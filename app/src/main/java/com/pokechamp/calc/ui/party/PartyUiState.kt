package com.pokechamp.calc.ui.party

import androidx.compose.runtime.Immutable
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.data.master.PartyImportPreview
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.SpPreset
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType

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
    val itemCategory: ItemCategory? = null,
    val moveIds: List<String>,
    val moves: List<MoveData>,
    val moveSlotIds: List<String?> = List(4) { idx -> moveIds.getOrNull(idx) }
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
    val format: BattleFormat = if (formatTag.contains("ダブル")) BattleFormat.DOUBLES else BattleFormat.SINGLES,
    val slots: List<PartySlotUiItem>
) {
    val filledCount: Int
        get() = slots.count { it.pokemon != null }
}

@Immutable
data class PokemonEditorSnapshot(
    val nickname: String,
    val speciesId: String,
    val isMegaDefault: Boolean,
    val nature: Nature,
    val spread: StatSpread,
    val abilityId: String?,
    val itemId: String?,
    val moveIds: List<String?>
)

@Immutable
data class PokemonRegistrationRequest(
    val assignToPartyId: Long?,
    val assignToSlotIndex: Int?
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
    val abilityId: String? = species.defaultAbilityId(),
    val itemId: String? = null,
    val moveIds: List<String?> = listOf(null, null, null, null),
    val initialSnapshot: PokemonEditorSnapshot? = null
) {
    fun currentSnapshot(): PokemonEditorSnapshot = PokemonEditorSnapshot(
        nickname = nickname.trim(),
        speciesId = species.id,
        isMegaDefault = isMegaDefault,
        nature = nature,
        spread = spread,
        abilityId = abilityId,
        itemId = itemId,
        moveIds = List(4) { idx -> moveIds.getOrNull(idx) }
    )

    val isDirty: Boolean
        get() = initialSnapshot != null && currentSnapshot() != initialSnapshot
}

@Immutable
data class PartyImportState(
    val text: String = "",
    val name: String = "",
    val format: BattleFormat = BattleFormat.SINGLES,
    val showdownChampions: Boolean = false,
    val preview: PartyImportPreview? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null
)

@Immutable
data class PartyUiState(
    val isLoading: Boolean = true,
    val activeSection: PartySectionTab = PartySectionTab.PARTIES,
    val parties: List<PartyUiItem> = emptyList(),
    val selectedPartyId: Long? = null,
    val savedPokemon: List<SavedPokemonUiItem> = emptyList(),
    val pokemonRegistration: PokemonRegistrationRequest? = null,
    val editor: PokemonEditorState? = null,
    val partyImport: PartyImportState? = null,
    val slotPickerSlotIndex: Int? = null,
    val catalog: MasterDataSnapshot? = null
) {
    val allSpecies get() = catalog?.pickerPokemonList.orEmpty()
    val allMoves get() = catalog?.movesList.orEmpty()
    val allAbilities get() = catalog?.abilitiesList.orEmpty()
    val allItems get() = catalog?.itemsList.orEmpty()

    val selectedParty: PartyUiItem?
        get() = parties.firstOrNull { it.id == selectedPartyId } ?: parties.firstOrNull()

    val selectedPartyFormat: BattleFormat
        get() = selectedParty?.format ?: BattleFormat.SINGLES
}

interface PartyScreenCallbacks {
    fun onOpenPartyImport()
    fun onDismissPartyImport()
    fun onUpdatePartyImport(transform: (PartyImportState) -> PartyImportState)
    fun onPreviewPartyImport()
    fun onSavePartyImport()
    fun onSelectSection(tab: PartySectionTab)
    fun onSelectParty(partyId: Long)
    fun onCreateParty(name: String, formatTag: String)
    fun onUpdatePartyMeta(partyId: Long, name: String, formatTag: String)
    fun onDeleteParty(partyId: Long, deleteExclusivePokemon: Boolean = false)
    fun onSwapPartySlots(indexA: Int, indexB: Int)
    fun onOpenPokemonRegistration(assignToPartyId: Long? = null, assignToSlotIndex: Int? = null)
    fun onSelectPokemonForRegistration(species: PokemonSpecies)
    fun onDismissPokemonRegistration()
    fun onOpenEditPokemon(item: SavedPokemonUiItem)
    fun onDismissEditor()
    fun onUpdateEditor(transform: (PokemonEditorState) -> PokemonEditorState)
    fun onChangeEditorSpecies(species: PokemonSpecies)
    fun onToggleEditorMega(megaFormId: String?)
    fun onSelectEditorItem(item: ItemData?)
    fun onSelectEditorAbility(ability: AbilityData?)
    fun onSelectEditorNature(nature: Nature)
    fun onToggleEditorNatureBoost(stat: StatType)
    fun onToggleEditorNatureLower(stat: StatType)
    fun onSetEditorStatSp(stat: StatType, sp: Int)
    fun onStepEditorActualStat(stat: StatType, delta: Int)
    fun onSetEditorActualStat(stat: StatType, targetActualStat: Int)
    fun onResetEditorSpread()
    fun onApplyEditorPreset(preset: SpPreset)
    fun onSelectEditorMove(slotIndex: Int, moveId: String?)
    fun onSwapEditorMoves(indexA: Int, indexB: Int) {}
    fun onSaveEditor(loadTarget: LoadCalcTarget = LoadCalcTarget.NONE)
    fun onDuplicateSavedPokemon(id: Long)
    fun onDeleteSavedPokemon(id: Long)
    fun onOpenSlotPicker(slotIndex: Int)
    fun onDismissSlotPicker()
    fun onAssignPokemonToSlot(slotIndex: Int, savedPokemonId: Long?)
    fun onLoadToCalc(item: SavedPokemonUiItem, asAttacker: Boolean)
}

enum class LoadCalcTarget {
    NONE,
    ATTACKER,
    DEFENDER
}
