package com.pokechamp.calc.ui.components

import android.content.Context
import com.pokechamp.calc.data.voice.VoiceCnn
import com.pokechamp.calc.data.voice.voiceKana
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.parseVoice

private object DebugModel {
    @Volatile private var cnn: VoiceCnn? = null
    fun get(context: Context) = cnn ?: synchronized(this) {
        cnn ?: context.assets.open("voice/cnn.bin").use { VoiceCnn(it) }.also { cnn = it }
    }
}

internal fun voiceRepair(context: Context, state: CalcUiState, text: String): VoiceRepair? {
    if (text.isBlank() || text.length > 200 || state.parseVoice(text).warnings.isEmpty()) return null
    return try {
        val matches = mutableListOf<VoiceMatch>()
        val fix = repairWords(state, text, DebugModel.get(context), matches)
        if (matches.isEmpty()) fix else (fix ?: VoiceRepair(text, emptyList())).copy(matches = matches)
    } catch (_: java.io.IOException) {
        null
    }
}

private val kanaRun = Regex("[ぁ-ゖァ-ヶー]+")
// Only substitute readings in a known context. Leave numbers, ranks and
// existing valid names untouched even when another word failed.
private val spokenReadings = listOf(
    Regex("容器|陽器|洋気") to "ようき",
    Regex("身長|新調") to "しんちょう",
    Regex("夕刊") to "ゆうかん",
    Regex("意地[っッ]?張[りリ]") to "いじっぱり",
    Regex("突撃(?=[ 　]*[ちチ])") to "とつげき",
    Regex("気合[いイ]?(?=[ 　]*[のノ])") to "きあい",
    Regex("命[のノ][玉球]") to "いのちのたま",
    Regex("弱点[ 　]*保険") to "じゃくてんほけん",
    Regex("食べ残し") to "たべのこし",
    Regex("進化[のノ]奇跡") to "しんかのきせき",
    Regex("足(?=[ 　]*[れレ])") to "あし",
    Regex("冷凍(?=[ 　]*[びビ])") to "れいとう"
)
private val protected = Regex("なし|ふぉるむ|しーるど|ぶれーど|えっくす|わい$|ぜっと")
private val conversational = setOf("ちょっと", "ちょっとまって", "だめーじ", "ぱーせんと", "くらいかな", "おねがい", "よろしく")

// Join only unresolved kana across whitespace. A number, punctuation or a known
// condition ends the span. Preserve the original offsets for replacement.
private fun kanaSpans(state: CalcUiState, text: String, join: Boolean): List<IntRange> {
    val spans = mutableListOf<IntRange>()
    var canExtend = false
    for (run in kanaRun.findAll(text)) {
        val word = voiceKana(run.value)
        val part = state.parseVoice(run.value, false)
        val fragment = word == "めが" || part.warnings.isNotEmpty() ||
            (part.attackerSpecies != null && voiceKana(part.attackerSpecies.nameJa) != word)
        if (fragment && canExtend && text.substring(spans.last().last + 1, run.range.first).isBlank()) {
            spans[spans.lastIndex] = spans.last().first..run.range.last
        } else {
            spans.add(run.range)
        }
        canExtend = fragment && (join || word == "めが")
    }
    return spans
}

internal fun repairWords(
    state: CalcUiState, text: String, cnn: VoiceCnn, matches: MutableList<VoiceMatch>? = null
): VoiceRepair? {
    val original = state.parseVoice(text)
    if (original.warnings.isEmpty() || original.alternatives.isNotEmpty()) return null
    val readings = mutableListOf<String>()
    var source = text
    for ((pattern, kana) in spokenReadings) {
        source = pattern.replace(source) { match ->
            if (state.parseVoice(match.value, false).warnings.isEmpty()) match.value else {
                readings.add("読み「${match.value}」→$kana")
                kana
            }
        }
    }
    val fix = repairKana(state, source, cnn, matches)
    if (readings.isEmpty()) return fix
    val result = fix ?: VoiceRepair(source, emptyList())
    val parsed = state.parseVoice(result.text)
    if (parsed.warnings.isNotEmpty() || parsed.alternatives.isNotEmpty()) return repairKana(state, text, cnn, matches)
    return result.copy(notes = readings + result.notes)
}

private fun repairKana(state: CalcUiState, text: String, cnn: VoiceCnn, matches: MutableList<VoiceMatch>?): VoiceRepair? {
    val separate = kanaSpans(state, text, join = false)
    val first = repairSpans(state, text, cnn, separate, matches)
    if (first != null && state.parseVoice(first.text).warnings.isEmpty()) return first
    val joined = kanaSpans(state, text, join = true)
    if (joined == separate) return first
    val second = repairSpans(state, text, cnn, joined, matches) ?: return first
    return if (first == null || state.parseVoice(second.text).warnings.isEmpty() ||
        second.notes.size > first.notes.size) second else first
}

private enum class Kind { SPECIES, MOVE, CONDITION }
private data class Edit(val range: IntRange, val name: String, val kind: Kind)

private fun repairSpans(
    state: CalcUiState, source: String, cnn: VoiceCnn, spans: List<IntRange>, matches: MutableList<VoiceMatch>?
): VoiceRepair? {
    val notes = mutableListOf<String>()
    val alternatives = mutableListOf<String>()
    var attempts = 0
    var corrected = source
    val edits = mutableListOf<Edit>()
    val readings = requireNotNull(state.catalog).voiceParser.conditionReadings
    search@ for (span in spans) {
        val offsets = span.filterNot { source[it].isWhitespace() }
        val word = voiceKana(source.substring(span))
        if (word.length !in 3..48 || word.length != offsets.size || protected.containsMatchIn(word)) continue
        var start = 0
        for (query in cnn.split(word, readings)) {
            val range = offsets[start]..offsets[start + query.length - 1]
            start += query.length
            if (query.length < 3 || query in conversational) continue
            val token = state.parseVoice(query, false)
            if (token.warnings.isEmpty() || token.alternatives.isNotEmpty()) continue
            if (++attempts > 6) break@search
            val hit = cnn.search(query)
            if (hit != null) matches?.add(VoiceMatch(query, hit.name, hit.secondName, hit.score, hit.gap, hit.passes))
            val condition = if (hit?.passes == true) null else cnn.condition(query, readings)
            if (hit?.passes == true) {
                edits.add(Edit(range, hit.name, if (hit.move) Kind.MOVE else Kind.SPECIES))
            } else if (condition != null) {
                edits.add(Edit(range, condition, Kind.CONDITION))
            } else if (hit != null && hit.score >= .70f && alternatives.isEmpty()) {
                // A confident first choice can still fail the automatic edit / form checks.
                // Allow a misheard メカ prefix only as an explicit user choice.
                val names = if (hit.gap < .15f) listOf(hit.name, hit.secondName) else listOf(hit.name)
                for (name in names) {
                    val mega = name.startsWith("メガ")
                    if (mega != query.startsWith("めが") && !(mega && query.startsWith("めか"))) continue
                    if (mega && cnn.hasMegaVariants(name) && hit.gap >= .15f) continue
                    val option = source.replaceRange(range, name)
                    val candidate = state.parseVoice(option)
                    if (candidate.warnings.isEmpty() && candidate.alternatives.isEmpty() &&
                        name in listOf(candidate.attackerSpecies?.nameJa, candidate.defenderSpecies?.nameJa, candidate.move?.nameJa)
                    ) alternatives.add(option)
                }
            }
        }
    }
    if (alternatives.isNotEmpty()) return VoiceRepair(source, emptyList(), alternatives)
    if (edits.isEmpty()) return null
    for ((range, name) in edits.asReversed()) {
        corrected = corrected.replaceRange(range, name)
        notes.add("AI「${source.substring(range)}」→$name")
    }
    val parsed = state.parseVoice(corrected)
    // Unknown words stay visible and block automatic application. Never bypass
    // conflicts, invalid values or ambiguous forms.
    if (parsed.warnings.any { !it.startsWith("未認識「") } || parsed.alternatives.isNotEmpty()) return null
    for ((_, name, kind) in edits) {
        val found = when (kind) {
            Kind.MOVE -> parsed.move?.nameJa == name
            Kind.SPECIES -> parsed.attackerSpecies?.nameJa == name || parsed.defenderSpecies?.nameJa == name
            Kind.CONDITION -> listOf(parsed.attack, parsed.defense).any {
                it.item?.nameJa == name || it.nature?.labelJa == name
            }
        }
        if (!found) return null
    }
    return VoiceRepair(corrected, notes.reversed())
}
