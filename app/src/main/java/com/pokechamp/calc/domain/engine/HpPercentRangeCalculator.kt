package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.HpRange
import com.pokechamp.calc.domain.model.KoVerdict
import kotlin.math.abs

/**
 * Exact Pokémon Champions HP% display and inverse integer HP range calculator.
 *
 * Champions display specification:
 *   displayPct(hp, M) = 0                       if hp == 0
 *                     = 1                       if hp > 0 and (100 * hp) / M == 0
 *                     = (100 * hp) / M          otherwise
 */
object HpPercentRangeCalculator {

    fun displayPercent(hp: Int, maxHp: Int): Int {
        require(maxHp > 0) { "maxHp must be positive, was $maxHp" }
        val clamped = hp.coerceIn(0, maxHp)
        if (clamped == 0) return 0
        val floored = (clamped * 100) / maxHp
        return if (floored == 0) 1 else floored
    }

    /**
     * Computes the exact inverse integer HP range [minHp, maxHp] that displays as [percent]%
     * out of [maxHp] in Pokémon Champions.
     */
    fun hpRangeForPercent(percent: Int, maxHp: Int): HpRange {
        require(maxHp > 0) { "maxHp must be positive, was $maxHp" }
        require(percent in 0..100) { "percent must be in 0..100, was $percent" }

        return when (percent) {
            0 -> HpRange(percent = 0, minHp = 0, maxHp = 0, maxPossibleHp = maxHp)
            100 -> HpRange(percent = 100, minHp = maxHp, maxHp = maxHp, maxPossibleHp = maxHp)
            1 -> {
                val rawMax = ((2 * maxHp + 99) / 100) - 1
                val hMax = rawMax.coerceIn(1, maxHp)
                HpRange(percent = 1, minHp = 1, maxHp = hMax, maxPossibleHp = maxHp)
            }
            else -> {
                val rawMin = (percent * maxHp + 99) / 100
                val rawMax = (((percent + 1) * maxHp + 99) / 100) - 1
                if (rawMin <= rawMax) {
                    HpRange(
                        percent = percent,
                        minHp = rawMin.coerceIn(1, maxHp),
                        maxHp = rawMax.coerceIn(1, maxHp),
                        maxPossibleHp = maxHp
                    )
                } else {
                    // For maxHp < 100, some integer percentages have no exact integer HP.
                    val nearest = ((percent * maxHp + 50) / 100).coerceIn(1, maxHp)
                    HpRange(percent = percent, minHp = nearest, maxHp = nearest, maxPossibleHp = maxHp)
                }
            }
        }
    }

    fun hasBoundaryDivergence(
        koProbAtMinHp: Double,
        koProbAtMaxHp: Double,
        verdictAtMinHp: KoVerdict,
        verdictAtMaxHp: KoVerdict
    ): Boolean {
        return verdictAtMinHp != verdictAtMaxHp || abs(koProbAtMinHp - koProbAtMaxHp) > 1e-9
    }
}
