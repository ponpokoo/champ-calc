package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.StatType

/** Apply the parsed inputs in one edit so that condition resets and recalculation run only once. */
internal fun CalcUiState.withVoiceCommand(command: ParsedVoiceCommand): CalcUiState {
    var next = this
    command.attackerSpecies?.let { next = next.withSpecies(it, asAttacker = true) }
    command.defenderSpecies?.let { next = next.withSpecies(it, asAttacker = false) }
    val move = command.move ?: next.selectedMove
    return next.copy(
        attacker = next.attacker?.withActualStats(command.attackerActualStats, move?.category),
        defender = next.defender?.withActualStats(command.defenderActualStats, move?.category),
        selectedMove = move,
        defenderHpInput = command.defenderHpPercent?.let { DefenderHpInput(percent = it.coerceIn(1, 100)) }
            ?: next.defenderHpInput,
        isVoiceInputSheetOpen = false
    )
}

private fun BattleSide.withActualStats(stats: Map<StatType, Int>, category: MoveCategory?): BattleSide =
    stats.entries.fold(this) { side, (stat, target) -> side.withActualStat(stat, target, category) }
