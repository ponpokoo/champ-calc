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

    @Test
    fun ordersLearnableTypesWithSpeciesTypesFirstThenByMoveCountDescending() {
        val moves = listOf(
            MoveData("tackle", "たいあたり", "Tackle", PokemonType.NORMAL, MoveCategory.PHYSICAL, 40),
            MoveData("facade", "からげんき", "Facade", PokemonType.NORMAL, MoveCategory.PHYSICAL, 70),
            MoveData("protect", "まもる", "Protect", PokemonType.NORMAL, MoveCategory.STATUS, 0),
            MoveData("swords_dance", "つるぎのまい", "Swords Dance", PokemonType.NORMAL, MoveCategory.STATUS, 0),
            MoveData("rock_slide", "いわなだれ", "Rock Slide", PokemonType.ROCK, MoveCategory.PHYSICAL, 75),
            MoveData("stone_edge", "ストーンエッジ", "Stone Edge", PokemonType.ROCK, MoveCategory.PHYSICAL, 100),
            MoveData("rock_tomb", "がんせきふうじ", "Rock Tomb", PokemonType.ROCK, MoveCategory.PHYSICAL, 60),
            MoveData("flamethrower", "かえんほうしゃ", "Flamethrower", PokemonType.FIRE, MoveCategory.SPECIAL, 90),
            MoveData("surf", "なみのり", "Surf", PokemonType.WATER, MoveCategory.SPECIAL, 90),
            MoveData("dragon_claw", "ドラゴンクロー", "Dragon Claw", PokemonType.DRAGON, MoveCategory.PHYSICAL, 80),
            MoveData("earthquake", "じしん", "Earthquake", PokemonType.GROUND, MoveCategory.PHYSICAL, 100),
            MoveData("earth_power", "だいちのちから", "Earth Power", PokemonType.GROUND, MoveCategory.SPECIAL, 90)
        )
        val garchomp = species.copy(
            types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
            learnableMoveIds = moves.map { it.id }
        )
        val moveIndex = MoveSearchIndex(moves)

        // All moves (including status): DRAGON (1), GROUND (2) first by species type order,
        // then NORMAL (4), ROCK (3), FIRE (1), WATER (1)
        val allMoveOptions = moveIndex.filterOptions(
            learnedIds = garchomp.learnableMoveIdSet,
            damageCalculableOnly = false,
            preferredTypes = garchomp.types
        )
        assertEquals(
            listOf(
                PokemonType.DRAGON,
                PokemonType.GROUND,
                PokemonType.NORMAL,
                PokemonType.ROCK,
                PokemonType.FIRE,
                PokemonType.WATER
            ),
            allMoveOptions.typesFor(learnableOnly = true)
        )
        assertEquals(PokemonType.entries, allMoveOptions.typesFor(learnableOnly = false))

        // Damage-calculable only: NORMAL drops to 2 (protect & swords_dance excluded), so ROCK (3) precedes NORMAL (2)
        val damageOnlyOptions = moveIndex.filterOptions(
            learnedIds = garchomp.learnableMoveIdSet,
            damageCalculableOnly = true,
            preferredTypes = garchomp.types
        )
        assertEquals(
            listOf(
                PokemonType.DRAGON,
                PokemonType.GROUND,
                PokemonType.ROCK,
                PokemonType.NORMAL,
                PokemonType.FIRE,
                PokemonType.WATER
            ),
            damageOnlyOptions.typesFor(learnableOnly = true)
        )
        assertEquals(PokemonType.entries, damageOnlyOptions.typesFor(learnableOnly = false))
    }
}
