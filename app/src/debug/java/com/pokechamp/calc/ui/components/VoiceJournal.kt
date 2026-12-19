package com.pokechamp.calc.ui.components

import android.app.Activity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

@Serializable
internal data class RecognitionStep(
    val source: String,
    val atMs: Long,
    val candidates: List<String>,
    val prefix: String,
    val correctedCandidates: List<String> = emptyList(),
    val selectedRank: Int? = null,
    val dictionarySummary: String = "",
    val dictionaryNotes: List<String> = emptyList(),
    val dictionaryWarnings: List<String> = emptyList(),
    val suggested: String? = null,
    val repairs: List<String> = emptyList(),
    val matches: List<VoiceMatch> = emptyList(),
    val selected: String? = null,
    val parsed: String? = null,
    val warnings: List<String> = emptyList(),
    val missing: List<String> = emptyList(),
    val decision: String = "判定前",
    val processingMs: Long? = null
)

@Serializable
internal data class VoiceEntry(
    val mode: String,
    val previous: String?,
    val id: String = UUID.randomUUID().toString(),
    val startedAtEpochMs: Long = System.currentTimeMillis(),
    val restarts: Int = 0,
    val engine: String = "通常",
    val hintCounts: List<Int> = emptyList(),
    val earlyRetryError: Int? = null,
    val earlyRetryAfterSpeechMs: Long? = null,
    val speechMs: Long? = null,
    val firstTextMs: Long? = null,
    val firstSource: String? = null,
    val speechEndMs: Long? = null,
    val steps: List<RecognitionStep> = emptyList(),
    val partial: String = "",
    val autoApplied: List<String> = emptyList(),
    val firstApplyMs: Long? = null,
    val endToApplyMs: Long? = null,
    val manual: String? = null,
    val endReason: String = "",
    val durationMs: Long = 0,
    val rating: String = "未評価",
) {
    val outcome: String get() = when {
        autoApplied.isNotEmpty() -> "自動反映"
        endReason.startsWith("認識エラー") || endReason.endsWith("失敗") -> "エラー"
        endReason.endsWith("タイムアウト") -> "時間切れ"
        else -> steps.lastOrNull()?.decision ?: endReason
    }
}

internal data class VoiceBook(val enabled: Boolean = true, val entries: List<VoiceEntry> = emptyList()) {
    fun append(entry: VoiceEntry) = copy(entries = listOf(entry) + entries.take(499))
    fun update(id: String, edit: (VoiceEntry) -> VoiceEntry) =
        copy(entries = entries.map { if (it.id == id) edit(it) else it })
}

private fun List<String>.counts() = groupingBy { it }.eachCount().toList()
    .sortedByDescending { it.second }.toMap()

@Serializable
internal data class VoiceComparison(
    val total: Int, val applied: Int, val ratings: Map<String, Int>,
    val earlyRetries: Int, val medianFirstTextMs: Long?, val medianEndToApplyMs: Long?
)

@Serializable
internal data class VoiceSummary(
    val total: Int,
    val ratings: Map<String, Int>,
    val modes: Map<String, Int>,
    val outcomes: Map<String, Int>,
    val endings: Map<String, Int>,
    val withDictionaryCorrection: Int,
    val withRepairProposal: Int,
    val unknown: Map<String, Int>,
    val medianFirstTextMs: Long?,
    val medianEndToApplyMs: Long?,
    val endToApplySamples: Int,
    val comparison: Map<String, VoiceComparison> = emptyMap()
)

private fun List<Long>.median(): Long? {
    if (isEmpty()) return null
    val values = sorted()
    return (values[(size - 1) / 2] + values[size / 2]) / 2
}

internal fun VoiceBook.summary(): VoiceSummary {
    val endTimes = entries.mapNotNull { it.endToApplyMs }
    return VoiceSummary(
        entries.size, entries.map { it.rating }.counts(), entries.map { it.mode }.counts(),
        entries.map { it.outcome }.counts(), entries.map { it.endReason }.counts(),
        entries.count { row -> row.steps.any { it.dictionaryNotes.isNotEmpty() } },
        entries.count { row -> row.steps.any { it.repairs.isNotEmpty() } },
        entries.flatMap { row ->
            row.steps.flatMap { it.warnings }.filter { it.startsWith("未認識「") }
                .map { it.removePrefix("未認識「").removeSuffix("」") }.distinct()
        }.counts(),
        entries.mapNotNull { it.firstTextMs }.median(), endTimes.median(), endTimes.size,
        entries.groupBy { it.engine + if (it.hintCounts.any { n -> n > 0 }) "・ヒントあり" else "・ヒントなし" }
            .mapValues { (_, rows) ->
                VoiceComparison(rows.size, rows.count { it.autoApplied.isNotEmpty() }, rows.map { it.rating }.counts(),
                    rows.count { it.earlyRetryError != null }, rows.mapNotNull { it.firstTextMs }.median(),
                    rows.mapNotNull { it.endToApplyMs }.median())
            }
    )
}

@Serializable
internal data class VoiceExport(val summary: VoiceSummary, val entries: List<VoiceEntry>)

// The system document picker temporarily stops the activity during manual export.
internal object VoiceJournal : DefaultLifecycleObserver {
    val options = MutableStateFlow(if (WhisperSupport.engine == VoiceEngine.HUBERT)
        VoiceOptions(engine = VoiceEngine.HUBERT) else VoiceOptions())
    val book = MutableStateFlow(VoiceBook())
    var choosingDestination = false

    fun change(edit: (VoiceBook) -> VoiceBook) {
        book.value = edit(book.value)
    }

    override fun onStop(owner: LifecycleOwner) {
        if (!choosingDestination && (owner as? Activity)?.isChangingConfigurations != true) book.value = VoiceBook()
    }
}
