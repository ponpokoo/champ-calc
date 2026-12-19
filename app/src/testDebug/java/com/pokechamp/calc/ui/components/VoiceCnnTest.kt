package com.pokechamp.calc.ui.components

import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.data.voice.VoiceCnn
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.VoiceSegments
import com.pokechamp.calc.ui.calc.VoiceTarget
import com.pokechamp.calc.ui.calc.parseVoice
import com.pokechamp.calc.ui.calc.VoiceDecision
import com.pokechamp.calc.domain.model.StatType
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VoiceCnnTest {
    @Test fun postposedMegaUsesTheCurrentSpeciesAndPreservesLongerWords() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        fun decide(line: String) = VoiceSegments(state).resolve("", listOf(line), null)
        for (name in listOf("ボーマンダ メガ", "ボーマンダメガ", "メガボーマンダ")) {
            val result = decide("$name すてみタックル ガブリアス")
            assertTrue(name, result.autoApply)
            assertEquals("メガボーマンダ", result.best?.attackerSpecies?.nameJa)
            assertNull(result.best?.attack?.item)
        }
        assertEquals("メガボーマンダ", decide("ガブリアス 地震 ボーマンダ メガ").best?.defenderSpecies?.nameJa)
        val ambiguous = decide("リザードン メガ すてみタックル ガブリアス")
        assertFalse(ambiguous.autoApply)
        val options = ambiguous.best!!.alternatives
        assertEquals(setOf("メガリザードンX","メガリザードンY"), options.map { state.parseVoice(it).attackerSpecies?.nameJa }.toSet())
        assertFalse(decide("ボーマンダ メガ メガ 地震 ガブリアス").autoApply)
        assertEquals("choice_specs", state.parseVoice("ボーマンダ メガネ").attack.item?.id)
        assertEquals("メガホーン", state.parseVoice("ボーマンダ メガホーン").move?.nameJa)
        assertEquals("メガボーマンダ", state.parseVoice("ガブリアス メガボーマンダ").defenderSpecies?.nameJa)
    }

    @Test fun voiceEndingsAndCnnChoicesDoNotGuessFormsOrNumbers() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        for (input in listOf("レイビー", "冷ビー", "鉢巻き", "八巻き")) {
            val parsed = state.parseVoice(input)
            assertTrue(input, parsed.warnings.isEmpty())
            if (input.endsWith("ー")) assertEquals("れいとうビーム", parsed.move?.nameJa)
            else assertEquals("choice_band", parsed.attack.item?.id)
        }
        for ((raw, option) in listOf("メカボマンダ" to "メガボーマンダ", "エートビーム" to "れいとうビーム",
            "メカボマンダ A182 地震 ガブリアス" to "メガボーマンダ A182 地震 ガブリアス")) {
            val batch = repairCandidates("", listOf(raw)) { repairWords(state, it, cnn) }
            val result = VoiceSegments(state).resolve("", batch.answers, null)
            assertFalse(result.autoApply)
            assertTrue(raw, batch.hasChoices(result))
            assertEquals(raw, batch.answers.single())
            assertEquals(listOf(option), batch.fixes.single()?.alternatives)
        }
        assertNull(repairWords(state, "ボーマンダ", cnn))
    }

    @Test fun laterRecognitionCanRecoverDefenderWithoutCreatingTerrain() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        val answers = listOf("グリグラス", "ブリージュラス", "グリジラス").map {
            "メタグロス 意地っ張り 地震 $it H 32"
        }
        val batch = repairCandidates("", answers) { repairWords(state, it, cnn) }
        val result = VoiceSegments(state).resolve("", batch.answers, null)
        assertTrue(batch.answers.toString(), result.autoApply)
        assertEquals(1, result.sourceIndex)
        assertEquals("ブリジュラス", result.best?.defenderSpecies?.nameJa)
        assertNull(result.best?.field?.terrain)
        assertTrue(result.withRepair(batch.chosen(result)).best!!.corrections.any { "ブリージュラス" in it })
        for (name in listOf("ダグラス", "グリグラス", "グラスター", "ダミスト", "ダエレキ", "ダサイコ")) {
            val parsed = state.parseVoice(name)
            assertNull(name, parsed.field.terrain)
            assertTrue(name, parsed.warnings.isNotEmpty())
        }
        val pair = listOf("メガボーマンダ", "ボーマンダ").map { "$it 地震 ガブリアス" }
        assertFalse(VoiceSegments(state).resolve("", pair, null).autoApply)
    }

    @Test fun candidateRepairsRespectEachDraftAndStopAtFive() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        val draft = "レジアイス ふぶき メガボー"
        val batch = repairCandidates(draft, listOf("不明", "ワンダ H 32", "不明", "不明", "不明", "除外")) {
            check("除外" !in it)
            repairWords(state, it, cnn)
        }
        assertEquals(setOf(1), batch.includesDraft)
        val result = VoiceSegments(state).resolve(draft, batch.answers, null, includesDraft = batch.includesDraft)
        assertTrue(result.autoApply)
        assertEquals("レジアイス ふぶき メガボーマンダ H 32", result.best?.rawText)
        assertEquals(1, result.sourceIndex)
    }

    @Test fun hintsMatchRoleAndPrioritizeMovesWhenOnlyMoveMissing() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        val names = state.recognitionHints(null, null)
        assertTrue(names.containsAll(listOf("メガガブリアスZ", "メガボーマンダ", "メガメタグロス", "ブリジュラス")))
        assertEquals(names.distinct(), names)
        val field = state.recognitionHints(VoiceTarget.FIELD, null)
        assertTrue("ステロ" in field && "ガブリアス" !in field)
        val defense = state.recognitionHints(VoiceTarget.DEFENSE, null)
        assertTrue("特防" in defense && "コメットパンチ" !in defense)
        val moves = state.recognitionHints(null, state.parseVoice("ガブリアス アシレーヌ"))
        assertTrue("じしん" in moves && "アシレーヌ" !in moves)
    }

    @Test fun repairsConditionsAndKeepsUnresolvedWordsForReview() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        fun repair(input: String) = repairWords(state, input, cnn)?.text
        assertEquals("こだわりハチマキ", repair("ハチマギ"))
        assertEquals("ずぶとい", repair("ズブトイイ"))
        assertEquals("ようき", repair("ヨーキ"))
        assertEquals("ガブリアスこだわりハチマキじしんアシレーヌずぶといH32",
            repair("ガブリアスハチマギじしんアシレーヌズブトイイH32"))
        assertEquals("こだわりハチマキ", repair("ハチ マギ"))
        assertEquals("ボーマンダハチマキ", repair("ボーマンタハチマキ"))
        assertEquals("ハチマキアシレーヌ", repair("ハチマキアシ レーム"))
        assertEquals("ガブリアス こだわりハチマキ 地震 アシレーヌ H32",
            repair("ガブリアス ハチマギ 地震 アシ レーム H32"))
        assertEquals("ガブリアス ようき こだわりハチマキ 地震 アシレーヌ ずぶとい H32 20",
            repair("ガブリアス 容器 ハチマギ 地震 アシレーム ズブトイイ H32 20"))
        assertEquals("とつげきチョッキ", repair("突撃チョッキ"))
        assertEquals("アシレーヌ", repair("足レーム"))
        val partial = requireNotNull(repair("ボーマンタ 地震 アシレーム 未知 H32"))
        assertEquals("ボーマンダ 地震 アシレーヌ 未知 H32", partial)
        val decision = VoiceSegments(state).resolve("", listOf(partial), null)
        assertFalse(decision.autoApply)
        assertTrue(decision.best!!.warnings.any { "未知" in it })
        assertNull(repair("ガブリアス 陽気 ハチマギ 眼鏡 地震 アシレーヌ"))
        assertNull(repair("ガブリアス 鉢巻 地震 アシレーヌ 図太い H32 20"))
    }

    @Test fun appliesRepairedConditionsOnlyToSelectedSide() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val session = VoiceSegments(CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true))
        val raw = "ガブリアス 容器 ハチマギ 地震 アシレーム ズブトイイ H32 20"
        val fix = requireNotNull(repairWords(session.state, raw, cnn))
        val decision = session.resolve("", listOf(fix.text), null).withRepair(fix)
        assertTrue(decision.autoApply)
        val command = requireNotNull(decision.best)
        assertEquals("ようき", command.attack.nature?.labelJa)
        assertEquals("choice_band", command.attack.item?.id)
        assertEquals("ずぶとい", command.defense.nature?.labelJa)
        assertEquals(20, command.defense.sp[StatType.DEF])
        val second = requireNotNull(repairWords(session.state, "突撃チョッキ", cnn))
        val change = session.resolve("", listOf(second.text), true, VoiceTarget.DEFENSE)
        assertTrue(change.autoApply)
        val defenseChange = requireNotNull(change.best)
        assertNull(defenseChange.attack.item)
        assertEquals("とつげきチョッキ", defenseChange.defense.item?.nameJa)
        assertEquals("choice_band", session.state.attacker?.itemId)
    }

    private val src = listOf(File("src"), File("app/src")).first { it.resolve("main/assets/data").isDirectory }
    private val cnn = src.resolve("debug/assets/voice/cnn.bin").inputStream().use { VoiceCnn(it) }

    @Test fun matchesOfflineEncoder() {
        for ((query, score) in mapOf("あしれーむ" to .840969f, "あちれーぬ" to .712679f, "あしれーの" to .728225f)) {
            val match = requireNotNull(cnn.search(query, false))
            assertEquals("アシレーヌ", match.name)
            assertEquals(score, match.score, .00001f)
            assertTrue(match.passes)
        }
        assertNull(cnn.search("えいじ32", false))
        assertFalse(requireNotNull(cnn.search("めがるかりおえ", false)).passes)
    }

    @Test fun repairsTwoSoundChangesAndShortNamesWithoutConvertingConversation() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        for (name in listOf("アスレーム", "アシレル", "アスレーノ")) {
            val fix = repairWords(state, "ガブリアス A182 地震 $name H32 20", cnn)
            assertEquals("ガブリアス A182 地震 アシレーヌ H32 20", fix?.text)
        }
        assertEquals("プクリン", repairWords(state, "プクリム", cnn)?.text)
        assertEquals("ボーマンダ", repairWords(state, "ボーマント", cnn)?.text)
        assertEquals("レジアイス ふぶき メガボーマンダ H 32",
            repairWords(state, "レジアイス ふぶき メガボー ワンタ H 32", cnn)?.text)
        for (word in listOf("ちょっと", "ダメージ", "パーセント", "くらいかな")) {
            assertTrue(repairWords(state, word, cnn)?.notes.isNullOrEmpty())
        }
    }

    @Test fun repairsBeforeAllFieldsArePresent() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        fun repair(text: String) = repairWords(state, text, cnn)?.text
        assertEquals("ボーマンダ", repair("ボーマンタ"))
        assertEquals("ボーマンダ 地震", repair("ボーマンタ 地震"))
        assertEquals("レジアイス ふぶき メガボーマンダ", repair("レジアイス ふぶき メガボーマンタ"))
        assertEquals("レジアイス ふぶき メガボーマンダ", repair("レジアイス ふぶき メガ ボーマンタ"))
        assertEquals("レジアイスふぶきメガボーマンダ", repair("レジアイスふぶきメガボーマンタ"))
        assertEquals("ボーマンダじしんアシレーヌ", repair("ボーマンタじしんアシレーム"))
        assertEquals("ガブリアス A182 地震 アシレーヌ H32", repair("ガブリアス A182 地震 アシレーム H32"))
        assertEquals("ボーマンダ 地震 アシレーヌ H32 20", repair("ボーマンタ 地震 アシレーム H32 20"))
        assertEquals("ガブリアス地震メガボーマンダ", repair("ガブリアス地震メガボーマンタ"))
        assertNull(repair("ガブリアス A182 地震 アシレーヌ H32"))
        assertNull(repair("ガブリアス A182 A200 地震 アシレーム H32"))
        assertNull(repair("メガルカリオえ"))
        assertNull(repair("パーセント"))
        assertNull(repair("くらいかな"))
        val forms = state.parseVoice("レジアイス ふぶき メガリザードン")
        assertEquals(2, forms.alternatives.size)
        assertTrue(forms.warnings.isNotEmpty())
        assertEquals("メガリザードンX", state.parseVoice("レジアイス ふぶき メガリザードンX").defenderSpecies?.nameJa)
    }

    @Test fun restoresSpacedNamesWithoutJoiningStatsOrConditions() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        fun fix(text: String) = repairWords(state, text, cnn)
        val input = "レジアイス ふぶき メガボー ワンダ H 32"
        val repaired = requireNotNull(fix(input))
        assertEquals("レジアイス ふぶき メガボーマンダ H 32", repaired.text)
        assertTrue(repaired.notes.single().contains("メガボー ワンダ"))
        val decision = VoiceSegments(state).resolve("", listOf(repaired.text), null)
        assertTrue(decision.autoApply)
        val result = requireNotNull(decision.best)
        assertEquals("メガボーマンダ", result.defenderSpecies?.nameJa)
        assertEquals(32, result.defense.sp[StatType.HP])
        assertNull(result.attack.item)
        assertEquals("レジアイス ふぶき メガボーマンダ H 32 20", fix("レジアイス ふぶき メガ　ボー   ワンダ H 32 20")?.text)
        assertEquals("ボーマンダ 地震 アシレーヌ H32 20", fix("ボー マンタ 地震 アシ レーム H32 20")?.text)
        assertEquals("ガブリアス 地震 アシレーヌ ステロ", fix("ガブリアス 地震 アシ レーム ステロ")?.text)
        assertNull(fix("レジアイス ふぶき メガボー H32 ワンダ"))
        assertNull(fix("レジアイス ふぶき メガボー、ワンダ"))
        assertNull(fix("レジアイス ふぶき メガボー マンダ H 32"))
    }

    @Test fun mergesRecognitionSegmentsWithoutDuplicatingAnEarlierCommand() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        val session = VoiceSegments(state)
        val first = session.resolve("", listOf("レジアイス ふぶき メガボー"), null)
        assertFalse(first.autoApply)
        val draft = requireNotNull(first.best).rawText
        val answer = "ワンダ H 32 20"
        val fix = requireNotNull(repairAnswer(draft, answer) { repairWords(state, it, cnn) })
        assertTrue(fix.includesDraft)
        val decision = session.resolve(draft, listOf(fix.text), null,
            includesDraft = setOf(0)).withRepair(fix)
        assertTrue(decision.autoApply)
        val command = requireNotNull(decision.best)
        assertEquals("レジアイス ふぶき メガボーマンダ H 32 20", command.rawText)
        assertEquals(32, command.defense.sp[StatType.HP])
        assertEquals(20, command.defense.sp[StatType.SPD])
    }

    @Test fun segmentedVoiceCommitsOnlyCompleteAllowedCommand() = runBlocking {
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(src.resolve("main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        val session = VoiceSegments(state)
        fun say(prefix: String, text: String, target: VoiceTarget? = null): VoiceDecision {
            val fix = repairWords(session.state, text, cnn)
            return session.resolve(prefix, listOf(fix?.text ?: text), null, target).withRepair(fix)
        }
        val first = say("", "ボーマンタ")
        assertFalse(first.autoApply)
        assertEquals("ボーマンダ", first.best?.attackerSpecies?.nameJa)
        val second = say(first.best!!.rawText, "地震")
        assertFalse(second.autoApply)
        val last = say(second.best!!.rawText, "メガボーマンタ")
        assertTrue(last.autoApply)
        assertEquals("メガボーマンダ", last.best?.defenderSpecies?.nameJa)
        assertTrue(last.best!!.corrections.any { it.contains("メガボーマンタ") })
        assertFalse(say("", "ボーマンタ", VoiceTarget.FIELD).autoApply)
    }
}
