package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.DefenderDamageCondition
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.party.SavedPokemonUiItem

interface CalcScreenCallbacks {
    fun onOpenPicker(target: CalcPickerTarget)
    fun onDismissPicker()
    fun onOpenPartyPicker(asAttacker: Boolean)
    fun onDismissPartyPicker()
    fun onSelectFromPartyPicker(item: SavedPokemonUiItem)
    fun onOpenDetailDialog()
    fun onDismissDetailDialog()
    fun onOpenVoiceInputSheet(followUp: Boolean = false)
    fun onDismissVoiceInputSheet()
    fun onBeginVoiceEdit()
    fun onUndoVoiceEdit()
    fun onUndoVoiceCommand()
    fun onApplyVoiceCommand(parsed: ParsedVoiceCommand, keepListening: Boolean = false): String
    fun onOpenTypeEditor(asAttacker: Boolean)
    fun onDismissTypeEditor()
    fun onSetAttackerCustomTypes(customTypes: List<PokemonType>?)
    fun onSetDefenderCustomTypes(customTypes: List<PokemonType>?)
    fun onToggleShowBothDefenseStats()
    fun onSelectAttackerSpecies(species: PokemonSpecies)
    fun onSelectDefenderSpecies(species: PokemonSpecies)
    fun onSelectMove(move: MoveData)
    fun onSelectAttackerAbility(ability: AbilityData?)
    fun onSelectDefenderAbility(ability: AbilityData?)
    fun onToggleAttackerAbilityBoosted()
    fun onToggleDefenderAbilityBoosted()
    fun onSelectAttackerItem(item: ItemData?)
    fun onSelectDefenderItem(item: ItemData?)
    fun onToggleAttackerMega(megaFormId: String?)
    fun onToggleDefenderMega(megaFormId: String?)
    fun onToggleBattleForm(asAttacker: Boolean)
    fun onAttackerSpChange(stat: StatType, sp: Int)
    fun onDefenderSpChange(stat: StatType, sp: Int)
    fun onSetAttackerActualStat(stat: StatType, targetActualStat: Int)
    fun onSetDefenderActualStat(stat: StatType, targetActualStat: Int)
    fun onStepAttackerActualStat(stat: StatType, delta: Int)
    fun onStepDefenderActualStat(stat: StatType, delta: Int)
    fun onAttackerNatureSignChange(stat: StatType, sign: Int)
    fun onDefenderNatureSignChange(stat: StatType, sign: Int)
    fun onAttackerStageChange(stat: StatType, stage: Int)
    fun onDefenderStageChange(stat: StatType, stage: Int)
    fun onToggleAttackerBurn()
    fun onSetAttackerStatus(status: StatusCondition)
    fun onToggleMoveTargetStatus()
    fun onToggleManualDoublePower()
    fun onSetMoveConditionValue(value: Int)
    fun onSetSupremeOverlordCount(count: Int)
    fun onSetAttackerSpeedOverride(speed: Int?)
    fun onSetDefenderSpeedOverride(speed: Int?)
    fun onToggleCriticalHit()
    fun onToggleHelpingHand()
    fun onToggleSingleTargetOverride()
    fun onSelectShellSideArmCategory(category: MoveCategory?)
    fun onSetManualHitCount(count: Int?)
    fun onToggleProtectActive()
    fun onToggleDefenderDamageCondition(condition: DefenderDamageCondition)
    fun onDefenderHpPercentChange(percent: Int)
    fun onSelectBattleFormat(format: BattleFormat)
    fun onSelectWeather(weather: Weather)
    fun onSelectTerrain(terrain: Terrain)
    fun onToggleGravity()
    fun onToggleAttackerGrounded()
    fun onToggleDefenderGrounded()
    fun onToggleReflect()
    fun onToggleLightScreen()
    fun onToggleAuroraVeil()
    fun onToggleFriendGuard()
    fun onToggleBattery()
    fun onTogglePowerSpot()
    fun onToggleSteelySpirit()
    fun onTogglePlusMinus()
    fun onToggleFlowerGift()
    fun onSwapSides()
    fun onResetBattleInputs()
    fun onAddCurrentToQueue(): Boolean
    fun onConfirmQueueOverwrite(): Boolean
    fun onDismissQueueOverwrite()
    fun onEditQueueHp(maxHp: Int, startHp: Int)
    fun onToggleSingleFixedEvent(type: FixedEventType)
    fun onToggleFixedEventInQueue(type: FixedEventType)
    fun onOpenTimelineSheet()
    fun onDismissTimelineSheet()
    fun onMoveTimelineStep(fromIndex: Int, toIndex: Int)
    fun onToggleTimelineStep(stepId: String, enabled: Boolean)
    fun onRemoveTimelineStep(stepId: String)
    fun onClearTimeline()
    fun onSaveCurrentResult()
    fun onSaveTimelineResult()
    fun buildCurrentShareText(): String?
    fun buildTimelineShareText(): String?
}
