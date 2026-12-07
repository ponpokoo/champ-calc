package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcDefaultSideTest {
    private val sampleSpecies = PokemonSpecies(
        id = "garchomp",
        dexNumber = 445,
        baseSpeciesId = "garchomp",
        nameJa = "ガブリアス",
        nameEn = "Garchomp",
        types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
        baseStats = BaseStats(108, 130, 95, 80, 85, 102),
        weightKg = 95.0,
        abilityIds = listOf("sand_veil", "rough_skin")
    )

    @Test
    fun attackerDefaultsTo32AttackAndSpecialAttackSp() {
        val side = createDefaultBattleSide(
            species = sampleSpecies,
            allSpecies = listOf(sampleSpecies),
            asAttacker = true
        )

        assertEquals(StatSpread(atk = 32, spa = 32), side.spread)
        assertTrue(side.spread.isValid)
    }

    @Test
    fun defenderDefaultsToZeroSp() {
        val side = createDefaultBattleSide(
            species = sampleSpecies,
            allSpecies = listOf(sampleSpecies),
            asAttacker = false
        )

        assertEquals(StatSpread(), side.spread)
    }

    @Test
    fun morpekoFormLabelsMatchCurrentFormAndToggleBack() {
        val fullBelly = checkNotNull(BattleForm.fromSpecies(sampleSpecies.copy(id = "morpeko")))
        val hangry = checkNotNull(BattleForm.fromSpecies(sampleSpecies.copy(id = "morpeko_hangry")))

        assertEquals("まんぷく", fullBelly.label)
        assertEquals("はらぺこ", hangry.label)
        assertEquals(hangry, fullBelly.other)
        assertEquals(fullBelly, hangry.other)
    }
}
