package com.pokechamp.calc.ui.components

import com.pokechamp.calc.data.master.KanaSearchNormalizer
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType

internal data class PokemonPickerSections(
    val recent: List<PokemonSpecies>,
    val catalog: List<PokemonSpecies>
)

internal fun pokemonPickerSections(
    speciesList: List<PokemonSpecies>,
    query: String,
    selectedType: PokemonType?,
    recentIds: List<String>,
    format: BattleFormat
): PokemonPickerSections {
    val tokens = KanaSearchNormalizer.tokenize(query)
    val catalog = speciesList.mapNotNull { species ->
        if (selectedType != null && selectedType !in species.types) return@mapNotNull null
        val score = if (tokens.isEmpty()) {
            0
        } else {
            val primary = KanaSearchNormalizer.normalize(species.nameJa)
            val keys = (listOf(species.nameEn) + species.searchKeys).map(KanaSearchNormalizer::normalize)
            KanaSearchNormalizer.matchScore(tokens, primary, keys) ?: return@mapNotNull null
        }
        score to species
    }.sortedWith(
        compareBy<Pair<Int, PokemonSpecies>>({ it.first }, {
            when (format) {
                BattleFormat.SINGLES -> it.second.metaRankSingle ?: 999
                BattleFormat.DOUBLES -> it.second.metaRankDouble ?: 999
            }
        }, { it.second.dexNumber })
    ).map { it.second }

    if (tokens.isNotEmpty() || selectedType != null || recentIds.isEmpty()) {
        return PokemonPickerSections(recent = emptyList(), catalog = catalog)
    }
    val byId = catalog.associateBy { it.id }
    val recent = recentIds.distinct().mapNotNull(byId::get)
    val recentIdSet = recent.mapTo(mutableSetOf()) { it.id }
    return PokemonPickerSections(recent, catalog.filterNot { it.id in recentIdSet })
}
