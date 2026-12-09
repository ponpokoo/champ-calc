package com.pokechamp.calc.data.master

import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import java.text.Normalizer

data class ImportedPartyMember(
    val sourceName: String,
    val species: PokemonSpecies?,
    val nickname: String,
    val ability: AbilityData?,
    val item: ItemData?,
    val nature: Nature,
    val spread: StatSpread,
    val moves: List<MoveData?>,
    val notes: List<String>
)

data class PartyImportPreview(
    val members: List<ImportedPartyMember>,
    val error: String? = null
) {
    val memberCount: Int get() = members.count { it.species != null }
    val canSave: Boolean get() = error == null && memberCount > 0
}

internal object PartyTextImporter {
    private val blockSeparator = Regex("\\n(?:[^\\S\\n]*\\n)+")
    private val actualStat = Regex("""(\d+)\s*(?:\(\s*(\d+)\s*\))?""")
    private val namedStat = Regex("""(\d+)\s+([A-Za-z]+)""")
    private val showdownName = Regex("""^(.*?)(?:\s+\((.*)\))?$""")
    private val genderSuffix = Regex("""\s+\([MF]\)$""", RegexOption.IGNORE_CASE)
    private val stats = StatType.entries.associateBy { it.name.lowercase() }
    private val emptyValues = setOf("", "-", "なし", "none", "(none)", "no ability", "(no item)")

    fun parse(
        text: String,
        catalog: MasterDataSnapshot,
        showdownChampions: Boolean = false,
        maxMembers: Int = 6
    ): PartyImportPreview {
        val lines = text.replace("\r\n", "\n").replace('\r', '\n')
            .trimStart('\uFEFF').lines()
        val headers = lines.filter { it.trim().startsWith("===") }
        if (headers.size > 1) {
            return PartyImportPreview(emptyList(), "チームを1つずつ貼り付けてください。")
        }
        val champions = showdownChampions || headers.any {
            it.substringAfter('[').substringBefore(']').contains("champions", ignoreCase = true)
        }
        val blocks = lines.filterNot { it.trim().startsWith("===") }
            .joinToString("\n").trim().split(blockSeparator)
            .map { block -> block.lines().map(String::trim).filter(String::isNotEmpty) }
            .filter(List<String>::isNotEmpty)
        if (blocks.isEmpty() || blocks.size > maxMembers) {
            return PartyImportPreview(emptyList(), "1〜${maxMembers}体のパーティテキストを貼り付けてください。")
        }
        val members = blocks.map { parseMember(it, catalog, champions) }
        val error = if (members.none { it.species != null }) "取り込めるポケモンがありません。" else null
        return PartyImportPreview(members, error)
    }

    private fun parseMember(
        lines: List<String>,
        catalog: MasterDataSnapshot,
        champions: Boolean
    ): ImportedPartyMember {
        val notes = mutableListOf<String>()
        val heading = lines.first().replace('＠', '@')
        val rawName = heading.substringBefore('@').trim().replace(genderSuffix, "")
        val itemName = heading.substringAfter('@', "").trim()
        val nameParts = showdownName.matchEntire(rawName)
        val directSpecies = findSpecies(rawName, catalog.pokemonList)
        val species = directSpecies ?: nameParts?.groups?.get(2)?.value?.let {
            findSpecies(it, catalog.pokemonList)
        }
        val nickname = if (species != null && directSpecies == null) {
            nameParts?.groups?.get(1)?.value.orEmpty().trim()
        } else ""
        if (species == null) notes += "ポケモンを特定できないため、この個体は保存されません。"
        else if (!species.legalInCurrentReg) notes += "現在のレギュレーションの対象外です。"

        val item = lookup(itemName, "持ち物", notes, catalog.itemsList) {
            listOf(it.nameJa, it.nameEn, it.id) + it.searchKeys
        }
        val heldItem = if (species?.isMega == true && isEmptyValue(itemName)) {
            val stone = MegaItemSync.requiredMegaStoneIdFor(species, catalog.pokemonList)
                ?.let(catalog.itemById::get)
            if (stone != null) notes += "対応するメガストーン「${stone.nameJa}」を補いました。"
            stone
        } else {
            resolveHeldItem(species, item, catalog, notes)
        }

        var nature = Nature.SERIOUS
        var ability: AbilityData? = null
        var originalAbility: String? = null
        var spread = StatSpread.ZERO
        var actualValues: List<Int>? = null
        val moveNames = mutableListOf<String>()
        val seenFields = mutableSetOf<String>()
        for (line in lines.drop(1)) {
            val syntax = Normalizer.normalize(line, Normalizer.Form.NFKC)
            val field = syntax.substringBefore(':').trim().lowercase()
            val value = syntax.substringAfter(':', "").trim()
            val statParts = syntax.split('-').map { actualStat.matchEntire(it.trim()) }
            val kind = when {
                field in setOf("特性", "ability") -> "特性"
                field in setOf("能力補正", "性格") || syntax.endsWith(" Nature", true) -> "性格"
                field in setOf("evs", "sp", "sps", "stat points") ||
                    (statParts.size == 6 && statParts.any { it != null }) -> "能力配分"
                else -> null
            }
            if (kind != null && !seenFields.add(kind)) {
                notes += "${kind}の指定が複数あるため、追加の行を取り込みません: $line"
                continue
            }
            when (kind) {
                "特性" -> {
                    val beforeMega = value.substringAfter('(', "").substringBeforeLast(')').trim()
                    originalAbility = beforeMega.takeIf(String::isNotEmpty)
                    ability = lookup(value.substringBefore('(').trim(), "特性", notes, catalog.abilitiesList) {
                        listOf(it.nameJa, it.nameEn, it.id) + it.searchKeys
                    }
                }
                "性格" -> {
                    val name = if (':' in syntax) value else syntax.dropLast(" Nature".length).trim()
                    nature = Nature.entries.firstOrNull {
                        key(it.labelJa) == key(name) || key(it.name) == key(name)
                    } ?: Nature.SERIOUS.also { notes += "性格「$name」を特定できないため、無補正で保存します。" }
                }
                "能力配分" -> {
                    val parsedSpread = when {
                        field == "evs" && !champions -> {
                            notes += "EVs（$value）はSPに換算せず、SP 0で保存します。"
                            null
                        }
                        ':' in syntax -> parseNamedSpread(value)
                        statParts.all { it != null } -> {
                            val matches = statParts.filterNotNull()
                            actualValues = matches.mapNotNull { it.groupValues[1].toIntOrNull() }
                                .takeIf { it.size == 6 }
                            toSpread(matches.map { match ->
                                match.groupValues[2].ifEmpty { "0" }.toIntOrNull()
                            })
                        }
                        else -> null
                    }
                    if (parsedSpread != null) spread = parsedSpread
                    else if (field != "evs" || champions) {
                        notes += "SPの書式または範囲が不正なため、SP 0で保存します: $line"
                    }
                }
                else -> when {
                    syntax.startsWith("- ") -> moveNames += syntax.removePrefix("- ").trim()
                    '/' in syntax && ':' !in syntax -> moveNames += syntax.split('/').map(String::trim)
                    ':' !in syntax && findMove(syntax, catalog.movesList) != null -> moveNames += syntax
                    field == "level" && value == "50" -> Unit
                    else -> notes += "取り込まない行: $line"
                }
            }
        }

        if (species != null && ability?.id !in species.abilityIds) {
            val baseSpecies = catalog.pokemonById[species.baseSpeciesId] ?: species
            if (species.isMega && ability?.id != null && ability.id in baseSpecies.abilityIds) {
                val suppliedAbility = ability.nameJa
                ability = species.abilityIds.singleOrNull()?.let(catalog.abilityById::get)
                notes += "メガ前の特性「$suppliedAbility」は保存せず、メガ後の特性${ability?.let { "「${it.nameJa}」" } ?: "なし"}で保存します。"
            } else if (ability != null) {
                notes += "特性「${ability.nameJa}」はこのフォルムでは使えないため保存しません。"
                ability = null
            }
        }
        if (originalAbility != null) {
            notes += "括弧内の特性「$originalAbility」は保存対象外です。"
        }
        actualValues?.let { values ->
            if (species != null &&
                StatType.entries.map { StatCalculator.calculateStat(species, spread[it], nature, it) } != values
            ) {
                notes += "元の実数値と計算結果が一致しないため、読み取ったSPで保存します。"
            }
        }

        val uniqueMoves = mutableSetOf<String>()
        val moves = moveNames.take(4).map { name ->
            val move = findMove(name, catalog.movesList)
            when {
                isEmptyValue(name) -> null
                move == null -> null.also { notes += "技「$name」を特定できないため保存しません。" }
                !uniqueMoves.add(move.id) -> null.also { notes += "技「$name」が重複しています。" }
                else -> move
            }
        }
        if (moveNames.size > 4) notes += "5枠目以降の技は保存しません: ${moveNames.drop(4).joinToString(" / ")}"
        return ImportedPartyMember(rawName, species, nickname, ability, heldItem, nature, spread, moves, notes)
    }

    private fun resolveHeldItem(
        species: PokemonSpecies?,
        item: ItemData?,
        catalog: MasterDataSnapshot,
        notes: MutableList<String>
    ): ItemData? {
        if (species == null || item?.category != ItemCategory.MEGA_STONE) return item
        val itemId = MegaItemSync.resolveConcreteMegaStoneId(species, item.id, catalog.pokemonList)
        val compatibleForms = MegaItemSync.megaFormsFor(species, catalog.pokemonList)
        if (species.isMega) {
            if (itemId == null || MegaItemSync.requiredMegaStoneIdFor(species, catalog.pokemonList) != itemId) {
                notes += "フォルムと持ち物が一致しません。入力したフォルムと持ち物で保存します。"
            }
        } else if (compatibleForms.none { it.requiredItemId == itemId }) {
            notes += "このポケモンに対応するメガストーンではありません。"
        }
        return if (itemId == item.id) item else itemId?.let(catalog.itemById::get)
    }

    private fun parseNamedSpread(value: String): StatSpread? {
        val points = mutableMapOf<StatType, Int>()
        for (part in value.split('/')) {
            val match = namedStat.matchEntire(part.trim()) ?: return null
            val stat = stats[match.groupValues[2].lowercase()] ?: return null
            val count = match.groupValues[1].toIntOrNull() ?: return null
            if (points.put(stat, count) != null) return null
        }
        return toSpread(StatType.entries.map { points[it] ?: 0 })
    }

    private fun toSpread(values: List<Int?>): StatSpread? {
        val points = values.filterNotNull()
        if (points.size != 6 || points.any { it !in 0..StatSpread.MAX_PER_STAT }) return null
        return StatSpread(points[0], points[1], points[2], points[3], points[4], points[5]).takeIf { it.isValid }
    }

    private fun findSpecies(name: String, entries: List<PokemonSpecies>): PokemonSpecies? =
        find(name, entries) { listOf(it.nameJa, it.nameEn, it.id) }
            ?: find(name, entries, PokemonSpecies::searchKeys)

    private fun findMove(name: String, entries: List<MoveData>): MoveData? =
        find(name, entries) { listOf(it.nameJa, it.nameEn, it.id) }
            ?: find(name, entries, MoveData::searchKeys)

    private fun <T> lookup(
        name: String,
        label: String,
        notes: MutableList<String>,
        entries: List<T>,
        names: (T) -> List<String>
    ): T? {
        if (isEmptyValue(name)) return null
        return find(name, entries, names).also {
            if (it == null) notes += "${label}「$name」を特定できないため保存しません。"
        }
    }

    private fun <T> find(name: String, entries: List<T>, names: (T) -> List<String>): T? {
        val normalized = key(name)
        if (normalized.isEmpty()) return null
        return entries.singleOrNull { entry -> names(entry).any { key(it) == normalized } }
    }

    private fun isEmptyValue(value: String): Boolean = value.trim().lowercase() in emptyValues

    private fun key(name: String): String = KanaSearchNormalizer.normalize(name)
        .filter { it.isLetterOrDigit() || it in "♀♂" }
}
