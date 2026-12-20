package com.pokechamp.calc.ui.components

import com.pokechamp.calc.ui.calc.VoiceFieldNeeded

// Use the displayed, already-rounded verdict (including the two-turn simulation).
private val verdict = Regex("""(確定|乱数)([0-9]+)発(?: \(([0-9]+)\.([0-9])%\))?""")

internal fun voiceResultClips(summary: String): List<String> {
    when (summary) {
        "無効" -> return listOf("results/immune.ogg")
        "0ダメージ" -> return listOf("results/zero.ogg")
    }
    val (kind, count, integer, decimal) = verdict.matchEntire(summary)?.destructured ?: return emptyList()
    val hits = count.toIntOrNull() ?: return emptyList()
    if (hits >= 10) return listOf("results/ten_plus.ogg")
    if (hits < 1) return emptyList()
    val prefix = if (kind == "確定") "sure" else "roll"
    val result = "results/${prefix}_$hits.ogg"
    if (prefix == "sure" || hits > 2) return listOf(result)
    val percent = when (val tenths = (integer + decimal).toIntOrNull()) {
        0 -> "below"
        1000 -> "above"
        in 1..999 -> "pct_" + tenths.toString().padStart(3, '0')
        else -> return listOf(result)
    }
    return listOf(result, "percent/$percent.ogg")
}

internal enum class VoicePrompt(val clip: String) {
    RETRY("retry"), CHOOSE("choose"), ATTACKER("attacker"), DEFENDER("defender"),
    MOVE("move"), MISSING("missing"), VALUES("values"), FAILED("failed")
}

internal fun adjustmentPrompt(
    missing: List<VoiceFieldNeeded>, warnings: List<String>, ambiguous: Boolean
): VoicePrompt = when {
    ambiguous -> VoicePrompt.CHOOSE
    missing.size > 1 -> VoicePrompt.MISSING
    missing.singleOrNull() == VoiceFieldNeeded.ATTACKER -> VoicePrompt.ATTACKER
    missing.singleOrNull() == VoiceFieldNeeded.DEFENDER -> VoicePrompt.DEFENDER
    missing.singleOrNull() == VoiceFieldNeeded.MOVE -> VoicePrompt.MOVE
    warnings.any { "SP" in it || "ランク" in it || "HP" in it || "→" in it } -> VoicePrompt.VALUES
    else -> VoicePrompt.CHOOSE
}
