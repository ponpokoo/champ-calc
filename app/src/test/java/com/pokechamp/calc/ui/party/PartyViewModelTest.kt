package com.pokechamp.calc.ui.party

import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.PartySlotWithPokemon
import com.pokechamp.calc.data.local.PartyWithSlots
import com.pokechamp.calc.data.local.entity.PartyEntity
import com.pokechamp.calc.data.local.entity.PartySlotEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PartyViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepo: InMemoryPartyRepository
    private lateinit var masterRepo: MasterDataRepository
    private var lastLoadedToCalc: Pair<SavedPokemonUiItem, Boolean>? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepo = InMemoryPartyRepository()
        val assetsDir = listOf(
            File("src/main/assets/data"),
            File("app/src/main/assets/data")
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate assets/data directory")
        masterRepo = MasterDataRepository(
            dataSource = DirectoryOverrideMasterDataSource(assetsDir),
            ioDispatcher = testDispatcher
        )
        lastLoadedToCalc = null
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): PartyViewModel = PartyViewModel(
        localPartyRepository = fakeRepo,
        masterDataRepository = masterRepo,
        onRequestLoadToCalc = { item, asAttacker -> lastLoadedToCalc = item to asAttacker }
    )

    private suspend fun createInitializedViewModel(): PartyViewModel =
        createViewModel().also { vm ->
            withTimeout(5_000) { vm.uiState.first { !it.isLoading } }
        }

    @Test
    fun partyImport_previewsThenSavesAsNewParty() = runTest(testDispatcher) {
        val vm = createInitializedViewModel()
        val originalParty = vm.uiState.value.selectedParty
        vm.onOpenPartyImport()
        vm.onUpdatePartyImport {
            it.copy(
                text = "Primarina @ Leftovers\nAbility: Torrent\nBold Nature\n- Protect",
                name = "取り込みテスト",
                format = BattleFormat.DOUBLES
            )
        }
        vm.onSavePartyImport()
        advanceUntilIdle()
        assertEquals(listOf(originalParty), vm.uiState.value.parties)

        vm.onPreviewPartyImport()
        assertTrue(vm.uiState.value.partyImport?.preview?.canSave == true)
        vm.onSavePartyImport()
        vm.onSavePartyImport()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.partyImport)
        assertEquals(2, state.parties.size)
        assertEquals(originalParty, state.parties.first())
        assertEquals("取り込みテスト", state.selectedParty?.name)
        assertEquals(BattleFormat.DOUBLES, state.selectedParty?.format)
        assertEquals("primarina", state.selectedParty?.slots?.first()?.pokemon?.speciesId)
        assertEquals(1, state.savedPokemon.size)
    }

    @Test
    fun partyCrud_createUpdateAndDeleteWorksCleanly() = runTest(testDispatcher) {
        val vm = createInitializedViewModel()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals(1, vm.uiState.value.parties.size)
        val defaultId = vm.uiState.value.parties.first().id

        // Create second party (Doubles)
        vm.onCreateParty("トリル構築", "ダブル")
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.parties.size)
        val created = vm.uiState.value.selectedParty
        assertNotNull(created)
        assertEquals("トリル構築", created!!.name)
        assertEquals(BattleFormat.DOUBLES, created.format)
        assertEquals("ダブル", created.formatTag)

        // Update name and format
        vm.onUpdatePartyMeta(created.id, "雨トリル構築", "シングル")
        advanceUntilIdle()
        val updated = vm.uiState.value.parties.first { it.id == created.id }
        assertEquals("雨トリル構築", updated.name)
        assertEquals(BattleFormat.SINGLES, updated.format)

        // Delete created party -> falls back to default party
        vm.onDeleteParty(created.id)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.parties.size)
        assertEquals(defaultId, vm.uiState.value.selectedPartyId)
    }

    @Test
    fun editorSwitchesMegaManuallyKeepsStoneOnBaseAndClearsItForUnrelatedSpecies() = runTest(testDispatcher) {
        val vm = createInitializedViewModel()

        val state = vm.uiState.value
        val charizard = state.allSpecies.first { it.id == "charizard" }
        val charizarditeY = state.allItems.first { it.id == "charizardite_y" }
        val garchomp = state.allSpecies.first { it.id == "garchomp" }
        val flamethrower = state.allMoves.first { it.id == "flamethrower" }

        vm.onOpenPokemonRegistration()
        assertEquals(PokemonRegistrationRequest(null, null), vm.uiState.value.pokemonRegistration)
        assertNull(vm.uiState.value.editor)

        // Pick Charizard, Mega X, add Flamethrower
        vm.onSelectPokemonForRegistration(charizard)
        vm.onDismissPokemonRegistration()
        val draft = vm.uiState.value.editor!!
        assertNull(vm.uiState.value.pokemonRegistration)
        assertEquals(charizard, draft.species)
        assertTrue(draft.moveIds.all { it == null })
        assertFalse(draft.isDirty)

        vm.onToggleEditorMega("charizard_mega_x")
        vm.onSelectEditorMove(0, flamethrower.id)
        val megaXEditor = vm.uiState.value.editor!!
        assertEquals("charizard_mega_x", megaXEditor.species.id)
        assertEquals("charizardite_x", megaXEditor.itemId)
        assertEquals(flamethrower.id, megaXEditor.moveIds[0])
        assertTrue(megaXEditor.isDirty)

        vm.onToggleEditorMega(null)
        val revertedEditor = vm.uiState.value.editor!!
        assertEquals("charizard", revertedEditor.species.id)
        assertEquals("charizardite_x", revertedEditor.itemId)
        assertFalse(revertedEditor.isMegaDefault)

        vm.onSelectEditorItem(charizarditeY)
        assertEquals("charizard", vm.uiState.value.editor!!.species.id)
        assertEquals("charizardite_y", vm.uiState.value.editor!!.itemId)
        vm.onToggleEditorMega("charizard_mega_y")
        val megaYEditor = vm.uiState.value.editor!!
        assertEquals("charizard_mega_y", megaYEditor.species.id)
        assertEquals("charizardite_y", megaYEditor.itemId)
        assertEquals(flamethrower.id, megaYEditor.moveIds[0])

        vm.onChangeEditorSpecies(charizard)
        assertEquals("charizardite_y", vm.uiState.value.editor!!.itemId)

        // An unrelated species clears the Mega Stone and moves.
        vm.onChangeEditorSpecies(garchomp)
        val garchompEditor = vm.uiState.value.editor!!
        assertEquals("garchomp", garchompEditor.species.id)
        assertNull(garchompEditor.itemId)
        assertFalse(garchompEditor.isMegaDefault)
        assertTrue(garchompEditor.moveIds.all { it == null })
    }

    @Test
    fun cancelRegistration_leavesNoDraftOrSavedPokemon() = runTest(testDispatcher) {
        val vm = createInitializedViewModel()
        val species = vm.uiState.value.allSpecies.first()

        vm.onOpenPokemonRegistration()
        vm.onDismissPokemonRegistration()
        vm.onSelectPokemonForRegistration(species)
        vm.onSaveEditor()
        advanceUntilIdle()

        assertNull(vm.uiState.value.pokemonRegistration)
        assertNull(vm.uiState.value.editor)
        assertTrue(vm.uiState.value.savedPokemon.isEmpty())
    }

    @Test
    fun editorStatTable_bidirectionalNatureSmartCapAndMoveSlotPreservation() = runTest(testDispatcher) {
        val vm = createInitializedViewModel()

        val state = vm.uiState.value
        val garchomp = state.allSpecies.first { it.id == "garchomp" }
        val eq = state.allMoves.first { it.id == "earthquake" }
        val dragonClaw = state.allMoves.first { it.id == "dragon_claw" }
        val compatibleMegaStone = state.allItems.first { it.id == BattleIds.MEGA_STONE_COMPATIBLE }

        vm.onOpenPokemonRegistration()
        vm.onSelectPokemonForRegistration(garchomp)

        // Bidirectional nature toggle: DEF+ then SPE- -> RELAXED (one of the 10 previously missing natures!)
        vm.onToggleEditorNatureBoost(StatType.DEF)
        vm.onToggleEditorNatureLower(StatType.SPE)
        assertEquals(Nature.RELAXED, vm.uiState.value.editor!!.nature)

        // Smart 66 SP cap: H32 + A32 + S32 -> S clamps cleanly to 2 (total 66)
        vm.onSetEditorStatSp(StatType.HP, 32)
        vm.onSetEditorStatSp(StatType.ATK, 32)
        vm.onSetEditorStatSp(StatType.SPE, 32)
        val spread = vm.uiState.value.editor!!.spread
        assertEquals(StatSpread(hp = 32, atk = 32, spe = 2), spread)
        assertEquals(66, spread.total)

        // Reset spread -> all 0
        vm.onResetEditorSpread()
        assertEquals(StatSpread.ZERO, vm.uiState.value.editor!!.spread)

        // Direct actual stat input reverse-calculates SP: Garchomp HP base 108 -> target 200 -> SP 17
        vm.onSetEditorActualStat(StatType.HP, 200)
        assertEquals(17, vm.uiState.value.editor!!.spread.hp)

        vm.onSelectEditorItem(compatibleMegaStone)
        assertEquals("garchomp", vm.uiState.value.editor!!.species.id)
        assertEquals("garchompite_z", vm.uiState.value.editor!!.itemId)

        // Move slot preservation & deduplication
        vm.onSelectEditorMove(0, eq.id)
        vm.onSelectEditorMove(2, dragonClaw.id)
        // Picking eq in slot 2 swaps slots instead of duplicating
        vm.onSelectEditorMove(2, eq.id)
        assertEquals(listOf(dragonClaw.id, null, eq.id, null), vm.uiState.value.editor!!.moveIds)

        // Clear slot 0 -> slot 2 stays at index 2 after save & re-open
        vm.onSelectEditorMove(0, null)
        vm.onSaveEditor(LoadCalcTarget.ATTACKER)
        advanceUntilIdle()

        assertNull(vm.uiState.value.editor)
        assertNotNull(lastLoadedToCalc)
        assertTrue(lastLoadedToCalc!!.second)
        assertEquals("garchomp", lastLoadedToCalc!!.first.speciesId)
        assertEquals("garchompite_z", lastLoadedToCalc!!.first.itemId)

        val saved = vm.uiState.value.savedPokemon.single()
        assertEquals("garchomp", saved.speciesId)
        assertEquals("garchompite_z", saved.itemId)
        assertEquals(listOf(null, null, eq.id, null), saved.moveSlotIds)
        vm.onOpenEditPokemon(saved)
        assertEquals(listOf(null, null, eq.id, null), vm.uiState.value.editor!!.moveIds)
    }

    @Test
    fun slotAssignment_preventsDuplicatesBySwappingAndSupportsDuplicatePokemon() = runTest(testDispatcher) {
        val vm = createInitializedViewModel()

        val garchomp = vm.uiState.value.allSpecies.first { it.id == "garchomp" }
        val partyId = vm.uiState.value.selectedParty!!.id

        vm.onOpenPokemonRegistration(assignToPartyId = partyId, assignToSlotIndex = 0)
        assertNull(vm.uiState.value.editor)
        vm.onSelectPokemonForRegistration(garchomp)
        vm.onUpdateEditor { it.copy(nickname = "先発ガブ") }
        vm.onSaveEditor(LoadCalcTarget.NONE)
        advanceUntilIdle()

        val mon1 = vm.uiState.value.savedPokemon.single()
        assertEquals(mon1.id, vm.uiState.value.selectedParty!!.slots[0].pokemon?.id)

        // Assigning the same mon1 to slot 2 swaps instead of duplicating
        vm.onAssignPokemonToSlot(slotIndex = 2, savedPokemonId = mon1.id)
        advanceUntilIdle()
        val slotsAfterMove = vm.uiState.value.selectedParty!!.slots
        assertNull(slotsAfterMove[0].pokemon)
        assertEquals(mon1.id, slotsAfterMove[2].pokemon?.id)
        assertEquals(1, vm.uiState.value.selectedParty!!.filledCount)

        // Duplicate saved Pokemon in BOX
        vm.onDuplicateSavedPokemon(mon1.id)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.savedPokemon.size)

        // Search filter works across kana and nickname
        val byNick = filterSavedPokemon(vm.uiState.value.savedPokemon, "先発")
        assertEquals(2, byNick.size)
        val bySpeciesKana = filterSavedPokemon(vm.uiState.value.savedPokemon, "がぶりあす")
        assertEquals(2, bySpeciesKana.size)
    }

    @Test
    fun deleteParty_optionallyRemovesOnlyExclusivePokemonAndPreservesSharedOnes() = runTest(testDispatcher) {
        val vm = createInitializedViewModel()
        val garchomp = vm.uiState.value.allSpecies.first { it.id == "garchomp" }
        val party1Id = vm.uiState.value.selectedParty!!.id

        // Create two Pokemon in party 1: exclusiveMon (party 1 only) and sharedMon (party 1 + party 2)
        vm.onOpenPokemonRegistration(assignToPartyId = party1Id, assignToSlotIndex = 0)
        vm.onSelectPokemonForRegistration(garchomp)
        vm.onUpdateEditor { it.copy(nickname = "専用個体") }
        vm.onSaveEditor(LoadCalcTarget.NONE)
        advanceUntilIdle()
        vm.onDismissEditor()

        vm.onOpenPokemonRegistration(assignToPartyId = party1Id, assignToSlotIndex = 1)
        vm.onSelectPokemonForRegistration(garchomp)
        vm.onUpdateEditor { it.copy(nickname = "共有個体") }
        vm.onSaveEditor(LoadCalcTarget.NONE)
        advanceUntilIdle()
        vm.onDismissEditor()

        val sharedMonId = vm.uiState.value.savedPokemon.first { it.nickname == "共有個体" }.id

        // Create party 2 and assign sharedMon to it
        vm.onCreateParty(name = "第2パーティ", formatTag = "シングル")
        advanceUntilIdle()
        vm.onAssignPokemonToSlot(slotIndex = 0, savedPokemonId = sharedMonId)
        advanceUntilIdle()

        // Delete party 1 with deleteExclusivePokemon = true
        vm.onDeleteParty(party1Id, deleteExclusivePokemon = true)
        advanceUntilIdle()

        val remainingNames = vm.uiState.value.savedPokemon.map { it.nickname }
        assertEquals(listOf("共有個体"), remainingNames)
    }
}

private class InMemoryPartyRepository : LocalPartyRepository {
    private var nextPokemonId = 1L
    private var nextPartyId = 1L

    private val pokemonFlow = MutableStateFlow<List<SavedPokemonEntity>>(emptyList())
    private val partiesFlow = MutableStateFlow<List<PartyEntity>>(emptyList())
    private val slotsFlow = MutableStateFlow<List<PartySlotEntity>>(emptyList())

    override fun observeSavedPokemon(): Flow<List<SavedPokemonEntity>> = pokemonFlow

    override fun observeSavedPokemonById(id: Long): Flow<SavedPokemonEntity?> =
        pokemonFlow.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun getSavedPokemonById(id: Long): SavedPokemonEntity? =
        pokemonFlow.value.firstOrNull { it.id == id }

    override suspend fun savePokemon(pokemon: SavedPokemonEntity): Long {
        return if (pokemon.id == 0L) {
            val id = nextPokemonId++
            val inserted = pokemon.copy(id = id)
            pokemonFlow.update { listOf(inserted) + it }
            id
        } else {
            pokemonFlow.update { list -> list.map { if (it.id == pokemon.id) pokemon else it } }
            pokemon.id
        }
    }

    override suspend fun duplicatePokemon(id: Long): Long? {
        val existing = getSavedPokemonById(id) ?: return null
        val copyName = if (existing.nickname.isBlank()) "" else "${existing.nickname} (コピー)"
        return savePokemon(existing.copy(id = 0L, nickname = copyName))
    }

    override suspend fun deletePokemon(id: Long) {
        pokemonFlow.update { list -> list.filterNot { it.id == id } }
        slotsFlow.update { list -> list.filterNot { it.savedPokemonId == id } }
    }

    override fun observePartiesWithSlots(): Flow<List<PartyWithSlots>> =
        combine(partiesFlow, slotsFlow, pokemonFlow) { parties, slots, mons ->
            val monById = mons.associateBy { it.id }
            parties.map { party ->
                val resolved = slots.filter { it.partyId == party.id }
                    .mapNotNull { slot ->
                        monById[slot.savedPokemonId]?.let { PartySlotWithPokemon(slot.slotIndex, it) }
                    }
                    .sortedBy { it.slotIndex }
                PartyWithSlots(party, resolved)
            }
        }

    override fun observePartyWithSlots(partyId: Long): Flow<PartyWithSlots?> =
        observePartiesWithSlots().map { list -> list.firstOrNull { it.party.id == partyId } }

    override suspend fun createParty(name: String, format: String, regulationId: String): Long {
        val id = nextPartyId++
        val entity = PartyEntity(
            id = id,
            name = name.trim().ifEmpty { "マイパーティ" },
            format = if (format.equals("DOUBLES", ignoreCase = true)) "DOUBLES" else "SINGLES",
            regulationId = regulationId
        )
        partiesFlow.update { it + entity }
        return id
    }

    override suspend fun importParty(
        name: String,
        format: String,
        regulationId: String,
        pokemon: List<SavedPokemonEntity>
    ): Long {
        val partyId = createParty(name, format, regulationId)
        pokemon.forEachIndexed { index, member -> assignSlot(partyId, index, savePokemon(member)) }
        return partyId
    }

    override suspend fun updatePartyMeta(partyId: Long, name: String, format: String?, regulationId: String?) {
        partiesFlow.update { list ->
            list.map { cur ->
                if (cur.id != partyId) cur
                else cur.copy(
                    name = name.trim().ifEmpty { cur.name },
                    format = format?.let { if (it.equals("DOUBLES", ignoreCase = true)) "DOUBLES" else "SINGLES" } ?: cur.format,
                    regulationId = regulationId ?: cur.regulationId
                )
            }
        }
    }

    override suspend fun deleteParty(partyId: Long, deleteExclusivePokemon: Boolean) {
        val exclusiveIds = if (deleteExclusivePokemon) {
            val currentSlots = slotsFlow.value
            val otherPartyIds = currentSlots
                .filter { it.partyId != partyId }
                .map { it.savedPokemonId }
                .toSet()
            currentSlots
                .filter { it.partyId == partyId }
                .map { it.savedPokemonId }
                .filterNot { it in otherPartyIds }
                .toSet()
        } else {
            emptySet()
        }
        partiesFlow.update { list -> list.filterNot { it.id == partyId } }
        slotsFlow.update { list -> list.filterNot { it.partyId == partyId } }
        if (exclusiveIds.isNotEmpty()) {
            pokemonFlow.update { list -> list.filterNot { it.id in exclusiveIds } }
        }
    }

    override suspend fun assignSlot(partyId: Long, slotIndex: Int, savedPokemonId: Long) {
        slotsFlow.update { list ->
            list.filterNot { it.partyId == partyId && it.slotIndex == slotIndex } +
                PartySlotEntity(partyId, slotIndex, savedPokemonId)
        }
    }

    override suspend fun clearSlot(partyId: Long, slotIndex: Int) {
        slotsFlow.update { list -> list.filterNot { it.partyId == partyId && it.slotIndex == slotIndex } }
    }

    override suspend fun swapSlots(partyId: Long, indexA: Int, indexB: Int) {
        if (indexA == indexB) return
        slotsFlow.update { list ->
            val slotA = list.firstOrNull { it.partyId == partyId && it.slotIndex == indexA }
            val slotB = list.firstOrNull { it.partyId == partyId && it.slotIndex == indexB }
            val remaining = list.filterNot { it.partyId == partyId && (it.slotIndex == indexA || it.slotIndex == indexB) }.toMutableList()
            if (slotA != null) remaining.add(PartySlotEntity(partyId, indexB, slotA.savedPokemonId))
            if (slotB != null) remaining.add(PartySlotEntity(partyId, indexA, slotB.savedPokemonId))
            remaining
        }
    }

    override suspend fun ensureDefaultPartyExists(defaultName: String): Long {
        return partiesFlow.value.firstOrNull()?.id ?: createParty(defaultName)
    }
}
