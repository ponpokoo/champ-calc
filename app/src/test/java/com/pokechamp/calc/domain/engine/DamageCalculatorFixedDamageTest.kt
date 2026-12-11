package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DamageCalculatorFixedDamageTest {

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
    fun usesPostChipHpForMultiscaleInBothNormalAndCriticalResults() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying.copy(fixedMaxHp = 160), abilityId = BattleIds.MULTISCALE)
        val comparison = DamageCalculator.calculate(attacker, defender, tackle)
        val (unreduced, unreducedCrit) = DamageCalculator.calculateWithCrit(
            attacker, defender.copy(abilityActive = false), tackle
        )
        assertEquals(unreduced.minDamage / 2, comparison.minDamage)
        for ((type, chip) in listOf(FixedEventType.FRACTION_1_8 to 20, FixedEventType.STEALTH_ROCK to 80)) {
            val fixedSteps = listOf(TimelineStep.FixedEvent("chip", eventType = type))
            val (normal, crit) = DamageCalculator.calculateWithCrit(attacker, defender, tackle, fixedSteps = fixedSteps)

            for ((expected, actual) in listOf(unreduced to normal, unreducedCrit to crit)) {
                assertEquals(chip, actual.appliedFixedDamage.single().damage)
                assertEquals(expected.rolls.map { it + chip }, actual.rolls.toList())
                assertEquals(expected.minDamage + chip, actual.minDamage)
                assertEquals(expected.maxDamage + chip, actual.maxDamage)
                val remainingMin = (160 - actual.maxDamage).coerceAtLeast(0)
                val remainingMax = (160 - actual.minDamage).coerceAtLeast(0)
                assertEquals(remainingMin..remainingMax, actual.remainingHpRange)
                assertEquals(actual.rolls.count { it >= 160 } / 16.0, actual.singleTurnKoProbability, 1e-12)
            }
        }
    }

    @Test
    fun spikesUnderGravityAreIncludedBeforeTheMove() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying.copy(fixedMaxHp = 160))
        val spikes = TimelineStep.FixedEvent("spikes", eventType = FixedEventType.SPIKES_1)
        for (gravity in listOf(false, true)) {
            val field = FieldState(gravity = gravity)
            val result = DamageCalculator.calculate(attacker, defender, tackle, field, fixedSteps = listOf(spikes))
            val base = DamageCalculator.calculate(attacker, defender, tackle, field)
            val damage = if (gravity) 20 else 0
            assertEquals(damage, result.appliedFixedDamage.single().damage)
            assertEquals(base.minDamage + damage, result.minDamage)
            assertEquals(160 - result.minDamage, result.remainingHpRange?.last)
        }
    }

    @Test
    fun hpDependentMovesUseTheHpAfterFixedDamage() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying.copy(fixedMaxHp = 100))
        val chip = TimelineStep.FixedEvent("chip", eventType = FixedEventType.CUSTOM_FLAT, customValue = 40)
        val fixedSteps = listOf(chip)
        val scaling = tackle.copy(basePower = 100, specialRule = MoveSpecialRule.HP_SCALING_TARGET)
        val expectedAttack = DamageCalculator.calculate(attacker, defender, tackle.copy(basePower = 60))
        val scaled = DamageCalculator.calculate(attacker, defender, scaling, fixedSteps = fixedSteps)
        assertEquals(60, scaled.finalMovePower)
        assertEquals(expectedAttack.rolls.map { it + 40 }, scaled.rolls.toList())
        assertEquals(scaled.rolls.count { it >= 100 } / 16.0, scaled.singleTurnKoProbability, 1e-12)

    }

    @Test
    fun excludedMovesDoNotApplyFixedDamageOrTakeEffectInSavedQueueRows() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying.copy(fixedMaxHp = 100))
        val field = FieldState()
        val fixed = TimelineStep.FixedEvent("fixed", eventType = FixedEventType.FRACTION_1_8)
        val ids = listOf(
            "counter", "mirror_coat", "metal_burst", "comeuppance",
            "fissure", "horn_drill", "guillotine", "sheer_cold",
            "super_fang", "ruination", "endeavor", "final_gambit", "beat_up"
        )
        val attacks = ids.map { id ->
            TimelineStep.AttackSnapshot(id, labelJa = id, attacker = attacker, move = tackle.copy(id = id), field = field)
        } + listOf("pain_split", "sleep_talk", "copycat", "instruct").map { id ->
            TimelineStep.AttackSnapshot(
                id, labelJa = id, attacker = attacker, move = tackle.copy(id = id, category = MoveCategory.STATUS),
                field = field
            )
        }
        for (step in attacks) {
            val result = DamageCalculator.calculate(attacker, defender, step.move, fixedSteps = listOf(fixed))
            assertEquals(step.id, "計算対象外", result.koSummaryJa)
            assertEquals(step.id, 0, result.maxDamage)
            assertEquals(step.id, emptyList<Any>(), result.appliedFixedDamage)
        }
        val queue = TimelineSimulator.simulate(defender, attacks + fixed)
        assertEquals(1, queue.enabledStepCount)
        assertEquals(attacks.size + 1, queue.totalStepCount)
        assertEquals(88, queue.remainingHpMin)
        assertEquals(88, queue.remainingHpMax)
        assertEquals(attacks.map { false } + true, queue.stepOutcomes.map { it.enabled })
    }

    @Test
    fun flingUsesTheSelectedItemOnEveryAttack() {
        val defender = BattleSide(defenderFireFlying.copy(fixedMaxHp = 220))
        val move = tackle.copy(id = "fling", type = PokemonType.DARK, specialRule = MoveSpecialRule.FLING)
        val attacker = BattleSide(attackerSpecies)
        for ((item, power) in listOf("iron_ball" to 130, "hard_stone" to 100, "sitrus_berry" to 10, "normal_gem" to 0)) {
            val result = DamageCalculator.calculate(attacker.copy(itemId = item), defender, move)
            assertEquals(item, power, result.finalMovePower)
            if (power == 0) assertEquals(0, result.maxDamage)
        }
        assertEquals(0, DamageCalculator.calculate(attacker, defender, move).maxDamage)
        val holdingBerry = attacker.copy(itemId = "sitrus_berry")
        val attack = TimelineStep.AttackSnapshot("fling", labelJa = "fling", attacker = holdingBerry, move = move, field = FieldState())
        val result = DamageCalculator.calculate(holdingBerry, defender, move)
        val queue = TimelineSimulator.simulate(defender, listOf(attack, attack.copy(id = "fling2")))
        assertEquals(220 - 2 * result.maxDamage, queue.remainingHpMin)
    }

    @Test
    fun spitUpUsesTheSelectedStockpileCount() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying)
        val move = tackle.copy(id = "spit_up", category = MoveCategory.SPECIAL, specialRule = MoveSpecialRule.SPIT_UP)
        for (count in 0..3) {
            val field = FieldState(powerConditions = BattlePowerConditions(stockpileCount = count))
            val result = DamageCalculator.calculate(attacker, defender, move, field)
            assertEquals(count * 100, result.finalMovePower)
            if (count == 0) assertEquals(0, result.maxDamage)
        }
    }

    @Test
    fun specialMovesFollowWeatherTypeAndSelectedPower() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying)
        val solar = tackle.copy(id = "solar_blade", type = PokemonType.GRASS, basePower = 125)
        assertEquals(125, DamageCalculator.calculate(attacker, defender, solar).finalMovePower)
        assertEquals(62, DamageCalculator.calculate(attacker, defender, solar, FieldState(weather = Weather.RAIN)).finalMovePower)
        val press = tackle.copy(id = "flying_press", type = PokemonType.FIGHTING)
        val grass = BattleSide(defenderFireFlying.copy(types = listOf(PokemonType.GRASS)))
        assertEquals(2.0, DamageCalculator.calculate(attacker, grass, press).typeEffectivenessMultiplier, 1e-12)
        val beam = tackle.copy(id = "fickle_beam", specialRule = MoveSpecialRule.FICKLE_BEAM)
        val field = FieldState(powerConditions = BattlePowerConditions(fickleBeamDoubled = true))
        assertEquals(160, DamageCalculator.calculate(attacker, defender, beam, field).finalMovePower)
        val shell = tackle.copy(id = "shell_side_arm", type = PokemonType.POISON, category = MoveCategory.SPECIAL)
        val physical = DamageCalculator.calculate(attacker, defender, shell)
        val expected = DamageCalculator.calculate(attacker, defender, shell.copy(id = "test_physical", category = MoveCategory.PHYSICAL))
        assertEquals(MoveCategory.PHYSICAL, physical.move.category)
        assertTrue(physical.move.flags.isContact)
        assertEquals(expected.minDamage, physical.minDamage)
    }

    @Test
    fun movesWithUnmodeledSuccessConditionsStillDealDamage() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying)
        val poltergeist = tackle.copy(id = "poltergeist", type = PokemonType.GHOST)
        val withoutItem = DamageCalculator.calculate(attacker, defender, poltergeist)
        assertTrue(withoutItem.maxDamage > 0)
        assertEquals(withoutItem.maxDamage, DamageCalculator.calculate(attacker, defender.copy(itemId = "leftovers"), poltergeist).maxDamage)
        assertTrue(DamageCalculator.calculate(attacker, defender, tackle.copy(id = "steel_roller")).maxDamage > 0)
        assertTrue(DamageCalculator.calculate(attacker, defender, tackle.copy(id = "sucker_punch")).maxDamage > 0)
        val snore = tackle.copy(id = "snore", category = MoveCategory.SPECIAL, basePower = 50)
        assertTrue(DamageCalculator.calculate(attacker, defender, snore).maxDamage > 0)
    }

    @Test
    fun hitSelectionsApplyToTheDamageResult() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying)
        val darts = tackle.copy(id = "dragon_darts", hitRule = MoveHitRule.FIXED_MULTI, fixedHitCount = 2)
        val doubles = FieldState(format = BattleFormat.DOUBLES)
        assertEquals(1..1, DamageCalculator.calculate(attacker, defender, darts, doubles).multiHitRolls?.hitCounts)
        assertEquals(2..2, DamageCalculator.calculate(attacker, defender, darts, doubles.copy(manualHitCount = 2)).multiHitRolls?.hitCounts)
        val bomb = darts.copy(id = "population_bomb", basePower = 20, fixedHitCount = 10)
        val oneHit = DamageCalculator.calculate(attacker, defender, bomb, FieldState(manualHitCount = 1))
        assertEquals(1..1, oneHit.multiHitRolls?.hitCounts)
    }

    @Test
    fun oneTimeChipIsNotRepeatedWhenCalculatingHitsToKo() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(defenderFireFlying.copy(fixedMaxHp = 140), abilityId = BattleIds.DISGUISE)
        val move = tackle.copy(specialRule = MoveSpecialRule.FIXED_LEVEL)
        val chip = TimelineStep.FixedEvent("chip", eventType = FixedEventType.FRACTION_1_8)
        val result = DamageCalculator.calculate(attacker, defender, move, fixedSteps = listOf(chip))
        assertEquals(67, result.minDamage)
        assertEquals(73..73, result.remainingHpRange)
        assertEquals("確定3発", result.koSummaryJa)
    }

    @Test
    fun fixedDamageAloneCanKoBeforeAnImmuneAttack() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(
            defenderFireFlying.copy(fixedMaxHp = 100, types = listOf(PokemonType.GHOST))
        )
        val chip = TimelineStep.FixedEvent("chip", eventType = FixedEventType.FRACTION_1_8)
        val result = DamageCalculator.calculate(
            attacker, defender, tackle, defenderHpInput = DefenderHpInput(12), fixedSteps = listOf(chip)
        )
        assertEquals(12, result.minDamage)
        assertEquals(12, result.maxDamage)
        assertEquals(0..0, result.remainingHpRange)
        assertEquals(KoVerdict.GUARANTEED_KO, result.koVerdict)
        assertEquals("定数で撃破", result.koSummaryJa)
    }

    @Test
    fun fixedDamageCanKoOnlyTheLowerHpBoundaryWhenTheMoveIsImmune() {
        val attacker = BattleSide(attackerSpecies)
        val defender = BattleSide(
            defenderFireFlying.copy(fixedMaxHp = 200, types = listOf(PokemonType.GHOST))
        )
        val chip = TimelineStep.FixedEvent("chip", eventType = FixedEventType.CUSTOM_FLAT, customValue = 24)
        val result = DamageCalculator.calculate(
            attacker, defender, tackle,
            defenderHpInput = DefenderHpInput(12, HpBoundaryMode.UNIFORM_BUCKET), fixedSteps = listOf(chip)
        )
        assertEquals(24, result.minDamage)
        assertEquals(0..1, result.remainingHpRange)
        assertEquals(0.5, result.singleTurnKoProbability, 1e-12)
        assertEquals(0, result.hitsToKoMin)
        assertEquals(Int.MAX_VALUE, result.hitsToKoMax)
    }

    @Test
    fun filtersRecoveryAndDisabledEventsAndUsesAllDamageBeforeTheAttack() {
        val attacker = BattleSide(attackerSpecies, spread = StatSpread(atk = 32))
        val defender = BattleSide(defenderFireFlying.copy(fixedMaxHp = 160))
        val field = FieldState()
        val base = DamageCalculator.calculate(attacker, defender, tackle, field)
        val chip = TimelineStep.FixedEvent("chip", eventType = FixedEventType.FRACTION_1_16)
        val ignored = listOf(
            TimelineStep.FixedEvent("leftovers", eventType = FixedEventType.LEFTOVERS),
            TimelineStep.FixedEvent("disabled", enabled = false, eventType = FixedEventType.STEALTH_ROCK)
        )
        assertEquals(base, DamageCalculator.calculate(attacker, defender, tackle, field, fixedSteps = ignored))

        val oldSavedAttackMarker = TimelineStep.AttackSnapshot(
            "__live_current_attack__", labelJa = tackle.nameJa, attacker = attacker, move = tackle, field = field
        )
        val steps = listOf(chip, oldSavedAttackMarker, chip.copy(id = "chip2")) + ignored
        val result = DamageCalculator.calculate(attacker, defender, tackle, field, fixedSteps = steps)
        assertEquals(listOf(10, 10), result.appliedFixedDamage.map { it.damage })
        assertEquals(base.minDamage + 20, result.minDamage)
        assertEquals(base.maxDamage + 20, result.maxDamage)
    }
}
