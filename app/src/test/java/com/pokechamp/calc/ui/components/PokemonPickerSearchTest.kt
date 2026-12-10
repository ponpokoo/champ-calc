package com.pokechamp.calc.ui.components

import com.pokechamp.calc.data.master.PokemonSearchIndex
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PokemonPickerSearchTest {
    private val base = PokemonSpecies(
        id = "aegislash", dexNumber = 681, baseSpeciesId = "aegislash",
        nameJa = "ギルガルド", nameEn = "Aegislash", types = listOf(PokemonType.STEEL, PokemonType.GHOST),
        baseStats = BaseStats(60, 50, 140, 50, 140, 60), weightKg = 53.0, abilityIds = emptyList(),
        metaRankSingle = 4, metaRankDouble = 8
    )
    private val blade = base.copy(id = "aegislash_blade", nameJa = "ギルガルド（ブレード）", metaRankSingle = 6)
    private val other = base.copy(
        id = "garchomp", dexNumber = 445, baseSpeciesId = "garchomp", nameJa = "ガブリアス",
        nameEn = "Garchomp", types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
        metaRankSingle = 1, metaRankDouble = 2
    )
    private val catalog = PokemonSearchIndex(listOf(base, other, blade))

    @Test
    fun recentsKeepOrderAndDifferentFormsButRemoveDuplicatesAndUnavailableIds() {
        val sections = pokemonPickerSections(
            catalog, "", null, listOf(blade.id, "unavailable", base.id, blade.id), BattleFormat.SINGLES
        )
        assertEquals(listOf(blade.id, base.id), sections.recent.map { it.id })
        assertEquals(listOf(other.id), sections.catalog.map { it.id })
    }

    @Test
    fun searchAndTypeFilterReturnMatchingRecentSpeciesWithoutASeparateSection() {
        val history = listOf(other.id, blade.id, base.id)
        val search = pokemonPickerSections(catalog, "ガブリアス", null, history, BattleFormat.SINGLES)
        assertTrue(search.recent.isEmpty())
        assertEquals(listOf(other.id), search.catalog.map { it.id })
        val type = pokemonPickerSections(catalog, "", PokemonType.STEEL, history, BattleFormat.SINGLES)
        assertTrue(type.recent.isEmpty())
        assertEquals(listOf(base.id, blade.id), type.catalog.map { it.id })
    }

    @Test
    fun missingOrUnavailableHistoryKeepsNormalOrdering() {
        for (history in listOf(emptyList(), listOf("unavailable"))) {
            val result = pokemonPickerSections(catalog, "", null, history, BattleFormat.SINGLES)
            assertTrue(result.recent.isEmpty())
            assertEquals(listOf(other.id, base.id, blade.id), result.catalog.map { it.id })
        }
    }

    @Test
    fun indexedSearchMatchesAliasesAndPreservesTheLegalSpeciesFallback() {
        val unavailable = blade.copy(legalInCurrentReg = false, searchKeys = listOf("blade form"))
        val index = PokemonSearchIndex(listOf(base, unavailable))
        val unavailableOnly = PokemonSearchIndex(listOf(unavailable))
        assertTrue(pokemonPickerSections(index, "ＢＬＡＤＥ", null, emptyList(), BattleFormat.SINGLES).catalog.isEmpty())
        assertEquals(
            listOf(unavailable),
            pokemonPickerSections(unavailableOnly, "ＢＬＡＤＥ", null, emptyList(), BattleFormat.SINGLES).catalog
        )
    }
}
