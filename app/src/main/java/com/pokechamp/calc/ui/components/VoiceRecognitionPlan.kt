package com.pokechamp.calc.ui.components

// One recovery per microphone session, even if the service repeats the same callback.
internal class EarlySpeechRetry {
    private var used = false
    fun reset() { used = false }
    fun allow(sinceSpeechMs: Long?, receivedText: Boolean, ending: Boolean): Boolean {
        if (used || ending || receivedText || sinceSpeechMs == null || sinceSpeechMs !in 0L..350L) return false
        used = true
        return true
    }
}
