package com.pokechamp.calc.ui.calc

import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.CalcHistoryRepository
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.testing.InMemoryPartyRepository
import com.pokechamp.calc.ui.testing.InMemoryUserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class CalcViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val party = InMemoryPartyRepository()
    private val history = RecordingHistory()
    private lateinit var vm: CalcViewModel
    private val state get() = vm.uiState.value

    @Before
    fun setUp() = runTest(dispatcher) {
        Dispatchers.setMain(dispatcher)
        val assets = listOf(File("src/main/assets/data"), File("app/src/main/assets/data")).first { it.isDirectory }
        val master = MasterDataRepository(DirectoryOverrideMasterDataSource(assets), ioDispatcher = dispatcher)
        master.load()
        vm = CalcViewModel(InMemoryUserPreferencesRepository(), master, history, party)
        vm.uiState.first { !it.isLoading }
    }

    @After
    fun tearDown() {
        if (::vm.isInitialized) vm.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun savedPokemonKeepsEmptySlotsAndLoadsOnEitherSide() = runTest(dispatcher) {
        val partyId = party.ensureDefaultPartyExists()
        val id = party.savePokemon(
            SavedPokemonEntity(speciesId = "garchomp", spAtk = 32, move2Id = "earthquake", move4Id = "protect")
        )
        party.assignSlot(partyId, 3, id)
        runCurrent()
        val item = state.savedPokemonList.single()
        assertEquals(listOf(null, "earthquake", null, "protect"), item.moveSlotIds)
        assertEquals(item, state.parties.single().slots[3].pokemon)
        vm.onOpenPartyPicker(asAttacker = false)
        vm.onSelectFromPartyPicker(item)
        assertEquals(32, state.defender?.spread?.atk)
        assertEquals(listOf("earthquake"), state.defenderQuickMoves.map { it.id })
        assertEquals(PartyLoadTargetSide.NONE, state.partyPickerTargetSide)
        vm.onSwapSides()
        assertEquals("earthquake", state.selectedMove?.id)
        assertEquals(32, state.attacker?.spread?.atk)
    }

    @Test
    fun savedPlaceholderStoneResolvesBeforeLoadingFromPartyPicker() = runTest(dispatcher) {
        val partyId = party.ensureDefaultPartyExists()
        val id = party.savePokemon(
            SavedPokemonEntity(speciesId = "venusaur", itemId = BattleIds.MEGA_STONE_COMPATIBLE)
        )
        party.assignSlot(partyId, 0, id)
        runCurrent()
        val item = state.savedPokemonList.single()
        assertEquals("venusaurite", item.itemId)
        assertEquals("フシギバナイト", item.itemNameJa)
        assertEquals(item, state.parties.single().slots.first().pokemon)
        vm.onOpenPartyPicker(asAttacker = true)
        vm.onSelectFromPartyPicker(item)
        assertEquals("venusaurite", state.attacker?.itemId)
    }

    @Test
    fun queueRetainsSnapshotsAndRequiresConfirmationForDifferentTarget() {
        vm.onDefenderHpPercentChange(50)
        vm.onSelectWeather(Weather.RAIN)
        assertTrue(vm.onAddCurrentToQueue())
        val queued = state
        vm.onSelectWeather(Weather.SUN)
        vm.onDefenderHpPercentChange(87)
        vm.onSelectDefenderSpecies(state.allSpecies.first { it.id == "garchomp" })
        assertFalse(vm.onAddCurrentToQueue())
        assertTrue(state.isQueueOverwriteDialogOpen)
        vm.onDismissQueueOverwrite()
        assertFalse(vm.onConfirmQueueOverwrite())
        assertEquals(50, state.timelineStart?.hpInput?.percent)
        assertEquals(queued.timelineSteps, state.timelineSteps)
        assertEquals(queued.timelineResult, state.timelineResult)
        assertFalse(vm.onAddCurrentToQueue())
        assertTrue(vm.onConfirmQueueOverwrite())
        assertEquals("garchomp", state.timelineStart?.defender?.species?.id)
        assertEquals(Weather.SUN, (state.timelineSteps.single() as TimelineStep.AttackSnapshot).field.weather)
        assertFalse(state.isQueueOverwriteDialogOpen)
    }

    @Test
    fun singleHistoryRestoresManualPowerAndFixedEventsAfterMoveChange() = runTest(dispatcher) {
        vm.onSelectMove(state.allMoves.first { it.id == "fickle_beam" })
        vm.onToggleManualDoublePower()
        vm.onToggleSingleFixedEvent(FixedEventType.STEALTH_ROCK)
        vm.onDefenderHpPercentChange(73)
        val original = state
        assertTrue(original.field.powerConditions.fickleBeamDoubled)
        vm.onSaveCurrentResult()
        runCurrent()
        val saved = history.entries.value.single()
        assertFalse(saved.isTimeline)
        assertEquals(vm.buildCurrentShareText(), saved.shareTextJa)
        vm.onSelectMove(state.allMoves.first { it.id == "earthquake" })
        assertFalse(state.field.powerConditions.fickleBeamDoubled)
        assertTrue(vm.onAddCurrentToQueue())
        assertTrue(vm.loadFromHistory(saved))
        assertEquals(original.field, state.field)
        assertEquals(original.selectedMove, state.selectedMove)
        assertEquals(original.defenderHpInput, state.defenderHpInput)
        assertEquals(original.singleFixedSteps, state.singleFixedSteps)
        assertEquals(saved.shareTextJa, vm.buildCurrentShareText())
        assertNull(state.timelineStart)
        assertTrue(state.timelineSteps.isEmpty())
    }

    @Test
    fun shellSideArmFreezesAutoAndManualCategoriesInTheQueue() = runTest(dispatcher) {
        val shellSideArm = state.allMoves.first { it.id == "shell_side_arm" }
        vm.onSelectMove(shellSideArm)
        val autoCategory = requireNotNull(state.damageResult).move.category
        val manualCategory = if (autoCategory == MoveCategory.PHYSICAL) {
            MoveCategory.SPECIAL
        } else {
            MoveCategory.PHYSICAL
        }
        assertTrue(vm.onAddCurrentToQueue())
        vm.onSelectShellSideArmCategory(manualCategory)
        assertEquals(manualCategory, state.damageResult?.move?.category)
        assertEquals(manualCategory == MoveCategory.PHYSICAL, state.damageResult?.move?.flags?.isContact)

        vm.onSaveCurrentResult()
        runCurrent()
        val single = history.entries.value.single()
        assertTrue(vm.onAddCurrentToQueue())
        val original = state
        val categories = listOf(autoCategory, manualCategory)
        assertEquals(categories, original.timelineSteps.filterIsInstance<TimelineStep.AttackSnapshot>()
            .map { it.field.shellSideArmCategory })
        vm.onSaveTimelineResult()
        runCurrent()
        val queue = history.entries.value.single { it.isTimeline }

        vm.onSelectMove(state.allMoves.first { it.id == "earthquake" })
        assertNull(state.field.shellSideArmCategory)
        assertTrue(vm.loadFromHistory(single))
        assertEquals(manualCategory, state.field.shellSideArmCategory)
        assertEquals(manualCategory, state.damageResult?.move?.category)

        assertTrue(vm.loadFromHistory(queue))
        assertEquals(original.timelineSteps, state.timelineSteps)
        assertEquals(original.timelineResult, state.timelineResult)
    }

    @Test
    fun queueHistoryPreservesEditedHpOrderAndDisabledSteps() = runTest(dispatcher) {
        assertTrue(vm.onAddCurrentToQueue())
        vm.onToggleFixedEventInQueue(FixedEventType.LEFTOVERS)
        vm.onMoveTimelineStep(1, 0)
        vm.onToggleTimelineStep(state.timelineSteps.first().id, false)
        vm.onEditQueueHp(150, 81)
        val original = state
        assertEquals(81, original.timelineStart?.exactHp)
        vm.onSaveTimelineResult()
        runCurrent()
        val saved = history.entries.value.single()
        assertTrue(saved.isTimeline)
        assertEquals(1, saved.timelineStepCount)
        assertEquals(vm.buildTimelineShareText(), saved.shareTextJa)
        vm.onClearTimeline()
        assertNull(state.timelineResult)
        assertTrue(vm.loadFromHistory(saved))
        assertNull(state.queueEdit)
        assertEquals(original.timelineStart, state.timelineStart)
        assertEquals(original.timelineSteps, state.timelineSteps)
        assertEquals(original.timelineResult?.finalKoProbability, state.timelineResult?.finalKoProbability)
        assertEquals(saved.shareTextJa, vm.buildTimelineShareText())
    }

    @Test
    fun voiceAndManualInputsResolveBothSidesUsingTheSelectedMove() {
        val command = ParsedVoiceCommand(
            rawText = "ガブリアス S169 じしん アシレーヌ H180 B120 HP65%",
            attackerSpecies = state.allSpecies.first { it.id == "garchomp" },
            attackerActualStats = mapOf(StatType.SPE to 169),
            move = state.allMoves.first { it.id == "earthquake" },
            defenderSpecies = state.allSpecies.first { it.id == "primarina" },
            defenderActualStats = linkedMapOf(StatType.HP to 180, StatType.DEF to 120),
            defenderHpPercent = 65
        )
        vm.onSelectMove(state.allMoves.first { it.id == "fickle_beam" })
        vm.onOpenVoiceInputSheet()
        assertEquals(command.toSummaryJa(), vm.onApplyVoiceCommand(command))
        val spoken = state
        assertFalse(spoken.isVoiceInputSheetOpen)
        assertEquals(listOf("primarina", "garchomp"), spoken.recentPokemonIds)
        assertEquals(Nature.JOLLY, spoken.attacker?.nature)
        assertEquals(169, StatCalculator.calculateAll(requireNotNull(spoken.attacker)).spe)
        assertEquals(65, spoken.defenderHpInput.percent)
        vm.onResetBattleInputs()
        vm.onSelectMove(requireNotNull(command.move))
        vm.onSetAttackerActualStat(StatType.SPE, 169)
        vm.onSetDefenderActualStat(StatType.HP, 180)
        vm.onSetDefenderActualStat(StatType.DEF, 120)
        assertEquals(spoken.attacker, state.attacker)
        assertEquals(spoken.defender, state.defender)
        vm.onApplyVoiceCommand(ParsedVoiceCommand("HP65%", defenderHpPercent = 65))
        assertEquals(spoken.selectedMove, state.selectedMove)
        assertEquals(spoken.damageResult?.minDamage, state.damageResult?.minDamage)
    }

    @Test
    fun legacyHistoryFallsBackToIdsAndInvalidIdsLeaveInputsAlone() = runTest(dispatcher) {
        vm.onSelectMove(state.allMoves.first { it.id == "earthquake" })
        vm.onSaveCurrentResult()
        runCurrent()
        val legacy = history.entries.value.single().copy(
            calcSnapshotJson = null, battleFormat = "DOUBLES", defenderStartHpPercent = 35
        )
        vm.onSwapSides()
        assertTrue(vm.onAddCurrentToQueue())
        vm.onOpenDetailDialog()
        val before = state
        assertFalse(vm.loadFromHistory(legacy.copy(moveId = "invalid")))
        assertEquals(before, state)
        assertTrue(vm.loadFromHistory(legacy))
        assertEquals(legacy.attackerSpeciesId, state.attacker?.species?.id)
        assertEquals(legacy.defenderSpeciesId, state.defender?.species?.id)
        assertEquals(legacy.moveId, state.selectedMove?.id)
        assertEquals(BattleFormat.DOUBLES, state.field.format)
        assertEquals(35, state.defenderHpInput.percent)
        assertFalse(state.isDetailDialogOpen)
        assertNull(state.timelineStart)
        assertNull(state.timelineResult)
    }

    @Test
    fun queueLimitAndFixedEventRemovalDoNotModifySingleCalculation() {
        val initial = state.damageResult
        repeat(10) { assertTrue(vm.onAddCurrentToQueue()) }
        assertFalse(vm.onAddCurrentToQueue())
        assertEquals(10, state.timelineSteps.size)
        vm.onToggleFixedEventInQueue(FixedEventType.STEALTH_ROCK)
        val hazard = state.timelineSteps.first() as TimelineStep.FixedEvent
        vm.onToggleTimelineStep(hazard.id, false)
        vm.onToggleFixedEventInQueue(FixedEventType.STEALTH_ROCK)
        assertEquals(hazard, state.timelineSteps.first())
        assertEquals(11, state.timelineSteps.size)
        vm.onToggleFixedEventInQueue(FixedEventType.STEALTH_ROCK)
        assertEquals(10, state.timelineSteps.size)
        vm.onEditQueueHp(9999, 100)
        assertNull(state.timelineStart?.exactHp)
        state.timelineSteps.forEach { vm.onRemoveTimelineStep(it.id) }
        assertNull(state.timelineStart)
        assertNull(state.timelineResult)
        assertEquals(initial, state.damageResult)
    }

    @Test
    fun changingOnlyDefenderPreservesAttackerOverridesAndQueue() {
        vm.onSelectMove(state.allMoves.first { it.id == "fickle_beam" })
        vm.onToggleManualDoublePower()
        vm.onSetAttackerSpeedOverride(100)
        vm.onSetDefenderSpeedOverride(200)
        vm.onToggleReflect()
        vm.onToggleHelpingHand()
        assertTrue(vm.onAddCurrentToQueue())
        val snapshot = state.timelineSteps.single() as TimelineStep.AttackSnapshot
        vm.onSelectDefenderSpecies(state.allSpecies.first { it.id == "garchomp" })
        assertTrue(state.field.powerConditions.fickleBeamDoubled)
        assertEquals(100, state.field.powerConditions.attackerSpeedOverride)
        assertNull(state.field.powerConditions.defenderSpeedOverride)
        assertEquals(200, snapshot.field.powerConditions.defenderSpeedOverride)
        assertTrue(snapshot.field.defenderSide.reflect)
        assertTrue(snapshot.field.attackerSide.helpingHand)
        vm.onSelectMove(state.allMoves.first { it.id == "earthquake" })
        assertNull(state.field.powerConditions.attackerSpeedOverride)
        assertFalse(state.field.powerConditions.fickleBeamDoubled)
        assertEquals(snapshot, state.timelineSteps.single())
    }

    @Test
    fun megaAndFormSwitchesKeepTheSelectedMoveAndExpectedConditions() {
        val species = state.allSpecies.first { it.id == "venusaur" }
        vm.onSelectAttackerSpecies(species)
        val move = state.selectedMove
        vm.onToggleAttackerMega(species.megaForms.first().megaPokemonId)
        assertTrue(state.attacker?.species?.isMega == true)
        assertEquals("venusaurite", state.attacker?.itemId)
        vm.onToggleAttackerMega(null)
        assertEquals(species, state.attacker?.species)
        assertEquals("venusaurite", state.attacker?.itemId)
        assertEquals(move, state.selectedMove)
        vm.onSelectAttackerSpecies(state.allSpecies.first { it.id == "morpeko" })
        vm.onSelectMove(state.allMoves.first { it.id == "fickle_beam" })
        vm.onToggleManualDoublePower()
        vm.onToggleBattleForm(asAttacker = true)
        assertEquals("morpeko_hangry", state.attacker?.species?.id)
        assertTrue(state.field.powerConditions.fickleBeamDoubled)
    }

    private val attacks get() = state.timelineSteps.filterIsInstance<TimelineStep.AttackSnapshot>()

    @Test
    fun queueBuildChangesPreserveStagesAndSeparateNormalInputs() = runTest(dispatcher) {
        vm.onSelectAttackerSpecies(state.allSpecies.first { it.id == "latios" })
        vm.onSelectDefenderSpecies(state.allSpecies.first { it.id == "primarina" })
        vm.onSelectMove(state.allMoves.first { it.id == "luster_purge" })
        assertTrue(vm.onAddCurrentToQueue())
        vm.onDefenderStageChange(StatType.SPD, -1)
        assertTrue(vm.onAddCurrentToQueue())
        val def = state.timelineStart!!.defender
        val next = def.copy(nature = Nature.CALM, spread = def.spread.copy(hp = 32, spd = 30))
        vm.adjust(false, def, next)
        assertEquals(listOf(0, -1), attacks.map { it.defender!!.stages.spd })
        assertTrue(attacks.all { it.defender!!.spread == next.spread && it.defender.nature == Nature.CALM })
        val max = StatCalculator.calculateAll(next).hp
        assertEquals(max, state.timelineStart!!.maxHp)
        assertEquals(max, state.timelineResult!!.startHpRange.maxHp)
        assertEquals(def.spread, state.defender!!.spread)
        val atk = attacks.first().attacker
        vm.adjust(true, atk, atk.copy(spread = atk.spread.copy(spa = 20)))
        assertTrue(vm.onAddCurrentToQueue())
        assertEquals(20, attacks.last().attacker.spread.spa)
        assertEquals(next.spread, attacks.last().defender!!.spread)
        vm.onEditQueueHp(max, max - 1)
        vm.adjust(false, next, def)
        assertEquals(StatCalculator.calculateAll(def).hp, state.timelineStart!!.exactHp)
        val oldMax = state.timelineStart!!.maxHp
        vm.onEditQueueHp(oldMax, oldMax)
        vm.adjust(false, def, next)
        assertEquals(max, state.timelineStart!!.exactHp)
        vm.onEditQueueHp(max, max / 2)
        vm.adjust(false, next, next.copy(itemId = BattleIds.SITRUS_BERRY, itemActive = true))
        assertTrue(state.timelineResult!!.sitrusTriggerProbability > 0.0)
    }

    @Test
    fun editAndDuplicatePreserveIdsOrderEnabledFlagsAndEquipment() = runTest(dispatcher) {
        vm.onSelectAttackerItem(state.allItems.first { it.id == "normal_gem" })
        vm.onAddCurrentToQueue()
        val first = attacks.single()
        vm.duplicate(first.id)
        val second = attacks.last()
        assertTrue(first.id != second.id)
        assertEquals(first, second.copy(id = first.id))
        vm.onToggleTimelineStep(second.id, false)
        vm.onSelectWeather(Weather.SUN)
        vm.onDefenderHpPercentChange(75)
        val original = state
        assertTrue(vm.startEdit(second.id))
        assertFalse(state.hasQueueEdits)
        vm.onSwapSides()
        vm.onSelectDefenderSpecies(state.allSpecies.first { it.id == "garchomp" })
        vm.onOpenPartyPicker(false)
        assertEquals(PartyLoadTargetSide.NONE, state.partyPickerTargetSide)
        assertFalse(state.hasQueueEdits)
        assertFalse(vm.onAddCurrentToQueue())
        vm.onSelectWeather(Weather.RAIN)
        assertTrue(state.hasQueueEdits)
        assertTrue(vm.finishEdit(false))
        assertEquals(original.timelineSteps, state.timelineSteps)
        assertEquals(original.field, state.field)
        assertEquals(original.defenderHpInput, state.defenderHpInput)
        assertTrue(vm.startEdit(second.id))
        vm.onSelectAttackerItem(null)
        vm.onAttackerSpChange(StatType.SPA, 14)
        vm.onSelectWeather(Weather.RAIN)
        assertTrue(vm.finishEdit(true))
        assertEquals(original.attacker, state.attacker)
        assertEquals(original.field, state.field)
        assertEquals(listOf(first.id, second.id), attacks.map { it.id })
        assertEquals(listOf("normal_gem", null), attacks.map { it.attacker.itemId })
        assertTrue(attacks.all { it.attacker.spread.spa == 14 })
        assertFalse(attacks.last().enabled)
        assertEquals(Weather.RAIN, attacks.last().field.weather)
        val saved = state
        vm.onSaveTimelineResult()
        runCurrent()
        vm.onClearTimeline()
        assertTrue(vm.loadFromHistory(history.entries.value.single()))
        assertEquals(saved.timelineSteps, state.timelineSteps)
        repeat(12) { vm.duplicate(first.id) }
        assertEquals(10, attacks.size)
    }

    @Test
    fun queueKeysAndStatsRespectFormsMirrorsAndMoveRules() {
        fun species(id: String) = state.allSpecies.first { it.id == id }
        assertEquals("morpeko", species("morpeko_hangry").queueIdentityKey)
        assertEquals("raichu_alola", species("raichu_alola").queueIdentityKey)
        vm.onSelectAttackerSpecies(species("venusaur"))
        vm.onSelectDefenderSpecies(species("venusaur"))
        vm.onSelectMove(state.allMoves.first { it.id == "psyshock" })
        assertTrue(vm.onAddCurrentToQueue())
        vm.onToggleDefenderMega(species("venusaur").megaForms.first().megaPokemonId)
        assertTrue(vm.onAddCurrentToQueue())
        val def = state.timelineStart!!.defender
        val mega = attacks.last().defender!!
        assertEquals(listOf(StatType.HP, StatType.DEF), attacks.queueStats(def, false))
        vm.adjust(false, def, def.copy(abilityId = null, itemId = BattleIds.SITRUS_BERRY, spread = def.spread.copy(hp = 22)))
        assertEquals(mega.abilityId, attacks.last().defender!!.abilityId)
        assertEquals(mega.itemId, attacks.last().defender!!.itemId)
        assertTrue(attacks.all { it.attacker.spread.hp == 0 && it.defender!!.spread.hp == 22 })
        vm.onSelectMove(state.allMoves.first { it.id == "shell_side_arm" })
        vm.onSelectShellSideArmCategory(MoveCategory.SPECIAL)
        assertTrue(vm.onAddCurrentToQueue())
        assertEquals(listOf(StatType.HP, StatType.DEF, StatType.SPD), attacks.queueStats(def, false))
    }

    @Test
    fun percentageStartAndLegacyDifferencesSurviveUnrelatedEdits() {
        vm.onDefenderHpPercentChange(67)
        vm.onAddCurrentToQueue()
        val original = attacks.single()
        val def = state.timelineStart!!.defender
        vm.adjust(false, def, def.copy(spread = def.spread.copy(hp = 19)))
        assertNull(state.timelineStart!!.exactHp)
        assertEquals(67, state.timelineStart!!.hpInput.percent)
        assertEquals(67, state.timelineResult!!.startHpRange.percent)
        val legacy = original.copy(id = "legacy", useDefenderItemSnapshot = true, defender = null,
            defenderItemId = BattleIds.ORAN_BERRY, defenderItemActive = true,
            attacker = original.attacker.copy(spread = original.attacker.spread.copy(atk = 7)))
        val restored = state.copy(timelineSteps = listOf(attacks.single(), legacy)).recalculateQueue()
        val edited = restored.startQueueEdit(original.id)
        val saved = edited.copy(field = edited.field.copy(isCriticalHit = true)).commitQueueEdit()
        assertEquals(legacy, saved.timelineSteps.last())
        val changed = saved.adjustQueue(false, def, def.copy(spread = def.spread.copy(hp = 10)))
        val last = changed.timelineSteps.last() as TimelineStep.AttackSnapshot
        assertEquals(BattleIds.ORAN_BERRY, last.defender!!.itemId)
        assertEquals(10, last.defender.spread.hp)
    }

    @Test
    fun nonDamageEditCannotCommitAndClearRestoresNormalInputs() {
        vm.onAddCurrentToQueue()
        val normal = state
        vm.startEdit(attacks.single().id)
        val invalid = state.copy(selectedMove = state.allMoves.first { !it.isDamageCalculable })
        assertEquals(invalid, invalid.commitQueueEdit())
        vm.onToggleHelpingHand()
        vm.onClearTimeline()
        assertNull(state.queueEdit)
        assertEquals(normal.field, state.field)
        assertTrue(state.timelineSteps.isEmpty())
    }

    @Test
    fun explicitApplyCopiesBuildButKeepsCalculatorStagesAndQueueIndependent() {
        vm.onAddCurrentToQueue()
        val before = state.timelineStart!!.defender
        val next = before.copy(spread = before.spread.copy(hp = 18), nature = Nature.CALM,
            itemId = BattleIds.ORAN_BERRY, itemActive = true)
        vm.adjust(false, before, next)
        vm.onDefenderStageChange(StatType.SPD, -2)
        vm.onSelectWeather(Weather.RAIN)
        assertEquals(before.spread, state.defender!!.spread)
        val queue = state.timelineSteps
        vm.applyBuild(false, next)
        assertEquals(next.spread, state.defender!!.spread)
        assertEquals(Nature.CALM, state.defender!!.nature)
        assertEquals(BattleIds.ORAN_BERRY, state.defender!!.itemId)
        assertEquals(-2, state.defender!!.stages.spd)
        assertEquals(Weather.RAIN, state.field.weather)
        assertEquals(queue, state.timelineSteps)
    }

    private class RecordingHistory : CalcHistoryRepository {
        val entries = MutableStateFlow(emptyList<SavedCalcResultEntity>())
        override fun observeSavedResults() = entries
        override suspend fun saveResult(entry: SavedCalcResultEntity): Long {
            entries.value += entry
            return entries.value.size.toLong()
        }
        override suspend fun setPinned(id: Long, pinned: Boolean) = error("Unexpected pin")
        override suspend fun deleteResult(id: Long) = error("Unexpected deletion")
        override suspend fun clearAll() = error("Unexpected clear")
    }
}
