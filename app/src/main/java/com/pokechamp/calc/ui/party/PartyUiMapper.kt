package com.pokechamp.calc.ui.party

import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.PartyWithSlots
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.StatSpread
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull

internal data class PartyUiItems(
    val parties: List<PartyUiItem>,
    val savedPokemon: List<SavedPokemonUiItem>
)

internal fun LocalPartyRepository.observePartyUiItems(
    catalog: Flow<MasterDataSnapshot?>
): Flow<PartyUiItems> = combine(
    observePartiesWithSlots(),
    observeSavedPokemon(),
    catalog.filterNotNull()
) { parties, saved, master ->
    PartyUiItems(
        parties = parties.map { it.toUi(master) },
        savedPokemon = saved.map { it.toUi(master) }
    )
}

private fun PartyWithSlots.toUi(catalog: MasterDataSnapshot): PartyUiItem {
    val isDoubles = party.format.equals("DOUBLES", ignoreCase = true)
    return PartyUiItem(
        id = party.id,
        name = party.name,
        formatTag = if (isDoubles) "ダブル" else "シングル",
        format = if (isDoubles) BattleFormat.DOUBLES else BattleFormat.SINGLES,
        slots = fixedSixSlots().mapIndexed { index, entity ->
            PartySlotUiItem(slotIndex = index, pokemon = entity?.toUi(catalog))
        }
    )
}

internal fun SavedPokemonEntity.toUi(catalog: MasterDataSnapshot): SavedPokemonUiItem {
    val species = catalog.pokemonById[speciesId]
    val resolvedItemId = MegaItemSync.resolveConcreteMegaStoneId(
        species = species,
        itemId = itemId,
        allSpecies = catalog.pokemonList
    )
    val itemData = resolvedItemId?.let { catalog.itemById[it] }
    val slotMoveIds = listOf(
        move1Id?.takeIf { it.isNotBlank() },
        move2Id?.takeIf { it.isNotBlank() },
        move3Id?.takeIf { it.isNotBlank() },
        move4Id?.takeIf { it.isNotBlank() }
    )
    return SavedPokemonUiItem(
        id = id,
        nickname = nickname,
        speciesId = speciesId,
        species = species,
        isMegaDefault = isMegaDefault,
        nature = Nature.fromNameOrNeutral(natureName),
        spread = StatSpread(
            hp = spHp.coerceIn(0, StatSpread.MAX_PER_STAT),
            atk = spAtk.coerceIn(0, StatSpread.MAX_PER_STAT),
            def = spDef.coerceIn(0, StatSpread.MAX_PER_STAT),
            spa = spSpa.coerceIn(0, StatSpread.MAX_PER_STAT),
            spd = spSpd.coerceIn(0, StatSpread.MAX_PER_STAT),
            spe = spSpe.coerceIn(0, StatSpread.MAX_PER_STAT)
        ),
        abilityId = abilityId,
        abilityNameJa = abilityId?.let { catalog.abilityById[it]?.nameJa },
        itemId = resolvedItemId,
        itemNameJa = itemData?.nameJa,
        itemCategory = itemData?.category,
        moveIds = moveIds,
        moves = moveIds.mapNotNull { catalog.moveById[it] },
        moveSlotIds = slotMoveIds
    )
}
