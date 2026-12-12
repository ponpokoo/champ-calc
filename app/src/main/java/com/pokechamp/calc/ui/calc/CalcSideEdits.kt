package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.hasStatusAbilityBoost
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatusCondition

internal fun BattleSide.withCustomTypes(types: List<PokemonType>?): BattleSide =
    copy(customTypes = types?.distinct()?.take(2)?.takeIf { it != species.types })

internal fun BattleSide.withAbility(ability: AbilityData?): BattleSide = copy(
    abilityId = ability?.id,
    abilityActive = ability != null,
    isAbilityBoosted = false,
    statusAbilityOverride = null
)

internal fun BattleSide.toggleAbilityBoost(asAttacker: Boolean): BattleSide = when {
    abilityId == BattleIds.SLOW_START -> copy(abilityActive = !abilityActive)
    asAttacker && (abilityId == BattleIds.GUTS || abilityId == BattleIds.TOXIC_BOOST) ->
        copy(abilityActive = true, statusAbilityOverride = !hasStatusAbilityBoost())
    else -> copy(isAbilityBoosted = !isAbilityBoosted)
}

internal fun BattleSide.withAttackerStatus(status: StatusCondition): BattleSide {
    val override = when (abilityId) {
        BattleIds.GUTS, BattleIds.TOXIC_BOOST -> hasStatusAbilityBoost()
        else -> statusAbilityOverride
    }
    return copy(status = status, statusAbilityOverride = override)
}

internal fun CalcUiState.withItem(item: ItemData?, asAttacker: Boolean): CalcUiState {
    val side = (if (asAttacker) attacker else defender) ?: return this
    val (next, speciesChanged) = MegaItemSync.applyItemSelection(side, item, allSpecies)
    return withUpdatedForm(next, asAttacker, refreshMoves = speciesChanged)
}

internal fun CalcUiState.withMegaForm(megaFormId: String?, asAttacker: Boolean): CalcUiState {
    val side = (if (asAttacker) attacker else defender) ?: return this
    val next = switchMegaSide(side, megaFormId, allSpecies, field.format)
    return withUpdatedForm(next, asAttacker, refreshMoves = true)
}

// Form and held-item changes can refresh the quick moves without replacing the selected move.
private fun CalcUiState.withUpdatedForm(side: BattleSide, asAttacker: Boolean, refreshMoves: Boolean): CalcUiState {
    val moves = if (refreshMoves) quickMovesFor(side.species) else null
    return if (asAttacker) {
        copy(attacker = side, attackerQuickMoves = moves ?: attackerQuickMoves)
    } else {
        copy(defender = side, defenderQuickMoves = moves ?: defenderQuickMoves)
    }
}

internal fun CalcUiState.toggleBattleForm(asAttacker: Boolean): CalcUiState {
    val side = (if (asAttacker) attacker else defender) ?: return this
    val target = BattleForm.fromSpecies(side.species)?.other ?: return this
    val species = allSpecies.firstOrNull { it.id == target.speciesId } ?: return this
    val updated = side.copy(species = species)
    return if (asAttacker) copy(attacker = updated) else copy(defender = updated)
}

private fun switchMegaSide(
    side: BattleSide,
    megaFormId: String?,
    allSpecies: List<PokemonSpecies>,
    format: BattleFormat
): BattleSide {
    if (megaFormId == null) {
        if (!side.species.isMega) return side
        val baseSpecies = allSpecies.firstOrNull { it.id == side.species.baseSpeciesId } ?: return side
        val nextAbility = baseSpecies.defaultAbilityId(format)
        val heldItemId = MegaItemSync.resolveConcreteMegaStoneId(side.species, side.itemId, allSpecies)
        return side.copy(
            species = baseSpecies,
            abilityId = nextAbility,
            abilityActive = nextAbility != null,
            itemId = heldItemId,
            itemActive = side.itemActive && heldItemId != null,
            gimmick = GimmickState.None,
            customTypes = null
        )
    }
    val link = MegaItemSync.megaFormsFor(side.species, allSpecies)
        .firstOrNull { it.megaPokemonId == megaFormId } ?: return side
    val megaSpecies = allSpecies.firstOrNull { it.id == megaFormId } ?: return side
    val nextAbility = megaSpecies.defaultAbilityId(format)
    val nextItem = link.requiredItemId.takeIf { it.isNotBlank() } ?: side.itemId
    return side.copy(
        species = megaSpecies,
        abilityId = nextAbility,
        abilityActive = nextAbility != null,
        itemId = nextItem,
        itemActive = nextItem != null,
        gimmick = GimmickState.MegaEvolved(
            megaPokemonId = megaSpecies.id,
            megaStoneItemId = nextItem.orEmpty()
        ),
        customTypes = null
    )
}
