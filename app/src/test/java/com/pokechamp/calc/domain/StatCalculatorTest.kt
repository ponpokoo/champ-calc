package com.pokechamp.calc.domain

import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatCalculatorTest {

    @Test
    fun championsHpFormula_matchesLv50Iv31() {
        // Base 100, SP 0 -> 175; SP 32 -> 207
        assertEquals(175, StatCalculator.calculateHp(100, 0))
        assertEquals(207, StatCalculator.calculateHp(100, 32))
        // Heatran Base HP 91, SP 32 -> 198
        assertEquals(198, StatCalculator.calculateHp(91, 32))
        // Garchomp Base HP 108, SP 0 -> 183, SP 32 -> 215
        assertEquals(183, StatCalculator.calculateHp(108, 0))
        assertEquals(215, StatCalculator.calculateHp(108, 32))
    }

    @Test
    fun shedinjaHpSafeguard_alwaysReturns1() {
        assertEquals(1, StatCalculator.calculateHp(baseHp = 1, spHp = 32))
        assertEquals(1, StatCalculator.calculateHp(baseHp = 100, spHp = 32, fixedMaxHp = 1))

        val shedinja = PokemonSpecies(
            id = "shedinja",
            dexNumber = 292,
            baseSpeciesId = "shedinja",
            nameJa = "ヌケニン",
            nameEn = "Shedinja",
            types = listOf(PokemonType.BUG, PokemonType.GHOST),
            baseStats = BaseStats(1, 90, 45, 30, 30, 40),
            weightKg = 1.2,
            abilityIds = listOf("wonder_guard"),
            fixedMaxHp = 1
        )
        val stats = StatCalculator.calculateAll(shedinja, StatSpread(hp = 32, atk = 32), Nature.ADAMANT)
        assertEquals(1, stats.hp)
        assertEquals(156, stats.atk) // (90+32+20)*11/10 = 142*11/10 = 156
    }

    @Test
    fun championsOtherStatFormula_usesExactIntegerFloorWithoutFloatError() {
        // Base 100, SP 32: raw = 152 -> UP = 167, NEUTRAL = 152, DOWN = 136
        assertEquals(167, StatCalculator.calculateOtherStat(100, 32, NatureModifier.UP))
        assertEquals(152, StatCalculator.calculateOtherStat(100, 32, NatureModifier.NEUTRAL))
        assertEquals(136, StatCalculator.calculateOtherStat(100, 32, NatureModifier.DOWN))

        // Base 120, SP 0: raw = 140 -> UP = 154 (140 * 1.1 in IEEE-754 can be 154.00000000000003)
        // Base 90, SP 30: raw = 140 -> DOWN = 126
        assertEquals(154, StatCalculator.calculateOtherStat(120, 0, NatureModifier.UP))
        assertEquals(126, StatCalculator.calculateOtherStat(90, 30, NatureModifier.DOWN))

        // Mega Heatran Base SpA 175, SP 32, Modest (+): (175+32+20)*11/10 = 227*11/10 = 249
        assertEquals(249, StatCalculator.calculateOtherStat(175, 32, NatureModifier.UP))
    }

    @Test
    fun statSpread_enforces32PerStatAnd66TotalRule() {
        val legal = StatSpread(hp = 32, spa = 32, spd = 2)
        assertEquals(66, legal.total)
        assertEquals(0, legal.remaining)
        assertTrue(legal.isValid)

        val overBudget = StatSpread(hp = 32, atk = 32, spe = 3)
        assertEquals(67, overBudget.total)
        assertEquals(-1, overBudget.remaining)
        assertFalse(overBudget.isValid)

        val capped = StatSpread(hp = 32, atk = 32).withStat(StatType.SPE, 10, enforceTotalCap = true)
        assertEquals(2, capped.spe)
        assertEquals(66, capped.total)
        assertTrue(capped.isValid)
    }

    @Test(expected = IllegalArgumentException::class)
    fun statSpread_rejectsAbove32() {
        StatSpread(hp = 33)
    }

    @Test
    fun stepSpForActualStatDelta_handles09xPlateauAnd10xAnd11xNatures() {
        val sample = PokemonSpecies(
            id = "sample",
            dexNumber = 100,
            baseSpeciesId = "sample",
            nameJa = "サンプル",
            nameEn = "Sample",
            types = listOf(PokemonType.NORMAL),
            baseStats = BaseStats(100, 100, 99, 100, 100, 100),
            weightKg = 50.0,
            abilityIds = emptyList()
        )

        // 0.9x nature (TIMID lowers ATK):
        // base 100 -> sp 0: (120*9)/10=108, sp 1: (121*9)/10=108, sp 2: (122*9)/10=109
        assertEquals(2, StatCalculator.stepSpForActualStatDelta(sample, 0, Nature.TIMID, StatType.ATK, +1))
        assertEquals(1, StatCalculator.stepSpForActualStatDelta(sample, 2, Nature.TIMID, StatType.ATK, -1))
        // At sp=1 (108), sp=0 is also 108 so actual stat cannot decrease further -> stays 1
        assertEquals(1, StatCalculator.stepSpForActualStatDelta(sample, 1, Nature.TIMID, StatType.ATK, -1))
        // Upper plateau on base 99 with 0.9x (LONELY lowers DEF): sp 31 -> 150*9/10=135, sp 32 -> 151*9/10=135
        assertEquals(31, StatCalculator.stepSpForActualStatDelta(sample, 31, Nature.LONELY, StatType.DEF, +1))

        // 1.0x neutral nature (SERIOUS): moves strictly by +/- 1 SP, clamped at 0 and 32
        assertEquals(1, StatCalculator.stepSpForActualStatDelta(sample, 0, Nature.SERIOUS, StatType.ATK, +1))
        assertEquals(0, StatCalculator.stepSpForActualStatDelta(sample, 0, Nature.SERIOUS, StatType.ATK, -1))
        assertEquals(32, StatCalculator.stepSpForActualStatDelta(sample, 32, Nature.SERIOUS, StatType.ATK, +1))
        assertEquals(31, StatCalculator.stepSpForActualStatDelta(sample, 32, Nature.SERIOUS, StatType.ATK, -1))

        // 1.1x boosted nature (ADAMANT): every +1 SP raises actual stat (including 9 -> 10 jump of +2 actual)
        assertEquals(10, StatCalculator.stepSpForActualStatDelta(sample, 9, Nature.ADAMANT, StatType.ATK, +1))
        assertEquals(9, StatCalculator.stepSpForActualStatDelta(sample, 10, Nature.ADAMANT, StatType.ATK, -1))

        // HP stat & Shedinja HP=1 safeguard
        assertEquals(1, StatCalculator.stepSpForActualStatDelta(sample, 0, Nature.SERIOUS, StatType.HP, +1))
        val shedinja = sample.copy(id = "shedinja", baseStats = BaseStats(1, 90, 45, 30, 30, 40), fixedMaxHp = 1)
        assertEquals(0, StatCalculator.stepSpForActualStatDelta(shedinja, 0, Nature.SERIOUS, StatType.HP, +1))
    }

    @Test
    fun spForTargetActualStat_invertsHpAndAllNaturesAndClampsSafely() {
        val sample = PokemonSpecies(
            id = "sample",
            dexNumber = 100,
            baseSpeciesId = "sample",
            nameJa = "サンプル",
            nameEn = "Sample",
            types = listOf(PokemonType.NORMAL),
            baseStats = BaseStats(100, 100, 99, 100, 100, 100),
            weightKg = 50.0,
            abilityIds = emptyList()
        )

        // HP: base 100 -> SP 0 = 175, SP 20 = 195, SP 32 = 207
        assertEquals(0, StatCalculator.spForTargetActualStat(sample, 175, Nature.SERIOUS, StatType.HP))
        assertEquals(20, StatCalculator.spForTargetActualStat(sample, 195, Nature.SERIOUS, StatType.HP))
        assertEquals(32, StatCalculator.spForTargetActualStat(sample, 207, Nature.SERIOUS, StatType.HP))
        // Out of range clamps to 0 / 32
        assertEquals(0, StatCalculator.spForTargetActualStat(sample, 100, Nature.SERIOUS, StatType.HP))
        assertEquals(32, StatCalculator.spForTargetActualStat(sample, 999, Nature.SERIOUS, StatType.HP))

        // 1.0x nature (SERIOUS): base 100 -> SP 0 = 120, SP 15 = 135, SP 32 = 152
        assertEquals(15, StatCalculator.spForTargetActualStat(sample, 135, Nature.SERIOUS, StatType.ATK))
        assertEquals(0, StatCalculator.spForTargetActualStat(sample, 50, Nature.SERIOUS, StatType.ATK))
        assertEquals(32, StatCalculator.spForTargetActualStat(sample, 300, Nature.SERIOUS, StatType.ATK))

        // 0.9x nature (TIMID lowers ATK): base 100 -> SP 0 & 1 both yield 108 -> picks smallest SP (0); SP 2 yields 109
        assertEquals(0, StatCalculator.spForTargetActualStat(sample, 108, Nature.TIMID, StatType.ATK))
        assertEquals(2, StatCalculator.spForTargetActualStat(sample, 109, Nature.TIMID, StatType.ATK))
        // 0.9x upper plateau (LONELY lowers DEF, base 99): SP 31 & 32 both yield 135 -> exact 135 returns 31; >135 clamps to 32
        assertEquals(31, StatCalculator.spForTargetActualStat(sample, 135, Nature.LONELY, StatType.DEF))
        assertEquals(32, StatCalculator.spForTargetActualStat(sample, 150, Nature.LONELY, StatType.DEF))

        // 1.1x nature (ADAMANT boosts ATK): base 100 -> SP 9 = 141, SP 10 = 143 (142 is unreachable -> tie picks smaller SP 9)
        assertEquals(9, StatCalculator.spForTargetActualStat(sample, 141, Nature.ADAMANT, StatType.ATK))
        assertEquals(10, StatCalculator.spForTargetActualStat(sample, 143, Nature.ADAMANT, StatType.ATK))
        assertEquals(9, StatCalculator.spForTargetActualStat(sample, 142, Nature.ADAMANT, StatType.ATK))
        assertEquals(32, StatCalculator.spForTargetActualStat(sample, 167, Nature.ADAMANT, StatType.ATK))

        // Shedinja fixed HP=1 always returns 0 regardless of target
        val shedinja = sample.copy(id = "shedinja", baseStats = BaseStats(1, 90, 45, 30, 30, 40), fixedMaxHp = 1)
        assertEquals(0, StatCalculator.spForTargetActualStat(shedinja, 1, Nature.SERIOUS, StatType.HP))
        assertEquals(0, StatCalculator.spForTargetActualStat(shedinja, 200, Nature.SERIOUS, StatType.HP))
    }

    @Test
    fun resolveSpAndNatureForTargetActualStat_switchesNatureAutomaticallyWhenNeeded() {
        val garchomp = PokemonSpecies(
            id = "garchomp",
            dexNumber = 445,
            baseSpeciesId = "garchomp",
            nameJa = "ガブリアス",
            nameEn = "Garchomp",
            types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
            baseStats = BaseStats(108, 130, 95, 80, 85, 102),
            weightKg = 95.0,
            abilityIds = listOf("rough_skin")
        )

        // Base ATK 130:
        //   0.9x: 135..163 (SP 6 -> 156*9/10 = 140)
        //   1.0x: 150..182 (SP 20 -> 170)
        //   1.1x: 165..200 (SP 32 -> 200, SP 5 -> 170)
        // 1. Target 200 from neutral (0) -> auto-switches to +1 (1.1x) SP 32!
        assertEquals(32 to 1, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 200, 0, StatType.ATK))
        // 2. Target 140 from neutral (0) -> auto-switches to -1 (0.9x) SP 6!
        assertEquals(6 to -1, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 140, 0, StatType.ATK))
        // 3. Target 170 from neutral (0) -> keeps 0 (SP 20)
        assertEquals(20 to 0, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 170, 0, StatType.ATK))
        // 4. Target 170 from +1 -> keeps +1 (SP 5)
        assertEquals(5 to 1, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 170, 1, StatType.ATK))
        // 5. Out-of-range high (999) -> clamps to (32, +1); out-of-range low (50) -> clamps to (0, -1)
        assertEquals(32 to 1, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 999, 0, StatType.ATK))
        assertEquals(0 to -1, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 50, 0, StatType.ATK))
        // 6. Unreachable 1.1x gap (197 is between SP 29 -> 196 and SP 30 -> 198) -> picks closest smaller SP (29, +1)
        assertEquals(29 to 1, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 197, 0, StatType.ATK))
        // 7. HP always keeps natureSign = 0 (Base HP 108 -> SP 12 = 195)
        assertEquals(12 to 0, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 195, 1, StatType.HP))
        assertEquals(32 to 0, StatCalculator.resolveSpAndNatureForTargetActualStat(garchomp, 999, -1, StatType.HP))
    }

    @Test
    fun natureBidirectionalToggle_syncsBoostedAndLoweredStatsCleanly() {
        // From JOLLY (S+ C-), clicking A+ -> ADAMANT (A+ C-)
        assertEquals(Nature.ADAMANT, Nature.toggleBoosted(Nature.JOLLY, StatType.ATK))
        // From ADAMANT (A+ C-), clicking S- -> BRAVE (A+ S-)
        assertEquals(Nature.BRAVE, Nature.toggleLowered(Nature.ADAMANT, StatType.SPE))
        // Clicking already-active A+ on ADAMANT -> SERIOUS (neutral)
        assertEquals(Nature.SERIOUS, Nature.toggleBoosted(Nature.ADAMANT, StatType.ATK))
        // Clicking already-active S- on BRAVE -> SERIOUS (neutral)
        assertEquals(Nature.SERIOUS, Nature.toggleLowered(Nature.BRAVE, StatType.SPE))
        // Clicking B+ and S- from neutral -> RELAXED (B+ S-)
        val impish = Nature.toggleBoosted(Nature.SERIOUS, StatType.DEF)
        assertEquals(Nature.IMPISH, impish)
        assertEquals(Nature.RELAXED, Nature.toggleLowered(impish, StatType.SPE))
        // HP is ignored
        assertEquals(Nature.ADAMANT, Nature.toggleBoosted(Nature.ADAMANT, StatType.HP))
        assertEquals(Nature.ADAMANT, Nature.toggleLowered(Nature.ADAMANT, StatType.HP))
        // All 21 practical natures present
        assertEquals(21, Nature.PRACTICAL_LIST.size)
    }

    @Test
    fun statSpreadMaxAssignableFor_respectsRemainingTotalBudget() {
        val spread = StatSpread(hp = 32, atk = 32)
        assertEquals(2, spread.maxAssignableFor(StatType.SPE))
        assertEquals(32, spread.maxAssignableFor(StatType.HP))
        assertEquals(32, spread.maxAssignableFor(StatType.ATK))
    }
}
