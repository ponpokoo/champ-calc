package com.pokechamp.calc.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import com.k2fsa.sherpa.onnx.*
import kotlinx.coroutines.*
import kotlin.math.log10

internal object WhisperSupport {
    const val available = true
    fun create(context: Context): VoiceRecognizer = WhisperMicrophone(context.applicationContext)

    // Serialize native calls. Reuse the model for follow-up commands, then free it after idle time.
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private var model: OfflineRecognizer? = null
    private var expiry: Job? = null

    private fun load(context: Context): OfflineRecognizer {
        val root = "sherpa-onnx-whisper-tiny/tiny"
        val config = OfflineRecognizerConfig().apply {
            modelConfig.whisper = OfflineWhisperModelConfig(
                encoder = "$root-encoder.int8.onnx",
                decoder = "$root-decoder.int8.onnx",
                language = "ja", task = "transcribe"
            )
            modelConfig.tokens = "$root-tokens.txt"
            modelConfig.modelType = "whisper"
            modelConfig.numThreads = 3
        }
        return OfflineRecognizer(context.assets, config)
    }

    suspend fun transcribe(context: Context, audio: FloatArray): String =
        withContext(worker.coroutineContext.minusKey(Job)) {
            expiry?.cancel()
            val decoder = model ?: load(context).also { model = it }
            try {
                ensureActive()
                val stream = decoder.createStream()
                try {
                    stream.acceptWaveform(audio, WhisperAudio.RATE)
                    decoder.decode(stream)
                    decoder.getResult(stream).text.trim()
                } finally {
                    stream.release()
                }
            } finally {
                expiry = worker.launch {
                    delay(60000)
                    model?.release()
                    model = null
                }
            }
        }
}

private class WhisperMicrophone(private val context: Context) : VoiceRecognizer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var events: RecognitionListener
    @Volatile private var stopping = false
    override fun setRecognitionListener(listener: RecognitionListener) { events = listener }
    override fun stopListening() { stopping = true }
    override fun cancel() = scope.cancel()
    override fun destroy() = cancel()

    override fun startListening() {
        scope.launch {
            var error = SpeechRecognizer.ERROR_AUDIO
            try {
                val samples = record()
                if (samples == null) {
                    events.onError(SpeechRecognizer.ERROR_NO_MATCH)
                    return@launch
                }
                events.onEndOfSpeech()
                error = SpeechRecognizer.ERROR_CLIENT
                val text = WhisperSupport.transcribe(context, samples)
                ensureActive()
                if (text.isBlank()) events.onError(SpeechRecognizer.ERROR_NO_MATCH)
                else events.onResults(Bundle().apply {
                    putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text))
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: LinkageError) {
                events.onError(SpeechRecognizer.ERROR_CLIENT)
            } catch (e: Exception) {
                ensureActive()
                events.onError(if (e is SecurityException) SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS else error)
            }
        }
    }

    @SuppressLint("MissingPermission") // VoiceInputSheet checks RECORD_AUDIO before starting.
    private suspend fun record(): FloatArray? = withContext(Dispatchers.IO) {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val pcm = AudioFormat.ENCODING_PCM_16BIT
        val min = AudioRecord.getMinBufferSize(WhisperAudio.RATE, channel, pcm)
        check(min > 0)
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, WhisperAudio.RATE,
            channel, pcm, maxOf(min, WhisperAudio.RATE))
        val audio = WhisperAudio()
        val frame = ShortArray(WhisperAudio.FRAME)
        try {
            mic.startRecording()
            check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            withContext(Dispatchers.Main) { events.onReadyForSpeech(null) }
            var frames = 0
            while (!stopping && !audio.finished) {
                ensureActive()
                var offset = 0
                while (offset < frame.size) {
                    val count = mic.read(frame, offset, frame.size - offset)
                    check(count > 0)
                    offset += count
                }
                val before = audio.speaking
                audio.append(frame)
                val start = !before && audio.speaking
                if (start || ++frames % 4 == 0) withContext(Dispatchers.Main) {
                    if (start) events.onBeginningOfSpeech()
                    events.onRmsChanged((8 * log10(audio.rms.coerceAtLeast(1.0) / 100)).toFloat())
                }
            }
        } finally {
            mic.release()
        }
        if (audio.speaking) audio.waveform() else null
    }
}
