package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.engine.TimelineSimulator
import com.pokechamp.calc.domain.engine.resolveDamageMove
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import java.util.UUID

internal fun CalcUiState.addCurrentAttack(id: String, overwrite: Boolean): CalcUiState {
    if (queueEdit != null) return this
    if (overwrite && !isQueueOverwriteDialogOpen) return this
    val atk = attacker ?: return this
    val def = defender ?: return this
    val move = selectedMove?.takeIf { it.isDamageCalculable } ?: return this
    val replacesQueue = hasDifferentQueueTarget
    if (replacesQueue && !overwrite) return copy(isQueueOverwriteDialogOpen = true)
    if (!replacesQueue && timelineSteps.hasReachedManualAttackLimit()) {
        return copy(isQueueOverwriteDialogOpen = false)
    }
    val start = if (replacesQueue) null else timelineStart
    val attackerBase = if (start == null) null else firstAttacker(atk.species.queueIdentityKey)
    val attack = captureAttack(id, atk.withBuild(attackerBase), def.withBuild(start?.defender), move)
    val steps = if (replacesQueue) listOf(attack) else timelineSteps + attack
    return copy(
        timelineStart = start ?: captureQueueStart(def),
        timelineSteps = steps,
        isQueueOverwriteDialogOpen = false
    ).recalculateQueue()
}

internal fun CalcUiState.captureAttack(
    id: String, atk: BattleSide, def: BattleSide, move: MoveData
): TimelineStep.AttackSnapshot {
    val attackField = if (move.isShellSideArm) {
        val category = resolveDamageMove(atk, def, move, field).category
        field.copy(shellSideArmCategory = category)
    } else {
        field
    }
    return TimelineStep.AttackSnapshot(
        id = id,
        labelJa = "${atk.species.nameJa} の ${move.nameJa}",
        attacker = atk,
        move = move,
        field = attackField,
        hitCountOverride = field.manualHitCount,
        defender = def.copy(currentHpPercent = 100)
    )
}

private fun CalcUiState.captureQueueStart(defender: BattleSide) =
    TimelineStart(defender, field, StatCalculator.calculateAll(defender).hp, defenderHpInput)

internal fun CalcUiState.toggleSingleFixedEvent(type: FixedEventType): CalcUiState =
    copy(singleFixedSteps = editFixedEvent(singleFixedSteps, type, toggle = true))

internal fun CalcUiState.toggleQueueFixedEvent(type: FixedEventType): CalcUiState {
    val target = defender ?: return this
    return copy(
        timelineStart = timelineStart ?: captureQueueStart(target),
        timelineSteps = editFixedEvent(timelineSteps, type, toggle = type.isSingleInstanceEvent())
    ).recalculateQueue()
}

private fun editFixedEvent(steps: List<TimelineStep>, type: FixedEventType, toggle: Boolean): List<TimelineStep> {
    val matching = steps.filterIsInstance<TimelineStep.FixedEvent>().filter { it.eventType == type }
    if (toggle && matching.isNotEmpty()) {
        return if (matching.any { it.enabled }) {
            steps.filterNot { it in matching }
        } else {
            steps.map { if (it is TimelineStep.FixedEvent && it.eventType == type) it.copy(enabled = true) else it }
        }
    }
    if (matching.size >= MAX_REPEATED_FIXED_EVENTS_PER_TYPE) return steps
    val event = TimelineStep.FixedEvent(
        id = UUID.randomUUID().toString(),
        labelJa = if (type == FixedEventType.SITRUS_BERRY) "オボン（1/4回復）" else type.labelJa,
        eventType = type
    )
    return if (type.isEntryHazard) listOf(event) + steps else steps + event
}

internal fun CalcUiState.editQueueHp(maxHp: Int, startHp: Int): CalcUiState {
    val start = timelineStart ?: return this
    if (maxHp !in 1..StatCalculator.maxPossibleHp(start.defender.species) || startHp !in 0..maxHp) return this
    return copy(timelineStart = start.copy(maxHp = maxHp, exactHp = startHp)).recalculateQueue()
}

internal fun CalcUiState.moveQueueStep(fromIndex: Int, toIndex: Int): CalcUiState {
    if (fromIndex !in timelineSteps.indices || toIndex !in timelineSteps.indices) return this
    val steps = timelineSteps.toMutableList()
    steps.add(toIndex, steps.removeAt(fromIndex))
    return copy(timelineSteps = steps).recalculateQueue()
}

internal fun CalcUiState.setQueueStepEnabled(stepId: String, enabled: Boolean): CalcUiState {
    val updated = timelineSteps.map { step ->
        if (step.id != stepId) step
        else when (step) {
            is TimelineStep.AttackSnapshot -> if (step.move.isDamageCalculable) step.copy(enabled = enabled) else step
            is TimelineStep.FixedEvent -> step.copy(enabled = enabled)
        }
    }
    return copy(timelineSteps = updated).recalculateQueue()
}

internal fun CalcUiState.removeQueueStep(stepId: String): CalcUiState =
    copy(timelineSteps = timelineSteps.filterNot { it.id == stepId }).recalculateQueue()

internal fun CalcUiState.recalculateQueue(): CalcUiState {
    val start = timelineStart
    if (start == null || timelineSteps.isEmpty()) {
        return copy(timelineStart = null, timelineResult = null)
    }
    return copy(timelineResult = TimelineSimulator.simulateQueue(start, timelineSteps))
}
