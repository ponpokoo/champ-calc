package com.pokechamp.calc.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.LifecycleOwner
import androidx.compose.runtime.SideEffect
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.ui.calc.*

@Composable
internal fun rememberVoiceTrace(): VoiceTrace? {
    val owner = LocalActivity.current as? LifecycleOwner
    SideEffect { owner?.lifecycle?.addObserver(VoiceJournal) }
    return remember { VoiceRecorder() }
}

internal class VoiceRecorder(
    private val enabled: () -> Boolean = { VoiceJournal.book.value.enabled },
    private val now: () -> Long = { SystemClock.elapsedRealtime() },
    private val change: ((VoiceBook) -> VoiceBook) -> Unit = VoiceJournal::change
) : VoiceTrace {
    private var startTime = 0L
    private var entry: VoiceEntry? = null
    private var review: String? = null
    private var requestedEnd: String? = null
    private fun elapsed() = now() - startTime
    override val options get() = VoiceJournal.options.value
    override val whisperAvailable get() = WhisperSupport.available
    override fun whisper(context: android.content.Context) = WhisperSupport.create(context)

    override fun requested(request: VoiceRequest) {
        val row = entry ?: return
        entry = row.copy(engine = request.engine.label,
            hintCounts = row.hintCounts + request.hints.size)
    }

    override fun earlyRetry(error: Int, elapsed: Long) {
        entry = entry?.copy(earlyRetryError = error, earlyRetryAfterSpeechMs = elapsed)
    }

    @Composable override fun Button(modifier: Modifier, onOpen: () -> Unit) =
        VoiceJournalButton(modifier, onOpen)

    override fun start(target: VoiceTarget?, state: CalcUiState) {
        review = null
        if (!enabled()) return
        entry?.let {
            entry = it.copy(restarts = it.restarts + 1)
            return
        }
        requestedEnd = null
        startTime = now()
        val previous = if (state.isVoiceFollowUp) listOfNotNull(
            state.attacker?.species?.nameJa, state.selectedMove?.nameJa, state.defender?.species?.nameJa
        ).joinToString(" ") else null
        entry = VoiceEntry(target?.label ?: "まとめて", previous)
    }

    override fun speech() {
        entry?.let { entry = it.copy(speechMs = it.speechMs ?: elapsed(), speechEndMs = null) }
    }

    override fun first(source: String) {
        entry?.let { if (it.firstTextMs == null) entry = it.copy(firstTextMs = elapsed(), firstSource = source) }
    }

    override fun speechEnd() {
        entry?.let { entry = it.copy(speechEndMs = elapsed()) }
    }

    override fun received(source: String, candidates: List<String>, prefix: String) {
        val row = entry ?: return
        val step = RecognitionStep(source, elapsed(), candidates.take(5).map { it.take(500) }, prefix.take(500))
        entry = row.copy(steps = row.steps + step)
    }

    override fun decided(state: CalcUiState, batch: VoiceCandidates, decision: VoiceDecision) {
        val row = entry ?: return
        val step = row.steps.lastOrNull() ?: return
        val processing = elapsed() - step.atMs
        val target = VoiceTarget.entries.find { it.label == row.mode }
        val fix = batch.chosen(decision) ?: batch.fixes.firstOrNull().takeIf { decision.sourceIndex < 0 }
        val original = (step.prefix + " " + step.candidates[decision.sourceIndex.coerceAtLeast(0)]).trim()
        val dictionary = state.parseVoice(original, target == VoiceTarget.DEFENSE, target)
        val best = decision.best
        val missing = best?.let { state.missingVoiceFields(it).map { field -> field.label } }.orEmpty()
        val warnings = when {
            best == null -> dictionary.warnings
            decision.autoApply -> best.warnings
            else -> state.previewVoice(best).warnings
        }
        val outcome = when {
            best == null -> "未認識"
            !best.acceptedBy(target) -> "入力先違い"
            decision.ambiguous || best.alternatives.isNotEmpty() -> "候補競合"
            decision.autoApply -> "反映可能"
            missing.isNotEmpty() -> "必須不足"
            else -> "要確認"
        }
        val completed = step.copy(
            selectedRank = decision.sourceIndex.takeIf { it >= 0 }?.plus(1),
            correctedCandidates = batch.answers.map { it.take(500) },
            dictionarySummary = dictionary.toSummaryJa(), dictionaryNotes = dictionary.corrections,
            dictionaryWarnings = dictionary.warnings, suggested = fix?.text?.takeIf { fix.notes.isNotEmpty() },
            repairs = fix?.notes.orEmpty(), matches = fix?.matches.orEmpty().distinct(),
            selected = best?.rawText, parsed = best?.toSummaryJa(), warnings = warnings,
            missing = missing, decision = outcome, processingMs = processing
        )
        entry = row.copy(steps = row.steps.dropLast(1) + completed)
    }

    override fun applied(command: ParsedVoiceCommand, automatic: Boolean) {
        if (!automatic) {
            val id = review ?: return
            if (enabled()) change { it.update(id) { row -> row.copy(manual = command.toSummaryJa()) } }
            review = null
            return
        }
        val row = entry ?: return
        val applied = elapsed()
        entry = row.copy(
            autoApplied = row.autoApplied + command.toSummaryJa(),
            firstApplyMs = row.firstApplyMs ?: applied,
            endToApplyMs = if (row.firstApplyMs == null) row.speechEndMs?.let { applied - it } else row.endToApplyMs
        )
    }

    override fun stopping(reason: String) { requestedEnd = reason }

    override fun end(reason: String, partial: String) {
        if (reason == "取消") review = null
        val row = entry ?: return
        entry = null
        if (reason == "バックグラウンド" || (reason == "ログを表示" && row.steps.isEmpty() && partial.isBlank())) return
        if (row.steps.isNotEmpty() && row.autoApplied.isEmpty() && reason !in listOf("取消", "画面終了")) {
            review = row.id
        }
        val completed = row.copy(
            durationMs = elapsed(), partial = partial.take(500),
            endReason = if (reason == "受付終了") requestedEnd ?: reason else reason
        )
        change { if (it.enabled) it.append(completed) else it }
    }
}
