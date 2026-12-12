package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.DefenderDamageCondition
import com.pokechamp.calc.domain.model.MoveSpecialRule

internal fun CalcUiState.toggleMoveTargetStatus(): CalcUiState {
    val conditions = field.powerConditions
    val updated = when (selectedMove?.specialRule) {
        MoveSpecialRule.TARGET_STATUS_DOUBLE -> conditions.copy(
            targetHasStatusForMove = !conditions.targetHasStatusForMove
        )
        MoveSpecialRule.TARGET_POISON_DOUBLE -> conditions.copy(
            targetIsPoisonedForMove = !conditions.targetIsPoisonedForMove
        )
        else -> return this
    }
    return copy(field = field.copy(powerConditions = updated))
}

internal fun CalcUiState.toggleManualDoublePower(): CalcUiState {
    val condition = ManualDoublePower.fromRule(selectedMove?.specialRule)
        ?: return this
    val updated = condition.toggle(field.powerConditions)
    return copy(field = field.copy(powerConditions = updated))
}

internal fun CalcUiState.toggleDefenderDamageCondition(condition: DefenderDamageCondition): CalcUiState {
    if (DefenderDamageCondition.forMove(selectedMove?.id) != condition) {
        return this
    }
    val conditions = field.powerConditions
    val updated = conditions.copy(
        defenderDamageCondition = condition.takeUnless { it == conditions.defenderDamageCondition }
    )
    return copy(field = field.copy(powerConditions = updated))
}

internal fun CalcUiState.withMoveConditionValue(value: Int): CalcUiState {
    val conditions = field.powerConditions
    val updated = when (selectedMove?.specialRule) {
        MoveSpecialRule.HP_SCALING_USER, MoveSpecialRule.LOW_HP_SCALING_USER -> {
            val atk = attacker ?: return this
            conditions.copy(attackerCurrentHp = value.coerceIn(1, StatCalculator.calculateAll(atk).hp))
        }
        MoveSpecialRule.RAGE_FIST -> conditions.copy(hitsTakenSinceEntry = value.coerceIn(0, 6))
        MoveSpecialRule.LAST_RESPECTS -> conditions.copy(alliedFaintCount = value.coerceIn(0, 100))
        MoveSpecialRule.SPIT_UP -> conditions.copy(stockpileCount = value.coerceIn(0, 3))
        MoveSpecialRule.STORED_POWER -> conditions.copy(storedPowerBasePower = value.coerceIn(20, 860))
        else -> return this
    }
    return copy(field = field.copy(powerConditions = updated))
}

internal fun CalcUiState.withSupremeOverlordCount(count: Int): CalcUiState {
    if (attacker?.abilityId != BattleIds.SUPREME_OVERLORD) return this
    val conditions = field.powerConditions.copy(alliedFaintCountOnEntry = count.coerceIn(0, 5))
    return copy(field = field.copy(powerConditions = conditions))
}
