package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.*
import java.util.UUID

internal val PokemonSpecies.queueIdentityKey: String
    get() = when (formType) {
        FormType.MEGA, FormType.MEGA_Z, FormType.BATTLE_FORM -> baseSpeciesId
        FormType.BASE, FormType.REGIONAL -> id
    }

internal fun CalcUiState.firstAttacker(key: String) = timelineSteps
    .filterIsInstance<TimelineStep.AttackSnapshot>()
    .firstOrNull { it.attacker.species.queueIdentityKey == key }?.attacker

internal fun BattleSide.withBuild(base: BattleSide?) =
    if (base == null) this else copy(spread = base.spread, nature = base.nature)

private fun TimelineStart.withUpdatedDefender(next: BattleSide): TimelineStart {
    if (next.spread.hp == defender.spread.hp) return copy(defender = next)
    val hp = StatCalculator.calculateAll(next).hp
    return copy(defender = next, maxHp = hp,
        exactHp = exactHp?.let { if (it == maxHp) hp else it.coerceIn(0, hp) })
}

private fun BattleSide.mergeAdjustment(
    before: BattleSide, next: BattleSide, speciesList: List<PokemonSpecies>
): BattleSide {
    if (species.queueIdentityKey != next.species.queueIdentityKey) return this
    var result = this
    if (before.spread != next.spread || before.nature != next.nature) result = withBuild(next)
    if (before.itemId != next.itemId || before.itemActive != next.itemActive) {
        val required = MegaItemSync.requiredMegaStoneIdFor(species, speciesList)
        val item = required ?: MegaItemSync.resolveConcreteMegaStoneId(species, next.itemId, speciesList)
        result = result.copy(itemId = item, itemActive = required != null || (item != null && next.itemActive))
    }
    if ((before.abilityId != next.abilityId || before.abilityActive != next.abilityActive) &&
        (species.id == next.species.id || next.abilityId in species.abilityIds)
    ) {
        result = result.copy(abilityId = next.abilityId, abilityActive = next.abilityActive,
            isAbilityBoosted = next.isAbilityBoosted, statusAbilityOverride = next.statusAbilityOverride)
    }
    return result
}

internal fun CalcUiState.adjustQueue(asAttacker: Boolean, before: BattleSide, next: BattleSide): CalcUiState {
    val start = timelineStart ?: return this
    if (before == next || before.species != next.species ||
        (next.spread != before.spread && !next.spread.isValid && next.spread.total >= before.spread.total)
    ) return this
    fun merge(side: BattleSide) = side.mergeAdjustment(before, next, allSpecies)
    val updated = timelineSteps.map { step ->
        when {
            step !is TimelineStep.AttackSnapshot -> step
            asAttacker -> step.copy(attacker = merge(step.attacker))
            else -> step.copy(defender = merge(step.defenderFor(start.defender)))
        }
    }
    return copy(timelineSteps = updated, timelineStart = if (asAttacker) start
        else start.withUpdatedDefender(merge(start.defender))).recalculateQueue()
}

internal fun CalcUiState.applyQueueBuild(asAttacker: Boolean, side: BattleSide): CalcUiState {
    val current = (if (asAttacker) attacker else defender) ?: return this
    val base = if (current.species.id == side.species.id) this else withSpecies(side.species, asAttacker)
    val target = (if (asAttacker) base.attacker else base.defender) ?: return this
    val applied = target.withBuild(side).copy(itemId = side.itemId, itemActive = side.itemActive,
        abilityId = side.abilityId, abilityActive = side.abilityActive, isAbilityBoosted = side.isAbilityBoosted)
    return recalculateAfterEdit(this, if (asAttacker) base.copy(attacker = applied) else base.copy(defender = applied))
}

internal fun CalcUiState.duplicateAttack(id: String): CalcUiState {
    if (queueEdit != null || timelineSteps.hasReachedManualAttackLimit()) return this
    val index = timelineSteps.indexOfFirst { it.id == id }
    val step = timelineSteps.getOrNull(index) as? TimelineStep.AttackSnapshot ?: return this
    if (!step.move.isDamageCalculable) return this
    return copy(timelineSteps = timelineSteps.toMutableList().apply {
        add(index + 1, step.copy(id = UUID.randomUUID().toString()))
    }).recalculateQueue()
}

class QueueEdit internal constructor(
    val id: String, val number: Int,
    internal val previous: CalcInputs, internal val initial: CalcInputs
)

internal data class CalcInputs(
    val attacker: BattleSide?, val defender: BattleSide?, val move: MoveData?,
    val quick: List<MoveData>, val defenderQuick: List<MoveData>, val defenderMove: MoveData?,
    val field: FieldState, val hp: DefenderHpInput, val fixed: List<TimelineStep>, val both: Boolean
)

private fun CalcUiState.inputs() = CalcInputs(attacker, defender, selectedMove, attackerQuickMoves,
    defenderQuickMoves, defenderMove, field, defenderHpInput, singleFixedSteps, showBothDefenseStats)

internal val CalcUiState.hasQueueEdits: Boolean
    get() = queueEdit?.initial?.let {
        attacker != it.attacker || defender != it.defender || selectedMove != it.move || field != it.field
    } == true

internal fun CalcUiState.startQueueEdit(id: String): CalcUiState {
    if (queueEdit != null) return this
    val start = timelineStart ?: return this
    val index = timelineSteps.indexOfFirst { it.id == id }
    val step = timelineSteps.getOrNull(index) as? TimelineStep.AttackSnapshot ?: return this
    val def = step.defenderFor(start.defender)
    val loaded = recalculate(copy(
        attacker = step.attacker, defender = def, selectedMove = step.move,
        field = step.field.copy(manualHitCount = step.hitCountOverride ?: step.field.manualHitCount),
        attackerQuickMoves = quickMovesFor(step.attacker.species, step.field.format),
        defenderQuickMoves = quickMovesFor(def.species, step.field.format), defenderMove = null,
        defenderHpInput = DefenderHpInput(), singleFixedSteps = emptyList(), showBothDefenseStats = false
    ))
    return loaded.copy(queueEdit = QueueEdit(id, index + 1, inputs(), loaded.inputs()))
}

internal fun CalcUiState.cancelQueueEdit(): CalcUiState {
    val old = queueEdit?.previous ?: return this
    return recalculate(copy(queueEdit = null, attacker = old.attacker, defender = old.defender,
        attackerQuickMoves = old.quick, defenderQuickMoves = old.defenderQuick, defenderMove = old.defenderMove,
        selectedMove = old.move, field = old.field, defenderHpInput = old.hp,
        singleFixedSteps = old.fixed, showBothDefenseStats = old.both,
        activePicker = CalcPickerTarget.NONE, partyPickerTargetSide = PartyLoadTargetSide.NONE,
        typeEditorTarget = TypeEditorTarget.NONE, isDetailDialogOpen = false, isVoiceInputSheetOpen = false))
}

internal fun CalcUiState.commitQueueEdit(): CalcUiState {
    val edit = queueEdit ?: return this
    val atk = attacker ?: return this
    val def = defender ?: return this
    val move = selectedMove?.takeIf { it.isDamageCalculable } ?: return this
    val start = timelineStart ?: return this
    if (hasDifferentQueueTarget) return this
    val original = timelineSteps.firstOrNull { it.id == edit.id } as? TimelineStep.AttackSnapshot ?: return this
    val previousDef = original.defenderFor(start.defender)
    fun changed(old: BattleSide, next: BattleSide) = old.spread != next.spread || old.nature != next.nature
    val atkKey = atk.species.queueIdentityKey
    val syncAtk = atkKey != original.attacker.species.queueIdentityKey || changed(original.attacker, atk)
    val syncDef = changed(previousDef, def)
    val updated = timelineSteps.map { step ->
        when {
            step !is TimelineStep.AttackSnapshot -> step
            step.id == edit.id -> captureAttack(edit.id, atk, def, move).copy(enabled = original.enabled)
            else -> step.copy(
                attacker = if (syncAtk && step.attacker.species.queueIdentityKey == atkKey)
                    step.attacker.withBuild(atk) else step.attacker,
                defender = if (syncDef) step.defenderFor(start.defender).withBuild(def) else step.defender
            )
        }
    }
    return cancelQueueEdit().copy(timelineSteps = updated, timelineStart = if (syncDef)
        start.withUpdatedDefender(start.defender.withBuild(def)) else start).recalculateQueue()
}
