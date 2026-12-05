package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.SideConditions
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather

/**
 * Speed calculation pipeline strictly dedicated to Speed-dependent moves
 * (Gyro Ball / Electro Ball).
 */
object SpeedCalculator {

    fun calculateEffectiveSpeed(
        side: BattleSide,
        field: FieldState,
        sideConditions: SideConditions
    ): Int {
        val allStats = StatCalculator.calculateAll(side)
        var s = Math4096.applyStatStage(allStats.spe, side.stages.spe)

        var speMod = Math4096.MOD_BASE
        val umbrellaActive = side.itemActive && side.itemId == BattleIds.UTILITY_UMBRELLA

        if (side.abilityActive) {
            when (side.abilityId) {
                BattleIds.CHLOROPHYLL -> {
                    if (field.weather == Weather.SUN && !umbrellaActive) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.SWIFT_SWIM -> {
                    if (field.weather == Weather.RAIN && !umbrellaActive) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.SAND_RUSH -> {
                    if (field.weather == Weather.SANDSTORM) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.SLUSH_RUSH -> {
                    if (field.weather == Weather.SNOW) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.SURGE_SURFER -> {
                    if (field.terrain == Terrain.ELECTRIC) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.UNBURDEN -> {
                    if (side.itemId == null || !side.itemActive || side.isAbilityBoosted) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.QUICK_FEET -> {
                    if (side.status != StatusCondition.NONE) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.SLOW_START -> {
                    speMod = Math4096.chainMod(speMod, Math4096.MOD_HALF)
                }
                BattleIds.PROTOSYNTHESIS -> {
                    val triggered = (field.weather == Weather.SUN && !umbrellaActive) ||
                        (side.itemId == BattleIds.BOOSTER_ENERGY && side.itemActive) ||
                        side.isAbilityBoosted
                    val boostedStat = side.boostHighestStat ?: StatCalculator.highestNonHpStat(allStats)
                    if (triggered && boostedStat == StatType.SPE) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.QUARK_DRIVE -> {
                    val triggered = field.terrain == Terrain.ELECTRIC ||
                        (side.itemId == BattleIds.BOOSTER_ENERGY && side.itemActive) ||
                        side.isAbilityBoosted
                    val boostedStat = side.boostHighestStat ?: StatCalculator.highestNonHpStat(allStats)
                    if (triggered && boostedStat == StatType.SPE) {
                        speMod = Math4096.chainMod(speMod, Math4096.MOD_1_5)
                    }
                }
            }
        }

        if (side.itemActive) {
            when (side.itemId) {
                BattleIds.CHOICE_SCARF -> speMod = Math4096.chainMod(speMod, Math4096.MOD_1_5)
                BattleIds.IRON_BALL -> speMod = Math4096.chainMod(speMod, Math4096.MOD_HALF)
            }
        }

        if (sideConditions.tailwind) {
            speMod = Math4096.chainMod(speMod, Math4096.MOD_2_0)
        }

        if (speMod != Math4096.MOD_BASE) {
            s = Math4096.pokeRound(s, speMod)
        }

        // Paralysis halves effective Speed with integer floor division (ignored by Quick Feet)
        if (side.status == StatusCondition.PARALYSIS &&
            !(side.abilityId == BattleIds.QUICK_FEET && side.abilityActive)
        ) {
            s /= 2
        }

        return s.coerceIn(0, 10000)
    }

    /**
     * Gyro Ball base power = min(150, floor(25 * defenderSpeed / attackerSpeed) + 1).
     */
    fun calculateGyroBallPower(attackerSpeed: Int, defenderSpeed: Int): Int {
        if (attackerSpeed <= 0) return 1
        return minOf(150, ((25 * defenderSpeed) / attackerSpeed) + 1)
    }

    /**
     * Electro Ball base power by integer Speed ratio (attackerSpeed / defenderSpeed).
     */
    fun calculateElectroBallPower(attackerSpeed: Int, defenderSpeed: Int): Int {
        if (defenderSpeed <= 0) return 150
        return when {
            attackerSpeed >= defenderSpeed * 4 -> 150
            attackerSpeed >= defenderSpeed * 3 -> 120
            attackerSpeed >= defenderSpeed * 2 -> 80
            attackerSpeed >= defenderSpeed -> 60
            else -> 40
        }
    }
}
