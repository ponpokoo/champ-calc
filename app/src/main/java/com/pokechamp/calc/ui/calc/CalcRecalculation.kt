package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.engine.variableHitCounts
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.StatusCondition

/** Ordinary edits clear only the manual inputs invalidated by changing a move, species or ability. */
internal fun recalculateAfterEdit(cur: CalcUiState, next: CalcUiState): CalcUiState =
    recalculate(resetInvalidatedConditions(cur, next))

internal fun resetInvalidatedConditions(cur: CalcUiState, next: CalcUiState): CalcUiState {
    val moveChanged = next.selectedMove?.id != cur.selectedMove?.id
    val attackerChanged = next.attacker?.species?.id != cur.attacker?.species?.id
    val defenderChanged = next.defender?.species?.id != cur.defender?.species?.id
    val abilityChanged = next.attacker?.abilityId != cur.attacker?.abilityId
    val leftFacade = cur.selectedMove?.specialRule == MoveSpecialRule.FACADE &&
        next.selectedMove?.specialRule != MoveSpecialRule.FACADE
    val baseAttacker = if (abilityChanged) next.attacker?.copy(statusAbilityOverride = null) else next.attacker
    val attacker = if (leftFacade &&
        baseAttacker?.status in listOf(StatusCondition.POISON, StatusCondition.BADLY_POISONED)
    ) {
        baseAttacker?.copy(status = StatusCondition.NONE)
    } else {
        baseAttacker
    }
    val conditions = next.field.powerConditions
    val entryFaints = if (attackerChanged || abilityChanged) {
        0
    } else {
        conditions.alliedFaintCountOnEntry
    }
    val updated = if (attackerChanged || moveChanged) {
        BattlePowerConditions(alliedFaintCountOnEntry = entryFaints)
    } else {
        conditions.copy(
            alliedFaintCountOnEntry = entryFaints,
            defenderSpeedOverride = if (defenderChanged) null else conditions.defenderSpeedOverride,
            defenderDamageCondition = if (defenderChanged) null else conditions.defenderDamageCondition
        )
    }
    val field = next.field.copy(
        manualHitCount = if (moveChanged) null else next.field.manualHitCount,
        shellSideArmCategory = next.field.shellSideArmCategory.takeUnless { moveChanged },
        powerConditions = updated
    )
    return next.copy(attacker = attacker, field = field)
}

internal fun recalculate(state: CalcUiState): CalcUiState {
    val atk = state.attacker ?: return state
    val def = state.defender ?: return state
    val mv = state.selectedMove ?: return state
    if (!mv.isDamageCalculable) {
        return state.copy(damageResult = null, critDamageResult = null, isDetailDialogOpen = false)
    }
    val requestedHits = state.field.manualHitCount
    val field = if (mv.hitRule == MoveHitRule.VARIABLE_2_TO_5 &&
        requestedHits != null && requestedHits !in variableHitCounts(atk)
    ) {
        state.field.copy(manualHitCount = null)
    } else {
        state.field
    }

    val (normalResult, critResult) = if (state.isDetailDialogOpen) {
        val (normal, crit) = DamageCalculator.calculateWithCrit(
            atk, def, mv, field, state.defenderHpInput, fixedSteps = state.singleFixedSteps
        )
        normal to crit.takeUnless { it === normal }
    } else {
        DamageCalculator.calculate(
            atk, def, mv, field, state.defenderHpInput,
            collectTrace = false, fixedSteps = state.singleFixedSteps
        ) to null
    }
    return state.copy(
        field = field,
        damageResult = normalResult,
        critDamageResult = critResult
    )
}
