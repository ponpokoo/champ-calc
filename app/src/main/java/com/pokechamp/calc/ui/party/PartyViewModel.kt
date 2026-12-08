package com.pokechamp.calc.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.PartyWithSlots
import com.pokechamp.calc.data.local.entity.PartySlotEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.data.master.PartyTextImporter
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.SpPreset
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PartyViewModel(
    private val localPartyRepository: LocalPartyRepository,
    private val masterDataRepository: MasterDataRepository,
    private val onRequestLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit
) : ViewModel(), PartyScreenCallbacks {

    private val _uiState = MutableStateFlow(PartyUiState(isLoading = true))
    val uiState: StateFlow<PartyUiState> = _uiState.asStateFlow()

    private val catalogFlow = MutableStateFlow<MasterDataSnapshot?>(null)
    private var pendingImportedPartyId: Long? = null

    init {
        viewModelScope.launch {
            localPartyRepository.ensureDefaultPartyExists()
            val catalog = masterDataRepository.load()
            _uiState.update {
                it.copy(
                    allSpecies = catalog.pokemonList.filter { sp -> sp.legalInCurrentReg }.ifEmpty { catalog.pokemonList },
                    allMoves = catalog.movesList,
                    allAbilities = catalog.abilitiesList,
                    allItems = catalog.itemsList
                )
            }
            // The collector can clear isLoading only after the picker data is published.
            catalogFlow.value = catalog
        }

        viewModelScope.launch {
            combine(
                localPartyRepository.observePartiesWithSlots(),
                localPartyRepository.observeSavedPokemon(),
                catalogFlow
            ) { parties, savedList, catalog ->
                Triple(parties, savedList, catalog)
            }.collect { (parties, savedList, catalog) ->
                if (catalog == null) return@collect

                val speciesById = catalog.pokemonById
                val movesById = catalog.moveById
                val abilitiesById = catalog.abilityById
                val itemsById = catalog.itemById

                fun SavedPokemonEntity.toUi(): SavedPokemonUiItem {
                    val species = speciesById[speciesId]
                    val resolvedItemId = MegaItemSync.resolveConcreteMegaStoneId(
                        species = species,
                        itemId = itemId,
                        allSpecies = catalog.pokemonList
                    )
                    val itemData = resolvedItemId?.let { itemsById[it] }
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
                        abilityNameJa = abilityId?.let { abilitiesById[it]?.nameJa },
                        itemId = resolvedItemId,
                        itemNameJa = itemData?.nameJa,
                        itemCategory = itemData?.category,
                        moveIds = moveIds,
                        moves = moveIds.mapNotNull { movesById[it] },
                        moveSlotIds = slotMoveIds
                    )
                }

                val savedUi = savedList.map { it.toUi() }
                val partyUi = parties.map { pws: PartyWithSlots ->
                    val fixedSix = pws.fixedSixSlots()
                    val isDoubles = pws.party.format.equals("DOUBLES", ignoreCase = true)
                    PartyUiItem(
                        id = pws.party.id,
                        name = pws.party.name,
                        formatTag = if (isDoubles) "ダブル" else "シングル",
                        format = if (isDoubles) BattleFormat.DOUBLES else BattleFormat.SINGLES,
                        slots = fixedSix.mapIndexed { idx, entity ->
                            PartySlotUiItem(slotIndex = idx, pokemon = entity?.toUi())
                        }
                    )
                }

                val importedId = pendingImportedPartyId
                if (importedId != null && partyUi.any { it.id == importedId }) pendingImportedPartyId = null
                _uiState.update { cur ->
                    val selectedId = cur.selectedPartyId
                        ?.takeIf { id -> partyUi.any { it.id == id } }
                        ?: partyUi.firstOrNull()?.id
                    cur.copy(
                        isLoading = false,
                        parties = partyUi,
                        selectedPartyId = importedId ?: selectedId,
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
        pendingImportedPartyId = null
        _uiState.update { it.copy(selectedPartyId = partyId) }
    }

    override fun onOpenPartyImport() {
        if (catalogFlow.value == null) return
        _uiState.update { it.copy(partyImport = PartyImportState()) }
    }

    override fun onDismissPartyImport() {
        _uiState.update { if (it.partyImport?.isSaving == true) it else it.copy(partyImport = null) }
    }

    override fun onUpdatePartyImport(transform: (PartyImportState) -> PartyImportState) {
        _uiState.update { current ->
            val draft = current.partyImport ?: return@update current
            if (draft.isSaving) return@update current
            val updated = transform(draft)
            val preview = updated.preview.takeIf {
                updated.text == draft.text && updated.showdownChampions == draft.showdownChampions
            }
            current.copy(partyImport = updated.copy(preview = preview, saveError = null))
        }
    }

    override fun onPreviewPartyImport() {
        val catalog = catalogFlow.value ?: return
        onUpdatePartyImport {
            it.copy(preview = PartyTextImporter.parse(it.text, catalog, it.showdownChampions, PartySlotEntity.MAX_SLOTS))
        }
    }

    override fun onSavePartyImport() {
        val catalog = catalogFlow.value ?: return
        val draft = _uiState.value.partyImport ?: return
        val preview = draft.preview?.takeIf { it.canSave } ?: return
        if (draft.isSaving) return
        _uiState.update { it.copy(partyImport = draft.copy(isSaving = true, saveError = null)) }
        viewModelScope.launch {
            try {
                val members = preview.members.mapNotNull { member ->
                    val species = member.species ?: return@mapNotNull null
                    val resolvedItemId = MegaItemSync.resolveConcreteMegaStoneId(
                        species = species,
                        itemId = member.item?.id,
                        allSpecies = catalog.pokemonList
                    )
                    PokemonEditorState(
                        nickname = member.nickname,
                        species = species,
                        nature = member.nature,
                        spread = member.spread,
                        abilityId = member.ability?.id,
                        itemId = resolvedItemId,
                        moveIds = List(4) { member.moves.getOrNull(it)?.id }
                    ).toEntity()
                }
                val name = draft.name.ifBlank { "マイパーティ ${_uiState.value.parties.size + 1}" }
                val newId = localPartyRepository.importParty(name, draft.format.name, catalog.regulation.regulationId, members)
                if (_uiState.value.parties.none { it.id == newId }) pendingImportedPartyId = newId
                _uiState.update { it.copy(partyImport = null, selectedPartyId = newId) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(partyImport = draft.copy(saveError = "保存できませんでした。もう一度お試しください。"))
                }
            }
        }
    }

    override fun onCreateParty(name: String, formatTag: String) {
        viewModelScope.launch {
            val format = if (formatTag.contains("ダブル")) "DOUBLES" else "SINGLES"
            val trimmed = name.trim()
            val resolvedName = if (trimmed.isNotEmpty()) {
                trimmed
            } else {
                val nextNum = _uiState.value.parties.size + 1
                "マイパーティ $nextNum"
            }
            val newId = localPartyRepository.createParty(name = resolvedName, format = format)
            _uiState.update { it.copy(selectedPartyId = newId) }
        }
    }

    override fun onUpdatePartyMeta(partyId: Long, name: String, formatTag: String) {
        viewModelScope.launch {
            val format = if (formatTag.contains("ダブル")) "DOUBLES" else "SINGLES"
            localPartyRepository.updatePartyMeta(
                partyId = partyId,
                name = name,
                format = format
            )
        }
    }

    override fun onDeleteParty(partyId: Long, deleteExclusivePokemon: Boolean) {
        viewModelScope.launch {
            localPartyRepository.deleteParty(partyId, deleteExclusivePokemon)
        }
    }

    override fun onSwapPartySlots(indexA: Int, indexB: Int) {
        val partyId = _uiState.value.selectedParty?.id ?: return
        if (indexA == indexB) return
        viewModelScope.launch {
            localPartyRepository.swapSlots(partyId, indexA, indexB)
        }
    }

    override fun onOpenNewPokemonEditor(assignToPartyId: Long?, assignToSlotIndex: Int?) {
        val state = _uiState.value
        val defaultSpecies = state.allSpecies.firstOrNull() ?: return
        val initialItem = MegaItemSync.resolveDefaultItemForSpecies(
            species = defaultSpecies,
            presetItemId = null,
            allSpecies = state.allSpecies
        )
        val draft = PokemonEditorState(
            editingId = null,
            assignToPartyId = assignToPartyId,
            assignToSlotIndex = assignToSlotIndex,
            openSpeciesPickerOnStart = true,
            species = defaultSpecies,
            isMegaDefault = defaultSpecies.isMega,
            abilityId = defaultSpecies.abilityIds.firstOrNull(),
            itemId = initialItem,
            moveIds = listOf(null, null, null, null)
        )
        _uiState.update {
            it.copy(editor = draft.copy(initialSnapshot = draft.currentSnapshot()))
        }
    }

    override fun onOpenEditPokemon(item: SavedPokemonUiItem) {
        val species = item.species ?: _uiState.value.allSpecies.firstOrNull() ?: return
        val slots = List(4) { idx -> item.moveSlotIds.getOrNull(idx) }
        val draft = PokemonEditorState(
            editingId = item.id,
            openSpeciesPickerOnStart = false,
            nickname = item.nickname,
            species = species,
            isMegaDefault = item.isMegaDefault || species.isMega,
            nature = item.nature,
            spread = item.spread,
            abilityId = item.abilityId,
            itemId = item.itemId,
            moveIds = slots
        )
        _uiState.update {
            it.copy(editor = draft.copy(initialSnapshot = draft.currentSnapshot()))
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

    override fun onChangeEditorSpecies(species: PokemonSpecies) {
        _uiState.update { cur ->
            val ed = cur.editor ?: return@update cur
            val sameLineage = ed.species.baseSpeciesId == species.baseSpeciesId && !ed.openSpeciesPickerOnStart
            val nextItemId = MegaItemSync.resolveItemForSpeciesChange(
                previousSpecies = ed.species,
                nextSpecies = species,
                currentItemId = if (ed.openSpeciesPickerOnStart) null else ed.itemId,
                allSpecies = cur.allSpecies
            )
            val nextMoveIds = if (sameLineage) {
                ed.moveIds
            } else {
                listOf(null, null, null, null)
            }
            val updated = ed.copy(
                species = species,
                openSpeciesPickerOnStart = false,
                isMegaDefault = species.isMega,
                abilityId = species.abilityIds.firstOrNull(),
                itemId = nextItemId,
                moveIds = nextMoveIds
            )
            val snapshot = if (ed.openSpeciesPickerOnStart && ed.editingId == null) {
                updated.currentSnapshot()
            } else {
                ed.initialSnapshot
            }
            cur.copy(editor = updated.copy(initialSnapshot = snapshot))
        }
    }

    override fun onToggleEditorMega(megaFormId: String?) {
        _uiState.update { cur ->
            val ed = cur.editor ?: return@update cur
            if (megaFormId == null) {
                val baseSpecies = cur.allSpecies.firstOrNull { it.id == ed.species.baseSpeciesId }
                    ?: return@update cur
                cur.copy(
                    editor = ed.copy(
                        species = baseSpecies,
                        isMegaDefault = false,
                        abilityId = baseSpecies.abilityIds.firstOrNull(),
                        itemId = null
                    )
                )
            } else {
                val baseSpecies = if (ed.species.isMega) {
                    cur.allSpecies.firstOrNull { it.id == ed.species.baseSpeciesId } ?: ed.species
                } else {
                    ed.species
                }
                val link = baseSpecies.megaForms.firstOrNull { it.megaPokemonId == megaFormId }
                val megaSpecies = cur.allSpecies.firstOrNull { it.id == megaFormId }
                    ?: return@update cur
                val stoneId = link?.requiredItemId?.takeIf { it.isNotBlank() }
                    ?: MegaItemSync.requiredMegaStoneIdFor(megaSpecies, cur.allSpecies)
                cur.copy(
                    editor = ed.copy(
                        species = megaSpecies,
                        isMegaDefault = true,
                        abilityId = megaSpecies.abilityIds.firstOrNull(),
                        itemId = stoneId
                    )
                )
            }
        }
    }

    override fun onSelectEditorItem(item: ItemData?) {
        _uiState.update { cur ->
            val ed = cur.editor ?: return@update cur
            val resolved = MegaItemSync.resolveItemSelection(
                currentSpecies = ed.species,
                currentAbilityId = ed.abilityId,
                selectedItem = item,
                allSpecies = cur.allSpecies
            )
            cur.copy(
                editor = ed.copy(
                    species = resolved.species,
                    abilityId = resolved.abilityId,
                    itemId = resolved.itemId,
                    isMegaDefault = resolved.isMega
                )
            )
        }
    }

    override fun onSelectEditorAbility(ability: AbilityData?) {
        onUpdateEditor { it.copy(abilityId = ability?.id) }
    }

    override fun onSelectEditorNature(nature: Nature) {
        onUpdateEditor { it.copy(nature = nature) }
    }

    override fun onToggleEditorNatureBoost(stat: StatType) {
        onUpdateEditor { cur ->
            cur.copy(nature = Nature.toggleBoosted(cur.nature, stat))
        }
    }

    override fun onToggleEditorNatureLower(stat: StatType) {
        onUpdateEditor { cur ->
            cur.copy(nature = Nature.toggleLowered(cur.nature, stat))
        }
    }

    override fun onSetEditorStatSp(stat: StatType, sp: Int) {
        onUpdateEditor { cur ->
            cur.copy(spread = cur.spread.withStat(stat, sp, enforceTotalCap = true))
        }
    }

    override fun onStepEditorActualStat(stat: StatType, delta: Int) {
        onUpdateEditor { cur ->
            val steppedSp = StatCalculator.stepSpForActualStatDelta(
                species = cur.species,
                currentSp = cur.spread[stat],
                nature = cur.nature,
                stat = stat,
                delta = delta
            )
            cur.copy(spread = cur.spread.withStat(stat, steppedSp, enforceTotalCap = true))
        }
    }

    override fun onSetEditorActualStat(stat: StatType, targetActualStat: Int) {
        onUpdateEditor { cur ->
            val resolvedSp = StatCalculator.spForTargetActualStat(
                species = cur.species,
                targetActualStat = targetActualStat,
                nature = cur.nature,
                stat = stat
            )
            cur.copy(spread = cur.spread.withStat(stat, resolvedSp, enforceTotalCap = true))
        }
    }

    override fun onResetEditorSpread() {
        onUpdateEditor { it.copy(spread = StatSpread.ZERO) }
    }

    override fun onApplyEditorPreset(preset: SpPreset) {
        _uiState.update { cur ->
            val ed = cur.editor ?: return@update cur
            val presetItem = preset.defaultItemId?.let { id ->
                cur.allItems.firstOrNull { it.id == id }
            }
            val nextItemId = if (ed.species.isMega) {
                MegaItemSync.requiredMegaStoneIdFor(ed.species, cur.allSpecies) ?: ed.itemId
            } else {
                presetItem?.id ?: ed.itemId
            }
            cur.copy(
                editor = ed.copy(
                    nature = preset.nature,
                    spread = preset.spread,
                    abilityId = preset.defaultAbilityId ?: ed.abilityId,
                    itemId = nextItemId
                )
            )
        }
    }

    override fun onSelectEditorMove(slotIndex: Int, moveId: String?) {
        if (slotIndex !in 0..3) return
        onUpdateEditor { cur ->
            val mutable = MutableList(4) { idx -> cur.moveIds.getOrNull(idx) }
            if (moveId != null) {
                val existingIdx = mutable.indexOfFirst { it == moveId }
                if (existingIdx in 0..3 && existingIdx != slotIndex) {
                    mutable[existingIdx] = mutable[slotIndex]
                }
            }
            mutable[slotIndex] = moveId
            cur.copy(moveIds = mutable)
        }
    }

    override fun onSwapEditorMoves(indexA: Int, indexB: Int) {
        if (indexA !in 0..3 || indexB !in 0..3 || indexA == indexB) return
        onUpdateEditor { cur ->
            val mutable = MutableList(4) { idx -> cur.moveIds.getOrNull(idx) }
            val tmp = mutable[indexA]
            mutable[indexA] = mutable[indexB]
            mutable[indexB] = tmp
            cur.copy(moveIds = mutable)
        }
    }

    private fun PokemonEditorState.toEntity(
        slotMoves: List<String?> = List(4) { moveIds.getOrNull(it)?.takeIf(String::isNotBlank) }
    ): SavedPokemonEntity = SavedPokemonEntity(
        id = editingId ?: 0L,
        nickname = nickname.trim(),
        speciesId = species.id,
        megaPokemonId = species.id.takeIf { species.isMega },
        isMegaDefault = isMegaDefault || species.isMega,
        natureName = nature.name,
        abilityId = abilityId,
        itemId = itemId,
        spHp = spread.hp,
        spAtk = spread.atk,
        spDef = spread.def,
        spSpa = spread.spa,
        spSpd = spread.spd,
        spSpe = spread.spe,
        move1Id = slotMoves[0],
        move2Id = slotMoves[1],
        move3Id = slotMoves[2],
        move4Id = slotMoves[3]
    )

    override fun onSaveEditor(loadTarget: LoadCalcTarget) {
        val editor = _uiState.value.editor ?: return
        if (!editor.spread.isValid) return

        viewModelScope.launch {
            val allSpecies = _uiState.value.allSpecies
            val resolvedItemId = MegaItemSync.resolveConcreteMegaStoneId(
                species = editor.species,
                itemId = editor.itemId,
                allSpecies = allSpecies
            )
            val normalizedEditor = editor.copy(itemId = resolvedItemId)
            val slotMoves = List(4) { idx -> normalizedEditor.moveIds.getOrNull(idx)?.takeIf { it.isNotBlank() } }
            val entity = normalizedEditor.toEntity(slotMoves)
            val savedId = localPartyRepository.savePokemon(entity)
            val partyId = normalizedEditor.assignToPartyId
            val slotIndex = normalizedEditor.assignToSlotIndex
            if (partyId != null && slotIndex != null) {
                localPartyRepository.assignSlot(partyId, slotIndex, savedId)
            }

            if (loadTarget != LoadCalcTarget.NONE) {
                _uiState.update { it.copy(editor = null) }
                val cur = _uiState.value
                val movesById = cur.allMoves.associateBy { it.id }
                val cleanMoveIds = slotMoves.filterNotNull()
                val itemObj = cur.allItems.firstOrNull { it.id == normalizedEditor.itemId }
                val uiItem = SavedPokemonUiItem(
                    id = savedId,
                    nickname = normalizedEditor.nickname.trim(),
                    speciesId = normalizedEditor.species.id,
                    species = normalizedEditor.species,
                    isMegaDefault = normalizedEditor.isMegaDefault || normalizedEditor.species.isMega,
                    nature = normalizedEditor.nature,
                    spread = normalizedEditor.spread,
                    abilityId = normalizedEditor.abilityId,
                    abilityNameJa = cur.allAbilities.firstOrNull { it.id == normalizedEditor.abilityId }?.nameJa,
                    itemId = normalizedEditor.itemId,
                    itemNameJa = itemObj?.nameJa,
                    itemCategory = itemObj?.category,
                    moveIds = cleanMoveIds,
                    moves = cleanMoveIds.mapNotNull { movesById[it] },
                    moveSlotIds = slotMoves
                )
                onRequestLoadToCalc(uiItem, loadTarget == LoadCalcTarget.ATTACKER)
            } else {
                _uiState.update { cur ->
                    val currentEditor = cur.editor ?: return@update cur
                    val persisted = currentEditor.copy(
                        editingId = savedId,
                        itemId = resolvedItemId,
                        moveIds = slotMoves,
                        assignToPartyId = null,
                        assignToSlotIndex = null,
                        openSpeciesPickerOnStart = false
                    )
                    cur.copy(editor = persisted.copy(initialSnapshot = persisted.currentSnapshot()))
                }
            }
        }
    }

    override fun onDuplicateSavedPokemon(id: Long) {
        viewModelScope.launch {
            localPartyRepository.duplicatePokemon(id)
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
        val party = _uiState.value.selectedParty ?: return
        val partyId = party.id
        viewModelScope.launch {
            if (savedPokemonId == null) {
                localPartyRepository.clearSlot(partyId, slotIndex)
            } else {
                val existingSlot = party.slots.firstOrNull { it.pokemon?.id == savedPokemonId }?.slotIndex
                if (existingSlot != null && existingSlot != slotIndex) {
                    localPartyRepository.swapSlots(partyId, existingSlot, slotIndex)
                } else {
                    localPartyRepository.assignSlot(partyId, slotIndex, savedPokemonId)
                }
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
