package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStep
import java.util.Locale

internal data class KoSummary(val minHits: Int, val maxHits: Int, val labelJa: String)

internal fun computeKoSummary(
    defender: BattleSide,
    firstAttackSteps: List<TimelineStep>,
    attack: TimelineStep.AttackSnapshot,
    defenderHpInput: DefenderHpInput,
    startHp: Int,
    minDamage: Int,
    maxDamage: Int,
    effectivenessQuarter: Int,
    oneTurnKoProb: Double,
    hasFixedDamage: Boolean
): KoSummary {
    if (effectivenessQuarter == 0 || maxDamage <= 0) {
        if (hasFixedDamage && oneTurnKoProb > 1e-12) {
            return KoSummary(0, Int.MAX_VALUE, "定数で乱数撃破 (${formatPct(oneTurnKoProb * 100.0)}%)")
        }
        val label = if (effectivenessQuarter == 0) "無効" else "0ダメージ"
        return KoSummary(0, 0, label)
    }
    if (oneTurnKoProb >= 1.0 - 1e-12) {
        return KoSummary(1, 1, "確定1発")
    }
    if (oneTurnKoProb > 1e-12) {
        val maxHits = maxOf(2, ceilDiv(startHp, maxOf(1, minDamage)))
        return KoSummary(1, maxHits, "乱数1発 (${formatPct(oneTurnKoProb * 100.0)}%)")
    }

    // Exact 2-turn DP check when 1-turn cannot KO (captures Multiscale / Sitrus accurately)
    val approxMinHits = maxOf(2, ceilDiv(startHp, maxDamage))
    if (approxMinHits <= 2) {
        val twoAttacks = firstAttackSteps + attack.copy(id = "single_preview_2")
        val sim2 = TimelineSimulator.simulate(
            defender, twoAttacks, defenderHpInput,
            fixedEventField = attack.field,
            scaleMovePowerByCurrentHp = hasFixedDamage
        )
        val prob2 = sim2.finalKoProbability
        if (prob2 >= 1.0 - 1e-12) {
            return KoSummary(2, 2, "確定2発")
        }
        if (prob2 > 1e-12) {
            val maxHits = maxOf(3, ceilDiv(startHp, maxOf(1, minDamage)))
            return KoSummary(2, maxHits, "乱数2発 (${formatPct(prob2 * 100.0)}%)")
        }
    }

    val hitsMin = maxOf(3, ceilDiv(startHp, maxDamage))
    val hitsMax = maxOf(hitsMin, ceilDiv(startHp, maxOf(1, minDamage)))
    val label = if (hitsMin == hitsMax) "確定${hitsMin}発" else "乱数${hitsMin}発"
    return KoSummary(hitsMin, hitsMax, label)
}

internal fun hasKoBoundaryDivergence(
    firstTurn: TimelineResult,
    hasFixedDamage: Boolean,
    minTotalDamage: Int,
    maxTotalDamage: Int
): Boolean {
    val hpRange = firstTurn.startHpRange
    if (!hpRange.hasMultipleCandidates) return false
    if (firstTurn.hasHpBoundaryDivergence || hasFixedDamage) return firstTurn.hasHpBoundaryDivergence
    if (maxTotalDamage <= 0 || firstTurn.conservativeKoProbability > 1e-12 ||
        firstTurn.optimisticKoProbability > 1e-12
    ) return false

    // If neither boundary can KO this turn, compare the hit counts at both ends.
    val hitsMaxAtHMax = ceilDiv(hpRange.maxHp, maxOf(1, minTotalDamage))
    val hitsMaxAtHMin = ceilDiv(hpRange.minHp, maxOf(1, minTotalDamage))
    val hitsMinAtHMax = ceilDiv(hpRange.maxHp, maxTotalDamage)
    val hitsMinAtHMin = ceilDiv(hpRange.minHp, maxTotalDamage)
    return hitsMinAtHMax != hitsMinAtHMin || hitsMaxAtHMax != hitsMaxAtHMin
}

private fun ceilDiv(a: Int, b: Int): Int = (a + b - 1) / b

internal fun formatPct(value: Double): String =
    String.format(Locale.US, "%.1f", value)
