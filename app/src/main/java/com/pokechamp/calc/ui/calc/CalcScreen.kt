package com.pokechamp.calc.ui.calc

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.engine.SingleFixedEventSummary
import com.pokechamp.calc.domain.engine.HpPercentRangeCalculator
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.engine.hasStatusAbilityBoost
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.AdaptivePokemonNameText
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.ContextualSpeedPanel
import com.pokechamp.calc.ui.components.ContextualSpeedState
import com.pokechamp.calc.ui.components.DefenderHpGauge
import com.pokechamp.calc.ui.components.DefenderHpGaugeState
import com.pokechamp.calc.ui.components.EffectiveTypeColumn
import com.pokechamp.calc.ui.components.EffectiveTypeRow
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.MegaFormPicker
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.NatureAndStageRow
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.PokemonTypeEditorDialog
import com.pokechamp.calc.ui.components.StatAndSpStepperRow
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.VoiceInputSheet
import com.pokechamp.calc.ui.components.fixedEventItemId
import com.pokechamp.calc.ui.party.PartyInlineSearchBar
import com.pokechamp.calc.ui.party.PartyUiItem
import com.pokechamp.calc.ui.party.SavedPokemonUiItem
import com.pokechamp.calc.ui.party.filterSavedPokemon
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.toVisualKey
import java.util.Locale
import kotlin.math.roundToInt

interface CalcScreenCallbacks {
    fun onOpenPicker(target: CalcPickerTarget)
    fun onDismissPicker()
    fun onOpenPartyPicker(asAttacker: Boolean)
    fun onDismissPartyPicker()
    fun onSelectFromPartyPicker(item: SavedPokemonUiItem)
    fun onOpenDetailDialog()
    fun onDismissDetailDialog()
    fun onOpenVoiceInputSheet()
    fun onDismissVoiceInputSheet()
    fun onApplyVoiceCommand(parsed: ParsedVoiceCommand): String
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
    fun onSetMoveConditionValue(value: Int)
    fun onSetSupremeOverlordCount(count: Int)
    fun onSetAttackerSpeedOverride(speed: Int?)
    fun onSetDefenderSpeedOverride(speed: Int?)
    fun onToggleCriticalHit()
    fun onToggleHelpingHand()
    fun onToggleSingleTargetOverride()
    fun onSetManualHitCount(count: Int?)
    fun onToggleProtectActive()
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

@Composable
fun CalcScreen(
    state: CalcUiState,
    callbacks: CalcScreenCallbacks,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val sectionTones = LocalSectionToneScheme.current

    if (state.isLoading || state.attacker == null || state.defender == null || state.selectedMove == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Champions データを準備中...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val attacker = state.attacker
    val defender = state.defender
    val move = state.selectedMove
    val activeConditionTags = remember(
        attacker,
        defender,
        move,
        state.field,
        state.allAbilities,
        state.allItems
    ) {
        CalcShareFormatter.buildActiveConditionTags(
            attacker = attacker,
            defender = defender,
            move = move,
            field = state.field,
            allAbilities = state.allAbilities,
            allItems = state.allItems,
            includeSideEquipment = false
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // ============================================================
        // 1. ULTRA-SIMPLE TOP HEADER BAR (~48dp): 攻防交代 | ChampCalc | リセット | 設定
        // ============================================================
        SimpleTopHeaderBar(
            onSwapSides = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                callbacks.onSwapSides()
            },
            onReset = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                callbacks.onResetBattleInputs()
            },
            onOpenSettings = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenSettings()
            }
        )

        // ============================================================
        // 2. MAIN SCROLLABLE 3-SECTION COLOR-CODED INPUT AREA
        //    ① 攻撃 (Warm Coral/Rose) -> ② 防御 (Cool Azure/Blue) -> ③ その他・場 (Fresh Sage/Green)
        // ============================================================
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AttackSectionCard(
                tone = sectionTones.attack,
                attacker = attacker,
                defender = defender,
                move = move,
                quickMoves = state.attackerQuickMoves,
                field = state.field,
                damageResult = state.damageResult,
                allSpecies = state.allSpecies,
                allAbilities = state.allAbilities,
                allItems = state.allItems,
                callbacks = callbacks
            )

            DefenseSectionCard(
                tone = sectionTones.defense,
                defender = defender,
                move = move,
                field = state.field,
                defenderHpPercent = state.defenderHpInput.percent,
                fixedSteps = state.singleFixedSteps,
                showBothDefenseStats = state.showBothDefenseStats,
                allSpecies = state.allSpecies,
                allAbilities = state.allAbilities,
                allItems = state.allItems,
                callbacks = callbacks
            )

            FieldSectionCard(
                tone = sectionTones.field,
                field = state.field,
                callbacks = callbacks
            )

            Spacer(Modifier.height(6.dp))
        }

        // ============================================================
        // 3. BOTTOM FLOATING RESULT & QUEUE BAR (Fixed Height, Zero Jitter!)
        //    Tap main row -> CalcDetailDialog (Normal + Crit + 16 Rolls + Trace)
        // ============================================================
        BottomFloatingResultBar(
            attacker = attacker,
            defender = defender,
            move = move,
            result = state.damageResult,
            singleFixedSummary = state.singleFixedSummary,
            timelineSteps = state.timelineSteps,
            timelineResult = state.timelineResult,
            canAddAttack = state.hasDifferentQueueTarget || !state.timelineSteps.hasReachedManualAttackLimit(),
            onOpenDetailDialog = callbacks::onOpenDetailDialog,
            onOpenTimelineSheet = callbacks::onOpenTimelineSheet,
            onAddCurrentToQueue = {
                if (callbacks.onAddCurrentToQueue()) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "現在の技を追加しました", Toast.LENGTH_SHORT).show()
                }
            },
            onOpenVoiceInput = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                callbacks.onOpenVoiceInputSheet()
            }
        )
    }

    // ============================================================
    // DIALOGS & MODAL BOTTOM SHEETS
    // ============================================================
    if (state.isQueueOverwriteDialogOpen) {
        AlertDialog(
            onDismissRequest = callbacks::onDismissQueueOverwrite,
            title = { Text("対象のポケモンが異なります。キューを上書きしますか？") },
            text = { Text("上書きすると、現在のキューの行がすべて削除されます。") },
            confirmButton = {
                TextButton(onClick = {
                    if (callbacks.onConfirmQueueOverwrite()) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        Toast.makeText(context, "現在の技を追加しました", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("上書きして追加", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = callbacks::onDismissQueueOverwrite) { Text("キャンセル") }
            }
        )
    }

    if (state.isDetailDialogOpen && state.damageResult != null) {
        CalcDetailDialog(
            attacker = attacker,
            defender = defender,
            move = move,
            result = state.damageResult,
            critResult = state.critDamageResult,
            singleFixedSummary = state.singleFixedSummary,
            activeConditionTags = activeConditionTags,
            allAbilities = state.allAbilities,
            allItems = state.allItems,
            recentlySaved = state.recentlySaved,
            onSave = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                callbacks.onSaveCurrentResult()
                Toast.makeText(context, "計算結果を履歴に保存しました", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                callbacks.buildCurrentShareText()?.let { text ->
                    CalcShareFormatter.sharePlainText(context, text)
                }
            },
            onDismiss = callbacks::onDismissDetailDialog
        )
    }

    if (state.partyPickerTargetSide != PartyLoadTargetSide.NONE) {
        PartyQuickLoadSheet(
            targetTitle = if (state.partyPickerTargetSide == PartyLoadTargetSide.ATTACKER) {
                "攻撃側へマイポケモンを呼ぶ"
            } else {
                "防御側へマイポケモンを呼ぶ"
            },
            parties = state.parties,
            savedPokemon = state.savedPokemonList,
            onSelect = callbacks::onSelectFromPartyPicker,
            onDismiss = callbacks::onDismissPartyPicker
        )
    }

    when (state.typeEditorTarget) {
        TypeEditorTarget.ATTACKER -> PokemonTypeEditorDialog(
            pokemonName = attacker.species.nameJa,
            defaultTypes = attacker.species.types,
            currentTypes = attacker.effectiveTypes,
            onApply = callbacks::onSetAttackerCustomTypes,
            onDismiss = callbacks::onDismissTypeEditor
        )

        TypeEditorTarget.DEFENDER -> PokemonTypeEditorDialog(
            pokemonName = defender.species.nameJa,
            defaultTypes = defender.species.types,
            currentTypes = defender.effectiveTypes,
            onApply = callbacks::onSetDefenderCustomTypes,
            onDismiss = callbacks::onDismissTypeEditor
        )

        TypeEditorTarget.NONE -> Unit
    }

    when (state.activePicker) {
        CalcPickerTarget.ATTACKER_POKEMON -> PokemonQuickPickerSheet(
            title = "攻撃側ポケモンを選択",
            speciesList = state.allSpecies,
            recentIds = state.recentPokemonIds,
            format = state.field.format,
            onSelect = { species ->
                callbacks.onSelectAttackerSpecies(species)
                callbacks.onDismissPicker()
            },
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.DEFENDER_POKEMON -> PokemonQuickPickerSheet(
            title = "防御側ポケモンを選択",
            speciesList = state.allSpecies,
            recentIds = state.recentPokemonIds,
            format = state.field.format,
            onSelect = { species ->
                callbacks.onSelectDefenderSpecies(species)
                callbacks.onDismissPicker()
            },
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.MOVE -> MoveQuickPickerSheet(
            title = "技を選択",
            moves = remember(state.allMoves) {
                state.allMoves.filter { it.category != MoveCategory.STATUS }
            },
            species = attacker.species,
            format = state.field.format,
            prioritizeDamaging = true,
            recommendedIds = state.attackerQuickMoves.map { it.id },
            initialLearnableOnly = true,
            onSelect = callbacks::onSelectMove,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.ATTACKER_ABILITY -> AbilityQuickPickerSheet(
            title = "攻撃側の特性を選択",
            abilities = state.allAbilities,
            speciesAbilityIds = attacker.species.orderedAbilityIds(state.field.format),
            onSelect = callbacks::onSelectAttackerAbility,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.DEFENDER_ABILITY -> AbilityQuickPickerSheet(
            title = "防御側の特性を選択",
            abilities = state.allAbilities,
            speciesAbilityIds = defender.species.orderedAbilityIds(state.field.format),
            onSelect = callbacks::onSelectDefenderAbility,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.ATTACKER_ITEM -> ItemQuickPickerSheet(
            title = "攻撃側の道具を選択",
            items = state.allItems,
            compatibleMegaStoneIds = MegaItemSync.megaFormsFor(attacker.species, state.allSpecies)
                .map { it.requiredItemId }.toSet(),
            onSelect = callbacks::onSelectAttackerItem,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.DEFENDER_ITEM -> ItemQuickPickerSheet(
            title = "防御側の道具を選択",
            items = state.allItems,
            compatibleMegaStoneIds = MegaItemSync.megaFormsFor(defender.species, state.allSpecies)
                .map { it.requiredItemId }.toSet(),
            onSelect = callbacks::onSelectDefenderItem,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.NONE -> Unit
    }

    if (state.isTimelineSheetOpen) {
        AdditiveTimelineSheet(
            start = state.timelineStart,
            steps = state.timelineSteps,
            result = state.timelineResult,
            allAbilities = state.allAbilities,
            allItems = state.allItems,
            onMoveStep = callbacks::onMoveTimelineStep,
            onToggleStep = callbacks::onToggleTimelineStep,
            onRemoveStep = callbacks::onRemoveTimelineStep,
            onToggleFixedEvent = callbacks::onToggleFixedEventInQueue,
            onEditHp = callbacks::onEditQueueHp,
            onSaveTimeline = {
                callbacks.onSaveTimelineResult()
                Toast.makeText(context, "タイムライン結果を履歴に保存しました", Toast.LENGTH_SHORT).show()
            },
            onShareTimeline = {
                callbacks.buildTimelineShareText()?.let { text ->
                    CalcShareFormatter.sharePlainText(context, text, "加算タイムラインを共有")
                }
            },
            onClearAll = callbacks::onClearTimeline,
            onDismiss = callbacks::onDismissTimelineSheet
        )
    }

    if (state.isVoiceInputSheetOpen) {
        VoiceInputSheet(
            speciesList = state.allSpecies,
            movesList = state.allMoves,
            onApplyCommand = callbacks::onApplyVoiceCommand,
            onApplied = { summary ->
                Toast.makeText(context, "反映しました: $summary", Toast.LENGTH_SHORT).show()
            },
            onDismiss = callbacks::onDismissVoiceInputSheet
        )
    }
}

@Composable
private fun SimpleTopHeaderBar(
    onSwapSides: () -> Unit,
    onReset: () -> Unit,
    onOpenSettings: () -> Unit
) {
    AppTopHeaderBar(
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp),
        horizontalSpacing = 6.dp
    ) {
        SlimPillButton(
            label = "攻防交代",
            iconRes = R.drawable.ic_swap_vert,
            onClick = onSwapSides,
            onClickLabel = "攻撃側と防御側を入れ替える"
        )

        AutoShrinkSingleLineText(
            text = "ChampCalc",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            SlimPillButton(
                label = "入力リセット",
                iconRes = R.drawable.ic_restart_alt,
                onClick = onReset,
                onClickLabel = "選択中のポケモンとキューを残して計算入力をリセット"
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "設定画面を開く",
                        onClick = onOpenSettings
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = "設定",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttackSectionCard(
    tone: SectionCardTone,
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    quickMoves: List<MoveData>,
    field: FieldState,
    damageResult: DamageResult?,
    allSpecies: List<PokemonSpecies>,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    callbacks: CalcScreenCallbacks
) {
    val stats = StatCalculator.calculateAll(attacker)
    var showAllyAbilitiesSheet by remember { mutableStateOf(false) }
    val primaryAtkStat = when {
        move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPA
        else -> StatType.ATK
    }
    val abilityName = allAbilities.firstOrNull { it.id == attacker.abilityId }?.nameJa ?: "なし"
    val item = allItems.firstOrNull { it.id == attacker.itemId }
    val itemName = item?.nameJa ?: "なし"

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = tone.cardContainer,
        border = BorderStroke(1.dp, tone.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Colored Header Bar: "攻撃" + "パーティから呼ぶ"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tone.headerContainer)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_swords),
                        contentDescription = null,
                        tint = tone.headerOnContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "攻撃",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = tone.headerOnContainer
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = tone.accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { callbacks.onOpenPartyPicker(asAttacker = true) }
                ) {
                    Text(
                        text = "パーティから呼ぶ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Unified Pokemon Header: Large Sprite (56dp) + Name + Base Stats, and Types + Single Mega Cycle Button
                PokemonHeaderBlock(
                    side = attacker,
                    tone = tone,
                    allSpecies = allSpecies,
                    onOpenPokemonPicker = { callbacks.onOpenPicker(CalcPickerTarget.ATTACKER_POKEMON) },
                    onEditTypes = { callbacks.onOpenTypeEditor(asAttacker = true) },
                    onToggleMega = callbacks::onToggleAttackerMega,
                    onToggleBattleForm = { callbacks.onToggleBattleForm(asAttacker = true) }
                )

                // Compact 1-row Direct-Editable Stat & 能力P (SP) Stepper Row
                StatAndSpStepperRow(
                    statLabel = when (primaryAtkStat) {
                        StatType.DEF -> "プレス"
                        StatType.SPA -> "特攻"
                        else -> "攻撃"
                    },
                    actualStat = stats[primaryAtkStat],
                    sp = attacker.spread[primaryAtkStat],
                    onSetActualStat = { target -> callbacks.onSetAttackerActualStat(primaryAtkStat, target) },
                    onStepActualStat = { delta -> callbacks.onStepAttackerActualStat(primaryAtkStat, delta) },
                    onSpChange = { callbacks.onAttackerSpChange(primaryAtkStat, it) },
                    accentColor = tone.accent,
                    resetKey = "${attacker.species.id}_${primaryAtkStat}"
                )

                // Nature [0.9 | 1.0 | 1.1] + Rank Stage [±0 ▼ ▲]
                NatureAndStageRow(
                    natureSign = attacker.nature.modifierFor(primaryAtkStat).toSign(),
                    onNatureSignChange = { callbacks.onAttackerNatureSignChange(primaryAtkStat, it) },
                    stage = attacker.stages[primaryAtkStat],
                    onStageChange = { callbacks.onAttackerStageChange(primaryAtkStat, it) }
                )

                // Ability & Item Pickers (with 1-tap clear × when selected)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionPickerChip(
                        prefix = "特性",
                        value = abilityName,
                        canClear = attacker.abilityId != null,
                        onClear = { callbacks.onSelectAttackerAbility(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.ATTACKER_ABILITY) },
                        modifier = Modifier.weight(1f)
                    )
                    SectionItemPickerChip(
                        prefix = "道具",
                        value = itemName,
                        itemId = item?.id,
                        itemCategory = item?.category,
                        canClear = attacker.itemId != null,
                        onClear = { callbacks.onSelectAttackerItem(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.ATTACKER_ITEM) },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(
                    visible = attacker.abilityId == BattleIds.SUPREME_OVERLORD,
                    enter = expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
                    exit = shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects())
                ) {
                    SupremeOverlordPanel(
                        count = field.powerConditions.alliedFaintCountOnEntry,
                        onSelect = callbacks::onSetSupremeOverlordCount
                    )
                }

                HorizontalDivider(color = tone.border.copy(alpha = 0.6f))

                AttackMoveRow(
                    move = move,
                    finalPower = damageResult?.finalMovePower ?: move.basePower,
                    effectiveMoveType = damageResult?.effectiveMoveType ?: move.type,
                    attacker = attacker,
                    defender = defender,
                    attackerMaxHp = stats.hp,
                    field = field,
                    tone = tone,
                    callbacks = callbacks
                )

                // Quick 4-Move 1-Tap Chips Row
                if (quickMoves.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickMoves.take(4).forEach { qm ->
                            val selected = qm.id == move.id
                            val qPal = LocalTypeColorScheme.current[qm.type.toVisualKey()]
                            Surface(
                                shape = if (selected) RoundedCornerShape(10.dp) else CircleShape,
                                color = if (selected) qPal.container else MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(
                                    width = if (selected) 1.4.dp else 0.8.dp,
                                    color = if (selected) qPal.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(if (selected) RoundedCornerShape(10.dp) else CircleShape)
                                    .clickable { callbacks.onSelectMove(qm) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = qm.nameJa,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) qPal.onContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (qm.basePower > 0) "${qm.basePower}" else "変",
                                        style = ExpressiveTextStyles.microNumeric,
                                        color = qPal.accent
                                    )
                                }
                            }
                        }
                    }
                }

                // STRICT CONTEXTUAL SPEED UI: ONLY appears when Gyro Ball / Electro Ball is selected!
                val defStats = StatCalculator.calculateAll(defender)
                val speedDetail = damageResult?.speedDetail
                val isGyroBall = move.specialRule == MoveSpecialRule.GYRO_BALL
                val attackerPresetLabel = if (isGyroBall) "自分最遅" else "自分最速"
                val attackerPresetSpeed = if (isGyroBall) {
                    StatCalculator.calculateOtherStat(attacker.species.baseStats.spe, 0, NatureModifier.DOWN)
                } else {
                    StatCalculator.calculateOtherStat(
                        attacker.species.baseStats.spe,
                        StatSpread.MAX_PER_STAT,
                        NatureModifier.UP
                    )
                }
                val defenderPresetLabel = if (isGyroBall) "相手最速" else "相手無振"
                val defenderPresetSpeed = if (isGyroBall) {
                    StatCalculator.calculateOtherStat(
                        defender.species.baseStats.spe,
                        StatSpread.MAX_PER_STAT,
                        NatureModifier.UP
                    )
                } else {
                    StatCalculator.calculateOtherStat(defender.species.baseStats.spe, 0, NatureModifier.NEUTRAL)
                }
                ContextualSpeedPanel(
                    state = ContextualSpeedState(
                        visible = move.isSpeedDependent,
                        attackerSpeed = speedDetail?.attackerEffectiveSpeed ?: stats.spe,
                        defenderSpeed = speedDetail?.defenderEffectiveSpeed ?: defStats.spe,
                        attackerPresetLabel = attackerPresetLabel,
                        attackerPresetSpeed = attackerPresetSpeed,
                        isAttackerPresetActive = field.powerConditions.attackerSpeedOverride == attackerPresetSpeed,
                        defenderPresetLabel = defenderPresetLabel,
                        defenderPresetSpeed = defenderPresetSpeed,
                        isDefenderPresetActive = field.powerConditions.defenderSpeedOverride == defenderPresetSpeed,
                        resetKey = Triple(attacker.species.id, defender.species.id, move.id)
                    ),
                    onAttackerSpeedChange = callbacks::onSetAttackerSpeedOverride,
                    onDefenderSpeedChange = callbacks::onSetDefenderSpeedOverride
                )

                // Attack Checkboxes / Toggle Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val atkConditionalAbility = conditionalAbilityToggleLabel(attacker.abilityId, isAttacker = true)
                    if (atkConditionalAbility != null) {
                        val isOn = when (attacker.abilityId) {
                            BattleIds.GUTS, BattleIds.TOXIC_BOOST -> attacker.hasStatusAbilityBoost()
                            BattleIds.SLOW_START -> attacker.abilityActive
                            else -> attacker.isAbilityBoosted
                        }
                        ExpressiveMorphToggleChip(
                            label = atkConditionalAbility,
                            selected = isOn,
                            onToggle = callbacks::onToggleAttackerAbilityBoosted,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    if (shouldShowGroundedToggle(attacker)) {
                        ExpressiveMorphToggleChip(
                            label = "接地",
                            selected = attacker.isGroundedOverride == true,
                            onToggle = callbacks::onToggleAttackerGrounded,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    ExpressiveMorphToggleChip(
                        label = "やけど",
                        selected = attacker.status == StatusCondition.BURN,
                        onToggle = callbacks::onToggleAttackerBurn,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "急所",
                        selected = field.isCriticalHit,
                        onToggle = callbacks::onToggleCriticalHit,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "てだすけ",
                        selected = field.attackerSide.helpingHand,
                        onToggle = callbacks::onToggleHelpingHand,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    if (field.format == BattleFormat.DOUBLES) {
                        val allyCount = field.attackerSide.activeAllyAbilityCount()
                        ExpressiveMorphToggleChip(
                            label = if (allyCount > 0) "味方の特性（${allyCount}件）" else "味方の特性",
                            selected = allyCount > 0,
                            onToggle = { showAllyAbilitiesSheet = true }
                        )
                    }
                    if (field.format == BattleFormat.DOUBLES && move.isSpread) {
                        ExpressiveMorphToggleChip(
                            label = "単体当て(1.0x)",
                            selected = field.isSingleTargetOverride,
                            onToggle = callbacks::onToggleSingleTargetOverride,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                }
            }
        }
    }

    if (showAllyAbilitiesSheet && field.format == BattleFormat.DOUBLES) {
        AllyAbilitiesBottomSheet(
            attackerSide = field.attackerSide,
            onTogglePowerSpot = callbacks::onTogglePowerSpot,
            onToggleBattery = callbacks::onToggleBattery,
            onToggleSteelySpirit = callbacks::onToggleSteelySpirit,
            onTogglePlusMinus = callbacks::onTogglePlusMinus,
            onToggleFlowerGift = callbacks::onToggleFlowerGift,
            onDismiss = { showAllyAbilitiesSheet = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefenseSectionCard(
    tone: SectionCardTone,
    defender: BattleSide,
    move: MoveData,
    field: FieldState,
    defenderHpPercent: Int,
    fixedSteps: List<TimelineStep>,
    showBothDefenseStats: Boolean,
    allSpecies: List<PokemonSpecies>,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    callbacks: CalcScreenCallbacks
) {
    val haptics = LocalHapticFeedback.current
    val stats = StatCalculator.calculateAll(defender)
    val primaryDefStat = when {
        move.specialRule == MoveSpecialRule.PSYSHOCK -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPD
        else -> StatType.DEF
    }
    val secondaryDefStat = if (primaryDefStat == StatType.DEF) StatType.SPD else StatType.DEF
    val abilityName = allAbilities.firstOrNull { it.id == defender.abilityId }?.nameJa ?: "なし"
    val item = allItems.firstOrNull { it.id == defender.itemId }
    val itemName = item?.nameJa ?: "なし"
    val wallLabel = if (field.format == BattleFormat.DOUBLES) "2/3" else "1/2"
    val fixedCounts = remember(fixedSteps) {
        fixedSteps.filterIsInstance<TimelineStep.FixedEvent>()
            .filter { it.enabled }
            .groupingBy { it.eventType }
            .eachCount()
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = tone.cardContainer,
        border = BorderStroke(1.dp, tone.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Colored Header Bar: "防御" + B/D両方 + パーティから呼ぶ
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tone.headerContainer)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield),
                        contentDescription = null,
                        tint = tone.headerOnContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "防御",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = tone.headerOnContainer
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (showBothDefenseStats) tone.accent else MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = if (showBothDefenseStats) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { callbacks.onToggleShowBothDefenseStats() }
                    ) {
                        Text(
                            text = "B/D両方",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = tone.accent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { callbacks.onOpenPartyPicker(asAttacker = false) }
                    ) {
                        Text(
                            text = "パーティから呼ぶ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PokemonHeaderBlock(
                    side = defender,
                    tone = tone,
                    allSpecies = allSpecies,
                    onOpenPokemonPicker = { callbacks.onOpenPicker(CalcPickerTarget.DEFENDER_POKEMON) },
                    onEditTypes = { callbacks.onOpenTypeEditor(asAttacker = false) },
                    onToggleMega = callbacks::onToggleDefenderMega,
                    onToggleBattleForm = { callbacks.onToggleBattleForm(asAttacker = false) }
                )

                // Compact 1-row Direct-Editable HP Row
                StatAndSpStepperRow(
                    statLabel = "HP",
                    actualStat = stats.hp,
                    sp = defender.spread.hp,
                    onSetActualStat = { target -> callbacks.onSetDefenderActualStat(StatType.HP, target) },
                    onStepActualStat = { delta -> callbacks.onStepDefenderActualStat(StatType.HP, delta) },
                    onSpChange = { callbacks.onDefenderSpChange(StatType.HP, it) },
                    accentColor = tone.accent,
                    resetKey = "${defender.species.id}_HP"
                )

                // Compact 1-row Direct-Editable Primary Defense Stat Row
                StatAndSpStepperRow(
                    statLabel = if (primaryDefStat == StatType.SPD) "特防" else "防御",
                    actualStat = stats[primaryDefStat],
                    sp = defender.spread[primaryDefStat],
                    onSetActualStat = { target -> callbacks.onSetDefenderActualStat(primaryDefStat, target) },
                    onStepActualStat = { delta -> callbacks.onStepDefenderActualStat(primaryDefStat, delta) },
                    onSpChange = { callbacks.onDefenderSpChange(primaryDefStat, it) },
                    accentColor = tone.accent,
                    resetKey = "${defender.species.id}_${primaryDefStat}"
                )

                // Optional Secondary Defense Stat Row
                AnimatedVisibility(
                    visible = showBothDefenseStats,
                    enter = expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
                    exit = shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects())
                ) {
                    StatAndSpStepperRow(
                        statLabel = if (secondaryDefStat == StatType.SPD) "特防" else "防御",
                        actualStat = stats[secondaryDefStat],
                        sp = defender.spread[secondaryDefStat],
                        onSetActualStat = { target -> callbacks.onSetDefenderActualStat(secondaryDefStat, target) },
                        onStepActualStat = { delta -> callbacks.onStepDefenderActualStat(secondaryDefStat, delta) },
                        onSpChange = { callbacks.onDefenderSpChange(secondaryDefStat, it) },
                        accentColor = tone.accent,
                        resetKey = "${defender.species.id}_${secondaryDefStat}"
                    )
                }

                // Nature [0.9 | 1.0 | 1.1] + Rank Stage [±0 ▼ ▲]
                NatureAndStageRow(
                    natureSign = defender.nature.modifierFor(primaryDefStat).toSign(),
                    onNatureSignChange = { callbacks.onDefenderNatureSignChange(primaryDefStat, it) },
                    stage = defender.stages[primaryDefStat],
                    onStageChange = { callbacks.onDefenderStageChange(primaryDefStat, it) }
                )

                // Ability & Item Pickers (with 1-tap clear × when selected)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionPickerChip(
                        prefix = "特性",
                        value = abilityName,
                        canClear = defender.abilityId != null,
                        onClear = { callbacks.onSelectDefenderAbility(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.DEFENDER_ABILITY) },
                        modifier = Modifier.weight(1f)
                    )
                    SectionItemPickerChip(
                        prefix = "道具",
                        value = itemName,
                        itemId = item?.id,
                        itemCategory = item?.category,
                        canClear = defender.itemId != null,
                        onClear = { callbacks.onSelectDefenderItem(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.DEFENDER_ITEM) },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = tone.border.copy(alpha = 0.55f))

                val hpRange = HpPercentRangeCalculator.hpRangeForPercent(defenderHpPercent, stats.hp)
                DefenderHpGauge(
                    state = DefenderHpGaugeState(
                        startHpPercent = defenderHpPercent,
                        maxHp = stats.hp,
                        startHpMin = hpRange.minHp,
                        startHpMax = hpRange.maxHp,
                        hasRecoveryBerry = item?.id == BattleIds.SITRUS_BERRY || item?.id == BattleIds.ORAN_BERRY
                    ),
                    onHpPercentChange = callbacks::onDefenderHpPercentChange
                )

                // Defense Toggle Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val defConditionalAbility = conditionalAbilityToggleLabel(defender.abilityId, isAttacker = false)
                    if (defConditionalAbility != null) {
                        val isOn = if (defender.abilityId == BattleIds.SLOW_START) {
                            defender.abilityActive
                        } else {
                            defender.isAbilityBoosted
                        }
                        ExpressiveMorphToggleChip(
                            label = defConditionalAbility,
                            selected = isOn,
                            onToggle = callbacks::onToggleDefenderAbilityBoosted,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    if (shouldShowGroundedToggle(defender)) {
                        ExpressiveMorphToggleChip(
                            label = "接地",
                            selected = defender.isGroundedOverride == true,
                            onToggle = callbacks::onToggleDefenderGrounded,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    ExpressiveMorphToggleChip(
                        label = "まもる",
                        selected = field.isProtectActive,
                        onToggle = callbacks::onToggleProtectActive,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "リフレクター ($wallLabel)",
                        selected = field.defenderSide.reflect,
                        onToggle = callbacks::onToggleReflect,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "ひかりのかべ ($wallLabel)",
                        selected = field.defenderSide.lightScreen,
                        onToggle = callbacks::onToggleLightScreen,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "オーロラベール ($wallLabel)",
                        selected = field.defenderSide.auroraVeil,
                        onToggle = callbacks::onToggleAuroraVeil,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "フレンドガード",
                        selected = field.defenderSide.friendGuard,
                        onToggle = callbacks::onToggleFriendGuard,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                }

                // Fixed-Event Chips for 定数ダメージ (recovery events are handled in the Additive Queue sheet)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "定数ダメージ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DAMAGE_QUICK_FIXED_EVENTS.take(5).forEach { chip ->
                            val count = fixedCounts[chip.type] ?: 0
                            val active = count > 0
                            val spriteItemId = fixedEventItemId(chip.type)
                            val shape = if (active) RoundedCornerShape(12.dp) else CircleShape
                            val chipLabel = when {
                                count > 1 -> "${chip.shortLabel} ×$count"
                                active -> "✓ ${chip.shortLabel}"
                                else -> chip.shortLabel
                            }
                            Surface(
                                shape = shape,
                                color = if (active) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = if (active) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    width = if (active) 1.5.dp else 0.9.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(shape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        callbacks.onToggleSingleFixedEvent(chip.type)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (spriteItemId != null) {
                                        ItemSpriteIcon(
                                            itemId = spriteItemId,
                                            category = ItemCategory.FIXED_EVENT,
                                            size = 17.dp,
                                            tintFallback = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldSectionCard(
    tone: SectionCardTone,
    field: FieldState,
    callbacks: CalcScreenCallbacks
) {
    val weatherOrder = remember {
        listOf(Weather.NONE, Weather.RAIN, Weather.SUN, Weather.SANDSTORM, Weather.SNOW)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = tone.cardContainer,
        border = BorderStroke(1.dp, tone.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Colored Header Bar: "その他（場）"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tone.headerContainer)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_landscape),
                    contentDescription = null,
                    tint = tone.headerOnContainer,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "その他（場）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = tone.headerOnContainer
                )
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 対戦形式
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("対戦形式", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isSingles = field.format == BattleFormat.SINGLES
                        val isDoubles = field.format == BattleFormat.DOUBLES
                        val singlesShape = if (isSingles) CircleShape else RoundedCornerShape(14.dp)
                        val doublesShape = if (isDoubles) CircleShape else RoundedCornerShape(14.dp)

                        Surface(
                            shape = singlesShape,
                            color = if (isSingles) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(
                                width = if (isSingles) 1.5.dp else 0.8.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(singlesShape)
                                .clickable { callbacks.onSelectBattleFormat(BattleFormat.SINGLES) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_person),
                                    contentDescription = null,
                                    tint = if (isSingles) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = BattleFormat.SINGLES.labelJa,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSingles) FontWeight.Black else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            shape = doublesShape,
                            color = if (isDoubles) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(
                                width = if (isDoubles) 1.5.dp else 0.8.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(doublesShape)
                                .clickable { callbacks.onSelectBattleFormat(BattleFormat.DOUBLES) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_groups),
                                    contentDescription = null,
                                    tint = if (isDoubles) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = BattleFormat.DOUBLES.labelJa,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isDoubles) FontWeight.Black else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // 天候: [なし | あめ | はれ | すな | ゆき]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("天候", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        weatherOrder.forEach { weather ->
                            val selected = field.weather == weather
                            val bg = when {
                                selected -> MaterialTheme.colorScheme.surfaceContainerHighest
                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                            val fg = when {
                                selected -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            val border = when {
                                selected -> MaterialTheme.colorScheme.outline
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            }
                            val shape = if (selected) CircleShape else RoundedCornerShape(12.dp)
                            val label = when (weather) {
                                Weather.SANDSTORM -> "すな"
                                else -> weather.labelJa
                            }
                            Surface(
                                shape = shape,
                                color = bg,
                                contentColor = fg,
                                border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, border),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(shape)
                                    .clickable { callbacks.onSelectWeather(weather) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // フィールド: [なし | エレキフィールド | グラスフィールド | サイコフィールド | ミストフィールド]
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("フィールド", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Terrain.entries.forEach { terrain ->
                            ExpressiveMorphToggleChip(
                                label = terrain.labelJa,
                                selected = field.terrain == terrain,
                                onToggle = { callbacks.onSelectTerrain(terrain) },
                                selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                selectedContentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // その他の場の状態: じゅうりょく
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("場の状態", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpressiveMorphToggleChip(
                            label = "じゅうりょく",
                            selected = field.gravity,
                            onToggle = callbacks::onToggleGravity,
                            selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            selectedContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bottom Floating Result & Queue Bar (placed directly above FloatingThreeTabNavBar):
 * - Strictly fixed heights (38dp large Queue action row + 64dp bold Result card) -> ZERO vertical jitter!
 * - Tapping the main result row opens `CalcDetailDialog` (Normal + Crit + 16 Rolls + Trace).
 */
@Composable
private fun BottomFloatingResultBar(
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    result: DamageResult?,
    singleFixedSummary: SingleFixedEventSummary?,
    timelineSteps: List<TimelineStep>,
    timelineResult: TimelineResult?,
    canAddAttack: Boolean,
    onOpenDetailDialog: () -> Unit,
    onOpenTimelineSheet: () -> Unit,
    onAddCurrentToQueue: () -> Unit,
    onOpenVoiceInput: () -> Unit
) {
    val semantics = LocalBattleSemanticColors.current
    val atkStats = StatCalculator.calculateAll(attacker)
    val defStats = StatCalculator.calculateAll(defender)
    val atkStatType = when {
        move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPA
        else -> StatType.ATK
    }
    val defStatType = when {
        move.specialRule == MoveSpecialRule.PSYSHOCK -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPD
        else -> StatType.DEF
    }

    val effectiveVerdict = singleFixedSummary?.koVerdict ?: result?.koVerdict
    val effectiveHitsMax = singleFixedSummary?.hitsToKoMax ?: result?.hitsToKoMax ?: Int.MAX_VALUE
    val koTone = when {
        result == null -> semantics.safeSurvive
        effectiveVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
        effectiveVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
        effectiveHitsMax <= 2 -> semantics.twoHitKo
        else -> semantics.safeSurvive
    }
    val barColor by animateColorAsState(
        targetValue = koTone.accent,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "floatingResultBarColor"
    )

    val shortVerdict = when {
        singleFixedSummary != null -> singleFixedSummary.shortVerdictJa
        result != null -> when (result.koVerdict) {
            KoVerdict.GUARANTEED_KO -> "確定1発"
            KoVerdict.RANDOM_KO -> "乱数1発 ${(result.singleTurnKoProbability * 100.0).roundToInt()}%"
            KoVerdict.GUARANTEED_SURVIVE -> result.koSummaryJa
                .substringBefore("(")
                .trim()
        }
        else -> "—"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 5.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Primary Hero Result Card (Tap -> CalcDetailDialog)
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.2.dp, koTone.accent.copy(alpha = 0.36f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 66.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(onClick = onOpenDetailDialog)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left: Attacker Sprite + Bold Stat
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        PokemonSpriteIcon(
                            species = attacker.species,
                            isMegaEvolved = attacker.gimmick is GimmickState.MegaEvolved || attacker.species.isMega,
                            size = 38.dp
                        )
                        Text(
                            text = "${atkStatType.shortLabel}${atkStats[atkStatType]}",
                            style = ExpressiveTextStyles.microNumeric.copy(
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Center: Prominent Damage Range + Semantic Verdict Badge + HP Bar + %
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayMinDamage = singleFixedSummary?.combinedMinDamage ?: result?.minDamage
                            val displayMaxDamage = singleFixedSummary?.combinedMaxDamage ?: result?.maxDamage
                            Text(
                                text = if (displayMinDamage != null && displayMaxDamage != null) {
                                    "${displayMinDamage}〜${displayMaxDamage}"
                                } else {
                                    "—"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = koTone.container,
                                contentColor = koTone.onContainer,
                                border = BorderStroke(0.9.dp, koTone.accent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = shortVerdict,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Dual-tone remaining HP bar
                        val maxHpF = (result?.defenderMaxHp ?: 1).coerceAtLeast(1).toFloat()
                        val startHp = result?.defenderStartHpRange?.maxHp ?: 0
                        val remMaxFrac = when {
                            singleFixedSummary != null -> (singleFixedSummary.remainingHpMax / maxHpF).coerceIn(0f, 1f)
                            result != null -> ((startHp - result.minDamage).coerceAtLeast(0) / maxHpF).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        val remMinFrac = when {
                            singleFixedSummary != null -> (singleFixedSummary.remainingHpMin / maxHpF).coerceIn(0f, 1f)
                            result != null -> ((startHp - result.maxDamage).coerceAtLeast(0) / maxHpF).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (remMaxFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMaxFrac)
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(barColor.copy(alpha = 0.42f))
                                )
                            }
                            if (remMinFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMinFrac)
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
                        }

                        val displayMinPct = singleFixedSummary?.combinedMinPercent ?: result?.minPercent
                        val displayMaxPct = singleFixedSummary?.combinedMaxPercent ?: result?.maxPercent
                        Text(
                            text = if (displayMinPct != null && displayMaxPct != null) {
                                String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", displayMinPct, displayMaxPct)
                            } else {
                                "0.0% 〜 0.0%"
                            },
                            style = ExpressiveTextStyles.statNumeric.copy(
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Right: Defender Sprite + Bold H / BD Stat
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        PokemonSpriteIcon(
                            species = defender.species,
                            isMegaEvolved = defender.gimmick is GimmickState.MegaEvolved || defender.species.isMega,
                            size = 38.dp
                        )
                        Text(
                            text = "H${defStats.hp} ${defStatType.shortLabel}${defStats[defStatType]}",
                            style = ExpressiveTextStyles.microNumeric.copy(
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            result?.takeIf { it.hasHpBoundaryDivergence }?.let { HpBoundaryWarning(it) }

            // 2. Compact active weather/terrain & fixed-event strip (only when present)
            val envImpacts = result?.environmentImpacts.orEmpty()
            val appliedFixed = singleFixedSummary?.appliedEvents.orEmpty()
            if (envImpacts.isNotEmpty() || appliedFixed.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    appliedFixed.forEach { ev ->
                        val deltaText = when {
                            ev.netDamageDelta > 0 -> "-${ev.netDamageDelta}"
                            ev.netDamageDelta < 0 -> "+${-ev.netDamageDelta}"
                            else -> "0"
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${ev.labelJa} $deltaText",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    envImpacts.forEach { impact ->
                        val bg = if (impact.isApplied) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow
                        val fg = if (impact.isApplied) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        val dotColor = if (impact.isApplied) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        val borderColor = if (impact.isApplied) MaterialTheme.colorScheme.outline.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        Surface(
                            shape = CircleShape,
                            color = bg,
                            contentColor = fg,
                            border = BorderStroke(0.8.dp, borderColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = impact.nameJa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (impact.isApplied) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 3. Subtle Secondary Controls Row: Compact Queue + Add to Queue + Voice Input
            val enabledAttackCount = timelineSteps.count { it is TimelineStep.AttackSnapshot && it.enabled }
            val queueCount = timelineSteps.manualAttackCount()
            val hasMultiAttack = enabledAttackCount >= 2 && timelineResult != null
            val queueText = if (hasMultiAttack) {
                val summary = when (timelineResult.finalKoVerdict) {
                    KoVerdict.GUARANTEED_KO -> "確定"
                    KoVerdict.RANDOM_KO -> "撃破${(timelineResult.finalKoProbability * 100.0).roundToInt()}%"
                    KoVerdict.GUARANTEED_SURVIVE -> "残${timelineResult.remainingPctMin}%"
                }
                "キュー($queueCount) 合算:$summary"
            } else {
                "キュー($queueCount)"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Compact neutral Queue button (never overpowers the primary calculation result)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasMultiAttack) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    contentColor = if (hasMultiAttack) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenTimelineSheet)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_queue_list),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = queueText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (canAddAttack) {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (canAddAttack) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (canAddAttack) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = canAddAttack, onClick = onAddCurrentToQueue)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (canAddAttack) "+ キュー追加" else "追加上限",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Compact Voice Input Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .width(40.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenVoiceInput)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = "音声でまとめて入力",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PokemonHeaderBlock(
    side: BattleSide,
    tone: SectionCardTone,
    allSpecies: List<PokemonSpecies>,
    onOpenPokemonPicker: () -> Unit,
    onEditTypes: () -> Unit,
    onToggleMega: (String?) -> Unit,
    onToggleBattleForm: () -> Unit
) {
    val bs = side.species.baseStats
    val battleForm = BattleForm.fromSpecies(side.species)
    val megaForms = remember(side.species, allSpecies) {
        MegaItemSync.megaFormsFor(side.species, allSpecies)
    }
    val hasMega = megaForms.isNotEmpty() || side.species.isMega

    // Compact 2-row Plan 2: Left Large Sprite (56dp) + Center 2 rows (Name + Mega / Form / Base Stats) + Right Stacked Types
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenPokemonPicker),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PokemonSpriteIcon(
                    species = side.species,
                    isMegaEvolved = side.gimmick is GimmickState.MegaEvolved || side.species.isMega,
                    size = 56.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val nameStyle = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        lineHeight = 20.sp
                    )
                    val formSubStyle = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp
                    )
                    val displayName = if (battleForm != null) {
                        side.species.nameJa.substringBefore('(').trimEnd()
                    } else {
                        side.species.nameJa
                    }
                    // Row 1: Pokemon Name (1 line if it fits, else semantic form wrap) + Inline Form / Mega Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AdaptivePokemonNameText(
                            nameJa = displayName,
                            isMega = side.species.isMega && battleForm == null,
                            primaryStyle = nameStyle,
                            secondaryStyle = formSubStyle,
                            modifier = Modifier.weight(1f)
                        )
                        if (battleForm != null) {
                            InlineBattleFormChip(
                                tone = tone,
                                form = battleForm,
                                onClick = onToggleBattleForm
                            )
                        } else if (hasMega) {
                            MegaFormPicker(side.species, side.itemId, megaForms, onToggleMega) { stateDesc, clickLabel, onClick ->
                                InlineMegaChip(
                                    tone = tone,
                                    active = side.species.isMega,
                                    stateDesc = stateDesc,
                                    clickLabel = clickLabel,
                                    onClick = onClick
                                )
                            }
                        } else {
                            Text(
                                text = "▸",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Row 2: Compact hyphenated base stats (e.g. 108-130-95-80-85-102)
                    Text(
                        text = "${bs.hp}-${bs.atk}-${bs.def}-${bs.spa}-${bs.spd}-${bs.spe}",
                        style = ExpressiveTextStyles.microNumeric.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Far Right: Stacked interactive type pills (2 rows matching the 56dp sprite height)
        EffectiveTypeColumn(
            types = side.effectiveTypes,
            isCustomized = side.customTypes != null,
            onClick = onEditTypes
        )
    }
}

@Composable
private fun HpBoundaryWarning(result: DamageResult) {
    var expanded by remember { mutableStateOf(false) }
    SlimPillButton(
        label = "HP境界",
        iconRes = R.drawable.ic_warning,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = { expanded = true }
    )
    if (expanded) {
        val range = result.defenderStartHpRange
        val conservative = result.singleTurnKoProbability
        val optimistic = result.singleTurnKoProbabilityOptimistic
        val detail = if (conservative > 1e-12 || optimistic > 1e-12) {
            String.format(Locale.JAPAN, "撃破率は上限側で %.1f%%、下限側で %.1f%% です。", conservative * 100, optimistic * 100)
        } else {
            "実HPによって撃破に必要な攻撃回数が変わります。"
        }
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text("開始HP%の境界") },
            text = {
                Text("このHP%に対応する実HPは ${range.minHp}〜${range.maxHp} です。\n\n$detail 計算結果は実HPの上限を基準に表示しています。")
            },
            confirmButton = { TextButton(onClick = { expanded = false }) { Text("閉じる") } }
        )
    }
}

@Composable
private fun InlineBattleFormChip(tone: SectionCardTone, form: BattleForm, onClick: () -> Unit) {
    val active = form.isAlternate
    val shape = if (active) RoundedCornerShape(10.dp) else CircleShape
    Surface(
        shape = shape,
        color = if (active) tone.headerContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = if (active) tone.headerOnContainer else tone.accent,
        border = BorderStroke(1.2.dp, tone.accent.copy(alpha = if (active) 0.9f else 0.55f)),
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .clickable(
                role = Role.Button,
                onClickLabel = "${form.other.label}に切り替え",
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = form.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun InlineMegaChip(
    tone: SectionCardTone,
    active: Boolean,
    stateDesc: String,
    clickLabel: String,
    onClick: () -> Unit
) {
    val shape = if (active) RoundedCornerShape(12.dp) else CircleShape
    Surface(
        shape = shape,
        color = if (active) tone.headerContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = if (active) tone.headerOnContainer else tone.accent,
        border = BorderStroke(
            width = 1.3.dp,
            color = tone.accent.copy(alpha = if (active) 0.85f else 0.7f)
        ),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .widthIn(min = 58.dp)
            .clip(shape)
            .semantics { stateDescription = stateDesc }
            .clickable(
                role = Role.Button,
                onClickLabel = clickLabel,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "メガ",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    lineHeight = 16.sp
                ),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SectionPickerChip(
    prefix: String,
    value: String,
    canClear: Boolean = false,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(
                start = 8.dp,
                end = if (canClear && onClear != null) 3.dp else 8.dp,
                top = 7.dp,
                bottom = 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            AutoShrinkSingleLineText(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                minFontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            if (canClear && onClear != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "${prefix}をなしにする",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionItemPickerChip(
    prefix: String,
    value: String,
    itemId: String?,
    itemCategory: ItemCategory?,
    canClear: Boolean = false,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(
                start = 8.dp,
                end = if (canClear && onClear != null) 3.dp else 8.dp,
                top = 7.dp,
                bottom = 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!itemId.isNullOrBlank()) {
                ItemSpriteIcon(
                    itemId = itemId,
                    category = itemCategory,
                    size = 18.dp
                )
            } else {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            AutoShrinkSingleLineText(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                minFontSize = 10.sp,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f)
            )
            if (canClear && onClear != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "${prefix}をなしにする",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PartyQuickLoadSheet(
    targetTitle: String,
    parties: List<PartyUiItem>,
    savedPokemon: List<SavedPokemonUiItem>,
    onSelect: (SavedPokemonUiItem) -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialPartyId = remember(parties) {
        parties.firstOrNull { it.filledCount > 0 }?.id
    }
    var selectedPartyId by remember(parties) { mutableStateOf<Long?>(initialPartyId) }
    var searchQuery by remember { mutableStateOf("") }

    val baseItems = remember(parties, savedPokemon, selectedPartyId) {
        if (selectedPartyId == null) {
            savedPokemon
        } else {
            parties.firstOrNull { it.id == selectedPartyId }
                ?.slots
                ?.mapNotNull { it.pokemon }
                .orEmpty()
        }
    }
    val displayedItems = remember(baseItems, searchQuery) {
        filterSavedPokemon(baseItems, searchQuery)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = targetTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            if (savedPokemon.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "マイポケモンが未登録です。「パーティ」タブから登録できます。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                // Party Filter Chips + All BOX Chip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parties.forEach { party ->
                        ExpressiveMorphToggleChip(
                            label = "${party.name} (${party.filledCount}/6)",
                            selected = selectedPartyId == party.id,
                            onToggle = { selectedPartyId = party.id },
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    ExpressiveMorphToggleChip(
                        label = "マイポケモン一覧 (${savedPokemon.size})",
                        selected = selectedPartyId == null,
                        onToggle = { selectedPartyId = null },
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                PartyInlineSearchBar(
                    query = searchQuery,
                    placeholder = "名前・種族・特性・道具で検索",
                    onQueryChange = { searchQuery = it }
                )

                if (displayedItems.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "「$searchQuery」に一致するポケモンが見つかりません。"
                            } else {
                                "このパーティにはまだポケモンが割り当てられていません。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(displayedItems, key = { idx, it -> "${it.id}_$idx" }) { index, item ->
                            val sp = item.species
                            SegmentedListItem(
                                onClick = { onSelect(item) },
                                shapes = ListItemDefaults.segmentedShapes(index = index, count = displayedItems.size),
                                colors = ListItemDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                leadingContent = {
                                    if (sp != null) {
                                        PokemonSpriteIcon(
                                            species = sp,
                                            isMegaEvolved = item.isMegaDefault || sp.isMega,
                                            size = 40.dp
                                        )
                                    }
                                },
                                supportingContent = {
                                    val spStr = "H${item.spread.hp} A${item.spread.atk} B${item.spread.def} C${item.spread.spa} D${item.spread.spd} S${item.spread.spe}"
                                    Text(
                                        text = "${item.nature.labelJa}・${item.itemNameJa ?: "道具なし"}・${item.abilityNameJa ?: "特性なし"}・$spStr",
                                        style = ExpressiveTextStyles.microNumeric,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                content = {
                                    Text(
                                        text = item.nickname.ifBlank { sp?.nameJa ?: item.speciesId },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun shouldShowGroundedToggle(side: BattleSide): Boolean =
    side.isGroundedOverride == true ||
        PokemonType.FLYING in side.effectiveTypes ||
        (side.abilityActive && BattleIds.isLevitateAbility(side.abilityId)) ||
        (side.itemActive && side.itemId == BattleIds.AIR_BALLOON)

private fun conditionalAbilityToggleLabel(abilityId: String?, isAttacker: Boolean): String? = when (abilityId) {
    BattleIds.GUTS -> if (isAttacker) "こんじょう発動" else null
    BattleIds.TOXIC_BOOST -> if (isAttacker) "どくぼうそう発動" else null
    BattleIds.FLASH_FIRE -> if (isAttacker) "もらいび発動" else null
    BattleIds.BLAZE -> if (isAttacker) "もうか発動" else null
    BattleIds.TORRENT -> if (isAttacker) "げきりゅう発動" else null
    BattleIds.OVERGROW -> if (isAttacker) "しんりょく発動" else null
    BattleIds.SWARM -> if (isAttacker) "むしのしらせ発動" else null
    BattleIds.ANALYTIC -> if (isAttacker) "アナライズ発動" else null
    BattleIds.PROTOSYNTHESIS -> "こだいかっせい発動"
    BattleIds.QUARK_DRIVE -> "クォークチャージ発動"
    BattleIds.UNBURDEN -> "かるわざ発動"
    BattleIds.SLOW_START -> "スロースタート発動"
    else -> null
}

private fun NatureModifier.toSign(): Int = when (this) {
    NatureModifier.UP -> 1
    NatureModifier.NEUTRAL -> 0
    NatureModifier.DOWN -> -1
}

private data class AllyAbilityOption(
    val title: String,
    val conditionDesc: String,
    val checked: Boolean,
    val onToggle: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllyAbilitiesBottomSheet(
    attackerSide: com.pokechamp.calc.domain.model.SideConditions,
    onTogglePowerSpot: () -> Unit,
    onToggleBattery: () -> Unit,
    onToggleSteelySpirit: () -> Unit,
    onTogglePlusMinus: () -> Unit,
    onToggleFlowerGift: () -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = listOf(
        AllyAbilityOption(
            title = "パワースポット",
            conditionDesc = "条件: 味方の攻撃技の威力 1.3倍",
            checked = attackerSide.powerSpot,
            onToggle = onTogglePowerSpot
        ),
        AllyAbilityOption(
            title = "バッテリー",
            conditionDesc = "条件: 味方の特殊技の威力 1.3倍",
            checked = attackerSide.battery,
            onToggle = onToggleBattery
        ),
        AllyAbilityOption(
            title = "はがねのせいしん",
            conditionDesc = "条件: はがねタイプ技の威力 1.5倍（本人特性とは別枠で重複）",
            checked = attackerSide.steelySpirit,
            onToggle = onToggleSteelySpirit
        ),
        AllyAbilityOption(
            title = "プラス／マイナス",
            conditionDesc = "条件: 攻撃側の特性がプラスまたはマイナス時に特攻 1.5倍",
            checked = attackerSide.plusMinus,
            onToggle = onTogglePlusMinus
        ),
        AllyAbilityOption(
            title = "フラワーギフト",
            conditionDesc = "条件: 天候がはれ時に物理攻撃（ボディプレス除く）の攻撃 1.5倍（本人特性とは別枠で重複）",
            checked = attackerSide.flowerGift,
            onToggle = onToggleFlowerGift
        )
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "味方の特性（ダブル）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "味方の場にいるポケモンの特性による火力補正（本人の特性と別枠で判定）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            options.forEachIndexed { index, opt ->
                val shape = ListItemDefaults.segmentedShapes(index = index, count = options.size).shape
                Surface(
                    shape = shape,
                    color = if (opt.checked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .clickable { opt.onToggle() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = opt.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = opt.conditionDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = opt.checked,
                            onCheckedChange = { opt.onToggle() }
                        )
                    }
                }
            }
        }
    }
}
