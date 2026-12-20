package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.*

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
    val defenderHpPercent: Int? = null,
    val attack: VoiceSide = VoiceSide(),
    val defense: VoiceSide = VoiceSide(),
    val field: VoiceField = VoiceField(),
    val warnings: List<String> = emptyList(),
    val alternatives: List<String> = emptyList(),
    val corrections: List<String> = emptyList(),
    val endsOnDefense: Boolean = false,
    val sideSpecified: Boolean = false,
    val moveArgument: VoiceMoveArgument? = null
) {
    val isEmpty: Boolean
        get() = attackerSpecies == null &&
            attackerActualStats.isEmpty() &&
            move == null &&
            defenderSpecies == null &&
            defenderActualStats.isEmpty() &&
            defenderHpPercent == null && attack == VoiceSide() && defense == VoiceSide() && this.field == VoiceField()

    val matchScore: Int
        get() = (if (attackerSpecies != null) 3 else 0) +
            attackerActualStats.size * 2 +
            (if (move != null) 3 else 0) +
            (if (defenderSpecies != null) 3 else 0) +
            defenderActualStats.size * 2 +
            (if (defenderHpPercent != null) 2 else 0) +
            2 * (attack.labels.size + defense.labels.size + this.field.labels.size) - warnings.size - corrections.size

    /** Concise human-readable summary of what was parsed for UI confirmation. */
    fun toSummaryJa(): String {
        val atkParts = buildList {
            attackerSpecies?.let { add(it.nameJa) }
            attackerActualStats.forEach { (stat, value) -> add("${stat.shortLabel}$value") }
            addAll(attack.labels)
            move?.let { add(it.nameJa + (moveArgument?.label ?: "")) }
        }
        val defParts = buildList {
            defenderSpecies?.let { add(it.nameJa) }
            defenderActualStats.forEach { (stat, value) -> add("${stat.shortLabel}$value") }
            addAll(defense.labels)
            defenderHpPercent?.let { add("HP$it%") }
        }
        val sides = when {
            atkParts.isNotEmpty() && defParts.isNotEmpty() ->
                "${atkParts.joinToString(" ")} → ${defParts.joinToString(" ")}"
            atkParts.isNotEmpty() -> atkParts.joinToString(" ")
            defParts.isNotEmpty() -> "防御: ${defParts.joinToString(" ")}"
            else -> ""
        }
        return (listOf(sides) + field.labels).filter { it.isNotEmpty() }.joinToString(" ")
    }
}

data class VoiceSide(
    val nature: Nature? = null,
    val item: ItemData? = null,
    val removeItem: Boolean = false,
    val sp: Map<StatType, Int> = emptyMap(),
    val stages: Map<StatType, Int> = emptyMap(),
    val burn: Boolean? = null,
    val ability: VoiceAbility? = null
) {
    val labels get() = buildList {
        nature?.let { add(it.labelJa) }
        ability?.let { add(it.label) }
        item?.let { add(it.nameJa) }
        if (removeItem) add("持ち物なし")
        sp.forEach { (stat, value) -> add("${stat.shortLabel} SP$value") }
        stages.forEach { (stat, value) -> add("${stat.shortLabel}${if (value >= 0) "+" else ""}$value") }
        burn?.let { add(if (it) "やけど" else "やけどなし") }
    }
}

enum class VoiceSwitch(val label: String) {
    ROCK("ステロ"), CRIT("急所"), REFLECT("リフレクター"), LIGHT("ひかりのかべ"), VEIL("オーロラベール")
}

data class VoiceField(
    val weather: Weather? = null,
    val terrain: Terrain? = null,
    val switches: Map<VoiceSwitch, Boolean> = emptyMap()
) {
    val labels get() = buildList {
        weather?.let { add("天候 " + it.labelJa) }
        terrain?.let { add("フィールド " + it.labelJa) }
        switches.forEach { (key, on) -> add(key.label + if (on) "" else "なし") }
    }
}

object VoiceCommandParser {
    fun parseBest(candidates: List<String>, speciesList: List<PokemonSpecies>, movesList: List<MoveData>) =
        IndexedParser(speciesList, movesList).parseBest(candidates)

    fun parse(rawText: String, speciesList: List<PokemonSpecies>, movesList: List<MoveData>) =
        IndexedParser(speciesList, movesList).parse(rawText)

    private data class Word(val key: String, val name: String, val value: Any, val primary: Boolean, val correction: Boolean)
    private enum class Marker { DEFENDER, ATTACKER, REMOVE_ITEM, BURN, END_BURN, MEGA }

    internal class IndexedParser(
        speciesList: List<PokemonSpecies>,
        movesList: List<MoveData>,
        items: List<ItemData> = emptyList(),
        aliases: Map<String, String> = emptyMap()
    ) {
        private val megaForms = speciesList.filter {
            it.formType == FormType.MEGA || it.formType == FormType.MEGA_Z
        }.groupBy { it.baseSpeciesId }

        private val index = buildList<Word> {
            val extra = aliases.entries.groupBy({ it.value }, { it.key })
            fun word(value: Any, name: String, keys: List<String> = emptyList()) {
                val main = normalize(name)
                val original = (listOf(name) + keys).map(::normalize).toSet()
                val corrections = extra[name].orEmpty().map(::normalize)
                (original + corrections).forEach { key ->
                    if (key.isEmpty()) return@forEach
                    if (value is ItemData && key == "めが") return@forEach
                    if (key.length < 2 && key !in corrections && key !in listOf("珠", "襷", "雨", "飴", "雪", "砂")) return@forEach
                    if (key.length < 3 && key.all { it in 'a'..'z' }) return@forEach
                    val correction = key !in original && (value is MoveData || value is PokemonSpecies)
                    add(Word(key, name, value, key == main, correction))
                }
            }
            // An explicit Mega name without X/Y must not parse as a stone plus the base species.
            val splitForms = speciesList.map { it.nameJa }.filter {
                it.startsWith("メガ") && it.last() in "XYZ"
            }.groupingBy { it.dropLast(1) }.eachCount()
            speciesList.forEach {
                val stem = it.nameJa.dropLast(1)
                val shared = if (splitForms.getOrDefault(stem, 0) > 1) listOf(stem) else emptyList()
                word(it, it.nameJa, it.searchKeys + it.nameEn + shared)
            }
            movesList.filter { it.isDamageCalculable }.forEach { word(it, it.nameJa, it.searchKeys + it.nameEn) }
            items.filterNot { it.id == "mega_stone_compatible" }.forEach { word(it, it.nameJa, it.searchKeys + it.nameEn) }
            items.firstOrNull { it.id == BattleIds.GENERIC_TYPE_BOOST_ITEM }?.let { word(it, "タイプ強化") }
            items.firstOrNull { it.id == BattleIds.GENERIC_TYPE_RESIST_BERRY }?.let { word(it, "半減") }
            voiceAbilities.forEach { (name, ability) -> word(ability, name) }
            Nature.entries.forEach { word(it, it.labelJa) }
            Terrain.entries.forEach {
                if (it == Terrain.NONE) word(it, "フィールドなし")
                else word(it, it.labelJa, listOf(it.labelJa.removeSuffix("フィールド")))
            }
            word(Weather.NONE, "天候なし", listOf("てんこうなし"))
            word(Weather.RAIN, "雨", listOf("あめ", "飴"))
            word(Weather.SUN, "晴れ", listOf("はれ"))
            word(Weather.SNOW, "雪", listOf("ゆき"))
            word(Weather.SANDSTORM, "砂", listOf("砂嵐", "すなあらし", "すな"))
            word(VoiceSwitch.ROCK, "ステロ", listOf("ステルスロック", "捨てろ"))
            word(VoiceSwitch.CRIT, "急所", listOf("きゅうしょ"))
            word(VoiceSwitch.REFLECT, "リフレクター", listOf("リフレク"))
            word(VoiceSwitch.LIGHT, "ひかりのかべ", listOf("光の壁", "光壁", "ひかりかべ"))
            word(VoiceSwitch.VEIL, "オーロラベール")
            word(Marker.DEFENDER, "防御", listOf("防御側", "ぼうぎょ", "受け", "うけ", "相手", "あいて"))
            word(Marker.ATTACKER, "攻撃", listOf("攻撃側", "こうげき"))
            word(Marker.MEGA, "メガ")
            word(Marker.REMOVE_ITEM, "持ち物なし", listOf("もちものなし", "道具なし"))
            word(Marker.BURN, "やけど", listOf("火傷"))
            word(Marker.END_BURN, "やけどなし", listOf("火傷なし"))
        }.groupBy { it.key.first() }.mapValues { (_, words) ->
            words.sortedWith(compareByDescending<Word> { it.key.length }.thenByDescending { it.primary })
        }

        // Reuse only selectable item readings and nature names, including short item names.
        internal val conditionReadings by lazy {
            index.values.flatten().filter { word ->
                val value = word.value
                (value is Nature || value is ItemData && value.category != ItemCategory.MEGA_STONE) &&
                    word.key.length in 3..24 && word.key.all { it in 'ぁ'..'ゖ' || it == 'ー' }
            }.map { it.key to it.name }.distinct().sortedByDescending { it.first.length }
        }

        fun parseBest(candidates: List<String>): ParsedVoiceCommand? =
            candidates.map(::parse).filterNot { it.isEmpty }.maxByOrNull { it.matchScore }

        private val Word.isField get() = value is Weather || value is Terrain || value is VoiceSwitch

        // A short field name may be embedded in a misheard species (ダグラス, グリグラス).
        private fun fieldBoundary(tail: String): Boolean {
            var rest = tail
            while (rest.isNotEmpty()) {
                if (index[rest.first()].orEmpty().any { rest.startsWith(it.key) } ||
                    statPattern.containsMatchIn(rest) || hpPattern.containsMatchIn(rest)) return true
                if (rest.first() !in " のにでをがはと") return false
                rest = rest.drop(1)
            }
            return true
        }
        private val elekiSpeciesAlias = index['え'].orEmpty().any { it.value is PokemonSpecies && it.key == "えれき" }
        private val fieldReadings by lazy {
            index.values.flatten().filter { it.isField && it.key.length >= 3 &&
                !it.key.endsWith("なし") && it.key.all { c -> c in 'ぁ'..'ゖ' || c == 'ー' } }
        }

        // In the dedicated field mode only, try one sound change in a complete term.
        // Keep negation separate so a guess can never introduce or remove it.
        fun parseField(rawText: String): ParsedVoiceCommand {
            val exact = parse(rawText, fieldOnly = true)
            if (exact.warnings.isEmpty() || rawText.length > 200) return exact
            val notes = mutableListOf<String>()
            fun correct(text: String): String {
                val key = normalize(text)
                val term = key.removeSuffix("なし")
                if (term.length !in 3..16 || term.endsWith("な") || term.any { it !in 'ぁ'..'ゖ' && it != 'ー' }) return text
                val match = fieldReadings.filter { nearFieldReading(term, it.key) }
                    .distinctBy { it.value }.singleOrNull() ?: return text
                val replacement = match.name + key.removePrefix(term)
                notes.add("「$text」→$replacement")
                return replacement
            }
            val whole = correct(rawText)
            val repaired = if (notes.isNotEmpty()) whole else spaces.split(rawText.replace(beforeOff, "")).joinToString(" ") {
                if (parse(it, fieldOnly = true).warnings.isEmpty()) it else correct(it)
            }
            if (notes.isEmpty()) return exact
            val parsed = parse(repaired, fieldOnly = true)
            return if (parsed.warnings.isEmpty() && parsed.alternatives.isEmpty())
                parsed.copy(rawText = rawText, corrections = parsed.corrections + notes) else exact
        }

        private fun nearFieldReading(input: String, key: String): Boolean {
            if (input == key || kotlin.math.abs(input.length - key.length) > 1) return false
            val i = input.commonPrefixWith(key).length
            if (minOf(input.length, key.length) == 3) {
                // Short names such as ステロ: allow voicing differences only.
                return input.length == key.length && input.drop(i + 1) == key.drop(i + 1) &&
                    java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD).replace("\u3099", "") ==
                    java.text.Normalizer.normalize(key, java.text.Normalizer.Form.NFD).replace("\u3099", "")
            }
            if (i < 2 && !input.endsWith(key.takeLast(2))) return false
            val skipInput = if (input.length >= key.length) 1 else 0
            val skipKey = if (key.length >= input.length) 1 else 0
            return input.drop(i + skipInput) == key.drop(i + skipKey)
        }

        fun parse(
            rawText: String,
            selectedMove: MoveData? = null,
            startOnDefense: Boolean = false,
            fieldOnly: Boolean = false
        ): ParsedVoiceCommand {
            // Keep a spoken form attached to its species even when stats come between them.
            val text = normalize(rawText)
                .replace(aegislashForm, "$1$3$2")
                .replace(compactHpSpread, "$1$2 $3")
            val attack = SideBuilder()
            val defense = SideBuilder()
            var side = if (startOnDefense) defense else attack
            var field = VoiceField()
            var move: MoveData? = null
            var moveArgument: VoiceMoveArgument? = null
            var percent: Int? = null
            var extraSp: Int? = null
            val warnings = mutableListOf<String>()
            val alternatives = mutableListOf<String>()
            val corrections = mutableListOf<String>()
            val unknown = StringBuilder()
            var explicitAttacker = false
            var sideSpecified = false
            var pos = 0
            var unknownEnd = -1
            var lastSpeciesRange = IntRange.EMPTY
            fun conflict(exists: Boolean) {
                if (exists) warnings.add("同じ項目に複数の指定があります")
            }
            while (pos < text.length) {
                val rest = text.substring(pos)
                val hp = hpPattern.find(rest)
                if (hp != null) {
                    conflict(percent != null)
                    val value = hp.groupValues[1].toInt()
                    percent = value.coerceIn(1, 100)
                    if (percent != value) warnings.add("HPは1〜100%で指定してください")
                    pos += hp.value.length
                    continue
                }
                val numeric = statPattern.find(rest)
                if (numeric != null) {
                    val (prefix, key, suffix, sign, digits) = numeric.destructured
                    val stat = statNames.getValue(key)
                    val value = digits.toInt()
                    val unit = prefix + suffix
                    if (sign.isNotEmpty()) {
                        if (stat == StatType.HP || value > 6) warnings.add("ランク指定を確認してください")
                        else {
                            conflict(stat in side.stages)
                            side.stages[stat] = if (sign in listOf("-", "−", "まいなす")) -value else value
                        }
                    } else {
                        conflict(stat in side.actual || stat in side.sp)
                        val isSp = unit == "sp" || (unit.isEmpty() && value <= 32)
                        if (isSp && value > 32) warnings.add("SPは0〜32で指定してください")
                        else if (isSp) side.sp[stat] = value else side.actual[stat] = value
                        if (side === defense && stat == StatType.HP && isSp) {
                            val tail = extraPattern.find(rest.substring(numeric.value.length))
                            if (tail != null) {
                                extraSp = tail.groupValues[1].toInt()
                                pos += tail.value.length
                            }
                        }
                    }
                    pos += numeric.value.length
                    continue
                }
                // A phonetic correction may fill a missing slot, never overwrite one.
                // エレキ also names レジエレキ. Longer matches like エレキネット always take priority.
                val elekiTerrain = fieldOnly || !elekiSpeciesAlias || rest.startsWith("えれきなし") ||
                    (attack.species != null && defense.species != null)
                val matches = index[text[pos]].orEmpty().filter { entry ->
                    rest.startsWith(entry.key) && (!fieldOnly || entry.isField) &&
                        (fieldOnly || !entry.isField || (unknownEnd != pos &&
                            fieldBoundary(rest.drop(entry.key.length).removePrefix("なし")))) &&
                        (entry.key != "えれき" || (entry.value == Terrain.ELECTRIC) == elekiTerrain) &&
                        (!entry.correction || when (entry.value) {
                            is MoveData -> move == null
                            is PokemonSpecies -> defense.species == null
                            else -> true
                        })
                }
                val word = matches.firstOrNull()
                if (word == null) {
                    if (text[pos] !in " のにでをがはと") {
                        unknown.append(text[pos])
                        unknownEnd = pos + 1
                    } else if (unknownEnd == pos) unknownEnd++
                    pos++
                    continue
                }
                val tied = matches.takeWhile { it.key.length == word.key.length && it.primary == word.primary }
                if (tied.size > 1) {
                    warnings.add("「${word.key}」の候補を選んでください")
                    tied.forEach { alternatives.add(text.replaceRange(pos, pos + word.key.length, it.name)) }
                }
                if (word.correction) corrections.add("「${word.key}」→${word.name}")
                pos += word.key.length
                when (val value = word.value) {
                    is PokemonSpecies -> {
                        if (side === attack && (attack.species != null || (move != null && !explicitAttacker))) side = defense
                        conflict(side.species != null)
                        side.species = value
                        lastSpeciesRange = pos - word.key.length until pos
                    }
                    is MoveData -> {
                        conflict(move != null)
                        move = value
                        moveArgument = VoiceMoveArgument.read(value, text.substring(pos))
                        pos += moveArgument?.label?.length ?: 0
                        // Between Knock Off and the defender, "持ち物なし" describes the target.
                        if (value.specialRule == MoveSpecialRule.KNOCK_OFF &&
                            (text.startsWith("持ち物なし", pos) || text.startsWith("もちものなし", pos))
                        ) side = defense
                    }
                    is VoiceAbility -> {
                        conflict(side.ability != null)
                        side.ability = value
                    }
                    is Nature -> {
                        conflict(side.nature != null)
                        side.nature = value
                    }
                    is ItemData -> {
                        conflict(side.item != null || side.removeItem)
                        val remove = text.startsWith("なし", pos)
                        if (remove) pos += 2
                        side.item = value.takeUnless { remove }
                        side.removeItem = remove
                    }
                    is Weather -> {
                        conflict(field.weather != null)
                        val off = value != Weather.NONE && text.startsWith("なし", pos)
                        if (off) pos += 2
                        field = field.copy(weather = if (off) Weather.NONE else value)
                    }
                    is Terrain -> {
                        conflict(field.terrain != null)
                        val off = value != Terrain.NONE && text.startsWith("なし", pos)
                        if (off) pos += 2
                        field = field.copy(terrain = if (off) Terrain.NONE else value)
                    }
                    is VoiceSwitch -> {
                        conflict(value in field.switches)
                        val off = text.startsWith("なし", pos)
                        if (off) pos += 2
                        field = field.copy(switches = field.switches + (value to !off))
                    }
                    Marker.DEFENDER -> {
                        sideSpecified = true
                        side = defense
                    }
                    Marker.ATTACKER -> {
                        side = attack
                        sideSpecified = true
                        explicitAttacker = true
                    }
                    Marker.MEGA -> {
                        // Longer tokens (メガネ, メガホーン, メガ＋種族名) win in the index.
                        val base = side.species
                        val forms = if (base?.formType == FormType.BASE &&
                            lastSpeciesRange.last + 1 == pos - word.key.length
                        ) megaForms[base.id].orEmpty() else emptyList()
                        when (forms.size) {
                            0 -> warnings.add("メガシンカするポケモンを確認してください")
                            1 -> side.species = forms.single()
                            else -> {
                                warnings.add("メガシンカの候補を選んでください")
                                forms.forEach { alternatives.add(text.replaceRange(lastSpeciesRange.first, pos, it.nameJa)) }
                            }
                        }
                    }
                    Marker.REMOVE_ITEM -> {
                        conflict(side.item != null)
                        side.item = null
                        side.removeItem = true
                    }
                    Marker.BURN, Marker.END_BURN -> {
                        conflict(side.burn != null)
                        side.burn = value == Marker.BURN
                    }
                }
            }
            extraSp?.let { sp ->
                val stat = when ((move ?: selectedMove)?.category) {
                    MoveCategory.PHYSICAL -> StatType.DEF
                    MoveCategory.SPECIAL -> StatType.SPD
                    else -> null
                }
                if (stat == null || sp > 32 || stat in defense.actual || stat in defense.sp) {
                    warnings.add("SP $sp の振り先をBかDで指定してください")
                } else defense.sp[stat] = sp
            }
            if (unknown.isNotEmpty()) warnings.add("未認識「$unknown」")
            return ParsedVoiceCommand(
                rawText, attack.species, attack.actual, move, defense.species, defense.actual, percent,
                attack.build(), defense.build(), field, warnings.distinct(), alternatives.distinct(), corrections,
                endsOnDefense = side === defense, sideSpecified = sideSpecified, moveArgument = moveArgument
            )
        }
    }

    private class SideBuilder {
        var species: PokemonSpecies? = null
        var nature: Nature? = null
        var item: ItemData? = null
        var removeItem = false
        var burn: Boolean? = null
        var ability: VoiceAbility? = null
        val sp = linkedMapOf<StatType, Int>()
        val actual = linkedMapOf<StatType, Int>()
        val stages = linkedMapOf<StatType, Int>()
        fun build() = VoiceSide(nature, item, removeItem, sp, stages, burn, ability)
    }

    internal fun standaloneSp(text: String): Int? = normalize(text).toIntOrNull()?.takeIf { it in 0..StatSpread.MAX_PER_STAT }

    private val statNames = buildMap {
        StatType.entries.forEach {
            put(it.shortLabel.lowercase(), it)
            put(it.labelJa, it)
        }
        put("えー", StatType.ATK)
        put("えい", StatType.ATK)
        put("攻撃", StatType.ATK)
        put("びー", StatType.DEF)
        put("防御", StatType.DEF)
        put("しー", StatType.SPA)
        put("特攻", StatType.SPA)
        put("でぃー", StatType.SPD)
        put("特防", StatType.SPD)
        put("えす", StatType.SPE)
        put("素早さ", StatType.SPE)
        put("えいち", StatType.HP)
        put("えっち", StatType.HP)
        put("えいじ", StatType.HP)
        put("えーち", StatType.HP)
        put("えいちぴー", StatType.HP)
        put("えっちぴー", StatType.HP)
    }
    private val hpPattern = Regex("^(?:残り|のこり)?(?:hp|えいちぴー|えっちぴー|h)?(\\d{1,3})(?:%|ぱーせんと)")
    private val statPattern = Regex(
        "^(sp|実数値|じっすうち)?(${statNames.keys.joinToString("|")})(sp|実数値|じっすうち)?" +
            "(?:(?:らんく)?([+−-]|ぷらす|まいなす))?(\\d{1,3})(?!\\d)"
    )
    private val aegislashForm = Regex(
        "((?:ぎる|でぃれ|でいれ|でぃる)がるど)" +
            "((?:(?:${statNames.keys.joinToString("|")})[0-9]{1,3})*)" +
            "(しーるど|ぶれーど)(?:ふぉるむ)?"
    )
    private val compactHpSpread = Regex("(h|えいち|えっち|えいじ)([0-2]\\d|3[0-2])([0-2]\\d|3[0-2])(?!\\d|%|ぱーせんと)")
    private val extraPattern = Regex("^ (\\d{1,2})(?!\\d|%|ぱーせんと)")
    private val kanjiNumber = Regex("(?:(?!八巻)[〇零一二三四五六七八九十百])+")
    private val spaces = Regex("[\\s、。,・:;]+")
    private val beforeOff = Regex("[\\s　]+(?=なし|無し|ナシ)")
    private val digitGap = Regex("(?<=\\d) (?=\\d)")

    private fun normalize(input: String): String {
        val kana = java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFKC)
            .lowercase().map { if (it in 'ァ'..'ヶ') it - 0x60 else it }.joinToString("")
        // Avoid joining 八 to a preceding number in A182八巻.
        val digits = kanjiNumber.replace(kana) { match ->
            var total = 0
            var value = 0
            for (c in match.value) {
                if (c == '十' || c == '百') {
                    total += maxOf(1, value) * if (c == '十') 10 else 100
                    value = 0
                } else value = value * 10 + "〇一二三四五六七八九".indexOf(c).coerceAtLeast(0)
            }
            (total + value).toString()
        }
        return digits.replace(spaces, " ").replace(digitGap, "_").replace(" ", "").replace('_', ' ')
            .replace("無し", "なし")
    }
}
