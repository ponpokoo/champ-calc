package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.CalculatedStats
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import kotlin.math.abs

/**
 * Exact integer Pokémon Champions Lv.50 / IV31 / SP (0..32) stat calculator.
 */
object StatCalculator {

    /**
     * HP = Base + SP + 75 (Lv.50, IV 31).
     * Safeguards Shedinja (baseHp == 1 or fixedMaxHp != null).
     */
    fun calculateHp(baseHp: Int, spHp: Int, fixedMaxHp: Int? = null): Int {
        if (fixedMaxHp != null) return fixedMaxHp
        require(spHp in 0..StatSpread.MAX_PER_STAT) {
            "HP SP must be in 0..${StatSpread.MAX_PER_STAT}, was $spHp"
        }
        if (baseHp == 1) return 1
        return baseHp + spHp + 75
    }

    fun maxPossibleHp(species: PokemonSpecies): Int =
        calculateHp(species.baseStats.hp, StatSpread.MAX_PER_STAT, species.fixedMaxHp)

    /**
     * Non-HP Stat = ((Base + SP + 20) * {9, 10, 11}) / 10 (integer floor division).
     */
    fun calculateOtherStat(base: Int, sp: Int, natureMod: NatureModifier): Int {
        require(sp in 0..StatSpread.MAX_PER_STAT) {
            "Stat SP must be in 0..${StatSpread.MAX_PER_STAT}, was $sp"
        }
        val raw = base + sp + 20
        return (raw * natureMod.numerator) / 10
    }

    fun calculateAll(
        species: PokemonSpecies,
        spread: StatSpread,
        nature: Nature
    ): CalculatedStats {
        val base = species.baseStats
        return CalculatedStats(
            hp = calculateHp(base.hp, spread.hp, species.fixedMaxHp),
            atk = calculateOtherStat(base.atk, spread.atk, nature.modifierFor(StatType.ATK)),
            def = calculateOtherStat(base.def, spread.def, nature.modifierFor(StatType.DEF)),
            spa = calculateOtherStat(base.spa, spread.spa, nature.modifierFor(StatType.SPA)),
            spd = calculateOtherStat(base.spd, spread.spd, nature.modifierFor(StatType.SPD)),
            spe = calculateOtherStat(base.spe, spread.spe, nature.modifierFor(StatType.SPE))
        )
    }

    fun calculateAll(side: BattleSide): CalculatedStats =
        calculateAll(side.species, side.spread, side.nature)

    fun calculateStat(
        species: PokemonSpecies,
        sp: Int,
        nature: Nature,
        stat: StatType
    ): Int = if (stat == StatType.HP) {
        calculateHp(species.baseStats.hp, sp, species.fixedMaxHp)
    } else {
        calculateOtherStat(species.baseStats[stat], sp, nature.modifierFor(stat))
    }

    /**
     * Steps SP so that tapping ▲ (delta > 0) or ▼ (delta < 0) next to an actual stat value
     * always changes the resulting integer stat when possible (e.g. skipping 0.9x nature
     * floor plateaus where SP+1 yields the same actual stat).
     */
    fun stepSpForActualStatDelta(
        species: PokemonSpecies,
        currentSp: Int,
        nature: Nature,
        stat: StatType,
        delta: Int
    ): Int {
        val clamped = currentSp.coerceIn(0, StatSpread.MAX_PER_STAT)
        if (delta == 0) return clamped

        val currentActual = calculateStat(species, clamped, nature, stat)
        if (delta > 0) {
            for (sp in (clamped + 1)..StatSpread.MAX_PER_STAT) {
                if (calculateStat(species, sp, nature, stat) > currentActual) return sp
            }
            return clamped
        } else {
            for (sp in (clamped - 1) downTo 0) {
                if (calculateStat(species, sp, nature, stat) < currentActual) return sp
            }
            return clamped
        }
    }

    /**
     * Inverse lookup from a user-entered target actual stat value to the closest Champions SP (0..32).
     * - Returns 0 for Shedinja fixed HP=1.
     * - Clamps values strictly below the SP=0 stat to 0, and strictly above the SP=32 stat to 32.
     * - When multiple SP values share the minimum distance (e.g. 0.9x nature floor plateaus),
     *   returns the smallest SP.
     */
    fun spForTargetActualStat(
        species: PokemonSpecies,
        targetActualStat: Int,
        nature: Nature,
        stat: StatType
    ): Int {
        if (stat == StatType.HP && (species.fixedMaxHp != null || species.baseStats.hp == 1)) {
            return 0
        }
        val minVal = calculateStat(species, 0, nature, stat)
        if (targetActualStat <= minVal) return 0
        val maxVal = calculateStat(species, StatSpread.MAX_PER_STAT, nature, stat)
        if (targetActualStat > maxVal) return StatSpread.MAX_PER_STAT

        var bestSp = 0
        var bestDiff = Int.MAX_VALUE
        for (sp in 0..StatSpread.MAX_PER_STAT) {
            val diff = abs(calculateStat(species, sp, nature, stat) - targetActualStat)
            if (diff < bestDiff) {
                bestDiff = diff
                bestSp = sp
                if (diff == 0) return sp
            }
        }
        return bestSp
    }

    /**
     * Resolves both Champions SP (0..32) and nature sign (-1, 0, +1) for a target actual stat.
     * - For HP, always keeps natureSign = 0.
     * - First searches for an exact match keeping [currentNatureSign], then falls back to
     *   other nature signs in order (current -> 0 -> +1 -> -1).
     * - If no exact match exists across any nature sign, chooses the closest (sp, sign)
     *   with tie-breaking priority: currentNatureSign -> 0 -> +1 -> -1, then smallest SP.
     */
    fun resolveSpAndNatureForTargetActualStat(
        species: PokemonSpecies,
        targetActualStat: Int,
        currentNatureSign: Int,
        stat: StatType
    ): Pair<Int, Int> {
        if (stat == StatType.HP) {
            return spForTargetActualStat(species, targetActualStat, Nature.SERIOUS, StatType.HP) to 0
        }
        val normalizedCurrent = currentNatureSign.coerceIn(-1, 1)
        val signOrder = listOf(normalizedCurrent, 0, 1, -1).distinct()
        val base = species.baseStats[stat]

        fun calcForSign(sp: Int, sign: Int): Int {
            val mod = when {
                sign > 0 -> NatureModifier.UP
                sign < 0 -> NatureModifier.DOWN
                else -> NatureModifier.NEUTRAL
            }
            return calculateOtherStat(base, sp, mod)
        }

        // 1. Exact match search prioritizing currentNatureSign -> 0 -> +1 -> -1
        for (sign in signOrder) {
            for (sp in 0..StatSpread.MAX_PER_STAT) {
                if (calcForSign(sp, sign) == targetActualStat) {
                    return sp to sign
                }
            }
        }

        // 2. Closest match across all signs and SPs
        var bestSp = 0
        var bestSign = normalizedCurrent
        var bestDiff = Int.MAX_VALUE
        for (sign in signOrder) {
            for (sp in 0..StatSpread.MAX_PER_STAT) {
                val diff = abs(calcForSign(sp, sign) - targetActualStat)
                if (diff < bestDiff) {
                    bestDiff = diff
                    bestSp = sp
                    bestSign = sign
                }
            }
        }
        return bestSp to bestSign
    }

    /**
     * Determines highest non-HP raw stat for Protosynthesis / Quark Drive.
     * Tie-break order matches mainline games: ATK > DEF > SPA > SPD > SPE.
     */
    fun highestNonHpStat(stats: CalculatedStats): StatType {
        val candidates = listOf(
            StatType.ATK to stats.atk,
            StatType.DEF to stats.def,
            StatType.SPA to stats.spa,
            StatType.SPD to stats.spd,
            StatType.SPE to stats.spe
        )
        return candidates.maxBy { it.second }.first
    }
}
