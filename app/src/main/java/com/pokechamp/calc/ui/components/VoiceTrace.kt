package com.pokechamp.calc.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.VoiceDecision
import com.pokechamp.calc.ui.calc.VoiceTarget

// Release builds supply no recorder. All callbacks run on the main thread.
internal interface VoiceTrace {
    val options: VoiceOptions
    val whisperAvailable: Boolean
    fun whisper(context: android.content.Context): VoiceRecognizer
    fun requested(request: VoiceRequest)
    fun earlyRetry(error: Int, elapsed: Long)
    @Composable fun Button(modifier: Modifier, onOpen: () -> Unit)
    fun start(target: VoiceTarget?, state: CalcUiState)
    fun speech()
    fun first(source: String)
    fun speechEnd()
    fun received(source: String, candidates: List<String>, prefix: String)
    fun decided(state: CalcUiState, batch: VoiceCandidates, decision: VoiceDecision)
    fun applied(command: ParsedVoiceCommand, automatic: Boolean)
    fun stopping(reason: String)
    fun end(reason: String, partial: String = "")
}
