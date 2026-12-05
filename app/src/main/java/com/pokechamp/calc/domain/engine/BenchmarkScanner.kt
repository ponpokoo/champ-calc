package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.DurabilityBenchmarkLine
import com.pokechamp.calc.domain.model.DurabilityLinePreset
import com.pokechamp.calc.domain.model.DurabilityScanResult
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.TimelineStep
import java.util.Locale

/**
 * Computes the 3-line Pokémon Champions SP durability scan strip:
 *   1. 無振り (H0 / BD0, neutral nature)
 *   2. H32 (H32 / BD0, neutral nature)
 *   3. 特化 (H32 / BD32, +B or +D nature)
 */
object BenchmarkScanner {

    fun defenseStatForMove(move: MoveData): StatType = when (move.specialRule) {
        MoveSpecialRule.PSYSHOCK, MoveSpecialRule.FOUL_PLAY, MoveSpecialRule.BODY_PRESS -> StatType.DEF
        else -> if (move.category == MoveCategory.SPECIAL) StatType.SPD else StatType.DEF
    }

    fun scan(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState = FieldState(),
        defenderHpInput: DefenderHpInput = DefenderHpInput()
    ): DurabilityScanResult {
        val defStatType = defenseStatForMove(move)
        val presets = buildPresets(defStatType)

        val lines = presets.map { (preset, spread, nature) ->
            val variant = defender.copy(spread = spread, nature = nature)
            val stats = StatCalculator.calculateAll(variant)
            val result = DamageCalculator.calculate(
                attacker = attacker,
                defender = variant,
                move = move,
                field = field,
                defenderHpInput = defenderHpInput
            )
            DurabilityBenchmarkLine(
                preset = preset,
                defenderSpread = spread,
                defenderNature = nature,
                defenderMaxHp = stats.hp,
                defenderDefenseStat = stats[defStatType],
                minDamage = result.minDamage,
                maxDamage = result.maxDamage,
                minPercent = result.minPercent,
                maxPercent = result.maxPercent,
                koProbability = result.singleTurnKoProbability,
                koVerdict = result.koVerdict,
                koSummaryJa = result.koSummaryJa
            )
        }

        return DurabilityScanResult(
            defenseStatType = defStatType,
            lines = lines
        )
    }

    /**
     * Evaluates the same 3 SP durability lines against an entire additive timeline queue.
     */
    fun scanTimeline(
        defender: BattleSide,
        steps: List<TimelineStep>,
        defenseStatType: StatType = StatType.DEF,
        defenderHpInput: DefenderHpInput = DefenderHpInput()
    ): DurabilityScanResult {
        val presets = buildPresets(defenseStatType)

        val lines = presets.map { (preset, spread, nature) ->
            val variant = defender.copy(spread = spread, nature = nature)
            val stats = StatCalculator.calculateAll(variant)
            val sim = TimelineSimulator.simulate(
                defender = variant,
                steps = steps,
                defenderHpInput = defenderHpInput
            )
            val startHp = sim.startHpRange.maxHp
            val minDmg = (startHp - sim.remainingHpMax).coerceAtLeast(0)
            val maxDmg = (startHp - sim.remainingHpMin).coerceAtLeast(0)
            val summary = when {
                sim.finalKoProbability >= 1.0 - 1e-12 -> "確定撃破"
                sim.finalKoProbability <= 1e-12 -> "確定耐え"
                else -> "乱数 (${String.format(Locale.US, "%.1f", sim.finalKoProbability * 100.0)}%)"
            }
            DurabilityBenchmarkLine(
                preset = preset,
                defenderSpread = spread,
                defenderNature = nature,
                defenderMaxHp = stats.hp,
                defenderDefenseStat = stats[defenseStatType],
                minDamage = minDmg,
                maxDamage = maxDmg,
                minPercent = (minDmg * 100.0) / stats.hp,
                maxPercent = (maxDmg * 100.0) / stats.hp,
                koProbability = sim.finalKoProbability,
                koVerdict = sim.finalKoVerdict,
                koSummaryJa = summary
            )
        }

        return DurabilityScanResult(
            defenseStatType = defenseStatType,
            lines = lines
        )
    }

    private fun buildPresets(defStatType: StatType): List<Triple<DurabilityLinePreset, StatSpread, Nature>> {
        val maxDefSpread = if (defStatType == StatType.SPD) {
            StatSpread(hp = StatSpread.MAX_PER_STAT, spd = StatSpread.MAX_PER_STAT)
        } else {
            StatSpread(hp = StatSpread.MAX_PER_STAT, def = StatSpread.MAX_PER_STAT)
        }
        return listOf(
            Triple(DurabilityLinePreset.UNINVESTED, StatSpread.ZERO, Nature.SERIOUS),
            Triple(DurabilityLinePreset.HP_MAX, StatSpread(hp = StatSpread.MAX_PER_STAT), Nature.SERIOUS),
            Triple(DurabilityLinePreset.DEFENSE_MAX, maxDefSpread, Nature.forBoostedStat(defStatType))
        )
    }
}
