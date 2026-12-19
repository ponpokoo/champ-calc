package com.pokechamp.calc.ui.calc

import androidx.compose.runtime.Immutable
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.ui.party.PartyUiItem
import com.pokechamp.calc.ui.party.SavedPokemonUiItem

/** Marker for pre/post-attack fixed events in older calculation history. */
internal const val LIVE_CURRENT_STEP_ID = "__live_current_attack__"
internal const val MAX_REPEATED_FIXED_EVENTS_PER_TYPE = 10
private const val MAX_MANUAL_ATTACK_STEPS = 10

internal fun List<TimelineStep>.manualAttackCount(): Int =
    count { it is TimelineStep.AttackSnapshot }

internal fun List<TimelineStep>.hasReachedManualAttackLimit(): Boolean =
    manualAttackCount() >= MAX_MANUAL_ATTACK_STEPS

internal val CalcUiState.hasDifferentQueueTarget: Boolean
    get() = timelineStart?.defender?.species?.queueIdentityKey?.let { it != defender?.species?.queueIdentityKey } == true

/** Single-trigger fixed events (ON/OFF toggle, never duplicated); all others can be added repeatedly. */
fun FixedEventType.isSingleInstanceEvent(): Boolean =
    this == FixedEventType.STEALTH_ROCK

enum class TypeEditorTarget {
    NONE,
    ATTACKER,
    DEFENDER
}

enum class CalcPickerTarget {
    NONE,
    ATTACKER_POKEMON,
    DEFENDER_POKEMON,
    MOVE,
    ATTACKER_ABILITY,
    DEFENDER_ABILITY,
    ATTACKER_ITEM,
    DEFENDER_ITEM
}

enum class PartyLoadTargetSide {
    NONE,
    ATTACKER,
    DEFENDER
}

internal enum class ManualDoublePower(
    val rule: MoveSpecialRule,
    val accessibilityLabel: String,
    val isEnabled: (BattlePowerConditions) -> Boolean,
    val toggle: (BattlePowerConditions) -> BattlePowerConditions
) {
    PREVIOUS_MOVE_FAILED(
        MoveSpecialRule.PREVIOUS_MOVE_FAILED_DOUBLE,
        "前のターンに動けなかった、または技が外れた・失敗したときに威力2倍",
        BattlePowerConditions::previousMoveFailed,
        { it.copy(previousMoveFailed = !it.previousMoveFailed) }
    ),
    DAMAGED_BY_TARGET(
        MoveSpecialRule.DAMAGED_BY_TARGET_DOUBLE,
        "このターンに相手の技でダメージを受けたときに威力2倍",
        BattlePowerConditions::attackerDamagedByTargetThisTurn,
        { it.copy(attackerDamagedByTargetThisTurn = !it.attackerDamagedByTargetThisTurn) }
    ),
    TARGET_DAMAGED(
        MoveSpecialRule.TARGET_DAMAGED_DOUBLE,
        "このターンに相手がすでにダメージを受けていたときに威力2倍",
        BattlePowerConditions::targetDamagedThisTurn,
        { it.copy(targetDamagedThisTurn = !it.targetDamagedThisTurn) }
    ),
    TARGET_ALREADY_MOVED(
        MoveSpecialRule.TARGET_ALREADY_MOVED_DOUBLE,
        "このターンに相手が先に行動したときに威力2倍",
        BattlePowerConditions::targetAlreadyMoved,
        { it.copy(targetAlreadyMoved = !it.targetAlreadyMoved) }
    ),
    USER_STATS_LOWERED(
        MoveSpecialRule.USER_STATS_LOWERED_DOUBLE,
        "このターンに自分の能力が下がったときに威力2倍",
        BattlePowerConditions::attackerStatsLoweredThisTurn,
        { it.copy(attackerStatsLoweredThisTurn = !it.attackerStatsLoweredThisTurn) }
    ),
    CHAINED_ROUND(
        MoveSpecialRule.CHAINED_ROUND,
        "このターンに先にりんしょうが使われたときに威力2倍",
        BattlePowerConditions::isChainedRound,
        { it.copy(isChainedRound = !it.isChainedRound) }
    ),
    FICKLE_BEAM(
        MoveSpecialRule.FICKLE_BEAM,
        "きまぐレーザーの威力を2倍にする",
        BattlePowerConditions::fickleBeamDoubled,
        { it.copy(fickleBeamDoubled = !it.fickleBeamDoubled) }
    );

    companion object {
        fun fromRule(rule: MoveSpecialRule?): ManualDoublePower? =
            entries.firstOrNull { it.rule == rule }
    }
}

internal enum class BattleForm(val speciesId: String, val label: String, val isAlternate: Boolean) {
    SHIELD("aegislash", "シールド", false),
    BLADE("aegislash_blade", "ブレード", true),
    FULL_BELLY("morpeko", "まんぷく", false),
    HANGRY("morpeko_hangry", "はらぺこ", true);

    val other: BattleForm get() = when (this) {
        SHIELD -> BLADE
        BLADE -> SHIELD
        FULL_BELLY -> HANGRY
        HANGRY -> FULL_BELLY
    }

    companion object {
        fun fromSpecies(species: PokemonSpecies): BattleForm? =
            entries.firstOrNull { it.speciesId == species.id }
    }
}

@Immutable
data class CalcUiState(
    val isLoading: Boolean = true,
    val attacker: BattleSide? = null,
    val defender: BattleSide? = null,
    val selectedMove: MoveData? = null,
    /** Saved 4-move quick dock when loaded from My Pokemon / Party, or species signature moves. */
    val attackerQuickMoves: List<MoveData> = emptyList(),
    /** Preserved move & 4-move dock for the defender so swapping sides never resets moves. */
    val defenderMove: MoveData? = null,
    val defenderQuickMoves: List<MoveData> = emptyList(),
    val field: FieldState = FieldState(),
    val defenderHpInput: DefenderHpInput = DefenderHpInput(percent = 100),
    val damageResult: DamageResult? = null,
    val critDamageResult: DamageResult? = null,
    val singleFixedSteps: List<TimelineStep> = emptyList(),
    val timelineStart: TimelineStart? = null,
    val timelineSteps: List<TimelineStep> = emptyList(),
    val timelineResult: TimelineResult? = null,
    val isQueueOverwriteDialogOpen: Boolean = false,
    val activePicker: CalcPickerTarget = CalcPickerTarget.NONE,
    val partyPickerTargetSide: PartyLoadTargetSide = PartyLoadTargetSide.NONE,
    val typeEditorTarget: TypeEditorTarget = TypeEditorTarget.NONE,
    val isDetailDialogOpen: Boolean = false,
    val queueEdit: QueueEdit? = null,
    val isVoiceInputSheetOpen: Boolean = false,
    val isVoiceFollowUp: Boolean = false,
    val liveVoiceInput: ParsedVoiceCommand? = null,
    val showBothDefenseStats: Boolean = false,
    val recentlySaved: Boolean = false,
    val parties: List<PartyUiItem> = emptyList(),
    val savedPokemonList: List<SavedPokemonUiItem> = emptyList(),
    val catalog: MasterDataSnapshot? = null,
    val recentPokemonIds: List<String> = emptyList()
) {
    val allSpecies get() = catalog?.pickerPokemonList.orEmpty()
    val allMoves get() = catalog?.movesList.orEmpty()
    val allAbilities get() = catalog?.abilitiesList.orEmpty()
    val allItems get() = catalog?.itemsList.orEmpty()
}
