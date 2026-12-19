package com.pokechamp.calc.ui.components

import android.speech.RecognitionListener

// Request a short speech endpoint. The app separately keeps unfinished drafts open.
internal const val VOICE_SILENCE_MS = 1_200
internal const val VOICE_DRAFT_WAIT_MS = 5_000L

internal sealed interface VoiceFeedback {
    data class Silence(val fraction: Float) : VoiceFeedback
    enum class Stage(val label: String) : VoiceFeedback {
        LOADING("認識モデルを準備中…"),
        ANALYZING("音声を解析中…"),
        MATCHING("辞書と照合中…"),
        RETRYING("候補を再確認中…")
    }
}

internal interface VoiceRecognizer {
    fun setFeedbackListener(listener: (VoiceFeedback) -> Unit) = Unit
    fun setRecognitionListener(listener: RecognitionListener)
    fun startListening()
    fun stopListening()
    fun cancel()
    fun destroy()
}
