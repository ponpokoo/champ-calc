package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatType

/**
 * Parsed result of a single voice utterance (e.g. "ガブリアスA182地震 ヒードランHP100％").
 */
data class ParsedVoiceCommand(
    val rawText: String,
    val attackerSpecies: PokemonSpecies? = null,
    val attackerActualStats: Map<StatType, Int> = emptyMap(),
    val move: MoveData? = null,
    val defenderSpecies: PokemonSpecies? = null,
    val defenderActualStats: Map<StatType, Int> = emptyMap(),
    val defenderHpPercent: Int? = null
) {
    val isEmpty: Boolean
        get() = attackerSpecies == null &&
            attackerActualStats.isEmpty() &&
            move == null &&
            defenderSpecies == null &&
            defenderActualStats.isEmpty() &&
            defenderHpPercent == null

    val matchScore: Int
        get() = (if (attackerSpecies != null) 3 else 0) +
            attackerActualStats.size * 2 +
            (if (move != null) 3 else 0) +
            (if (defenderSpecies != null) 3 else 0) +
            defenderActualStats.size * 2 +
            (if (defenderHpPercent != null) 2 else 0)

    /** Concise human-readable summary of what was parsed for UI confirmation. */
    fun toSummaryJa(): String {
        val atkParts = buildList {
            attackerSpecies?.let { add(it.nameJa) }
            attackerActualStats.forEach { (stat, value) -> add("${stat.shortCode()}$value") }
            move?.let { add(it.nameJa) }
        }
        val defParts = buildList {
            defenderSpecies?.let { add(it.nameJa) }
            defenderActualStats.forEach { (stat, value) -> add("${stat.shortCode()}$value") }
            defenderHpPercent?.let { add("HP$it%") }
        }
        return when {
            atkParts.isNotEmpty() && defParts.isNotEmpty() ->
                "${atkParts.joinToString(" ")} → ${defParts.joinToString(" ")}"
            atkParts.isNotEmpty() -> atkParts.joinToString(" ")
            defParts.isNotEmpty() -> "防御: ${defParts.joinToString(" ")}"
            else -> ""
        }
    }

    private fun StatType.shortCode(): String = when (this) {
        StatType.HP -> "H"
        StatType.ATK -> "A"
        StatType.DEF -> "B"
        StatType.SPA -> "C"
        StatType.SPD -> "D"
        StatType.SPE -> "S"
    }
}

/**
 * Pure-Kotlin offline parser for standardized Pokémon Champions voice commands.
 *
 * Supported single-utterance format:
 *   [攻撃ポケモン] [実数値(H/A/B/C/D/S+数値)] [技名] [防御ポケモン] [実数値] [HP割合(%)]
 *
 * Examples:
 * - "ガブリアスA182地震 ヒードランHP100％"
 * - "ガブリアス A182 じしん ヒードラン H198 B126 HP80%"
 * - "ガブリアスA182地震" (attacker only)
 * - "防御 ヒードラン HP50%" (defender only)
 */
object VoiceCommandParser {

    private enum class ParseSide { ATTACKER, DEFENDER }

    private sealed interface DictionaryEntry {
        val key: String
        val isPrimaryName: Boolean

        data class SpeciesEntry(
            override val key: String,
            override val isPrimaryName: Boolean,
            val species: PokemonSpecies
        ) : DictionaryEntry

        data class MoveEntry(
            override val key: String,
            override val isPrimaryName: Boolean,
            val move: MoveData
        ) : DictionaryEntry
    }

    private val hpPercentRegex = Regex("^(?:hp|h)?\\s*(\\d{1,3})\\s*(?:%|ぱーせんと)")
    private val statValueRegex = Regex("^([habcds])\\s*(\\d{2,3})(?!\\s*(?:%|ぱーせんと))")
    private val defenderPrefixKeywords = listOf("ぼうぎょ", "防御", "うけ", "受け", "あいて", "相手")

    /**
     * Parses multiple recognition hypotheses (e.g. from Android SpeechRecognizer RESULTS_RECOGNITION)
     * and returns the highest-scoring non-empty command, or null if none matched.
     */
    fun parseBest(
        candidates: List<String>,
        speciesList: List<PokemonSpecies>,
        movesList: List<MoveData>
    ): ParsedVoiceCommand? = IndexedParser(speciesList, movesList).parseBest(candidates)

    /**
     * Parses a single utterance string.
     */
    fun parse(
        rawText: String,
        speciesList: List<PokemonSpecies>,
        movesList: List<MoveData>
    ): ParsedVoiceCommand = IndexedParser(speciesList, movesList).parse(rawText)

    internal class IndexedParser(speciesList: List<PokemonSpecies>, movesList: List<MoveData>) {
        private val index by lazy { buildDictionaryIndex(speciesList, movesList) }

        fun parse(rawText: String): ParsedVoiceCommand {
            if (rawText.isBlank()) return ParsedVoiceCommand(rawText = rawText)
            return parseWithIndex(rawText, index)
        }

        fun parseBest(candidates: List<String>): ParsedVoiceCommand? {
            var best: ParsedVoiceCommand? = null
            for (raw in candidates) {
                val parsed = parse(raw)
                if (!parsed.isEmpty && (best == null || parsed.matchScore > best.matchScore)) {
                    best = parsed
                }
            }
            return best
        }
    }

    private fun parseWithIndex(
        rawText: String,
        index: Map<Char, List<DictionaryEntry>>
    ): ParsedVoiceCommand {
        val normalized = normalize(rawText)
        if (normalized.isEmpty()) return ParsedVoiceCommand(rawText = rawText)

        var currentSide = ParseSide.ATTACKER
        var attackerSpecies: PokemonSpecies? = null
        val attackerStats = linkedMapOf<StatType, Int>()
        var move: MoveData? = null
        var defenderSpecies: PokemonSpecies? = null
        val defenderStats = linkedMapOf<StatType, Int>()
        var defenderHpPercent: Int? = null

        var pos = 0
        while (pos < normalized.length) {
            val ch = normalized[pos]
            if (isSeparator(ch)) {
                pos++
                continue
            }

            // 1. Check HP percentage (e.g., "hp100%", "100%", "hp80ぱーせんと")
            val hpMatch = hpPercentRegex.find(normalized.substring(pos))
            if (hpMatch != null && !isPrecededByAsciiLetter(normalized, pos)) {
                val pct = hpMatch.groupValues[1].toIntOrNull()
                if (pct != null) {
                    defenderHpPercent = pct.coerceIn(1, 100)
                    pos += hpMatch.value.length
                    continue
                }
            }

            // 2. Check stat actual value (e.g., "a182", "h 198", "b126")
            val statMatch = statValueRegex.find(normalized.substring(pos))
            if (statMatch != null && !isPrecededByAsciiLetter(normalized, pos)) {
                val statLetter = statMatch.groupValues[1]
                val statValue = statMatch.groupValues[2].toIntOrNull()
                val statType = letterToStatType(statLetter)
                if (statType != null && statValue != null && statValue in 1..999) {
                    if (currentSide == ParseSide.ATTACKER) {
                        attackerStats[statType] = statValue
                    } else {
                        defenderStats[statType] = statValue
                    }
                    pos += statMatch.value.length
                    continue
                }
            }

            // 3. Longest-match against species & moves dictionary
            val bestEntry = findLongestMatch(
                normalized = normalized,
                pos = pos,
                index = index,
                preferMove = currentSide == ParseSide.ATTACKER && attackerSpecies != null && move == null
            )
            if (bestEntry != null) {
                when (bestEntry) {
                    is DictionaryEntry.SpeciesEntry -> {
                        if (currentSide == ParseSide.ATTACKER) {
                            if (attackerSpecies == null) {
                                attackerSpecies = bestEntry.species
                            } else {
                                currentSide = ParseSide.DEFENDER
                                defenderSpecies = bestEntry.species
                            }
                        } else {
                            defenderSpecies = bestEntry.species
                        }
                    }

                    is DictionaryEntry.MoveEntry -> {
                        if (move == null || currentSide == ParseSide.ATTACKER) {
                            move = bestEntry.move
                        }
                    }
                }
                pos += bestEntry.key.length
                continue
            }

            // 4. Explicit defender side keyword (e.g., "防御 ヒードラン HP80%")
            val defKeyword = defenderPrefixKeywords.firstOrNull { normalized.startsWith(it, pos) }
            if (defKeyword != null) {
                currentSide = ParseSide.DEFENDER
                pos += defKeyword.length
                continue
            }

            // Skip unrecognized character (particles like の/に/で, etc.)
            pos++
        }

        return ParsedVoiceCommand(
            rawText = rawText,
            attackerSpecies = attackerSpecies,
            attackerActualStats = attackerStats,
            move = move,
            defenderSpecies = defenderSpecies,
            defenderActualStats = defenderStats,
            defenderHpPercent = defenderHpPercent
        )
    }

    private fun buildDictionaryIndex(
        speciesList: List<PokemonSpecies>,
        movesList: List<MoveData>
    ): Map<Char, List<DictionaryEntry>> {
        val entries = ArrayList<DictionaryEntry>(speciesList.size * 3 + movesList.size * 3)

        for (species in speciesList) {
            val keys = buildCandidateKeys(species.nameJa, species.nameEn, species.searchKeys)
            val primaryNorm = normalizeKey(species.nameJa)
            for (key in keys) {
                entries.add(
                    DictionaryEntry.SpeciesEntry(
                        key = key,
                        isPrimaryName = key == primaryNorm,
                        species = species
                    )
                )
            }
        }

        for (move in movesList) {
            val keys = buildCandidateKeys(move.nameJa, move.nameEn, move.searchKeys)
            val primaryNorm = normalizeKey(move.nameJa)
            for (key in keys) {
                entries.add(
                    DictionaryEntry.MoveEntry(
                        key = key,
                        isPrimaryName = key == primaryNorm,
                        move = move
                    )
                )
            }
        }

        // Group by first char and sort longest-first (primary names first on ties)
        return entries
            .groupBy { it.key[0] }
            .mapValues { (_, list) ->
                list.sortedWith(
                    compareByDescending<DictionaryEntry> { it.key.length }
                        .thenByDescending { it.isPrimaryName }
                )
            }
    }

    private fun buildCandidateKeys(
        nameJa: String,
        nameEn: String,
        searchKeys: List<String>
    ): Set<String> {
        val result = linkedSetOf<String>()
        val rawKeys = buildList {
            add(nameJa)
            add(nameEn)
            addAll(searchKeys)
        }
        for (raw in rawKeys) {
            val norm = normalizeKey(raw)
            if (norm.length < 2) continue
            // Avoid 2-char pure ASCII keys colliding with "hp" or stat tokens
            if (norm.all { it in 'a'..'z' } && norm.length < 3) continue
            result.add(norm)
        }
        return result
    }

    private fun findLongestMatch(
        normalized: String,
        pos: Int,
        index: Map<Char, List<DictionaryEntry>>,
        preferMove: Boolean
    ): DictionaryEntry? {
        val candidates = index[normalized[pos]] ?: return null
        var best: DictionaryEntry? = null
        for (entry in candidates) {
            if (best != null && entry.key.length < best.key.length) break
            if (!normalized.startsWith(entry.key, pos)) continue
            // For pure-ASCII keys, require word boundaries so we don't match inside another ASCII word
            if (entry.key.all { it in 'a'..'z' }) {
                if (isPrecededByAsciiLetter(normalized, pos)) continue
                val endPos = pos + entry.key.length
                if (endPos < normalized.length && normalized[endPos] in 'a'..'z') continue
            }
            if (best == null) {
                best = entry
            } else if (entry.key.length == best.key.length) {
                val entryPreferred = if (preferMove) entry is DictionaryEntry.MoveEntry else entry is DictionaryEntry.SpeciesEntry
                val bestPreferred = if (preferMove) best is DictionaryEntry.MoveEntry else best is DictionaryEntry.SpeciesEntry
                if (entryPreferred && !bestPreferred) {
                    best = entry
                }
            }
        }
        return best
    }

    private fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                in '\u30A1'..'\u30F6' -> (ch.code - 0x60).toChar() // Katakana -> Hiragana
                in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar() // Fullwidth ASCII -> Halfwidth
                '\u3000' -> ' '
                'ー', '－', '―', '‐' -> 'ー'
                else -> ch
            }
            sb.append(mapped.lowercaseChar())
        }
        return sb.toString().trim()
    }

    private fun normalizeKey(input: String): String =
        normalize(input).replace(" ", "")

    private fun isSeparator(ch: Char): Boolean =
        ch.isWhitespace() || ch in "、,。./・:：;；"

    private fun isPrecededByAsciiLetter(text: String, pos: Int): Boolean =
        pos > 0 && text[pos - 1] in 'a'..'z'

    private fun letterToStatType(letter: String): StatType? = when (letter) {
        "h" -> StatType.HP
        "a" -> StatType.ATK
        "b" -> StatType.DEF
        "c" -> StatType.SPA
        "d" -> StatType.SPD
        "s" -> StatType.SPE
        else -> null
    }
}
