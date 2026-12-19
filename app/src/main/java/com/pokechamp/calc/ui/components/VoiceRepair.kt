package com.pokechamp.calc.ui.components

import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.ui.calc.VoiceDecision

internal data class VoiceRepair(
    val text: String,
    val notes: List<String>,
    val alternatives: List<String> = emptyList(),
    val includesDraft: Boolean = false,
    val matches: List<VoiceMatch> = emptyList()
)

@kotlinx.serialization.Serializable
internal data class VoiceMatch(
    val input: String, val first: String, val second: String,
    val similarity: Float, val gap: Float, val passes: Boolean
)

// An ASR pause can split a name in two. Retry with just the uncommitted draft.
internal fun repairAnswer(
    prefix: String,
    answer: String,
    repair: (String) -> VoiceRepair?
): VoiceRepair? {
    val single = repair(answer)
    if (prefix.isBlank() || single?.notes?.isNotEmpty() == true) return single
    val combined = repair("$prefix $answer")
    return if (combined != null && combined.notes.isNotEmpty()) combined.copy(includesDraft = true) else single
}

internal data class VoiceCandidates(val answers: List<String>, val fixes: List<VoiceRepair?>) {
    val includesDraft = fixes.indices.filter { fixes[it]?.includesDraft == true }.toSet()
    fun chosen(decision: VoiceDecision) = fixes.getOrNull(decision.sourceIndex)
    fun hasChoices(decision: VoiceDecision): Boolean =
        !fixes.getOrNull(decision.sourceIndex.coerceAtLeast(0))?.alternatives.isNullOrEmpty()
}

internal fun repairCandidates(
    prefix: String, answers: List<String>, repair: ((String) -> VoiceRepair?)?
): VoiceCandidates {
    val lines = answers.take(5)
    val cache = mutableMapOf<String, VoiceRepair?>()
    val fixes = lines.map { answer ->
        if (repair == null) null else repairAnswer(prefix, answer) { text ->
            if (text !in cache) cache[text] = repair(text)
            cache[text]
        }
    }
    return VoiceCandidates(lines.mapIndexed { i, line -> fixes[i]?.text ?: line }, fixes)
}

internal fun ParsedVoiceCommand.withRepair(fix: VoiceRepair?): ParsedVoiceCommand =
    if (fix == null || fix.notes.isEmpty() || !rawText.endsWith(fix.text)) this
    else copy(corrections = corrections + fix.notes)

internal fun VoiceDecision.withRepair(fix: VoiceRepair?): VoiceDecision =
    if (fix == null) this else copy(best = best?.withRepair(fix))
