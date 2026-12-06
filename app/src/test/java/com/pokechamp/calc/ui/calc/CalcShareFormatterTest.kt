package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.engine.SingleFixedEventCalculator
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.TimelineStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CalcShareFormatterTest {
    @Test
    fun singleShareAndSavedHistoryUseTheSameFixedEventResult() {
        val side = BattleSide(
            PokemonSpecies(
                id = "test", dexNumber = 1, baseSpeciesId = "test",
                nameJa = "テスト", nameEn = "Test", types = listOf(PokemonType.NORMAL),
                baseStats = BaseStats(100, 100, 100, 100, 100, 100),
                weightKg = 10.0, abilityIds = emptyList()
            )
        )
        val move = MoveData(
            id = "tackle", nameJa = "たいあたり", nameEn = "Tackle",
            type = PokemonType.NORMAL, category = MoveCategory.PHYSICAL, basePower = 40
        )
        val field = FieldState()
        val hp = DefenderHpInput()
        val base = DamageCalculator.calculate(side, side, move, field, hp)
        val liveId = "live"
        val steps = listOf(
            TimelineStep.FixedEvent("fixed1", true, "固定ダメージ", FixedEventType.CUSTOM_FLAT, customValue = 80),
            TimelineStep.FixedEvent("fixed2", true, "固定ダメージ", FixedEventType.CUSTOM_FLAT, customValue = 80),
            TimelineStep.AttackSnapshot(liveId, true, move.nameJa, side, move, field)
        )
        val summary = checkNotNull(
            SingleFixedEventCalculator.calculateFromTimeline(side, side, move, field, hp, base, steps, liveId)
        )
        assertEquals(KoVerdict.GUARANTEED_KO, summary.koVerdict)
        val raw = CalcShareFormatter.buildSingleShareText(
            side, side, move, field, hp.percent, base, emptyList(), emptyList()
        )
        assertTrue(raw.endsWith(base.koSummaryJa))
        assertTrue(raw.contains(": ${base.minDamage}〜${base.maxDamage}"))

        val share = CalcShareFormatter.buildSingleShareText(
            side, side, move, field, hp.percent, base, emptyList(), emptyList(), summary
        )
        val saved = CalcShareFormatter.buildSingleSavedEntity(
            side, side, move, field, hp, base, emptyList(), emptyList(),
            singleFixedSummary = summary, fixedEventTimelineSteps = steps
        )
        assertEquals(share, saved.shareTextJa)
        assertTrue(share.contains("[固定ダメージ×2]"))
        val percents = String.format(Locale.JAPAN, "%.1f%%〜%.1f%%", saved.minPercent, saved.maxPercent)
        assertTrue(share.endsWith(": ${saved.minDamage}〜${saved.maxDamage} ($percents) 確定1発"))
    }
}
