package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.data.local.CalcHistorySnapshotCodec
import com.pokechamp.calc.data.local.RestoredCalcSnapshot
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import java.util.UUID

internal fun CalcUiState.restoreHistory(entity: SavedCalcResultEntity): CalcUiState? {
    val master = catalog ?: return null
    val snapshot = CalcHistorySnapshotCodec.decodeOrNull(entity.calcSnapshotJson)?.let {
        CalcHistorySnapshotCodec.restore(it, master.pokemonById, master.moveById)
    }
    val restored = snapshot ?: entity.legacyInputs(master) ?: return null
    val next = withHistoryInputs(restored)
    // Only a snapshot has explicit move conditions to preserve across a species or move change.
    return if (snapshot != null) recalculate(next) else recalculateAfterEdit(this, next)
}

private fun SavedCalcResultEntity.legacyInputs(master: MasterDataSnapshot): RestoredCalcSnapshot? {
    val format = BattleFormat.entries.firstOrNull { it.name == battleFormat } ?: BattleFormat.SINGLES
    fun side(id: String, isMega: Boolean): BattleSide? {
        val species = master.pokemonById[id] ?: return null
        val ability = species.defaultAbilityId(format)
        return BattleSide(
            species = species,
            abilityId = ability,
            abilityActive = ability != null,
            gimmick = if (isMega && species.isMega) GimmickState.MegaEvolved(species.id, "") else GimmickState.None
        )
    }
    return RestoredCalcSnapshot(
        attacker = side(attackerSpeciesId, attackerIsMega) ?: return null,
        defender = side(defenderSpeciesId, defenderIsMega) ?: return null,
        move = master.moveById[moveId] ?: return null,
        field = FieldState(format = format),
        defenderHpInput = DefenderHpInput(percent = defenderStartHpPercent.coerceIn(1, 100)),
        singleFixedEvents = emptySet(),
        timelineSteps = emptyList(),
        isTimeline = false
    )
}

private fun CalcUiState.withHistoryInputs(restored: RestoredCalcSnapshot): CalcUiState {
    val moves = quickMovesFor(restored.attacker.species)
    val atkQuick = if (moves.any { it.id == restored.move.id }) moves else (listOf(restored.move) + moves).take(4)
    val defQuick = quickMovesFor(restored.defender.species)
    val restoredQueueSteps = if (restored.isTimeline) {
        restored.timelineSteps.map { step ->
            if (step is TimelineStep.AttackSnapshot && step.id == LIVE_CURRENT_STEP_ID) {
                step.copy(id = UUID.randomUUID().toString())
            } else step
        }
    } else emptyList()
    val restoredQueueStart = if (restoredQueueSteps.isNotEmpty()) {
        TimelineStart(
            defender = restored.defender,
            field = restored.field,
            maxHp = restored.queueMaxHp ?: StatCalculator.calculateAll(restored.defender).hp,
            hpInput = restored.defenderHpInput,
            exactHp = restored.queueExactHp
        )
    } else null
    val restoredFixedSteps = when {
        restored.isTimeline -> emptyList()
        restored.timelineSteps.isNotEmpty() -> restored.timelineSteps
        else -> FixedEventType.entries.filter { it in restored.singleFixedEvents }.map { type ->
            TimelineStep.FixedEvent(id = UUID.randomUUID().toString(), eventType = type)
        }
    }
    return copy(
        attacker = restored.attacker,
        defender = restored.defender,
        selectedMove = restored.move,
        attackerQuickMoves = atkQuick,
        defenderQuickMoves = defQuick,
        defenderMove = defQuick.firstOrNull() ?: defenderMove,
        field = restored.field,
        defenderHpInput = restored.defenderHpInput,
        singleFixedSteps = restoredFixedSteps,
        timelineStart = restoredQueueStart,
        timelineSteps = restoredQueueSteps,
        isQueueOverwriteDialogOpen = false,
        isDetailDialogOpen = false,
        isTimelineSheetOpen = restored.isTimeline,
        isVoiceInputSheetOpen = false,
        activePicker = CalcPickerTarget.NONE,
        partyPickerTargetSide = PartyLoadTargetSide.NONE,
        typeEditorTarget = TypeEditorTarget.NONE
    ).recalculateQueue()
}
