package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveData

internal fun variableHitCounts(attacker: BattleSide): IntRange = when {
    attacker.abilityActive && attacker.abilityId == BattleIds.SKILL_LINK -> 5..5
    attacker.itemActive && attacker.itemId == BattleIds.LOADED_DICE -> 4..5
    else -> 2..5
}

internal fun fixedHitOptions(move: MoveData, attacker: BattleSide, format: BattleFormat): List<Int>? =
    when (move.id) {
        "dragon_darts" -> if (format == BattleFormat.DOUBLES) listOf(1, 2) else listOf(2)
        "population_bomb" -> if (attacker.itemActive && attacker.itemId == BattleIds.LOADED_DICE) {
            (10 downTo 4).toList()
        } else (10 downTo 1).toList()
        else -> null
    }

internal fun fixedHitCount(move: MoveData, attacker: BattleSide, field: FieldState, override: Int? = null): Int {
    val specified = override ?: field.manualHitCount
    val options = fixedHitOptions(move, attacker, field.format)
    return if (options != null) specified?.takeIf { it in options } ?: options.first()
    else (specified ?: move.fixedHitCount ?: 2).coerceAtLeast(1)
}
