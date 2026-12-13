package com.pokechamp.calc.ui.components

internal object WhisperSupport {
    const val available = false
    fun create(context: android.content.Context): VoiceRecognizer = error("Whisper Tiny is not bundled")
}
