package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide

internal fun variableHitCounts(attacker: BattleSide): IntRange = when {
    attacker.abilityActive && attacker.abilityId == BattleIds.SKILL_LINK -> 5..5
    attacker.itemActive && attacker.itemId == BattleIds.LOADED_DICE -> 4..5
    else -> 2..5
}
