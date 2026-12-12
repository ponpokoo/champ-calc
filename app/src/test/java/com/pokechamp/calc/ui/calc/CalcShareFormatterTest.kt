package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveFlags
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatStages
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CalcShareFormatterTest {
    private val side = BattleSide(
        PokemonSpecies(
            id = "test", dexNumber = 1, baseSpeciesId = "test",
            nameJa = "テスト", nameEn = "Test", types = listOf(PokemonType.NORMAL),
            baseStats = BaseStats(100, 100, 100, 100, 100, 100),
            weightKg = 10.0, abilityIds = emptyList()
        )
    )

    @Test
    fun singleShareAndSavedHistoryUseTheSameFixedEventResult() {
        val move = MoveData(
            id = "tackle", nameJa = "たいあたり", nameEn = "Tackle",
            type = PokemonType.NORMAL, category = MoveCategory.PHYSICAL, basePower = 40
        )
        val field = FieldState()
        val hp = DefenderHpInput()
        val base = DamageCalculator.calculate(side, side, move, field, hp)
        val steps = listOf(
            TimelineStep.FixedEvent("fixed1", true, "固定ダメージ", FixedEventType.CUSTOM_FLAT, customValue = 80),
            TimelineStep.FixedEvent("fixed2", true, "固定ダメージ", FixedEventType.CUSTOM_FLAT, customValue = 80)
        )
        val result = DamageCalculator.calculate(side, side, move, field, hp, fixedSteps = steps)
        assertEquals(KoVerdict.GUARANTEED_KO, result.koVerdict)
        val raw = CalcShareFormatter.buildSingleShareText(
            side, side, move, field, hp.percent, base, emptyList(), emptyList()
        )
        assertTrue(raw.endsWith(base.koSummaryJa))
        assertTrue(raw.contains(": ${base.minDamage}〜${base.maxDamage}"))

        val share = CalcShareFormatter.buildSingleShareText(
            side, side, move, field, hp.percent, result, emptyList(), emptyList()
        )
        val saved = CalcHistoryEntryBuilder.buildSingleSavedEntity(
            side, side, move, field, hp, result, emptyList(), emptyList(), fixedEventTimelineSteps = steps
        )
        assertEquals(share, saved.shareTextJa)
        assertTrue(share.contains("[固定ダメージ×2]"))
        val percents = String.format(Locale.JAPAN, "%.1f%%〜%.1f%%", saved.minPercent, saved.maxPercent)
        assertTrue(share.endsWith(": ${saved.minDamage}〜${saved.maxDamage} ($percents) 確定1発"))
    }

    @Test
    fun savedSpreadsAndStageTagsKeepTheirDisplayedSidesAndResolvedCategory() {
        val attacker = side.copy(
            spread = StatSpread(atk = 20, def = 7, spa = 4),
            stages = StatStages(atk = 1, def = 2, spa = -1)
        )
        val defender = side.copy(
            spread = StatSpread(hp = 5, atk = 32, def = 6, spd = 11),
            stages = StatStages(atk = 2, def = -1, spd = 2)
        )
        val physical = MoveData(
            id = "tackle", nameJa = "たいあたり", nameEn = "Tackle",
            type = PokemonType.NORMAL, category = MoveCategory.PHYSICAL, basePower = 40
        )
        val special = physical.copy(id = "swift", category = MoveCategory.SPECIAL)

        fun checkSummary(move: MoveData, spread: String, stages: String) {
            val result = DamageCalculator.calculate(attacker, defender, move)
            val entry = CalcHistoryEntryBuilder.buildSingleSavedEntity(
                attacker, defender, move, FieldState(), DefenderHpInput(), result, emptyList(), emptyList()
            )
            assertEquals(move.id, spread, entry.spreadSummaryJa)
            assertEquals(move.id, stages, entry.conditionsSummaryJa)
            assertTrue(move.id, entry.shareTextJa.contains("[$stages]"))
        }

        checkSummary(physical, "A20 → H5/B6", "攻撃A+1・防御B-1")
        checkSummary(special, "C4 → H5/D11", "攻撃C-1・防御D+2")
        checkSummary(physical.copy(specialRule = MoveSpecialRule.BODY_PRESS), "B7 → H5/B6", "攻撃B+2・防御B-1")
        checkSummary(special.copy(specialRule = MoveSpecialRule.PSYSHOCK), "C4 → H5/B6", "攻撃C-1・防御B-1")
        // Foul Play still displays the attacker's spread and stage, even though damage uses the defender's.
        checkSummary(physical.copy(specialRule = MoveSpecialRule.FOUL_PLAY), "A20 → H5/B6", "攻撃A+1・防御B-1")
        checkSummary(special.copy(id = "shell_side_arm"), "A20 → H5/B6", "攻撃A+1・防御B-1")
    }

    @Test
    fun savedMoveTypeFollowsWeatherAndGroundedTerrain() {
        val weatherBall = MoveData(
            id = "weather_ball", nameJa = "ウェザーボール", nameEn = "Weather Ball",
            type = PokemonType.NORMAL, category = MoveCategory.SPECIAL, basePower = 50,
            specialRule = MoveSpecialRule.WEATHER_BALL
        )
        val terrainPulse = MoveData(
            id = "terrain_pulse", nameJa = "だいちのはどう", nameEn = "Terrain Pulse",
            type = PokemonType.NORMAL, category = MoveCategory.SPECIAL, basePower = 50,
            specialRule = MoveSpecialRule.TERRAIN_PULSE
        )
        val grassy = FieldState(terrain = Terrain.GRASSY)

        assertSavedType(weatherBall, FieldState(weather = Weather.SUN), PokemonType.FIRE)
        assertSavedType(weatherBall, FieldState(weather = Weather.RAIN), PokemonType.WATER)
        assertSavedType(weatherBall, FieldState(), PokemonType.NORMAL)
        assertSavedType(terrainPulse, grassy, PokemonType.GRASS)
        assertSavedType(terrainPulse, grassy, PokemonType.NORMAL, side.copy(isGroundedOverride = false))
        assertSavedType(terrainPulse, FieldState(), PokemonType.NORMAL)
    }

    @Test
    fun savedMoveTypeFollowsTypeChangingAbilities() {
        val hyperVoice = MoveData(
            id = "hyper_voice", nameJa = "ハイパーボイス", nameEn = "Hyper Voice",
            type = PokemonType.NORMAL, category = MoveCategory.SPECIAL, basePower = 90,
            flags = MoveFlags(isSound = true)
        )
        val pixilate = side.copy(abilityId = BattleIds.PIXILATE)

        assertSavedType(hyperVoice, FieldState(), PokemonType.FAIRY, pixilate)
        assertSavedType(hyperVoice, FieldState(), PokemonType.NORMAL, pixilate.copy(abilityActive = false))
        assertSavedType(hyperVoice, FieldState(), PokemonType.WATER, side.copy(abilityId = BattleIds.LIQUID_VOICE))
    }

    private fun assertSavedType(
        move: MoveData,
        field: FieldState,
        expected: PokemonType,
        attacker: BattleSide = side
    ) {
        val hp = DefenderHpInput()
        val result = DamageCalculator.calculate(attacker, side, move, field, hp)
        val saved = CalcHistoryEntryBuilder.buildSingleSavedEntity(
            attacker, side, move, field, hp, result, emptyList(), emptyList()
        )
        assertEquals(expected, result.effectiveMoveType)
        assertEquals(expected.name, saved.moveTypeName)
    }
}
