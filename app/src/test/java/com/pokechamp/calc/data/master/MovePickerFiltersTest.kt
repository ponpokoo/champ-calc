package com.pokechamp.calc.data.master

import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovePickerFiltersTest {
    private val catalog = listOf(
        MoveData("water_gun", "みずでっぽう", "Water Gun", PokemonType.WATER, MoveCategory.SPECIAL, 40),
        MoveData("tackle", "たいあたり", "Tackle", PokemonType.NORMAL, MoveCategory.PHYSICAL, 40),
        MoveData("ember", "ひのこ", "Ember", PokemonType.FIRE, MoveCategory.SPECIAL, 40)
    )
    private val species = PokemonSpecies(
        id = "sample", dexNumber = 1, baseSpeciesId = "sample",
        nameJa = "テスト", nameEn = "Sample", types = listOf(PokemonType.WATER),
        baseStats = BaseStats(50, 50, 50, 50, 50, 50), weightKg = 10.0, abilityIds = emptyList(),
        learnableMoveIds = listOf("water_gun", "tackle", "not_in_catalog")
    )
    private val index = MoveSearchIndex(catalog)
    private val options = index.filterOptions(species.learnableMoveIdSet)

    private fun search(learnableOnly: Boolean, type: PokemonType? = null, query: String = "") =
        index.search(query, emptyList(), type, species, BattleFormat.SINGLES, learnableOnly, true)

    @Test
    fun defaultsToLearnedMovesWhenRequestedAndShowsOnlyTheirTypes() {
        val initial = options.startLearnableOnly(preferLearnableOnly = true)
        assertTrue(initial)
        assertEquals(2, options.learnableCount)
        assertEquals(listOf(PokemonType.NORMAL, PokemonType.WATER), options.typesFor(initial))
        assertEquals(setOf("water_gun", "tackle"), search(initial).map { it.id }.toSet())
    }

    @Test
    fun showingAllRestoresTheFullTypeRowAndNonLearnableSearchResults() {
        assertEquals(PokemonType.entries, options.typesFor(learnableOnly = false))
        assertTrue(search(true, query = "ひのこ").isEmpty())
        assertEquals(listOf("ember"), search(false, PokemonType.FIRE, "ひのこ").map { it.id })
        assertEquals(listOf("water_gun"), search(true, PokemonType.WATER).map { it.id })
    }

    @Test
    fun switchingBackToLearnedMovesClearsUnavailableSelectionOnly() {
        assertEquals(PokemonType.FIRE, options.selectedTypeFor(PokemonType.FIRE, false))
        assertNull(options.selectedTypeFor(PokemonType.FIRE, true))
        assertEquals(PokemonType.WATER, options.selectedTypeFor(PokemonType.WATER, true))
    }

    @Test
    fun missingLearnsetOrCallerOptOutDoesNotStartWithAnEmptyPicker() {
        assertFalse(options.startLearnableOnly(preferLearnableOnly = false))
        for (ids in listOf(emptySet(), setOf("not_in_catalog"))) {
            val unavailable = index.filterOptions(ids)
            assertFalse(unavailable.startLearnableOnly(preferLearnableOnly = true))
            assertEquals(PokemonType.entries, unavailable.typesFor(false))
        }
    }

    @Test
    fun oneIndexCanHideStatusMovesInTheCalculatorAndShowThemInThePartyEditor() {
        val protect = MoveData("protect", "まもる", "Protect", PokemonType.NORMAL, MoveCategory.STATUS, 0)
        val counter = MoveData("counter", "カウンター", "Counter", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 0)
        val sharedIndex = MoveSearchIndex(catalog + listOf(protect, counter))
        val pokemon = species.copy(learnableMoveIds = listOf("protect", "counter"))
        assertTrue(sharedIndex.filterOptions(pokemon.learnableMoveIdSet).hasLearnableMoves)
        assertFalse(sharedIndex.filterOptions(pokemon.learnableMoveIdSet, damageCalculableOnly = true).hasLearnableMoves)
        assertEquals(
            listOf(protect),
            sharedIndex.search("まもる", emptyList(), null, pokemon, BattleFormat.SINGLES, false, false)
        )
        assertTrue(
            sharedIndex.search("まもる", emptyList(), null, pokemon, BattleFormat.SINGLES, false, true, damageCalculableOnly = true)
                .isEmpty()
        )
        assertEquals(
            listOf(counter),
            sharedIndex.search("カウンター", emptyList(), null, pokemon, BattleFormat.SINGLES, true, false)
        )
        assertTrue(
            sharedIndex.search("カウンター", emptyList(), null, pokemon, BattleFormat.SINGLES, false, true, damageCalculableOnly = true)
                .isEmpty()
        )
    }
}
