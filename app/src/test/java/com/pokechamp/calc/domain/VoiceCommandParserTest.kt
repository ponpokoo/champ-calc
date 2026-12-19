package com.pokechamp.calc.domain

import com.pokechamp.calc.domain.engine.VoiceCommandParser
import com.pokechamp.calc.domain.engine.VoiceSwitch
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.FormType
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    private val garchomp = PokemonSpecies(
        id = "garchomp",
        dexNumber = 445,
        baseSpeciesId = "garchomp",
        nameJa = "ガブリアス",
        nameEn = "Garchomp",
        types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
        baseStats = BaseStats(108, 130, 95, 80, 85, 102),
        weightKg = 95.0,
        abilityIds = listOf("rough_skin"),
        searchKeys = listOf("がぶりあす", "ガブリアス", "がぶ", "ガブ", "garchomp")
    )

    private val megaGarchomp = PokemonSpecies(
        id = "garchomp_mega",
        dexNumber = 445,
        baseSpeciesId = "garchomp",
        formType = FormType.MEGA,
        nameJa = "メガガブリアス",
        nameEn = "Mega Garchomp",
        types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
        baseStats = BaseStats(108, 170, 115, 120, 95, 92),
        weightKg = 95.0,
        abilityIds = listOf("sand_force"),
        searchKeys = listOf("めががぶりあす", "メガガブリアス", "mega garchomp")
    )

    private val heatran = PokemonSpecies(
        id = "heatran",
        dexNumber = 485,
        baseSpeciesId = "heatran",
        nameJa = "ヒードラン",
        nameEn = "Heatran",
        types = listOf(PokemonType.FIRE, PokemonType.STEEL),
        baseStats = BaseStats(91, 90, 106, 130, 106, 77),
        weightKg = 430.0,
        abilityIds = listOf("flash_fire"),
        searchKeys = listOf("ひーどらん", "ヒードラン", "ドラン", "heatran")
    )

    private val earthquake = MoveData(
        id = "earthquake",
        nameJa = "じしん",
        nameEn = "Earthquake",
        type = PokemonType.GROUND,
        category = MoveCategory.PHYSICAL,
        basePower = 100,
        accuracy = 100,
        searchKeys = listOf("じしん", "ジシン", "地震", "earthquake")
    )

    private val earthPower = MoveData(
        id = "earth_power",
        nameJa = "だいちのちから",
        nameEn = "Earth Power",
        type = PokemonType.GROUND,
        category = MoveCategory.SPECIAL,
        basePower = 90,
        accuracy = 100,
        searchKeys = listOf("だいちのちから", "だいち", "大地", "earth power")
    )

    private val speciesList = listOf(garchomp, megaGarchomp, heatran)
    private val movesList = listOf(earthquake, earthPower)

    @Test
    fun parsesFullSingleUtterance_withoutSpaces_andFullwidthPercent() {
        val result = VoiceCommandParser.parse(
            rawText = "ガブリアスA182地震 ヒードランHP100％",
            speciesList = speciesList,
            movesList = movesList
        )

        assertFalse(result.isEmpty)
        assertEquals("garchomp", result.attackerSpecies?.id)
        assertEquals(mapOf(StatType.ATK to 182), result.attackerActualStats)
        assertEquals("earthquake", result.move?.id)
        assertEquals("heatran", result.defenderSpecies?.id)
        assertTrue(result.defenderActualStats.isEmpty())
        assertEquals(100, result.defenderHpPercent)
        assertEquals("ガブリアス A182 じしん → ヒードラン HP100%", result.toSummaryJa())
    }

    @Test
    fun parsesFullUtterance_withSpacesAndMultipleDefenderStats() {
        val result = VoiceCommandParser.parse(
            rawText = "ガブリアス A 182 じしん ヒードラン H198 B126 HP80パーセント",
            speciesList = speciesList,
            movesList = movesList
        )

        assertEquals("garchomp", result.attackerSpecies?.id)
        assertEquals(mapOf(StatType.ATK to 182), result.attackerActualStats)
        assertEquals("earthquake", result.move?.id)
        assertEquals("heatran", result.defenderSpecies?.id)
        assertEquals(mapOf(StatType.HP to 198, StatType.DEF to 126), result.defenderActualStats)
        assertEquals(80, result.defenderHpPercent)
    }

    @Test
    fun prefersLongestSpeciesMatch_forMegaForm() {
        val result = VoiceCommandParser.parse(
            rawText = "メガガブリアスA222地震 ヒードランHP75%",
            speciesList = speciesList,
            movesList = movesList
        )

        assertEquals("garchomp_mega", result.attackerSpecies?.id)
        assertEquals(mapOf(StatType.ATK to 222), result.attackerActualStats)
        assertEquals("earthquake", result.move?.id)
        assertEquals("heatran", result.defenderSpecies?.id)
        assertEquals(75, result.defenderHpPercent)
    }

    @Test
    fun parsesAttackerOnlyUtterance() {
        val result = VoiceCommandParser.parse(
            rawText = "ガブリアスA182地震",
            speciesList = speciesList,
            movesList = movesList
        )

        assertEquals("garchomp", result.attackerSpecies?.id)
        assertEquals(mapOf(StatType.ATK to 182), result.attackerActualStats)
        assertEquals("earthquake", result.move?.id)
        assertNull(result.defenderSpecies)
        assertNull(result.defenderHpPercent)
    }

    @Test
    fun parsesDefenderOnlyUtterance_withExplicitPrefix() {
        val result = VoiceCommandParser.parse(
            rawText = "防御 ヒードラン H198 HP50%",
            speciesList = speciesList,
            movesList = movesList
        )

        assertNull(result.attackerSpecies)
        assertEquals("heatran", result.defenderSpecies?.id)
        assertEquals(mapOf(StatType.HP to 198), result.defenderActualStats)
        assertEquals(50, result.defenderHpPercent)
    }

    @Test
    fun parseBest_picksCandidateWithMoreMatchedFields() {
        val best = VoiceCommandParser.parseBest(
            candidates = listOf(
                "ガブリアス A182 自信 ヒードラン HP100%",
                "ガブリアス A182 地震 ヒードラン HP100%"
            ),
            speciesList = speciesList,
            movesList = movesList
        )

        assertNotNull(best)
        assertEquals("garchomp", best?.attackerSpecies?.id)
        assertEquals("earthquake", best?.move?.id)
        assertEquals("heatran", best?.defenderSpecies?.id)
        assertEquals(100, best?.defenderHpPercent)
    }

    @Test
    fun indexedParserReadsCurrentTextAndKeepsCandidateOrderOnTies() {
        val parser = VoiceCommandParser.IndexedParser(speciesList, movesList)
        assertTrue(parser.parse(" ").isEmpty)

        val original = "ガブリアスA182地震"
        val edited = "ガブリアスA190地震"
        assertEquals(182, parser.parse(original).attackerActualStats[StatType.ATK])
        assertEquals(190, parser.parse(edited).attackerActualStats[StatType.ATK])
        assertEquals(edited, parser.parseBest(listOf(" ", edited, original))?.rawText)
        assertNull(parser.parseBest(listOf(" ", "あいうえお")))
    }

    @Test
    fun clampsHpPercentTo1To100_andReturnsEmptyOnUnrecognizedText() {
        val clamped = VoiceCommandParser.parse(
            rawText = "ヒードラン HP150%",
            speciesList = speciesList,
            movesList = movesList
        )
        assertEquals(100, clamped.defenderHpPercent)

        val empty = VoiceCommandParser.parse(
            rawText = "あいうえお",
            speciesList = speciesList,
            movesList = movesList
        )
        assertTrue(empty.isEmpty)
    }

    @Test
    fun fieldAliasesAndNegationWorkInCombinedCommands() {
        val parser = VoiceCommandParser.IndexedParser(speciesList, movesList)
        val command = parser.parse("ガブ地震ドラン 飴 グラス 捨てろ リフレク 光壁")
        assertTrue(command.warnings.toString(), command.warnings.isEmpty())
        assertEquals(Weather.RAIN, command.field.weather)
        assertEquals(Terrain.GRASSY, command.field.terrain)
        assertEquals(mapOf(VoiceSwitch.ROCK to true, VoiceSwitch.REFLECT to true, VoiceSwitch.LIGHT to true),
            command.field.switches)
        for (name in listOf("エレキ", "グラス", "サイコ", "ミストフィールド")) {
            val off = parser.parse("$name 無し 雨なし 捨てろなし 光壁なし リフレクなし")
            assertTrue(off.warnings.toString(), off.warnings.isEmpty())
            assertEquals(Terrain.NONE, off.field.terrain)
            assertEquals(Weather.NONE, off.field.weather)
            assertEquals(3, off.field.switches.size)
            assertTrue(off.field.switches.values.none { it })
        }
    }

    @Test
    fun fuzzyFieldMatchingKeepsNegationAndRejectsUncertainCommands() {
        val parser = VoiceCommandParser.IndexedParser(speciesList, movesList)
        val on = parser.parseField("リフレクタ オーロラベイル グラスフィルド")
        assertTrue(on.warnings.toString(), on.warnings.isEmpty())
        assertEquals(Terrain.GRASSY, on.field.terrain)
        assertEquals(true, on.field.switches[VoiceSwitch.REFLECT])
        assertEquals(true, on.field.switches[VoiceSwitch.VEIL])
        assertEquals(false, parser.parseField("リフレ クタ 無し").field.switches[VoiceSwitch.REFLECT])
        assertEquals(false, parser.parseField("ステロなし").field.switches[VoiceSwitch.ROCK])
        assertEquals(false, parser.parseField("スデロなし").field.switches[VoiceSwitch.ROCK])
        assertTrue(parser.parse("リフレクタ").warnings.isNotEmpty())
        assertEquals(false, parser.parseField("雨 リフレクタ なし").field.switches[VoiceSwitch.REFLECT])
        for (text in listOf("雨 晴れ", "リフレクタ なし あり", "サイコショック", "ミス", "ステロな", "リフレクな", "なし")) {
            assertTrue(text, parser.parseField(text).warnings.isNotEmpty())
        }
    }

    @Test
    fun fullCommandsKeepNaturesAndStagesWhenMoveComesLast() {
        val parser = VoiceCommandParser.IndexedParser(speciesList, movesList)
        for (text in listOf(
            "ガブリアス ようき A+2 じしん ヒードラン ずぶとい B-1",
            "ようき ガブリアス A+2 相手 ずぶとい ヒードラン B-1 じしん",
            "ガブリアス じしん A+2 ようき ヒードラン B-1 ずぶとい"
        )) {
            val command = parser.parse(text)
            assertTrue("$text ${command.warnings}", command.warnings.isEmpty())
            assertEquals(garchomp, command.attackerSpecies)
            assertEquals(heatran, command.defenderSpecies)
            assertEquals(earthquake, command.move)
            assertEquals(Nature.JOLLY, command.attack.nature)
            assertEquals(Nature.BOLD, command.defense.nature)
            assertEquals(mapOf(StatType.ATK to 2), command.attack.stages)
            assertEquals(mapOf(StatType.DEF to -1), command.defense.stages)
        }
    }

    @Test
    fun spokenHpAndRankPreserveSignAndPercent() {
        val parser = VoiceCommandParser.IndexedParser(speciesList, movesList)
        for (hp in listOf("エーチ", "エイチピー", "エッチピー")) {
            val command = parser.parse("ガブ Aランクプラス2 地震 ドラン $hp 32 20 Bランクマイナス1")
            assertTrue(command.warnings.toString(), command.warnings.isEmpty())
            assertEquals(2, command.attack.stages[StatType.ATK])
            assertEquals(-1, command.defense.stages[StatType.DEF])
            assertEquals(mapOf(StatType.HP to 32, StatType.DEF to 20), command.defense.sp)
        }
        assertEquals(80, parser.parse("エイチピー80％").defenderHpPercent)
        assertTrue(parser.parse("Aランクプラス7").warnings.isNotEmpty())
    }

    @Test
    fun distinguishesExplicitUnitsRanksAndPercentages() {
        val parser = VoiceCommandParser.IndexedParser(speciesList, movesList)
        val command = parser.parse("ガ ブのエー百八十二 地 震 ドラン ＨＳＰ３２ ２０ Ｂマイナス一 残り八十％")
        assertTrue(command.warnings.isEmpty())
        assertEquals(182, command.attackerActualStats[StatType.ATK])
        assertEquals(mapOf(StatType.HP to 32, StatType.DEF to 20), command.defense.sp)
        assertEquals(-1, command.defense.stages[StatType.DEF])
        assertEquals(80, command.defenderHpPercent)
        assertEquals(20, parser.parse("実数値B20").attackerActualStats[StatType.DEF])
        assertTrue(parser.parse("防御H32 20").warnings.isNotEmpty())
        assertEquals(20, parser.parse("防御H32 20", earthquake).defense.sp[StatType.DEF])
    }

    @Test
    fun ambiguousShortNamesOfferDistinctFullNames() {
        val other = heatran.copy(searchKeys = heatran.searchKeys + "ガブ")
        val parser = VoiceCommandParser.IndexedParser(listOf(garchomp, other), movesList)
        val ambiguous = parser.parse("ガブ地震")
        assertTrue(ambiguous.warnings.isNotEmpty())
        assertEquals(setOf("garchomp", "heatran"), ambiguous.alternatives.map {
            parser.parse(it).attackerSpecies?.id
        }.toSet())
        assertTrue(parser.parse("ガブリアスの地震").warnings.isEmpty())
    }
}
