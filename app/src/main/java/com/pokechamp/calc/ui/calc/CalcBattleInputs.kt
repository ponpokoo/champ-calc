package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.ui.party.SavedPokemonUiItem

internal fun withDefaultBattleInputs(
    state: CalcUiState,
    attackerSpecies: PokemonSpecies,
    defenderSpecies: PokemonSpecies,
    initialBattleFormat: BattleFormat
): CalcUiState {
    val quickMoves = state.quickMovesFor(attackerSpecies, initialBattleFormat)
    val defenderQuickMoves = state.quickMovesFor(defenderSpecies, initialBattleFormat)
    val defaultMove = quickMoves.firstOrNull()
        ?: state.allMoves.firstOrNull { it.id in attackerSpecies.signatureMoveIds }
        ?: state.allMoves.firstOrNull { it.id == "earthquake" }
        ?: state.allMoves.first()
    return state.copy(
        attacker = createDefaultBattleSide(attackerSpecies, state.allSpecies, asAttacker = true, format = initialBattleFormat),
        defender = createDefaultBattleSide(defenderSpecies, state.allSpecies, asAttacker = false, format = initialBattleFormat),
        selectedMove = defaultMove,
        attackerQuickMoves = quickMoves,
        defenderMove = defenderQuickMoves.firstOrNull() ?: defaultMove,
        defenderQuickMoves = defenderQuickMoves,
        field = FieldState(format = initialBattleFormat),
        defenderHpInput = DefenderHpInput(percent = 100),
        showBothDefenseStats = false
    )
}

internal fun createDefaultBattleSide(
    species: PokemonSpecies,
    allSpecies: List<PokemonSpecies>,
    asAttacker: Boolean,
    format: BattleFormat = BattleFormat.SINGLES
): BattleSide {
    val abilityId = species.defaultAbilityId(format)
    val itemId = MegaItemSync.requiredMegaStoneIdFor(species, allSpecies)
    val initialSpread = if (asAttacker) {
        StatSpread(atk = StatSpread.MAX_PER_STAT, spa = StatSpread.MAX_PER_STAT)
    } else {
        StatSpread()
    }
    return BattleSide(
        species = species,
        spread = initialSpread,
        abilityId = abilityId,
        abilityActive = abilityId != null,
        itemId = itemId,
        itemActive = itemId != null,
        gimmick = if (species.isMega) {
            GimmickState.MegaEvolved(species.id, itemId.orEmpty())
        } else {
            GimmickState.None
        }
    )
}

internal fun CalcUiState.quickMovesFor(
    species: PokemonSpecies,
    format: BattleFormat = field.format
): List<MoveData> {
    val learnedIds = species.learnableMoveIdSet
    if (learnedIds.isEmpty()) {
        return allMoves.filter { it.type in species.types && it.isDamageCalculable }
            .sortedByDescending { it.basePower }
            .take(4)
    }

    val byId = catalog?.moveById ?: return emptyList()
    val rankedIds = species.moveUsageFor(format).entries.sortedByDescending { it.value }.map { it.key }
    return (rankedIds + species.signatureMoveIds + species.learnableMoveIds)
        .asSequence()
        .filter { it in learnedIds }
        .distinct()
        .mapNotNull(byId::get)
        .filter { it.isDamageCalculable }
        .take(4)
        .toList()
}

internal fun CalcUiState.withSpecies(species: PokemonSpecies, asAttacker: Boolean): CalcUiState {
    val side = createDefaultBattleSide(species, allSpecies, asAttacker, field.format)
    val recent = (listOf(species.id) + recentPokemonIds.filterNot { it == species.id }).take(8)
    return withSideAndMoves(side, quickMovesFor(species), asAttacker).copy(recentPokemonIds = recent)
}

internal fun CalcUiState.withSavedPokemon(item: SavedPokemonUiItem, asAttacker: Boolean): CalcUiState {
    val species = item.species ?: allSpecies.firstOrNull { it.id == item.speciesId } ?: return this
    val resolvedAbility = item.abilityId
    val side = BattleSide(
        species = species,
        nature = item.nature,
        spread = item.spread,
        abilityId = resolvedAbility,
        abilityActive = resolvedAbility != null,
        itemId = item.itemId,
        itemActive = item.itemId != null,
        gimmick = if (species.isMega) {
            GimmickState.MegaEvolved(species.id, item.itemId.orEmpty())
        } else {
            GimmickState.None
        }
    )
    val moves = item.moves.filter { it.isDamageCalculable }.ifEmpty { quickMovesFor(species) }
    return withSideAndMoves(side, moves, asAttacker).copy(partyPickerTargetSide = PartyLoadTargetSide.NONE)
}

private fun CalcUiState.withSideAndMoves(
    side: BattleSide,
    moves: List<MoveData>,
    asAttacker: Boolean
): CalcUiState = if (asAttacker) {
    copy(attacker = side, attackerQuickMoves = moves, selectedMove = moves.firstOrNull() ?: selectedMove)
} else {
    copy(defender = side, defenderQuickMoves = moves, defenderMove = moves.firstOrNull() ?: defenderMove)
}

internal fun CalcUiState.swapSides(): CalcUiState {
    val atk = attacker ?: return this
    val def = defender ?: return this
    val nextAttackerQuickMoves = defenderQuickMoves.ifEmpty {
        quickMovesFor(def.species)
    }
    val nextSelectedMove = defenderMove
        ?: nextAttackerQuickMoves.firstOrNull()
        ?: selectedMove
    val nextDefenderQuickMoves = attackerQuickMoves.ifEmpty {
        quickMovesFor(atk.species)
    }
    val nextDefenderMove = selectedMove
        ?: nextDefenderQuickMoves.firstOrNull()
    return copy(
        attacker = def,
        defender = atk,
        attackerQuickMoves = nextAttackerQuickMoves,
        selectedMove = nextSelectedMove,
        defenderQuickMoves = nextDefenderQuickMoves,
        defenderMove = nextDefenderMove,
        field = field.copy(powerConditions = BattlePowerConditions())
    )
}
