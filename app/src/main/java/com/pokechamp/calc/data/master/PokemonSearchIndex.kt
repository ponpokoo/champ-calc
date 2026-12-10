package com.pokechamp.calc.data.master

import com.pokechamp.calc.domain.model.PokemonSpecies

internal class PokemonSearchIndex(species: List<PokemonSpecies>) {
    val hasLegalPokemon = species.any { it.legalInCurrentReg }
    private val entries = species.map { pokemon ->
        Entry(
            pokemon,
            KanaSearchNormalizer.normalize(pokemon.nameJa),
            (listOf(pokemon.nameEn) + pokemon.searchKeys).map(KanaSearchNormalizer::normalize).distinct()
        )
    }

    fun matches(
        tokens: List<String>,
        include: (PokemonSpecies) -> Boolean
    ): List<Pair<Int, PokemonSpecies>> = entries.mapNotNull { (pokemon, name, keys) ->
        if (!include(pokemon)) return@mapNotNull null
        val score = KanaSearchNormalizer.matchScore(tokens, name, keys) ?: return@mapNotNull null
        score to pokemon
    }

    private data class Entry(val pokemon: PokemonSpecies, val primaryName: String, val keys: List<String>)
}
