package com.pokechamp.calc.ui.calc

import android.content.Context
import android.content.Intent
import com.pokechamp.calc.data.local.CalcHistorySnapshotCodec
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.domain.engine.SingleFixedEventSummary
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.Weather
import java.util.Locale

object CalcShareFormatter {

    fun sharePlainText(context: Context, text: String, chooserTitle: String = "ChampCalc - 計算結果を共有") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    /**
     * Collects all currently active battle conditions (weather, terrain, screens, items,
     * abilities, ranks, crits, burn, spread, ruin abilities) for the fixed-height 24dp
     * condition strip and saved history summary.
     */
    fun buildActiveConditionTags(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        allAbilities: List<AbilityData>,
        allItems: List<ItemData>,
        includeSideEquipment: Boolean = true
    ): List<String> = buildList {
        if (field.weather != Weather.NONE) add(field.weather.labelJa)
        if (field.terrain != Terrain.NONE) add(field.terrain.labelJa)
        if (field.gravity) add("じゅうりょく")
        if (attacker.isGroundedOverride == true) add("攻撃側接地")
        if (defender.isGroundedOverride == true) add("防御側接地")
        if (field.defenderSide.reflect) add("リフレクター")
        if (field.defenderSide.lightScreen) add("ひかりのかべ")
        if (field.defenderSide.auroraVeil) add("オーロラベール")
        if (field.attackerSide.helpingHand) add("てだすけ")
        if (field.defenderSide.friendGuard) add("フレンドガード")
        if (field.format == BattleFormat.DOUBLES) {
            if (field.attackerSide.battery) add("バッテリー")
            if (field.attackerSide.powerSpot) add("パワースポット")
            if (field.attackerSide.steelySpirit) add("はがねのせいしん(味方)")
            if (field.attackerSide.plusMinus) add("プラス/マイナス(味方)")
            if (field.attackerSide.flowerGift) add("フラワーギフト(味方)")
        }
        if (field.isCriticalHit) add("急所")
        if (attacker.status == StatusCondition.BURN) add("攻撃側やけど")
        if (field.format == BattleFormat.DOUBLES && move.isSpread) {
            add(if (field.isSingleTargetOverride) "単体当て" else "範囲0.75x")
        }
        if (field.isProtectActive) add("相手まもる")

        val atkStat = when {
            move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
            move.category == MoveCategory.SPECIAL -> StatType.SPA
            else -> StatType.ATK
        }
        val defStat = when {
            move.specialRule == MoveSpecialRule.PSYSHOCK -> StatType.DEF
            move.category == MoveCategory.SPECIAL -> StatType.SPD
            else -> StatType.DEF
        }
        val atkStage = attacker.stages[atkStat]
        if (atkStage != 0) add("攻撃${atkStat.shortLabel}${formatStage(atkStage)}")
        val defStage = defender.stages[defStat]
        if (defStage != 0) add("防御${defStat.shortLabel}${formatStage(defStage)}")

        if (attacker.isAbilityBoosted && !attacker.abilityId.isNullOrBlank()) {
            allAbilities.firstOrNull { it.id == attacker.abilityId }?.let { add("${it.nameJa}発動") }
        }
        if (defender.isAbilityBoosted && !defender.abilityId.isNullOrBlank()) {
            allAbilities.firstOrNull { it.id == defender.abilityId }?.let { add("防御:${it.nameJa}発動") }
        }
        if (includeSideEquipment) {
            if (attacker.itemActive && !attacker.itemId.isNullOrBlank()) {
                allItems.firstOrNull { it.id == attacker.itemId }?.let { add("攻撃:${it.nameJa}") }
            }
            if (defender.itemActive && !defender.itemId.isNullOrBlank()) {
                allItems.firstOrNull { it.id == defender.itemId }?.let { add("防御:${it.nameJa}") }
            }
            if (attacker.abilityActive && !attacker.abilityId.isNullOrBlank()) {
                allAbilities.firstOrNull { it.id == attacker.abilityId }?.let { add("攻撃特性:${it.nameJa}") }
            }
            if (defender.abilityActive && !defender.abilityId.isNullOrBlank()) {
                allAbilities.firstOrNull { it.id == defender.abilityId }?.let { add("防御特性:${it.nameJa}") }
            }
        }
        if (attacker.customTypes != null) {
            add("攻撃タイプ:${formatEffectiveTypesJa(attacker.effectiveTypes)}")
        }
        if (defender.customTypes != null) {
            add("防御タイプ:${formatEffectiveTypesJa(defender.effectiveTypes)}")
        }
    }

    fun formatEffectiveTypesJa(types: List<PokemonType>): String =
        if (types.isEmpty()) "タイプなし" else types.joinToString("/") { it.labelJa }

    fun buildSingleShareText(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        defenderHpPercent: Int,
        result: DamageResult,
        allAbilities: List<AbilityData>,
        allItems: List<ItemData>,
        singleFixedSummary: SingleFixedEventSummary? = null
    ): String {
        val atkStat = when {
            move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
            move.category == MoveCategory.SPECIAL -> StatType.SPA
            else -> StatType.ATK
        }
        val defStat = when {
            move.specialRule == MoveSpecialRule.PSYSHOCK -> StatType.DEF
            move.category == MoveCategory.SPECIAL -> StatType.SPD
            else -> StatType.DEF
        }
        val atkTag = "${atkStat.shortLabel}${attacker.spread[atkStat]}${natureArrow(attacker.nature.modifierFor(atkStat))}"
        val defTag = "H${defender.spread.hp}/${defStat.shortLabel}${defender.spread[defStat]}${natureArrow(defender.nature.modifierFor(defStat))}"
        val condTags = buildActiveConditionTags(attacker, defender, move, field, allAbilities, allItems) +
            fixedEventConditionTags(singleFixedSummary)
        val condPart = if (condTags.isNotEmpty()) " [${condTags.joinToString("・")}]" else ""
        val hpPart = if (defenderHpPercent < 100) " (開始HP${defenderHpPercent}%)" else ""
        val minDamage = singleFixedSummary?.combinedMinDamage ?: result.minDamage
        val maxDamage = singleFixedSummary?.combinedMaxDamage ?: result.maxDamage
        val minPercent = singleFixedSummary?.combinedMinPercent ?: result.minPercent
        val maxPercent = singleFixedSummary?.combinedMaxPercent ?: result.maxPercent
        val koSummary = singleFixedSummary?.shortVerdictJa ?: result.koSummaryJa
        val pctPart = String.format(Locale.JAPAN, "%.1f%%〜%.1f%%", minPercent, maxPercent)
        return "${attacker.species.nameJa}($atkTag) ${move.nameJa} → ${defender.species.nameJa}($defTag)$hpPart$condPart: $minDamage〜$maxDamage ($pctPart) $koSummary"
    }

    private fun fixedEventConditionTags(summary: SingleFixedEventSummary?): List<String> =
        summary?.appliedEvents.orEmpty()
            .groupingBy { it.labelJa }
            .eachCount()
            .map { (label, count) -> if (count > 1) "${label}×$count" else label }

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
        singleFixedSummary: SingleFixedEventSummary? = null,
        fixedEventTimelineSteps: List<TimelineStep> = emptyList()
    ): SavedCalcResultEntity {
        val atkStat = when {
            move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
            move.category == MoveCategory.SPECIAL -> StatType.SPA
            else -> StatType.ATK
        }
        val defStat = when {
            move.specialRule == MoveSpecialRule.PSYSHOCK -> StatType.DEF
            move.category == MoveCategory.SPECIAL -> StatType.SPD
            else -> StatType.DEF
        }
        val atkTag = "${atkStat.shortLabel}${attacker.spread[atkStat]}${natureArrow(attacker.nature.modifierFor(atkStat))}"
        val defTag = "H${defender.spread.hp}/${defStat.shortLabel}${defender.spread[defStat]}${natureArrow(defender.nature.modifierFor(defStat))}"
        val spreadSummary = "$atkTag → $defTag"

        val condTags = buildActiveConditionTags(attacker, defender, move, field, allAbilities, allItems) +
            fixedEventConditionTags(singleFixedSummary)
        val shareText = buildSingleShareText(
            attacker, defender, move, field, defenderHpInput.percent, result, allAbilities, allItems,
            singleFixedSummary = singleFixedSummary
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
        val effectiveVerdict = singleFixedSummary?.koVerdict ?: result.koVerdict
        val effectiveHitsMax = singleFixedSummary?.hitsToKoMax ?: result.hitsToKoMax
        val effectiveMinDamage = singleFixedSummary?.combinedMinDamage ?: result.minDamage
        val effectiveMaxDamage = singleFixedSummary?.combinedMaxDamage ?: result.maxDamage
        val effectiveMinPercent = singleFixedSummary?.combinedMinPercent ?: result.minPercent
        val effectiveMaxPercent = singleFixedSummary?.combinedMaxPercent ?: result.maxPercent
        val effectiveKoSummary = singleFixedSummary?.shortVerdictJa ?: result.koSummaryJa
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
            minDamage = effectiveMinDamage,
            maxDamage = effectiveMaxDamage,
            defenderMaxHp = result.defenderMaxHp,
            minPercent = effectiveMinPercent,
            maxPercent = effectiveMaxPercent,
            koSummaryJa = effectiveKoSummary,
            koVerdictName = effectiveVerdict.name,
            hitsToKoMax = effectiveHitsMax,
            spreadSummaryJa = spreadSummary,
            conditionsSummaryJa = condTags.joinToString("・"),
            shareTextJa = shareText,
            isTimeline = false,
            timelineStepCount = 0,
            calcSnapshotJson = snapshotJson
        )
    }

    fun buildTimelineShareText(
        defender: BattleSide,
        steps: List<TimelineStep>,
        defenderHpPercent: Int,
        result: TimelineResult
    ): String {
        val enabledSteps = steps.filter { it.enabled }
        val stepList = enabledSteps.mapIndexed { idx, step ->
            val label = when (step) {
                is TimelineStep.AttackSnapshot -> step.labelJa
                is TimelineStep.FixedEvent -> step.effectiveLabelJa
            }
            "${idx + 1}.$label"
        }.joinToString(" → ")
        val koLabel = when (result.finalKoVerdict) {
            KoVerdict.GUARANTEED_KO -> "確定 (100%)"
            KoVerdict.RANDOM_KO -> String.format(Locale.JAPAN, "累計撃破率 %.1f%%", result.finalKoProbability * 100.0)
            KoVerdict.GUARANTEED_SURVIVE -> "確定耐え (残HP ${result.remainingHpMin}〜${result.remainingHpMax}/${result.defenderMaxHp})"
        }
        val hpNote = if (defenderHpPercent < 100) "開始HP${defenderHpPercent}% " else ""
        return "【加算計算】対 ${defender.species.nameJa} (${hpNote}最大HP${result.defenderMaxHp}): $stepList => $koLabel"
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
        val firstAttack = steps.filterIsInstance<TimelineStep.AttackSnapshot>().firstOrNull { it.enabled }
            ?: steps.filterIsInstance<TimelineStep.AttackSnapshot>().firstOrNull()
        val atk = firstAttack?.attacker ?: fallbackAttacker
        val mv = firstAttack?.move ?: fallbackMove
        val enabledSteps = steps.filter { it.enabled }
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
        val shareText = buildTimelineShareText(defender, steps, startPercent, result)
        val defSpreadSummary = "防御 H${defender.spread.hp}/B${defender.spread.def}${natureArrow(defender.nature.modifierFor(StatType.DEF))}/D${defender.spread.spd}${natureArrow(defender.nature.modifierFor(StatType.SPD))}"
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
            spreadSummaryJa = defSpreadSummary,
            conditionsSummaryJa = stepSummary,
            shareTextJa = shareText,
            isTimeline = true,
            timelineStepCount = enabledSteps.size,
            calcSnapshotJson = snapshotJson
        )
    }

    private fun natureArrow(mod: NatureModifier): String = when (mod) {
        NatureModifier.UP -> "↑"
        NatureModifier.DOWN -> "↓"
        NatureModifier.NEUTRAL -> ""
    }

    private fun formatStage(stage: Int): String = if (stage > 0) "+$stage" else "$stage"
}
