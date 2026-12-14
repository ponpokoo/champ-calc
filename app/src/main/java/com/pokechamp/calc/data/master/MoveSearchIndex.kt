package com.pokechamp.calc.data.master

import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType

internal data class MovePickerFilterOptions(
    val learnableCount: Int,
    private val learnableTypes: List<PokemonType>
) {
    val hasLearnableMoves: Boolean get() = learnableCount > 0

    fun startLearnableOnly(preferLearnableOnly: Boolean): Boolean =
        preferLearnableOnly && hasLearnableMoves

    fun typesFor(learnableOnly: Boolean): List<PokemonType> =
        if (learnableOnly && hasLearnableMoves) learnableTypes else PokemonType.entries

    fun selectedTypeFor(selection: PokemonType?, learnableOnly: Boolean): PokemonType? =
        selection?.takeIf { it in typesFor(learnableOnly) }
}

internal class MoveSearchIndex(moves: List<MoveData>) {
    private val entries = moves.map { move ->
        Entry(
            move = move,
            primaryName = KanaSearchNormalizer.normalize(move.nameJa),
            keys = (listOf(move.nameEn) + move.searchKeys).map(KanaSearchNormalizer::normalize).distinct()
        )
    }

    fun filterOptions(
        learnedIds: Set<String>,
        damageCalculableOnly: Boolean = false,
        preferredTypes: List<PokemonType> = emptyList()
    ): MovePickerFilterOptions {
        val learnable = entries.filter { (move) ->
            move.id in learnedIds && (!damageCalculableOnly || move.isDamageCalculable)
        }
        val counts = learnable.groupingBy { it.move.type }.eachCount()
        val preferredOrder = preferredTypes.distinct().withIndex().associate { (index, type) -> type to index }
        val orderedTypes = counts.keys.sortedWith(
            compareBy<PokemonType>(
                { preferredOrder[it] ?: Int.MAX_VALUE },
                { -(counts[it] ?: 0) },
                { it.ordinal }
            )
        )
        return MovePickerFilterOptions(learnable.size, orderedTypes)
    }

    fun search(
        query: String,
        priorityMoveIds: List<String>,
        typeFilter: PokemonType?,
        species: PokemonSpecies?,
        format: BattleFormat,
        learnableOnly: Boolean,
        prioritizeDamaging: Boolean,
        damageCalculableOnly: Boolean = false
    ): List<MoveData> {
        val tokens = KanaSearchNormalizer.tokenize(query)
        val learnedIds = species?.learnableMoveIdSet.orEmpty()
        val usage = species?.moveUsageFor(format).orEmpty()
        val speciesTypes = species?.types.orEmpty()
        val priority = priorityMoveIds.withIndex().associate { (index, id) -> id to index }
        val matches = entries.mapNotNull { (move, name, keys) ->
            if (damageCalculableOnly && !move.isDamageCalculable) return@mapNotNull null
            if (typeFilter != null && move.type != typeFilter) return@mapNotNull null
            val outsideLearnset = learnedIds.isNotEmpty() && move.id !in learnedIds
            if (learnableOnly && outsideLearnset) return@mapNotNull null
            val score = KanaSearchNormalizer.matchScore(tokens, name, keys) ?: return@mapNotNull null
            Match(move, score, outsideLearnset)
        }

        return matches.sortedWith(
            compareBy<Match> { it.score }
                .thenBy { it.outsideLearnset }
                .thenBy { priority[it.move.id]?.takeIf { rank -> rank < 4 } ?: Int.MAX_VALUE }
                .thenByDescending { prioritizeDamaging && it.move.category != MoveCategory.STATUS && (usage[it.move.id] ?: 0.0) > 0.0 }
                .thenByDescending { usage[it.move.id] ?: 0.0 }
                .thenBy { priority[it.move.id] ?: Int.MAX_VALUE }
                .thenBy { prioritizeDamaging && it.move.category == MoveCategory.STATUS }
                .thenByDescending { it.move.type in speciesTypes && it.move.category != MoveCategory.STATUS }
                .thenByDescending { it.move.basePower }
                .thenBy { it.move.nameJa }
        ).map { it.move }
    }

    private data class Entry(val move: MoveData, val primaryName: String, val keys: List<String>)
    private data class Match(val move: MoveData, val score: Int, val outsideLearnset: Boolean)
}
