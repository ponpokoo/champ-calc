package com.pokechamp.calc.ui.components

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import kotlinx.coroutines.*
import kotlin.math.log10

internal class OfflineMicrophone(
    private val recognize: suspend OfflineMicrophone.(FloatArray) -> Bundle
) : VoiceRecognizer {
    var expectReadyTone = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var events: RecognitionListener
    @Volatile private var stopping = false
    private var feedback: (VoiceFeedback) -> Unit = {}
    override fun setFeedbackListener(listener: (VoiceFeedback) -> Unit) { feedback = listener }
    fun reportStage(stage: VoiceFeedback.Stage) {
        scope.launch { feedback(stage) }
    }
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
                val result = recognize(samples)
                ensureActive()
                val text = result.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) events.onError(SpeechRecognizer.ERROR_NO_MATCH)
                else events.onResults(result)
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
        val min = AudioRecord.getMinBufferSize(VoiceAudio.RATE, channel, pcm)
        check(min > 0)
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, VoiceAudio.RATE,
            channel, pcm, maxOf(min, VoiceAudio.RATE))
        val frame = ShortArray(VoiceAudio.FRAME)
        try {
            mic.startRecording()
            check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            withContext(Dispatchers.Main) { events.onReadyForSpeech(null) }
            val audio = VoiceAudio(expectReadyTone)
            var frames = 0
            var lastSilence = 0f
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
                    if (audio.silenceFraction != lastSilence) {
                        lastSilence = audio.silenceFraction
                        feedback(VoiceFeedback.Silence(lastSilence))
                    }
                    events.onRmsChanged((8 * log10(audio.rms.coerceAtLeast(1.0) / 100)).toFloat())
                }
            }
            if (audio.speaking) audio.waveform() else null
        } finally {
            mic.release()
        }
    }
}
