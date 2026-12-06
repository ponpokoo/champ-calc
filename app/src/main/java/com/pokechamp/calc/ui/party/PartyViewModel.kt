package com.pokechamp.calc.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.PartyWithSlots
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.data.master.MasterDataSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PartyViewModel(
    private val localPartyRepository: LocalPartyRepository,
    private val masterDataRepository: MasterDataRepository,
    private val onRequestLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit
) : ViewModel(), PartyScreenCallbacks {

    private val _uiState = MutableStateFlow(PartyUiState(isLoading = true))
    val uiState: StateFlow<PartyUiState> = _uiState.asStateFlow()

    private val catalogFlow = MutableStateFlow<MasterDataSnapshot?>(null)

    init {
        viewModelScope.launch {
            localPartyRepository.ensureDefaultPartyExists()
            val catalog = withContext(Dispatchers.Default) { masterDataRepository.load() }
            catalogFlow.value = catalog
            _uiState.update {
                it.copy(
                    allSpecies = catalog.pokemonList.filter { sp -> sp.legalInCurrentReg }.ifEmpty { catalog.pokemonList },
                    allMoves = catalog.movesList,
                    allAbilities = catalog.abilitiesList,
                    allItems = catalog.itemsList
                )
            }
        }

        viewModelScope.launch {
            combine(
                localPartyRepository.observePartiesWithSlots(),
                localPartyRepository.observeSavedPokemon(),
                catalogFlow
            ) { parties, savedList, catalog ->
                Triple(parties, savedList, catalog)
            }.collect { (parties, savedList, catalog) ->
                val speciesById = catalog?.pokemonById.orEmpty()
                val movesById = catalog?.moveById.orEmpty()
                val abilitiesById = catalog?.abilityById.orEmpty()
                val itemsById = catalog?.itemById.orEmpty()

                fun SavedPokemonEntity.toUi(): SavedPokemonUiItem = SavedPokemonUiItem(
                    id = id,
                    nickname = nickname,
                    speciesId = speciesId,
                    species = speciesById[speciesId],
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
                    abilityNameJa = abilityId?.let { abilitiesById[it]?.nameJa },
                    itemId = itemId,
                    itemNameJa = itemId?.let { itemsById[it]?.nameJa },
                    moveIds = moveIds,
                    moves = moveIds.mapNotNull { movesById[it] }
                )

                val savedUi = savedList.map { it.toUi() }
                val partyUi = parties.map { pws: PartyWithSlots ->
                    val fixedSix = pws.fixedSixSlots()
                    PartyUiItem(
                        id = pws.party.id,
                        name = pws.party.name,
                        formatTag = if (pws.party.format == "DOUBLES") "ダブル" else "シングル",
                        slots = fixedSix.mapIndexed { idx, entity ->
                            PartySlotUiItem(slotIndex = idx, pokemon = entity?.toUi())
                        }
                    )
                }

                _uiState.update { cur ->
                    val selectedId = cur.selectedPartyId
                        ?.takeIf { id -> partyUi.any { it.id == id } }
                        ?: partyUi.firstOrNull()?.id
                    cur.copy(
                        isLoading = false,
                        parties = partyUi,
                        selectedPartyId = selectedId,
                        savedPokemon = savedUi
                    )
                }
            }
        }
    }

    override fun onSelectSection(tab: PartySectionTab) {
        _uiState.update { it.copy(activeSection = tab) }
    }

    override fun onSelectParty(partyId: Long) {
        _uiState.update { it.copy(selectedPartyId = partyId) }
    }

    override fun onCreateParty(name: String, formatTag: String) {
        viewModelScope.launch {
            val format = if (formatTag.contains("ダブル")) "DOUBLES" else "SINGLES"
            val newId = localPartyRepository.createParty(name = name, format = format)
            _uiState.update { it.copy(selectedPartyId = newId) }
        }
    }

    override fun onDeleteParty(partyId: Long) {
        viewModelScope.launch {
            localPartyRepository.deleteParty(partyId)
        }
    }

    override fun onOpenNewPokemonEditor(assignToPartyId: Long?, assignToSlotIndex: Int?) {
        val defaultSpecies = _uiState.value.allSpecies.firstOrNull() ?: return
        _uiState.update {
            it.copy(
                editor = PokemonEditorState(
                    editingId = null,
                    assignToPartyId = assignToPartyId,
                    assignToSlotIndex = assignToSlotIndex,
                    species = defaultSpecies,
                    abilityId = defaultSpecies.abilityIds.firstOrNull(),
                    moveIds = List(4) { idx -> defaultSpecies.signatureMoveIds.getOrNull(idx) }
                )
            )
        }
    }

    override fun onOpenEditPokemon(item: SavedPokemonUiItem) {
        val species = item.species ?: _uiState.value.allSpecies.firstOrNull() ?: return
        _uiState.update {
            it.copy(
                editor = PokemonEditorState(
                    editingId = item.id,
                    nickname = item.nickname,
                    species = species,
                    isMegaDefault = item.isMegaDefault,
                    nature = item.nature,
                    spread = item.spread,
                    abilityId = item.abilityId,
                    itemId = item.itemId,
                    moveIds = List(4) { idx -> item.moveIds.getOrNull(idx) }
                )
            )
        }
    }

    override fun onDismissEditor() {
        _uiState.update { it.copy(editor = null) }
    }

    override fun onUpdateEditor(transform: (PokemonEditorState) -> PokemonEditorState) {
        _uiState.update { cur ->
            val ed = cur.editor ?: return@update cur
            cur.copy(editor = transform(ed))
        }
    }

    override fun onSaveEditor(loadTarget: LoadCalcTarget) {
        val editor = _uiState.value.editor ?: return
        if (!editor.spread.isValid) return

        viewModelScope.launch {
            val entity = SavedPokemonEntity(
                id = editor.editingId ?: 0L,
                nickname = editor.nickname.trim(),
                speciesId = editor.species.id,
                megaPokemonId = if (editor.species.isMega) editor.species.id else null,
                isMegaDefault = editor.isMegaDefault || editor.species.isMega,
                natureName = editor.nature.name,
                abilityId = editor.abilityId,
                itemId = editor.itemId,
                spHp = editor.spread.hp,
                spAtk = editor.spread.atk,
                spDef = editor.spread.def,
                spSpa = editor.spread.spa,
                spSpd = editor.spread.spd,
                spSpe = editor.spread.spe,
                move1Id = editor.moveIds.getOrNull(0),
                move2Id = editor.moveIds.getOrNull(1),
                move3Id = editor.moveIds.getOrNull(2),
                move4Id = editor.moveIds.getOrNull(3)
            )
            val savedId = localPartyRepository.savePokemon(entity)
            val partyId = editor.assignToPartyId
            val slotIndex = editor.assignToSlotIndex
            if (partyId != null && slotIndex != null) {
                localPartyRepository.assignSlot(partyId, slotIndex, savedId)
            }

            _uiState.update { it.copy(editor = null) }

            if (loadTarget != LoadCalcTarget.NONE) {
                val cur = _uiState.value
                val movesById = cur.allMoves.associateBy { it.id }
                val cleanMoveIds = editor.moveIds.filterNotNull()
                val uiItem = SavedPokemonUiItem(
                    id = savedId,
                    nickname = editor.nickname.trim(),
                    speciesId = editor.species.id,
                    species = editor.species,
                    isMegaDefault = editor.isMegaDefault || editor.species.isMega,
                    nature = editor.nature,
                    spread = editor.spread,
                    abilityId = editor.abilityId,
                    abilityNameJa = cur.allAbilities.firstOrNull { it.id == editor.abilityId }?.nameJa,
                    itemId = editor.itemId,
                    itemNameJa = cur.allItems.firstOrNull { it.id == editor.itemId }?.nameJa,
                    moveIds = cleanMoveIds,
                    moves = cleanMoveIds.mapNotNull { movesById[it] }
                )
                onRequestLoadToCalc(uiItem, loadTarget == LoadCalcTarget.ATTACKER)
            }
        }
    }

    override fun onDeleteSavedPokemon(id: Long) {
        viewModelScope.launch {
            localPartyRepository.deletePokemon(id)
        }
    }

    override fun onOpenSlotPicker(slotIndex: Int) {
        _uiState.update { it.copy(slotPickerSlotIndex = slotIndex) }
    }

    override fun onDismissSlotPicker() {
        _uiState.update { it.copy(slotPickerSlotIndex = null) }
    }

    override fun onAssignPokemonToSlot(slotIndex: Int, savedPokemonId: Long?) {
        val partyId = _uiState.value.selectedParty?.id ?: return
        viewModelScope.launch {
            if (savedPokemonId == null) {
                localPartyRepository.clearSlot(partyId, slotIndex)
            } else {
                localPartyRepository.assignSlot(partyId, slotIndex, savedPokemonId)
            }
        }
    }

    override fun onLoadToCalc(item: SavedPokemonUiItem, asAttacker: Boolean) {
        onRequestLoadToCalc(item, asAttacker)
    }

    class Factory(
        private val localPartyRepository: LocalPartyRepository,
        private val masterDataRepository: MasterDataRepository,
        private val onRequestLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PartyViewModel(
                localPartyRepository = localPartyRepository,
                masterDataRepository = masterDataRepository,
                onRequestLoadToCalc = onRequestLoadToCalc
            ) as T
        }
    }
}
