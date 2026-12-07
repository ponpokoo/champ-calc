package com.pokechamp.calc.domain

import com.pokechamp.calc.domain.engine.VoiceCommandParser
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.FormType
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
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
}
