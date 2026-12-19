package com.pokechamp.calc.ui.components

import android.content.Context
import android.os.Bundle
import android.speech.SpeechRecognizer
import com.pokechamp.calc.PokeChampApp
import com.pokechamp.calc.ui.calc.CalcUiState
import kotlinx.coroutines.*

// The optional build shares the existing offline microphone slot with Whisper.
internal object WhisperSupport {
    const val available = true
    val engine = VoiceEngine.HUBERT
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private var model: HubertEngine? = null
    private var expiry: Job? = null

    fun create(context: Context): VoiceRecognizer {
        val app = context.applicationContext as PokeChampApp
        return OfflineMicrophone { audio ->
            val report = this::reportStage
            val catalog = app.container.masterDataRepository.load()
            withContext(worker.coroutineContext.minusKey(Job)) {
                expiry?.cancel()
                val decoder = model ?: run {
                    report(VoiceFeedback.Stage.LOADING)
                    HubertEngine(app).also { model = it }
                }
                try {
                    val state = CalcUiState(isLoading=false, catalog=catalog, isVoiceInputSheetOpen=true)
                    val result = decoder.recognize(audio, state, report)
                    Bundle().apply {
                        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(result.text))
                        putBoolean("hubert.hold", result.hold.isNotEmpty())
                        putStringArrayList("hubert.options", ArrayList(result.choices))
                    }
                } finally {
                    expiry = worker.launch {
                        delay(60000)
                        model?.close()
                        model = null
                    }
                }
            }
        }
    }
}
