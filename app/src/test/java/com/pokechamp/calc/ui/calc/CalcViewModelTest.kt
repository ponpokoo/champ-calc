package com.pokechamp.calc.ui.calc

import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.CalcHistoryRepository
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.HpPercentRangeCalculator
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.domain.model.Terrain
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
    fun voiceAppliesEquipmentAbilitiesAndEntryCountTogether() {
        speak("ドドゲザン そうだいしょう2 ハチマキ ドゲザン カイリュー マルスケなし 半減")
        assertEquals(BattleIds.SUPREME_OVERLORD, state.attacker?.abilityId)
        assertEquals(2, state.field.powerConditions.alliedFaintCountOnEntry)
        assertEquals("choice_band", state.attacker?.itemId)
        assertNull(state.defender?.abilityId)
        assertEquals("type_resist_berry", state.defender?.itemId)
        speak("ドドゲザン そうだいしょう0 ドゲザン カイリュー マルスケ")
        assertEquals(0, state.field.powerConditions.alliedFaintCountOnEntry)
        assertEquals("multiscale", state.defender?.abilityId)
        speak("リザードン もうか かえんほうしゃ ヒードラン 特性なし")
        assertTrue(state.attacker!!.isAbilityBoosted)
        assertNull(state.defender?.abilityId)
        speak("カイリキー こんじょう からげんき 2倍 カイリュー")
        assertEquals(true, state.attacker?.statusAbilityOverride)
        assertEquals("POISON", state.attacker?.status?.name)
        speak("ヒードラン もらいび かえんほうしゃ ガブリアス")
        assertFalse(state.attacker!!.isAbilityBoosted)
        speak("ヒードラン もらいび発動 かえんほうしゃ ガブリアス")
        assertTrue(state.attacker!!.isAbilityBoosted)
    }

    @Test
    fun voiceItemNamesResolveWithoutAmbiguity() {
        for ((name, id) in mapOf(
            "ハチマキ" to "choice_band", "メガネ" to "choice_specs", "たま" to "life_orb",
            "チョッキ" to "assault_vest", "タイプ強化" to "type_boost_item", "おび" to "expert_belt",
            "半減きのみ" to "type_resist_berry", "きせき" to "eviolite", "ダイス" to "loaded_dice",
            "ジュエル" to "normal_gem", "持ち物なし" to null
        )) {
            val text = "ガブリアス $name じしん カイリュー"
            val command = voice.parse(text)
            assertEquals(text, emptyList<String>(), state.previewVoice(command).warnings)
            assertEquals(text, id, command.attack.item?.id)
            assertEquals(text, id == null, command.attack.removeItem)
        }
    }

    @Test
    fun voiceMoveArgumentsSurviveEditsAndResetOnRepeat() {
        speak("イダイトウ♂ てきおうりょく おはかまいり 2 カイリュー")
        assertEquals(2, state.field.powerConditions.alliedFaintCount)
        speak("イダイトウ♂ おはかまいり カイリュー")
        assertEquals(0, state.field.powerConditions.alliedFaintCount)
        speak("コノヨザル カイリュー ふんどのこぶし3")
        assertEquals(3, state.field.powerConditions.hitsTakenSinceEntry)
        speak("ガブリアス はきだす3 カイリュー")
        assertEquals(3, state.field.powerConditions.stockpileCount)
        speak("ラティアス アシストパワー140 カイリュー")
        assertEquals(140, state.field.powerConditions.storedPowerBasePower)
        speak("コータス ふんか 50% カイリュー H32")
        val max = StatCalculator.calculateAll(state.attacker!!).hp
        assertEquals(HpPercentRangeCalculator.hpRangeForPercent(50, max).maxHp,
            state.field.powerConditions.attackerCurrentHp)
        assertEquals(100, state.defenderHpInput.percent)
        speak("ガブリアス じたばた 残り 1 カイリュー")
        assertEquals(1, state.field.powerConditions.attackerCurrentHp)
        repeat(2) {
            speak("ガブリアス じだんだ 2倍 カイリュー")
            assertTrue(state.field.powerConditions.previousMoveFailed)
        }
        speak("ガブリアス じだんだ カイリュー")
        assertFalse(state.field.powerConditions.previousMoveFailed)
        speak("ガブリアス たたりめ2倍 カイリュー")
        assertTrue(state.field.powerConditions.targetHasStatusForMove)
        speak("ガブリアス ベノムショック2倍 カイリュー")
        assertTrue(state.field.powerConditions.targetIsPoisonedForMove)
    }

    @Test
    fun voiceHitCountsAndKnockOffAreScopedToSpokenChoices() {
        speak("ガブリアス スケイルショット カイリュー")
        assertEquals(5, state.field.manualHitCount)
        speak("ガブリアス ダイス スケイルショット4回 カイリュー")
        assertEquals(4, state.field.manualHitCount)
        speak("ガブリアス トリプルアクセル カイリュー")
        assertEquals(3, state.field.manualHitCount)
        speak("ガブリアス ネズミざん カイリュー")
        assertEquals(10, state.field.manualHitCount)
        speak("ガブリアス ネズミざん8回 カイリュー")
        assertEquals(8, state.field.manualHitCount)
        speak("ガブリアス はたきおとす カイリュー 特性なし")
        val boosted = state.damageResult!!.minDamage
        assertEquals(BattleIds.UNSPECIFIED_REMOVABLE_ITEM, state.defender?.itemId)
        speak("ガブリアス はたきおとす 持ち物なし カイリュー 特性なし")
        assertNull(state.defender?.itemId)
        assertTrue(boosted > state.damageResult!!.minDamage)
        speak("ガブリアス はたきおとす メガフシギバナ")
        assertEquals("venusaurite", state.defender?.itemId)
        for (text in listOf("コノヨザル ふんどのこぶし7 カイリュー",
            "ガブリアス ダイス スケイルショット3回 カイリュー",
            "ドドゲザン そうだいしょう6 じしん カイリュー",
            "コータス ふんか 101% カイリュー")) {
            assertFalse(text, state.chooseVoiceCommand(listOf(voice.parse(text))).autoApply)
        }
    }

    @Test
    fun spokenAbilitiesAndMoveVariantsUseTheExistingConditionControls() {
        val abilities = mapOf(
            "もうか" to "blaze", "げきりゅう" to "torrent", "しんりょく" to "overgrow",
            "むしのしらせ" to "swarm", "こんじょう" to "guts", "もらいび" to "flash_fire",
            "アナライズ" to "analytic", "てきおうりょく" to "adaptability", "ちからもち" to "huge_power",
            "テクニシャン" to "technician", "きれあじ" to "sharpness", "ちからずく" to "sheer_force",
            "かたやぶり" to "mold_breaker", "サンパワー" to "solar_power", "てんねん" to "unaware",
            "マルチスケイル" to "multiscale", "特性なし" to null, "総大将5" to "supreme_overlord"
        )
        for ((name, id) in abilities) {
            val command = voice.parse("ガブリアス $name じしん カイリュー")
            val preview = state.previewVoice(command)
            assertEquals(name, emptyList<String>(), preview.warnings)
            assertEquals(name, id, preview.state.attacker?.abilityId)
        }
        for (name in listOf("たたりめ", "ひゃっきやこう", "ベノムショック", "どくばりセンボン",
            "からげんき", "じだんだ", "やけっぱち", "ゆきなだれ", "ダメおし", "しっぺがえし",
            "うっぷんばらし", "りんしょう", "きまぐレーザー")) {
            val base = "ガブリアス $name"
            val normal = state.voicePreviewResult(voice.parse("$base ガブリアス"))!!
            val boosted = state.voicePreviewResult(voice.parse("$base 2倍 ガブリアス"))!!
            assertTrue(name, boosted.damageResult!!.maxDamage > normal.damageResult!!.maxDamage)
        }
        for (name in listOf("スケイルショット", "つららばり", "タネマシンガン", "ロックブラスト",
            "みずしゅりけん", "ミサイルばり", "スイープビンタ", "ボーンラッシュ")) {
            val command = voice.parse("ガブリアス $name カイリュー")
            assertEquals(name, 5, state.voicePreviewResult(command)?.field?.manualHitCount)
        }
        for (name in listOf("ふんか", "しおふき", "ドラゴンエナジー", "じたばた", "きしかいせい")) {
            val command = voice.parse("ガブリアス $name 残り1 カイリュー")
            assertEquals(name, 1, state.voicePreviewResult(command)?.field?.powerConditions?.attackerCurrentHp)
        }
    }

    @Test
    fun voiceDefaultsDoNotAffectManualMoveSelection() {
        val initial = state.withSpecies(state.allSpecies.first { it.id == "garchomp" }, true)
            .withSpecies(state.allSpecies.first { it.id == "dragonite" }, false)
        val manual = recalculateAfterEdit(initial, initial.copy(
            selectedMove = initial.allMoves.first { it.id == "scale_shot" }
        ))
        assertNull(manual.field.manualHitCount)
        val knock = recalculateAfterEdit(manual, manual.copy(
            selectedMove = initial.allMoves.first { it.id == "knock_off" }
        ))
        assertNull(knock.defender!!.itemId)
        val spoken = knock.voicePreviewResult(voice.parse("ガブリアス はたきおとす カイリュー"))!!
        assertTrue(spoken.damageResult!!.maxDamage > knock.damageResult!!.maxDamage)
    }

    private val voice get() = requireNotNull(state.catalog).voiceParser

    private fun speak(text: String) {
        vm.onOpenVoiceInputSheet(followUp = true)
        val command = state.parseVoice(text)
        assertFalse(command.isEmpty)
        assertEquals(text, emptyList<String>(), state.previewVoice(command).warnings)
        vm.onApplyVoiceCommand(command)
    }

    @Test
    fun spokenFormAfterHpResolvesBeforePartialNicknameAndOnlyNeedsMissingMove() {
        vm.onOpenVoiceInputSheet()
        val prefix = "ガブリアス A + 2 A 32"
        val inputs = listOf("ギルガルド", "ディレガルド", "デイレガルド").map {
            voice.parse("$prefix $it H 32 シールド フォルム ステロ")
        }
        for (draft in inputs) {
            assertEquals("aegislash", draft.defenderSpecies?.id)
            assertTrue(draft.warnings.toString(), draft.warnings.isEmpty())
            assertEquals(listOf(VoiceFieldNeeded.MOVE), state.missingVoiceFields(draft))
            assertEquals(32, draft.defense.sp[StatType.HP])
            assertEquals(2, draft.attack.stages[StatType.ATK])
            assertEquals(32, draft.attack.sp[StatType.ATK])
        }
        val decision = state.chooseVoiceCommand(inputs)
        assertFalse(decision.autoApply)
        assertFalse(decision.ambiguous)
        val full = state.completeVoice(requireNotNull(decision.best), "地震", VoiceFieldNeeded.MOVE)
        assertTrue(state.chooseVoiceCommand(listOf(full)).autoApply)
        assertTrue(state.previewVoice(full).state.singleFixedSteps.isNotEmpty())
        assertEquals("aegislash_blade", voice.parse("ギルガルド H32 ブレードフォルム").attackerSpecies?.id)
        assertTrue(voice.parse("ギルガルド").alternatives.isNotEmpty())
    }

    @Test
    fun misheardPrimarinaHpAcceptsOnlyTheNumberFollowingTheStatLabel() {
        val command = voice.parse("ガブリアス A 32 ハチマキ 地震 アス レール エイジ 32 B 32 図太い")
        assertTrue(command.warnings.toString(), state.chooseVoiceCommand(listOf(command)).autoApply)
        assertEquals("primarina", command.defenderSpecies?.id)
        assertEquals(32, command.defense.sp[StatType.HP])
        assertEquals(32, command.defense.sp[StatType.DEF])
        assertEquals(Nature.BOLD, command.defense.nature)
        assertEquals("choice_band", command.attack.item?.id)
        assertTrue(voice.parse("エイジ").isEmpty)
    }

    @Test
    fun bundledVoiceAliasesResolveWithoutConfirmationInCompleteCommands() {
        val catalog = requireNotNull(state.catalog)
        val species = catalog.pickerPokemonList.map { it.nameJa }.toSet()
        val moves = catalog.movesList.filter { it.isDamageCalculable }.map { it.nameJa }.toSet()
        assertTrue(catalog.voiceAliases.isNotEmpty())
        for ((alias, name) in catalog.voiceAliases) {
            val text = when (name) {
                in species -> "$alias 地震 アシレーヌ"
                in moves -> "ガブリアス $alias アシレーヌ"
                else -> "ガブリアス $alias 地震 アシレーヌ"
            }
            val command = voice.parse(text)
            val actual = when (name) {
                in species -> command.attackerSpecies?.nameJa
                in moves -> command.move?.nameJa
                else -> command.attack.item?.nameJa ?: command.attack.nature?.labelJa
            }
            assertEquals(text, name, actual)
            assertTrue("$text ${state.previewVoice(command).warnings}",
                state.chooseVoiceCommand(listOf(command)).autoApply)
        }
    }

    @Test
    fun voiceAliasesAgreeWithOfficialNamesButDoNotResolveConflictingCommands() {
        val corrected = voice.parse("海流 火炎放射 足レーヌ")
        val exact = voice.parse("カイリュー かえんほうしゃ アシレーヌ")
        assertEquals(exact.toSummaryJa(), corrected.toSummaryJa())
        assertTrue(state.chooseVoiceCommand(listOf(corrected, exact)).autoApply)
        assertFalse(state.chooseVoiceCommand(listOf(voice.parse("海流 地震 火炎放射 足レーヌ"))).autoApply)
        assertFalse(state.chooseVoiceCommand(listOf(voice.parse("海流 火炎放射 不明 足レーヌ"))).autoApply)
    }

    @Test
    fun voiceReadsNaturalSpeechAndResetsNamedSidesOnly() {
        speak("ガブリアス　A182　地震　アシレーヌHP100％")
        val first = state
        assertEquals("garchomp", first.attacker?.species?.id)
        assertEquals("primarina", first.defender?.species?.id)
        assertEquals("earthquake", first.selectedMove?.id)
        assertEquals(182, StatCalculator.calculateAll(requireNotNull(first.attacker)).atk)
        assertEquals(100, first.defenderHpInput.percent)
        speak("ガブ リアスのエー百八十二じ しん アシレーヌ 残り百パーセント")
        assertEquals(first.attacker, state.attacker)
        assertEquals(first.defender, state.defender)
        speak("ガブリアス陽気　鉢巻　地震　アシレーヌ　図太い　H32　20")
        assertEquals(Nature.JOLLY, state.attacker?.nature)
        assertEquals("choice_band", state.attacker?.itemId)
        assertEquals(Nature.BOLD, state.defender?.nature)
        assertEquals(32, state.defender?.spread?.hp)
        assertEquals(20, state.defender?.spread?.def)
        val defense = state.defender
        speak("ガブの地震")
        assertNull(state.attacker?.itemId)
        assertEquals(Nature.SERIOUS, state.attacker?.nature)
        assertEquals(defense, state.defender)
        vm.onUndoVoiceCommand()
        assertEquals("choice_band", state.attacker?.itemId)
        speak("冷ビ アシレ H32 20")
        assertEquals(20, state.defender?.spread?.spd)
        assertEquals(0, state.defender?.spread?.def)
        assertEquals("choice_band", state.attacker?.itemId)
    }

    @Test
    fun voiceRockMatchesSingleFixedDamageAndLeavesQueueAlone() {
        val sentence = "ガブ A200 地震 鉢巻 ステロ アシレーヌ H187 B115"
        speak(sentence.replace("ステロ", ""))
        vm.onToggleSingleFixedEvent(FixedEventType.STEALTH_ROCK)
        val manual = requireNotNull(state.damageResult)
        vm.onToggleSingleFixedEvent(FixedEventType.STEALTH_ROCK)
        speak(sentence)
        val stats = StatCalculator.calculateAll(requireNotNull(state.defender))
        assertEquals(187, stats.hp)
        assertEquals(115, stats.def)
        assertEquals(200, StatCalculator.calculateAll(requireNotNull(state.attacker)).atk)
        assertEquals(manual.singleTurnKoProbability, state.damageResult?.singleTurnKoProbability)
        assertEquals(manual.minDamage, state.damageResult?.minDamage)
        assertEquals(manual.appliedFixedDamage, state.damageResult?.appliedFixedDamage)
        speak("ステロ")
        assertEquals(1, state.singleFixedSteps.size)
        assertTrue(state.timelineSteps.isEmpty())
        speak("ステロなし")
        assertTrue(state.singleFixedSteps.isEmpty())
    }

    @Test
    fun voiceFlagsConflictsAndAppliesOnlyExplicitConditions() {
        speak("雨 ガブ Aプラス2 やけど 地震 急所 アシレ Bマイナス1 光の壁")
        assertEquals(2, state.attacker?.stages?.atk)
        assertEquals(-1, state.defender?.stages?.def)
        assertTrue(state.field.defenderSide.lightScreen)
        assertTrue(state.field.isCriticalHit)
        speak("急所なし")
        assertEquals(Weather.RAIN, state.field.weather)
        assertFalse(state.field.isCriticalHit)
        for (text in listOf("ガブ陽気A200地震", "ガブ地震不明", "A+7", "防御H32B32D32", "ガブ地震冷ビ")) {
            assertTrue(text, state.previewVoice(voice.parse(text)).warnings.isNotEmpty())
        }
    }

    @Test
    fun onlyUnambiguousFinalCandidatesAutoApply() {
        fun decide(vararg texts: String) = state.chooseVoiceCommand(texts.map(voice::parse))
        val first = "ガブA182地震アシレーヌHP100%"
        assertTrue(decide(first, "ガブリアス 攻撃182 じしん アシレ HP100％").autoApply)
        assertTrue(decide("ガブ自信アシレ", first).autoApply)
        assertTrue(decide("ガブ自信アシレ").autoApply)
        assertFalse(decide("ガブ不明アシレ").autoApply)
        assertFalse(decide(first, first.replace("182", "200")).autoApply)
        assertFalse(decide("ガブ陽気A200地震").autoApply)
        assertFalse(decide("ガブ").autoApply)
        assertFalse(decide("あいうえお").autoApply)
        assertTrue(decide("ガブリアス陽気鉢巻地震アシレーヌ図太いH32 20").autoApply)
        assertTrue(decide("ガブリアス陽気鉢巻地震アシレーヌ図太いH3220").autoApply)
        assertTrue(decide("ガブA200地震鉢巻ステロアシレーヌH187B115").autoApply)
    }

    @Test
    fun freshVoiceRequiresOnlyThreeFieldsAndNeverBorrowsTheCurrentMove() {
        vm.onOpenVoiceInputSheet()
        val initial = state
        for (text in listOf("ガブ", "地震アシレ", "ガブ地震", "ガブアシレ", "鉢巻")) {
            val partial = state.parseVoice(text)
            assertFalse(state.chooseVoiceCommand(listOf(partial)).autoApply)
            assertEquals("", vm.onApplyVoiceCommand(partial))
            assertEquals(initial, state)
        }
        val draft = state.parseVoice("鉢巻ガブ アシレ H32 20")
        assertEquals(listOf(VoiceFieldNeeded.MOVE), state.missingVoiceFields(draft))
        assertEquals(draft, state.completeVoice(draft, "ガブ アシレ", VoiceFieldNeeded.MOVE))
        assertEquals(draft, state.completeVoice(draft, "えーと", VoiceFieldNeeded.MOVE))
        val full = state.completeVoice(draft, "冷媒", VoiceFieldNeeded.MOVE)
        assertTrue(state.chooseVoiceCommand(listOf(full)).autoApply)
        vm.onApplyVoiceCommand(full)
        assertEquals("choice_band", state.attacker?.itemId)
        assertEquals(20, state.defender?.spread?.spd)
        assertEquals("ice_beam", state.selectedMove?.id)
        vm.onOpenVoiceInputSheet(followUp = true)
        val update = state.parseVoice("鉢巻なし")
        assertTrue(state.chooseVoiceCommand(listOf(update)).autoApply)
        vm.onApplyVoiceCommand(update)
        assertNull(state.attacker?.itemId)
        assertEquals("ice_beam", state.selectedMove?.id)
        vm.onOpenVoiceInputSheet()
        assertFalse(state.chooseVoiceCommand(listOf(state.parseVoice("急所"))).autoApply)
    }

    @Test
    fun speechCorrectionsPreferExactMatchesAndKeepRecognizedSlots() {
        val recovered = state.parseVoice("株A182八巻自信足レーヌ")
        assertEquals("garchomp", recovered.attackerSpecies?.id)
        assertEquals("earthquake", recovered.move?.id)
        assertEquals("primarina", recovered.defenderSpecies?.id)
        assertEquals("choice_band", recovered.attack.item?.id)
        assertEquals(182, recovered.attackerActualStats[StatType.ATK])
        assertTrue(state.chooseVoiceCommand(listOf(recovered)).autoApply)
        val exact = state.parseVoice("ガブA182鉢巻地震アシレ")
        assertEquals(exact, state.chooseVoiceCommand(listOf(recovered, exact)).best)
        assertEquals("ice_beam", state.parseVoice("ガブ冷ビ自信アシレ").move?.id)
        val attacker = state.completeVoice(state.parseVoice("地震アシレ"), "ガブ", VoiceFieldNeeded.ATTACKER)
        val defender = state.completeVoice(state.parseVoice("ガブ地震"), "アシレ", VoiceFieldNeeded.DEFENDER)
        assertEquals(attacker.toSummaryJa(), defender.toSummaryJa())
        assertTrue(state.chooseVoiceCommand(listOf(attacker)).autoApply)
    }

    @Test
    fun voiceModePreviewsWithoutCommittingAndLocksTheSelectedTarget() {
        vm.onOpenVoiceInputSheet()
        val initial = state
        assertNull(state.voicePreviewResult(state.parseVoice("ガブ 地震")))
        val base = state.parseVoice("ガブ A182 地震 アシレーヌ")
        assertEquals(155, state.voicePreviewResult(base)?.damageResult?.defenderMaxHp)
        assertEquals(initial, state)
        vm.onApplyVoiceCommand(base, true)
        vm.onBeginVoiceEdit()
        val session = VoiceSegments(state)
        assertFalse(session.resolve("", listOf("攻撃 鉢巻"), true, VoiceTarget.DEFENSE).autoApply)
        assertFalse(session.resolve("", listOf("H32"), true, VoiceTarget.FIELD).autoApply)
        assertFalse(session.resolve("", listOf("ステロ"), false, VoiceTarget.ATTACK).autoApply)
        assertTrue(state.parseVoice("ステロ").acceptedBy(VoiceTarget.FIELD))
        assertTrue(state.parseVoice("鉢巻", false).acceptedBy(VoiceTarget.ATTACK))
        val addition = session.resolve("", listOf("図太い H32 20"), true, VoiceTarget.DEFENSE)
        assertTrue(addition.autoApply)
        vm.onApplyVoiceCommand(requireNotNull(addition.best), true)
        assertEquals(187, state.damageResult?.defenderMaxHp)
        assertEquals(20, state.defender?.spread?.def)
        vm.onUndoVoiceEdit()
        assertTrue(state.isVoiceInputSheetOpen)
        assertEquals(155, state.damageResult?.defenderMaxHp)
        assertEquals(base, state.liveVoiceInput)
        vm.onDismissVoiceInputSheet()
        assertFalse(state.isVoiceInputSheetOpen)
        assertEquals(155, state.damageResult?.defenderMaxHp)
    }

    @Test
    fun newCombinedInputStartsOnAttackAndDoesNotBorrowPreviousMoveOrDefender() {
        vm.onOpenVoiceInputSheet()
        vm.onApplyVoiceCommand(state.parseVoice("ガブリアス 鉢巻 地震 アシレーヌ H32 雨"), true)
        val previous = state
        vm.onBeginVoiceEdit()
        val fresh = state.voiceDraftFor(null)
        assertNull(fresh.liveVoiceInput)
        assertFalse(fresh.isVoiceFollowUp)
        val first = fresh.parseVoice("ボーマンダ")
        assertEquals("ボーマンダ", first.attackerSpecies?.nameJa)
        assertEquals(listOf(VoiceFieldNeeded.MOVE, VoiceFieldNeeded.DEFENDER), fresh.missingVoiceFields(first))
        assertFalse(fresh.chooseVoiceCommand(listOf(first)).autoApply)
        assertNull(fresh.voicePreviewResult(first))
        assertFalse(fresh.chooseVoiceCommand(listOf(fresh.parseVoice("ボーマンダ ふぶき"))).autoApply)
        assertEquals(previous, state)
        val session = VoiceSegments(fresh)
        assertFalse(session.resolve("", listOf("ボーマンダ"), null).autoApply)
        val full = session.resolve("ボーマンダ", listOf("ふぶき ガブリアス"), null)
        assertTrue(full.autoApply)
        assertEquals(previous, state)
        vm.onApplyVoiceCommand(requireNotNull(full.best), true)
        assertEquals("ボーマンダ", state.attacker?.species?.nameJa)
        assertNull(state.attacker?.itemId)
        assertEquals("ふぶき", state.selectedMove?.nameJa)
        assertEquals("ガブリアス", state.defender?.species?.nameJa)
        assertEquals(0, state.defender?.spread?.hp)
        assertEquals(Weather.RAIN, state.field.weather)
        vm.onUndoVoiceEdit()
        assertEquals(previous.damageResult, state.damageResult)
        assertEquals(previous.liveVoiceInput, state.liveVoiceInput)
        assertEquals(previous.attacker, state.attacker)
        assertEquals(previous.defender, state.defender)
    }

    @Test
    fun fieldSpeechDisambiguatesElekiAndOnlyChangesFieldConditions() {
        vm.onOpenVoiceInputSheet()
        val base = "ガブリアス 地震 アシレーヌ"
        assertEquals("レジエレキ", state.parseVoice("エレキ").attackerSpecies?.nameJa)
        assertEquals(Terrain.ELECTRIC, state.parseVoice("$base エレキ").field.terrain)
        for (name in listOf("エレキネット", "グラススライダー", "サイコキネシス", "ミストボール")) {
            val parsed = state.parseVoice("ガブリアス $name アシレーヌ")
            assertEquals(name, parsed.move?.nameJa)
            assertNull(parsed.field.terrain)
        }
        vm.onApplyVoiceCommand(state.parseVoice(base), true)
        val previous = state
        val session = VoiceSegments(state)
        fun field(text: String) = session.resolve("", listOf(text), false, VoiceTarget.FIELD)
        assertFalse(field("エレキネット").autoApply)
        assertFalse(field("攻撃 鉢巻").autoApply)
        assertFalse(field("H32").autoApply)
        assertFalse(field("グラス サイコ").autoApply)
        val on = field("エレキ 飴 リフレクタ")
        assertTrue(on.autoApply)
        vm.onApplyVoiceCommand(requireNotNull(on.best), true)
        assertEquals(Terrain.ELECTRIC, state.field.terrain)
        assertEquals(Weather.RAIN, state.field.weather)
        assertTrue(state.field.defenderSide.reflect)
        val off = field("エレキなし 天候なし リフレクタなし")
        assertTrue(off.autoApply)
        vm.onApplyVoiceCommand(requireNotNull(off.best), true)
        assertEquals(previous.field, state.field)
        assertEquals(previous.attacker, state.attacker)
        assertEquals(previous.defender, state.defender)
        assertEquals(previous.selectedMove, state.selectedMove)
    }

    @Test
    fun targetedDefenseAfterDiscardedDraftKeepsPreviousAttackAndMove() {
        vm.onOpenVoiceInputSheet()
        vm.onApplyVoiceCommand(state.parseVoice("ガブリアス 地震 アシレーヌ H32"), true)
        val previous = state
        vm.onBeginVoiceEdit()
        val failed = VoiceSegments(state.voiceDraftFor(null))
        assertFalse(failed.resolve("", listOf("ボーマンダ"), null).autoApply)
        assertEquals(previous, state)
        vm.onBeginVoiceEdit()
        val targeted = VoiceSegments(state.voiceDraftFor(VoiceTarget.DEFENSE))
        val change = targeted.resolve("", listOf("ボーマンダ"), true, VoiceTarget.DEFENSE)
        assertTrue(change.autoApply)
        vm.onApplyVoiceCommand(requireNotNull(change.best), true)
        assertEquals(previous.attacker, state.attacker)
        assertEquals(previous.selectedMove, state.selectedMove)
        assertEquals("ボーマンダ", state.defender?.species?.nameJa)
    }

    @Test
    fun fullHpSpreadPreviewsBeforeSilenceAndAcceptsAFollowingDefenseAmount() {
        vm.onOpenVoiceInputSheet()
        val initial = state
        val line = "ガブリアス A182 地震 アシレーヌ H32"
        val preview = requireNotNull(state.voicePreviewResult(state.parseVoice(line)))
        assertEquals(187, preview.damageResult?.defenderMaxHp)
        assertEquals(initial, state)
        val session = VoiceSegments(state)
        val decision = session.resolve("", listOf(line), null)
        assertTrue(decision.autoApply)
        vm.onApplyVoiceCommand(requireNotNull(decision.best), keepListening = true)
        assertEquals(preview.damageResult?.defenderMaxHp, state.damageResult?.defenderMaxHp)
        val extra = session.resolve("", listOf("20"), null)
        assertTrue(extra.autoApply)
        vm.onApplyVoiceCommand(requireNotNull(extra.best), keepListening = true)
        assertEquals(187, state.damageResult?.defenderMaxHp)
        assertEquals(20, state.defender?.spread?.def)
    }

    @Test
    fun continuousSegmentsJoinSplitWordsAndKeepChangesBeforeRecomposition() {
        vm.onOpenVoiceInputSheet()
        val session = VoiceSegments(state)
        var prefix = ""
        fun receive(text: String): Boolean {
            val decision = session.resolve(prefix, listOf(text), null)
            if (decision.autoApply) {
                vm.onApplyVoiceCommand(requireNotNull(decision.best), keepListening = true)
                prefix = ""
            } else prefix = decision.best?.rawText ?: "$prefix $text".trim()
            return decision.autoApply
        }
        assertFalse(receive("ガブリアス A"))
        assertFalse(receive("182 地震 アシ"))
        assertTrue(receive("レーヌ"))
        assertEquals(182, state.liveVoiceInput?.attackerActualStats?.get(StatType.ATK))
        assertTrue(receive("H32"))
        assertTrue(receive("20"))
        assertEquals(187, state.damageResult?.defenderMaxHp)
        assertEquals(20, state.defender?.spread?.def)
        assertFalse(receive("攻撃"))
        assertTrue(receive("鉢巻"))
        assertEquals("choice_band", state.attacker?.itemId)
        assertNull(state.defender?.itemId)
    }

    @Test
    fun segmentedVoiceCalculatesOnFinalsAndKeepsTheActiveSide() {
        val original = state
        vm.onOpenVoiceInputSheet()
        var draft = state.parseVoice("ガブリアス")
        draft = state.completeVoice(draft, "A182", VoiceFieldNeeded.MOVE)
        assertEquals(182, draft.attackerActualStats[StatType.ATK])
        draft = state.completeVoice(draft, "地震", VoiceFieldNeeded.MOVE)
        assertFalse(state.chooseVoiceCommand(listOf(draft)).autoApply)
        assertEquals(original.damageResult, state.damageResult)
        draft = state.completeVoice(draft, "アシレーヌ", VoiceFieldNeeded.DEFENDER)
        assertTrue(state.chooseVoiceCommand(listOf(draft)).autoApply)
        vm.onApplyVoiceCommand(draft, keepListening = true)
        assertTrue(state.isVoiceInputSheetOpen)
        val first = requireNotNull(state.damageResult)
        assertEquals(155, first.defenderMaxHp)
        fun add(text: String) {
            val next = state.parseVoice(text)
            assertTrue(text, state.chooseVoiceCommand(listOf(next)).autoApply)
            vm.onApplyVoiceCommand(next, keepListening = true)
        }
        add("H32")
        assertEquals(187, state.damageResult?.defenderMaxHp)
        assertTrue(requireNotNull(state.damageResult).maxPercent < first.maxPercent)
        assertEquals(20, state.parseVoice("二十").defense.sp[StatType.DEF])
        add("B20")
        assertEquals(20, state.defender?.spread?.def)
        assertTrue(requireNotNull(state.damageResult).maxDamage < first.maxDamage)
        add("攻撃 鉢巻")
        assertEquals("choice_band", state.attacker?.itemId)
        assertNull(state.defender?.itemId)
        add("急所")
        assertTrue(state.field.isCriticalHit)
        assertTrue(state.timelineSteps.isEmpty())
        vm.onDismissVoiceInputSheet()
        assertNull(state.liveVoiceInput)
        vm.onUndoVoiceCommand()
        assertEquals(original.attacker, state.attacker)
        assertEquals(original.defender, state.defender)
        assertEquals(original.field, state.field)
        assertFalse(state.isVoiceInputSheetOpen)
    }

    @Test
    fun segmentedOptionsBeforeMoveDoNotAdvanceToDefensePrematurely() {
        val start = state.parseVoice("ガブ")
        val equipped = state.completeVoice(start, "鉢巻", VoiceFieldNeeded.MOVE)
        val draft = state.completeVoice(equipped, "A182 地震", VoiceFieldNeeded.MOVE)
        assertEquals("choice_band", draft.attack.item?.id)
        assertEquals(182, draft.attackerActualStats[StatType.ATK])
        val final = state.completeVoice(draft, "アシレ H32", VoiceFieldNeeded.DEFENDER)
        assertTrue(final.endsOnDefense)
        assertEquals(32, final.defense.sp[StatType.HP])
        assertTrue(state.chooseVoiceCommand(listOf(final)).autoApply)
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
        vm.onOpenVoiceInputSheet(followUp = true)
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
    fun voiceCannotOpenOrOverwriteInputsDuringQueueEdit() {
        val command = state.parseVoice("ガブリアス じしん アシレーヌ")
        vm.onAddCurrentToQueue()
        vm.startEdit(attacks.single().id)
        val editing = state
        assertTrue(editing.queueEdit != null)
        vm.onOpenVoiceInputSheet()
        assertFalse(state.isVoiceInputSheetOpen)
        assertEquals("", vm.onApplyVoiceCommand(command, true))
        assertEquals(editing, state)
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
