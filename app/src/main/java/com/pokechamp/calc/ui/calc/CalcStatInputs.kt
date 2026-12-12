package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.StatType

internal fun BattleSide.withActualStat(
    stat: StatType,
    target: Int,
    moveCategory: MoveCategory?
): BattleSide {
    val currentSign = nature.modifierFor(stat).toSign()
    val (sp, sign) = StatCalculator.resolveSpAndNatureForTargetActualStat(species, target, currentSign, stat)
    val nextNature = if (stat == StatType.HP || sign == currentSign) {
        nature
    } else {
        resolveNatureForStatSign(nature, stat, sign, moveCategory)
    }
    return copy(spread = spread.withStat(stat, sp), nature = nextNature)
}

internal fun BattleSide.stepActualStat(stat: StatType, delta: Int): BattleSide {
    val sp = StatCalculator.stepSpForActualStatDelta(species, spread[stat], nature, stat, delta)
    return copy(spread = spread.withStat(stat, sp))
}

internal fun resolveNatureForStatSign(
    currentNature: Nature,
    stat: StatType,
    sign: Int,
    moveCategory: MoveCategory?
): Nature {
    if (stat == StatType.HP) return currentNature
    return when {
        sign == 0 -> {
            if (currentNature.boosted != stat && currentNature.lowered != stat) {
                currentNature
            } else {
                Nature.SERIOUS
            }
        }
        sign > 0 -> {
            if (currentNature.boosted == stat) return currentNature
            val preservedLowered = currentNature.lowered?.takeIf { it != stat }
            if (preservedLowered != null) {
                Nature.entries.firstOrNull { it.boosted == stat && it.lowered == preservedLowered }
                    ?: Nature.forBoostedStat(stat)
            } else if (stat == StatType.SPE) {
                if (moveCategory == MoveCategory.PHYSICAL) Nature.JOLLY else Nature.TIMID
            } else {
                Nature.forBoostedStat(stat)
            }
        }
        else -> {
            if (currentNature.lowered == stat) return currentNature
            val preservedBoosted = currentNature.boosted?.takeIf { it != stat }
            if (preservedBoosted != null) {
                Nature.entries.firstOrNull { it.boosted == preservedBoosted && it.lowered == stat }
                    ?: defaultLoweredNature(stat, moveCategory)
            } else {
                defaultLoweredNature(stat, moveCategory)
            }
        }
    }
}

private fun defaultLoweredNature(stat: StatType, moveCategory: MoveCategory?): Nature = when (stat) {
    StatType.ATK -> Nature.BOLD
    StatType.DEF -> Nature.LONELY
    StatType.SPA -> Nature.ADAMANT
    StatType.SPD -> Nature.NAUGHTY
    StatType.SPE -> if (moveCategory == MoveCategory.SPECIAL) Nature.QUIET else Nature.BRAVE
    StatType.HP -> Nature.SERIOUS
}

internal fun NatureModifier.toSign(): Int = when (this) {
    NatureModifier.UP -> 1
    NatureModifier.NEUTRAL -> 0
    NatureModifier.DOWN -> -1
}
