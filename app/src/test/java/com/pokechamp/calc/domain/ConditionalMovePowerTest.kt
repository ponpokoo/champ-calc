package com.pokechamp.calc.domain

import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Use the shipped move data, so missing rule mappings fail these tests too. */
class ConditionalMovePowerTest {
    companion object {
        private val master by lazy {
            val dir = listOf(File("src/main/assets/data"), File("app/src/main/assets/data"))
                .first { it.isDirectory }
            MasterDataRepository(DirectoryOverrideMasterDataSource(dir)).loadBlocking()
        }
    }

    private val attacker = BattleSide(requireNotNull(master.getPokemon("garchomp")), abilityId = null)
    private val defender = attacker

    private fun calculate(
        moveId: String,
        atk: BattleSide = attacker,
        def: BattleSide = defender,
        field: FieldState = FieldState()
    ) = DamageCalculator.calculate(atk, def, requireNotNull(master.getMove(moveId)), field)

    @Test
    fun targetStatusAndPoisonAreDistinct() {
        for (move in listOf("hex", "infernal_parade")) {
            assertEquals(move, 65, calculate(move).finalMovePower)
            assertEquals(move, 130, calculate(move, def = defender.copy(status = StatusCondition.SLEEP)).finalMovePower)
            assertEquals(move, 130, calculate(move, field = FieldState(
                powerConditions = BattlePowerConditions(targetHasStatusForMove = true)
            )).finalMovePower)
        }

        for ((move, base) in mapOf("venoshock" to 65, "barb_barrage" to 60)) {
            assertEquals(move, base, calculate(move, def = defender.copy(status = StatusCondition.BURN)).finalMovePower)
            assertEquals(move, 2 * base, calculate(move, def = defender.copy(
                status = StatusCondition.BADLY_POISONED
            )).finalMovePower)
            assertEquals(move, 2 * base, calculate(move, field = FieldState(
                powerConditions = BattlePowerConditions(targetIsPoisonedForMove = true)
            )).finalMovePower)
        }
        assertEquals(70, calculate("facade", field = FieldState(
            powerConditions = BattlePowerConditions(targetHasStatusForMove = true)
        )).finalMovePower)
        assertEquals(140, calculate("facade", atk = attacker.copy(
            status = StatusCondition.POISON
        )).finalMovePower)
    }

    @Test
    fun manualStatusAbilityActivationPreservesTheMoveStatus() {
        val guts = attacker.copy(abilityId = BattleIds.GUTS)
        val manualGuts = guts.copy(statusAbilityOverride = true)
        assertTrue(calculate("earthquake", atk = manualGuts).maxDamage > calculate("earthquake", atk = guts).maxDamage)
        assertEquals(70, calculate("facade", atk = manualGuts).finalMovePower)

        val burnedGuts = guts.copy(status = StatusCondition.BURN)
        val inactiveGuts = burnedGuts.copy(statusAbilityOverride = false)
        assertEquals(
            calculate("earthquake", atk = attacker.copy(status = StatusCondition.BURN)).maxDamage,
            calculate("earthquake", atk = inactiveGuts).maxDamage
        )
        assertTrue(calculate("earthquake", atk = burnedGuts).maxDamage > calculate("earthquake", atk = inactiveGuts).maxDamage)
        assertEquals(140, calculate("facade", atk = inactiveGuts).finalMovePower)

        val toxicBoost = attacker.copy(abilityId = BattleIds.TOXIC_BOOST)
        assertEquals(200, calculate("earthquake", atk = toxicBoost.copy(statusAbilityOverride = true)).finalMovePower)
        assertEquals(100, calculate("earthquake", atk = toxicBoost.copy(
            status = StatusCondition.POISON,
            statusAbilityOverride = false
        )).finalMovePower)
    }

    @Test
    fun acrobaticsUsesHeldItemAndPackagedBasePower() {
        assertEquals(55, master.getMove("acrobatics")!!.basePower)
        assertEquals(110, calculate("acrobatics").finalMovePower)
        assertEquals(55, calculate("acrobatics", atk = attacker.copy(
            itemId = BattleIds.SITRUS_BERRY
        )).finalMovePower)
    }

    @Test
    fun terrainBonusesRequireGroundedAttackerAndExpandingForceBecomesSpread() {
        val psychic = FieldState(format = BattleFormat.DOUBLES, terrain = Terrain.PSYCHIC)
        val grounded = calculate("expanding_force", field = psychic)
        assertEquals(156, grounded.finalMovePower)
        assertTrue(grounded.isSpreadApplied)
        assertFalse(calculate("expanding_force", field = psychic.copy(
            isSingleTargetOverride = true
        )).isSpreadApplied)
        val airborne = attacker.copy(isGroundedOverride = false)
        val unboosted = calculate("expanding_force", atk = airborne, field = psychic)
        assertEquals(80, unboosted.finalMovePower)
        assertFalse(unboosted.isSpreadApplied)
        assertEquals(150, calculate("misty_explosion", field = FieldState(terrain = Terrain.MISTY)).finalMovePower)
        assertEquals(100, calculate("misty_explosion", atk = airborne, field = FieldState(
            terrain = Terrain.MISTY
        )).finalMovePower)
    }

    @Test
    fun turnDependentMovesOnlyReadTheirOwnCondition() {
        val cases = mapOf(
            "stomping_tantrum" to BattlePowerConditions(previousMoveFailed = true),
            "temper_flare" to BattlePowerConditions(previousMoveFailed = true),
            "avalanche" to BattlePowerConditions(attackerDamagedByTargetThisTurn = true),
            "assurance" to BattlePowerConditions(targetDamagedThisTurn = true),
            "payback" to BattlePowerConditions(targetAlreadyMoved = true),
            "lash_out" to BattlePowerConditions(attackerStatsLoweredThisTurn = true),
            "round" to BattlePowerConditions(isChainedRound = true)
        )
        for ((id, conditions) in cases) {
            val base = master.getMove(id)!!.basePower
            assertEquals(id, base, calculate(id).finalMovePower)
            assertEquals(id, base * 2, calculate(id, field = FieldState(powerConditions = conditions)).finalMovePower)
            assertEquals(id, base, calculate(id, field = FieldState(
                powerConditions = BattlePowerConditions(targetHasStatusForMove = true)
            )).finalMovePower)
        }
    }

    @Test
    fun currentHpControlsBothHighAndLowHpMoves() {
        val maxHp = StatCalculator.calculateAll(attacker).hp
        fun at(hp: Int) = FieldState(powerConditions = BattlePowerConditions(attackerCurrentHp = hp))
        for (id in listOf("flail", "reversal")) {
            assertEquals(id, 200, calculate(id, field = at(1)).finalMovePower)
            val first150 = (2 * maxHp + 47) / 48
            assertEquals(id, 200, calculate(id, field = at(first150 - 1)).finalMovePower)
            assertEquals(id, 150, calculate(id, field = at(first150)).finalMovePower)
            assertEquals(id, 20, calculate(id).finalMovePower)
        }
        for (id in listOf("eruption", "water_spout", "dragon_energy")) {
            assertEquals(id, 150, calculate(id).finalMovePower)
            assertEquals(id, 150 * (maxHp / 2) / maxHp, calculate(id, field = at(maxHp / 2)).finalMovePower)
        }
    }

    @Test
    fun hitsAndFaintsFeedSeparateCountersAndCapCorrectly() {
        val field = FieldState(powerConditions = BattlePowerConditions(
            hitsTakenSinceEntry = 2, alliedFaintCount = 4, alliedFaintCountOnEntry = 3
        ))
        assertEquals(50, calculate("rage_fist").finalMovePower)
        assertEquals(150, calculate("rage_fist", field = field).finalMovePower)
        assertEquals(350, calculate("rage_fist", field = FieldState(
            powerConditions = BattlePowerConditions(hitsTakenSinceEntry = 20)
        )).finalMovePower)
        assertEquals(50, calculate("last_respects").finalMovePower)
        assertEquals(250, calculate("last_respects", field = field).finalMovePower)
        val overlord = attacker.copy(abilityId = BattleIds.SUPREME_OVERLORD)
        assertEquals(130, calculate("earthquake", atk = overlord, field = field).finalMovePower)
        assertEquals(150, calculate("earthquake", atk = overlord, field = FieldState(
            powerConditions = BattlePowerConditions(alliedFaintCountOnEntry = 8)
        )).finalMovePower)
        assertEquals(100, calculate("earthquake", atk = overlord.copy(abilityActive = false), field = field).finalMovePower)
    }
}
