package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.HpPercentRangeCalculator
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.engine.VoiceAbility
import com.pokechamp.calc.domain.engine.VoiceMoveUnit
import com.pokechamp.calc.domain.engine.fixedHitOptions
import com.pokechamp.calc.domain.engine.variableHitCounts
import com.pokechamp.calc.domain.model.*

/** Apply the utterance after ordinary edit resets, including when repeating the same matchup. */
internal fun CalcUiState.withVoiceConditions(
    command: ParsedVoiceCommand, warnings: MutableList<String>
): CalcUiState {
    fun BattleSide.select(input: VoiceAbility?): BattleSide {
        if (input == null) return this
        // As in the manual picker, allow e.g. Skill Swap and other non-native abilities.
        val ability = input.id?.let { catalog?.abilityById?.get(it) }
        if (input.id != null && ability == null) {
            warnings.add("${species.nameJa}の特性を確認してください（${input.label}）")
            return this
        }
        return withAbility(ability).copy(
            isAbilityBoosted = input.boosted && input.id != BattleIds.GUTS,
            statusAbilityOverride = true.takeIf { input.id == BattleIds.GUTS }
        )
    }
    val atk = attacker?.select(command.attack.ability)
    val def = defender?.select(command.defense.ability)
    val move = command.move
    val fresh = command.attackerSpecies != null || move != null
    val entry = command.attack.ability?.fainted
        ?: if (command.attackerSpecies != null || command.attack.ability != null) 0
        else field.powerConditions.alliedFaintCountOnEntry
    val conditions = if (fresh) BattlePowerConditions() else field.powerConditions
    var next = copy(attacker = atk, defender = def, field = field.copy(
        powerConditions = conditions.copy(alliedFaintCountOnEntry = entry),
        manualHitCount = if (fresh) null else field.manualHitCount
    ))
    if (move == null || atk == null) return next
    val arg = command.moveArgument
    fun invalid(): CalcUiState {
        warnings.add("${move.nameJa}の指定を確認してください")
        return next
    }
    if (move.specialRule == MoveSpecialRule.KNOCK_OFF && def != null && def.itemId == null &&
        !command.defense.removeItem
    ) {
        // A removable item with no other effects. Never replace a real item or a required Mega Stone.
        val item = catalog?.getItem(BattleIds.UNSPECIFIED_REMOVABLE_ITEM) ?: return invalid()
        next = next.withItem(item, false)
    }
    val hits = when {
        move.hitRule == MoveHitRule.VARIABLE_2_TO_5 -> variableHitCounts(atk).toList()
        move.hitRule == MoveHitRule.TRIPLE_AXEL_SCALING -> listOf(1, 2, 3)
        move.id == "population_bomb" -> fixedHitOptions(move, atk, field.format)
        else -> null
    }
    if (hits != null) {
        if (arg != null && (arg.unit != VoiceMoveUnit.HITS || arg.value !in hits)) return invalid()
        return next.copy(field = next.field.copy(manualHitCount = arg?.value ?: hits.max()))
    }
    if (arg == null) return next
    val n = arg.value
    val rule = move.specialRule
    when (arg.unit) {
        VoiceMoveUnit.HITS -> return invalid()
        VoiceMoveUnit.VALUE -> {
            val range = when (rule) {
                MoveSpecialRule.LAST_RESPECTS -> 0..100
                MoveSpecialRule.RAGE_FIST -> 0..6
                MoveSpecialRule.SPIT_UP -> 0..3
                MoveSpecialRule.STORED_POWER -> 20..860
                else -> return invalid()
            }
            return if (n in range) next.withMoveConditionValue(n) else invalid()
        }
        VoiceMoveUnit.HP, VoiceMoveUnit.PERCENT -> {
            if (rule != MoveSpecialRule.HP_SCALING_USER && rule != MoveSpecialRule.LOW_HP_SCALING_USER) return invalid()
            val maxHp = StatCalculator.calculateAll(atk).hp
            val hp = if (arg.unit == VoiceMoveUnit.PERCENT) {
                if (n !in 1..100) return invalid()
                HpPercentRangeCalculator.hpRangeForPercent(n, maxHp).maxHp
            } else n
            return if (hp in 1..maxHp) next.withMoveConditionValue(hp) else invalid()
        }
        VoiceMoveUnit.DOUBLE -> {
            if (n != 2) return invalid()
            return when {
                rule == MoveSpecialRule.TARGET_STATUS_DOUBLE || rule == MoveSpecialRule.TARGET_POISON_DOUBLE ->
                    next.toggleMoveTargetStatus()
                rule == MoveSpecialRule.FACADE -> if (atk.status in listOf(StatusCondition.NONE, StatusCondition.SLEEP, StatusCondition.FREEZE)) {
                    next.copy(attacker = atk.copy(status = StatusCondition.POISON))
                } else next
                ManualDoublePower.fromRule(rule) != null -> next.toggleManualDoublePower()
                else -> invalid()
            }
        }
    }
}
