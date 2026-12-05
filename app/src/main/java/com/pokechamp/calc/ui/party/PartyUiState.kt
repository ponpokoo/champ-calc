package com.pokechamp.calc.ui.party

import androidx.compose.runtime.Immutable
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatSpread

enum class PartySectionTab(val labelJa: String) {
    PARTIES("マイパーティ"),
    BOX("マイポケモン")
}

@Immutable
data class SavedPokemonUiItem(
    val id: Long,
    val nickname: String,
    val speciesId: String,
    val species: PokemonSpecies?,
    val isMegaDefault: Boolean,
    val nature: Nature,
    val spread: StatSpread,
    val abilityId: String?,
    val abilityNameJa: String?,
    val itemId: String?,
    val itemNameJa: String?,
    val moveIds: List<String>,
    val moves: List<MoveData>
)

@Immutable
data class PartySlotUiItem(
    val slotIndex: Int,
    val pokemon: SavedPokemonUiItem?
)

@Immutable
data class PartyUiItem(
    val id: Long,
    val name: String,
    val formatTag: String,
    val slots: List<PartySlotUiItem>
)

@Immutable
data class PokemonEditorState(
    val editingId: Long? = null,
    val assignToPartyId: Long? = null,
    val assignToSlotIndex: Int? = null,
    val nickname: String = "",
    val species: PokemonSpecies,
    val isMegaDefault: Boolean = false,
    val nature: Nature = Nature.SERIOUS,
    val spread: StatSpread = StatSpread.ZERO,
    val abilityId: String? = species.abilityIds.firstOrNull(),
    val itemId: String? = null,
    val moveIds: List<String?> = listOf(null, null, null, null)
)

@Immutable
data class PartyUiState(
    val isLoading: Boolean = true,
    val activeSection: PartySectionTab = PartySectionTab.PARTIES,
    val parties: List<PartyUiItem> = emptyList(),
    val selectedPartyId: Long? = null,
    val savedPokemon: List<SavedPokemonUiItem> = emptyList(),
    val editor: PokemonEditorState? = null,
    val slotPickerSlotIndex: Int? = null,
    val allSpecies: List<PokemonSpecies> = emptyList(),
    val allMoves: List<MoveData> = emptyList(),
    val allAbilities: List<AbilityData> = emptyList(),
    val allItems: List<ItemData> = emptyList()
) {
    val selectedParty: PartyUiItem?
        get() = parties.firstOrNull { it.id == selectedPartyId } ?: parties.firstOrNull()
}
