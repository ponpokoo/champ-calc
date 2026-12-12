package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.data.local.CalcHistorySnapshotCodec
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import java.util.Locale

internal object CalcHistoryEntryBuilder {
    fun buildSingleSavedEntity(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        defenderHpInput: DefenderHpInput,
        result: DamageResult,
        allAbilities: List<AbilityData>,
        allItems: List<ItemData>,
        singleFixedEvents: Set<FixedEventType> = emptySet(),
        fixedEventTimelineSteps: List<TimelineStep> = emptyList()
    ): SavedCalcResultEntity {
        val text = CalcShareFormatter.formatSingle(
            attacker, defender, move, field, defenderHpInput.percent, result, allAbilities, allItems
        )
        val snapshotJson = CalcHistorySnapshotCodec.encode(
            CalcHistorySnapshotCodec.fromSingle(
                attacker = attacker,
                defender = defender,
                move = move,
                field = field,
                defenderHpInput = defenderHpInput,
                singleFixedEvents = singleFixedEvents,
                timelineSteps = fixedEventTimelineSteps
            )
        )
        return SavedCalcResultEntity(
            titleJa = "${attacker.species.nameJa} → ${defender.species.nameJa} (${move.nameJa})",
            attackerSpeciesId = attacker.species.id,
            attackerNameJa = attacker.species.nameJa,
            attackerIsMega = attacker.gimmick is GimmickState.MegaEvolved || attacker.species.isMega,
            defenderSpeciesId = defender.species.id,
            defenderNameJa = defender.species.nameJa,
            defenderIsMega = defender.gimmick is GimmickState.MegaEvolved || defender.species.isMega,
            moveId = move.id,
            moveNameJa = move.nameJa,
            moveTypeName = result.effectiveMoveType.name,
            battleFormat = field.format.name,
            defenderStartHpPercent = defenderHpInput.percent,
            minDamage = result.minDamage,
            maxDamage = result.maxDamage,
            defenderMaxHp = result.defenderMaxHp,
            minPercent = result.minPercent,
            maxPercent = result.maxPercent,
            koSummaryJa = result.koSummaryJa,
            koVerdictName = result.koVerdict.name,
            hitsToKoMax = result.hitsToKoMax,
            spreadSummaryJa = text.spreadSummary,
            conditionsSummaryJa = text.conditionsSummary,
            shareTextJa = text.shareText,
            isTimeline = false,
            timelineStepCount = 0,
            calcSnapshotJson = snapshotJson
        )
    }

    fun buildTimelineSavedEntity(
        fallbackAttacker: BattleSide,
        defender: BattleSide,
        fallbackMove: MoveData,
        field: FieldState,
        defenderHpInput: DefenderHpInput,
        steps: List<TimelineStep>,
        result: TimelineResult,
        start: TimelineStart? = null
    ): SavedCalcResultEntity {
        val firstAttack = steps.filterIsInstance<TimelineStep.AttackSnapshot>().firstOrNull { it.isCalculationEnabled }
            ?: steps.filterIsInstance<TimelineStep.AttackSnapshot>().firstOrNull { it.move.isDamageCalculable }
        val atk = firstAttack?.attacker ?: fallbackAttacker
        val mv = firstAttack?.move ?: fallbackMove
        val enabledSteps = steps.filter { it.isCalculationEnabled }
        val stepSummary = enabledSteps.joinToString(" → ") { step ->
            when (step) {
                is TimelineStep.AttackSnapshot -> step.move.nameJa
                is TimelineStep.FixedEvent -> step.effectiveLabelJa
            }
        }
        val startHp = result.startHpRange.maxHp
        val minDmg = (startHp - result.remainingHpMax).coerceAtLeast(0)
        val maxDmg = (startHp - result.remainingHpMin).coerceAtLeast(0)
        val maxHpD = result.defenderMaxHp.coerceAtLeast(1).toDouble()
        val koSummary = when (result.finalKoVerdict) {
            KoVerdict.GUARANTEED_KO -> "確定"
            KoVerdict.RANDOM_KO -> String.format(Locale.JAPAN, "撃破 %.1f%%", result.finalKoProbability * 100.0)
            KoVerdict.GUARANTEED_SURVIVE -> "残${result.remainingPctMin}〜${result.remainingPctMax}%"
        }
        val startPercent = result.startHpRange.percent
        val shareText = CalcShareFormatter.buildTimelineShareText(defender, steps, startPercent, result)
        val snapshotJson = CalcHistorySnapshotCodec.encode(
            CalcHistorySnapshotCodec.fromTimeline(
                attacker = atk,
                defender = defender,
                move = mv,
                field = field,
                defenderHpInput = defenderHpInput,
                steps = steps,
                start = start
            )
        )
        return SavedCalcResultEntity(
            titleJa = "加算(${enabledSteps.size}) → ${defender.species.nameJa}",
            attackerSpeciesId = atk.species.id,
            attackerNameJa = atk.species.nameJa,
            attackerIsMega = atk.gimmick is GimmickState.MegaEvolved || atk.species.isMega,
            defenderSpeciesId = defender.species.id,
            defenderNameJa = defender.species.nameJa,
            defenderIsMega = defender.gimmick is GimmickState.MegaEvolved || defender.species.isMega,
            moveId = mv.id,
            moveNameJa = "加算 (${enabledSteps.size}手順)",
            moveTypeName = mv.type.name,
            battleFormat = field.format.name,
            defenderStartHpPercent = startPercent,
            minDamage = minDmg,
            maxDamage = maxDmg,
            defenderMaxHp = result.defenderMaxHp,
            minPercent = (minDmg * 100.0) / maxHpD,
            maxPercent = (maxDmg * 100.0) / maxHpD,
            koSummaryJa = koSummary,
            koVerdictName = result.finalKoVerdict.name,
            hitsToKoMax = 0,
            spreadSummaryJa = CalcShareFormatter.formatTimelineSpread(defender),
            conditionsSummaryJa = stepSummary,
            shareTextJa = shareText,
            isTimeline = true,
            timelineStepCount = enabledSteps.size,
            calcSnapshotJson = snapshotJson
        )
    }
}
