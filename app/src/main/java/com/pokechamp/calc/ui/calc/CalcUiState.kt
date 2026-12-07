package com.pokechamp.calc.ui.calc

import androidx.compose.runtime.Immutable
import com.pokechamp.calc.domain.engine.SingleFixedEventSummary
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.ui.party.PartyUiItem
import com.pokechamp.calc.ui.party.SavedPokemonUiItem

/** Step ID for the live auto-synced current calculation step in the additive queue. */
const val LIVE_CURRENT_STEP_ID = "__live_current_attack__"
internal const val MAX_REPEATED_FIXED_EVENTS_PER_TYPE = 10
private const val MAX_MANUAL_ATTACK_STEPS = 10

internal fun List<TimelineStep>.manualAttackCount(): Int =
    count { it is TimelineStep.AttackSnapshot && it.id != LIVE_CURRENT_STEP_ID }

internal fun List<TimelineStep>.hasReachedManualAttackLimit(): Boolean =
    manualAttackCount() >= MAX_MANUAL_ATTACK_STEPS

/** Single-trigger fixed events (ON/OFF toggle, never duplicated); all others can be added repeatedly. */
fun FixedEventType.isSingleInstanceEvent(): Boolean =
    this == FixedEventType.STEALTH_ROCK || this == FixedEventType.SITRUS_BERRY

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
    val singleFixedSummary: SingleFixedEventSummary? = null,
    val timelineSteps: List<TimelineStep> = emptyList(),
    val timelineResult: TimelineResult? = null,
    val activePicker: CalcPickerTarget = CalcPickerTarget.NONE,
    val partyPickerTargetSide: PartyLoadTargetSide = PartyLoadTargetSide.NONE,
    val typeEditorTarget: TypeEditorTarget = TypeEditorTarget.NONE,
    val isDetailDialogOpen: Boolean = false,
    val isTimelineSheetOpen: Boolean = false,
    val isVoiceInputSheetOpen: Boolean = false,
    val showBothDefenseStats: Boolean = false,
    val recentlySaved: Boolean = false,
    val parties: List<PartyUiItem> = emptyList(),
    val savedPokemonList: List<SavedPokemonUiItem> = emptyList(),
    val allSpecies: List<PokemonSpecies> = emptyList(),
    val allMoves: List<MoveData> = emptyList(),
    val allAbilities: List<AbilityData> = emptyList(),
    val allItems: List<ItemData> = emptyList(),
    val recentPokemonIds: List<String> = emptyList()
)
