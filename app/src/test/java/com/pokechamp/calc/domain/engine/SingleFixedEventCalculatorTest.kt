package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SingleFixedEventCalculatorTest {

    private val attackerSpecies = PokemonSpecies(
        id = "attacker",
        dexNumber = 1,
        baseSpeciesId = "attacker",
        nameJa = "テスト攻撃",
        nameEn = "Test Attacker",
        types = listOf(PokemonType.NORMAL),
        baseStats = BaseStats(100, 120, 100, 100, 100, 100),
        weightKg = 50.0,
        abilityIds = emptyList()
    )

    private val defenderFireFlying = PokemonSpecies(
        id = "defender_ff",
        dexNumber = 6,
        baseSpeciesId = "defender_ff",
        nameJa = "テスト防御",
        nameEn = "Test Defender",
        types = listOf(PokemonType.FIRE, PokemonType.FLYING),
        baseStats = BaseStats(78, 84, 78, 109, 85, 100),
        weightKg = 90.5,
        abilityIds = emptyList()
    )

    private val tackle = MoveData(
        id = "tackle",
        nameJa = "たいあたり",
        nameEn = "Tackle",
        type = PokemonType.NORMAL,
        category = MoveCategory.PHYSICAL,
        basePower = 80
    )

    @Test
    fun returnsNullWhenNoFixedEventsSelected() {
        val atk = BattleSide(species = attackerSpecies, spread = StatSpread(atk = 32))
        val def = BattleSide(species = defenderFireFlying, spread = StatSpread(hp = 32))
        val base = DamageCalculator.calculate(atk, def, tackle, FieldState(), DefenderHpInput(100))

        val summary = SingleFixedEventCalculator.calculate(
            attacker = atk,
            defender = def,
            move = tackle,
            field = FieldState(),
            defenderHpInput = DefenderHpInput(100),
            baseResult = base,
            fixedEvents = emptySet()
        )
        assertNull(summary)
    }

    @Test
    fun stealthRockAddsFourTimesWeaknessDamageAndImprovesKo() {
        val atk = BattleSide(species = attackerSpecies, spread = StatSpread(atk = 32))
        val def = BattleSide(species = defenderFireFlying, spread = StatSpread(hp = 0))
        val field = FieldState()
        val base = DamageCalculator.calculate(atk, def, tackle, field, DefenderHpInput(100))

        val summary = SingleFixedEventCalculator.calculate(
            attacker = atk,
            defender = def,
            move = tackle,
            field = field,
            defenderHpInput = DefenderHpInput(100),
            baseResult = base,
            fixedEvents = setOf(FixedEventType.STEALTH_ROCK)
        )

        assertNotNull(summary)
        summary!!
        val expectedSr = base.defenderMaxHp / 2
        assertEquals(expectedSr, summary.netFixedDamage)
        assertEquals(base.minDamage + expectedSr, summary.combinedMinDamage)
        assertEquals(base.maxDamage + expectedSr, summary.combinedMaxDamage)
        val expectedRemainingMax = (base.defenderMaxHp - expectedSr - base.minDamage).coerceAtLeast(0)
        assertEquals(expectedRemainingMax, summary.remainingHpMax)
        assertTrue(summary.koProbability >= base.singleTurnKoProbability)
    }

    @Test
    fun leftoversReducesNetDamage() {
        val atk = BattleSide(species = attackerSpecies, spread = StatSpread(atk = 32))
        val def = BattleSide(species = defenderFireFlying, spread = StatSpread(hp = 32))
        val field = FieldState()
        val base = DamageCalculator.calculate(atk, def, tackle, field, DefenderHpInput(100))

        val summary = SingleFixedEventCalculator.calculate(
            attacker = atk,
            defender = def,
            move = tackle,
            field = field,
            defenderHpInput = DefenderHpInput(100),
            baseResult = base,
            fixedEvents = setOf(FixedEventType.LEFTOVERS)
        )

        assertNotNull(summary)
        summary!!
        val expectedHeal = base.defenderMaxHp / 16
        assertEquals(-expectedHeal, summary.netFixedDamage)
        assertEquals((base.minDamage - expectedHeal).coerceAtLeast(0), summary.combinedMinDamage)
        assertEquals((base.maxDamage - expectedHeal).coerceAtLeast(0), summary.combinedMaxDamage)
        assertEquals(KoVerdict.GUARANTEED_SURVIVE, summary.koVerdict)
    }
}
