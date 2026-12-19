package com.pokechamp.calc.ui.components

import android.content.Context
import android.os.Bundle
import android.speech.SpeechRecognizer
import com.k2fsa.sherpa.onnx.*
import kotlinx.coroutines.*

internal object WhisperSupport {
    const val available = true
    val engine = VoiceEngine.WHISPER
    fun create(context: Context): VoiceRecognizer = OfflineMicrophone { samples ->
        val text = transcribe(context.applicationContext, samples)
        Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text)) }
    }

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
