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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.StatCalculator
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
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.ContextualSpeedPanel
import com.pokechamp.calc.ui.components.ContextualSpeedState
import com.pokechamp.calc.ui.components.DefenderHpGauge
import com.pokechamp.calc.ui.components.DefenderHpGaugeState
import com.pokechamp.calc.ui.components.EffectiveTypeRow
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.NatureAndStageRow
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.PokemonTypeEditorDialog
import com.pokechamp.calc.ui.components.StatAndSpStepperRow
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.fixedEventItemId
import com.pokechamp.calc.ui.party.SavedPokemonUiItem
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
    fun onSelectAttackerItem(item: ItemData?)
    fun onSelectDefenderItem(item: ItemData?)
    fun onToggleAttackerMega(megaFormId: String?)
    fun onToggleDefenderMega(megaFormId: String?)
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
    fun onToggleAttackerParalyzed()
    fun onToggleDefenderParalyzed()
    fun onToggleAttackerTailwind()
    fun onToggleDefenderTailwind()
    fun onToggleCriticalHit()
    fun onToggleHelpingHand()
    fun onToggleSingleTargetOverride()
    fun onSetManualHitCount(count: Int?)
    fun onToggleProtectActive()
    fun onDefenderHpPercentChange(percent: Int)
    fun onSelectBattleFormat(format: BattleFormat)
    fun onSelectWeather(weather: Weather)
    fun onSelectTerrain(terrain: Terrain)
    fun onToggleReflect()
    fun onToggleLightScreen()
    fun onToggleAuroraVeil()
    fun onToggleFriendGuard()
    fun onToggleBattery()
    fun onTogglePowerSpot()
    fun onSwapSides()
    fun onResetModifiers()
    fun onAddCurrentToQueue()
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
            allItems = state.allItems
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // ============================================================
        // 1. ULTRA-SIMPLE TOP HEADER BAR (~48dp): 攻防交代 | ChampCalc | リセット
        // ============================================================
        SimpleTopHeaderBar(
            onSwapSides = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                callbacks.onSwapSides()
            },
            onReset = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                callbacks.onResetModifiers()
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
                damageResult = state.damageResult,
                timelineSteps = state.timelineSteps,
                showBothDefenseStats = state.showBothDefenseStats,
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
            timelineSteps = state.timelineSteps,
            timelineResult = state.timelineResult,
            onOpenDetailDialog = callbacks::onOpenDetailDialog,
            onOpenTimelineSheet = callbacks::onOpenTimelineSheet,
            onAddCurrentToQueue = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                callbacks.onAddCurrentToQueue()
                Toast.makeText(context, "加算キューに追加しました", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // ============================================================
    // DIALOGS & MODAL BOTTOM SHEETS
    // ============================================================
    if (state.isDetailDialogOpen && state.damageResult != null) {
        CalcDetailDialog(
            attacker = attacker,
            defender = defender,
            move = move,
            result = state.damageResult,
            critResult = state.critDamageResult,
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
            onSelect = callbacks::onSelectAttackerSpecies,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.DEFENDER_POKEMON -> PokemonQuickPickerSheet(
            title = "防御側ポケモンを選択",
            speciesList = state.allSpecies,
            recentIds = state.recentPokemonIds,
            onSelect = callbacks::onSelectDefenderSpecies,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.MOVE -> MoveQuickPickerSheet(
            title = "技を選択",
            moves = state.allMoves,
            recommendedIds = (state.attackerQuickMoves.map { it.id } + attacker.species.signatureMoveIds).distinct(),
            onSelect = callbacks::onSelectMove,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.ATTACKER_ABILITY -> AbilityQuickPickerSheet(
            title = "攻撃側の特性を選択",
            abilities = state.allAbilities,
            speciesAbilityIds = attacker.species.abilityIds,
            onSelect = callbacks::onSelectAttackerAbility,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.DEFENDER_ABILITY -> AbilityQuickPickerSheet(
            title = "防御側の特性を選択",
            abilities = state.allAbilities,
            speciesAbilityIds = defender.species.abilityIds,
            onSelect = callbacks::onSelectDefenderAbility,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.ATTACKER_ITEM -> ItemQuickPickerSheet(
            title = "攻撃側の道具を選択",
            items = state.allItems,
            onSelect = callbacks::onSelectAttackerItem,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.DEFENDER_ITEM -> ItemQuickPickerSheet(
            title = "防御側の道具を選択",
            items = state.allItems,
            onSelect = callbacks::onSelectDefenderItem,
            onDismiss = callbacks::onDismissPicker
        )

        CalcPickerTarget.NONE -> Unit
    }

    if (state.isTimelineSheetOpen) {
        AdditiveTimelineSheet(
            steps = state.timelineSteps,
            result = state.timelineResult,
            onMoveStep = callbacks::onMoveTimelineStep,
            onToggleStep = callbacks::onToggleTimelineStep,
            onRemoveStep = callbacks::onRemoveTimelineStep,
            onToggleFixedEvent = callbacks::onToggleFixedEventInQueue,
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
}

@Composable
private fun SimpleTopHeaderBar(
    onSwapSides: () -> Unit,
    onReset: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSwapSides)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_swap_vert),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "攻防交代",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(
                text = "ChampCalc",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onReset)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_restart_alt),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "リセット",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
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
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    callbacks: CalcScreenCallbacks
) {
    val stats = StatCalculator.calculateAll(attacker)
    val primaryAtkStat = when {
        move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPA
        else -> StatType.ATK
    }
    val abilityName = allAbilities.firstOrNull { it.id == attacker.abilityId }?.nameJa ?: "なし"
    val item = allItems.firstOrNull { it.id == attacker.itemId }
    val itemName = item?.nameJa ?: "なし"
    val movePalette = LocalTypeColorScheme.current[move.type.toVisualKey()]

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
                // Base Stats Mini Strip + Tappable Effective Types
                BaseStatsAndTypesStrip(
                    side = attacker,
                    onEditTypes = { callbacks.onOpenTypeEditor(asAttacker = true) }
                )

                // Name Row: PokemonSpriteIcon(32dp) + Name Picker + Inline ⚡メガ
                PokemonNameAndMegaRow(
                    side = attacker,
                    onOpenPokemonPicker = { callbacks.onOpenPicker(CalcPickerTarget.ATTACKER_POKEMON) },
                    onToggleMega = callbacks::onToggleAttackerMega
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

                HorizontalDivider(color = tone.border.copy(alpha = 0.6f))

                // Move Row: Move Name Pill + Category + Power + Optional Multi-Hit Dropdown
                val isMultiHit = move.hitRule == MoveHitRule.VARIABLE_2_TO_5 || move.hitRule == MoveHitRule.TRIPLE_AXEL_SCALING
                var hitMenuExpanded by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { callbacks.onOpenPicker(CalcPickerTarget.MOVE) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.2.dp, movePalette.accent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                TypePillBadge(type = move.type.toVisualKey(), compact = true)
                                Text(
                                    text = move.nameJa,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = movePalette.container
                                ) {
                                    Text(
                                        text = "${move.category.labelJa} ${damageResult?.finalMovePower ?: move.basePower}",
                                        style = ExpressiveTextStyles.microNumeric,
                                        fontWeight = FontWeight.Black,
                                        color = movePalette.onContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "▸",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Multi-hit Count Dropdown Pill (only shown for multi-hit moves!)
                    if (isMultiHit) {
                        val hitOptions = if (move.hitRule == MoveHitRule.TRIPLE_AXEL_SCALING) listOf(1, 2, 3) else listOf(2, 3, 4, 5)
                        val currentHits = field.manualHitCount ?: hitOptions.last()
                        Box {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { hitMenuExpanded = true }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${currentHits}回 ▾",
                                        style = ExpressiveTextStyles.statNumeric,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = hitMenuExpanded,
                                onDismissRequest = { hitMenuExpanded = false }
                            ) {
                                hitOptions.forEach { cnt ->
                                    DropdownMenuItem(
                                        text = { Text("${cnt}回ヒット") },
                                        onClick = {
                                            hitMenuExpanded = false
                                            callbacks.onSetManualHitCount(cnt)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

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
                ContextualSpeedPanel(
                    state = ContextualSpeedState(
                        visible = move.isSpeedDependent,
                        moveName = move.nameJa,
                        computedBasePower = speedDetail?.computedBasePower ?: move.basePower,
                        attackerSpeedSp = attacker.spread.spe,
                        attackerActualSpeed = stats.spe,
                        attackerEffectiveSpeed = speedDetail?.attackerEffectiveSpeed ?: stats.spe,
                        attackerNatureSign = attacker.nature.modifierFor(StatType.SPE).toSign(),
                        attackerSpeedStage = attacker.stages.spe,
                        attackerParalyzed = attacker.status == StatusCondition.PARALYSIS,
                        attackerTailwind = field.attackerSide.tailwind,
                        defenderSpeedSp = defender.spread.spe,
                        defenderActualSpeed = defStats.spe,
                        defenderEffectiveSpeed = speedDetail?.defenderEffectiveSpeed ?: defStats.spe,
                        defenderNatureSign = defender.nature.modifierFor(StatType.SPE).toSign(),
                        defenderSpeedStage = defender.stages.spe,
                        defenderParalyzed = defender.status == StatusCondition.PARALYSIS,
                        defenderTailwind = field.defenderSide.tailwind
                    ),
                    onAttackerSpChange = { callbacks.onAttackerSpChange(StatType.SPE, it) },
                    onAttackerNatureChange = { callbacks.onAttackerNatureSignChange(StatType.SPE, it) },
                    onAttackerStageChange = { callbacks.onAttackerStageChange(StatType.SPE, it) },
                    onAttackerParalyzedToggle = callbacks::onToggleAttackerParalyzed,
                    onAttackerTailwindToggle = callbacks::onToggleAttackerTailwind,
                    onDefenderSpChange = { callbacks.onDefenderSpChange(StatType.SPE, it) },
                    onDefenderNatureChange = { callbacks.onDefenderNatureSignChange(StatType.SPE, it) },
                    onDefenderStageChange = { callbacks.onDefenderStageChange(StatType.SPE, it) },
                    onDefenderParalyzedToggle = callbacks::onToggleDefenderParalyzed,
                    onDefenderTailwindToggle = callbacks::onToggleDefenderTailwind
                )

                // Attack Checkboxes / Toggle Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpressiveMorphToggleChip(
                        label = "やけど",
                        selected = attacker.status == StatusCondition.BURN,
                        onToggle = callbacks::onToggleAttackerBurn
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
                        onToggle = callbacks::onToggleHelpingHand
                    )
                    ExpressiveMorphToggleChip(
                        label = "パワースポット",
                        selected = field.attackerSide.powerSpot,
                        onToggle = callbacks::onTogglePowerSpot
                    )
                    ExpressiveMorphToggleChip(
                        label = "バッテリー",
                        selected = field.attackerSide.battery,
                        onToggle = callbacks::onToggleBattery
                    )
                    if (field.format == BattleFormat.DOUBLES && move.isSpread) {
                        ExpressiveMorphToggleChip(
                            label = "単体当て(1.0x)",
                            selected = field.isSingleTargetOverride,
                            onToggle = callbacks::onToggleSingleTargetOverride
                        )
                    }
                }
            }
        }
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
    damageResult: DamageResult?,
    timelineSteps: List<TimelineStep>,
    showBothDefenseStats: Boolean,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    callbacks: CalcScreenCallbacks
) {
    val semantics = LocalBattleSemanticColors.current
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
    val fixedCounts = remember(timelineSteps) {
        timelineSteps.filterIsInstance<TimelineStep.FixedEvent>()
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
                BaseStatsAndTypesStrip(
                    side = defender,
                    onEditTypes = { callbacks.onOpenTypeEditor(asAttacker = false) }
                )

                PokemonNameAndMegaRow(
                    side = defender,
                    onOpenPokemonPicker = { callbacks.onOpenPicker(CalcPickerTarget.DEFENDER_POKEMON) },
                    onToggleMega = callbacks::onToggleDefenderMega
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

                // Draggable Expressive Remaining HP% Wave Bar (NO % preset chips, zero vertical jitter!)
                if (damageResult != null) {
                    val maxHpF = damageResult.defenderMaxHp.coerceAtLeast(1).toFloat()
                    val startMax = damageResult.defenderStartHpRange.maxHp
                    val remMin = (startMax - damageResult.maxDamage).coerceAtLeast(0) / maxHpF
                    val remMax = (startMax - damageResult.minDamage).coerceAtLeast(0) / maxHpF
                    val boundaryWarning = if (damageResult.hasHpBoundaryDivergence) {
                        val hasOneTurnKo = damageResult.singleTurnKoProbability > 1e-12 ||
                            damageResult.singleTurnKoProbabilityOptimistic > 1e-12
                        if (hasOneTurnKo) {
                            val cPct = String.format(Locale.JAPAN, "%.1f%%", damageResult.singleTurnKoProbability * 100.0)
                            val oPct = String.format(Locale.JAPAN, "%.1f%%", damageResult.singleTurnKoProbabilityOptimistic * 100.0)
                            "実HP ${damageResult.defenderStartHpRange.minHp}〜${damageResult.defenderStartHpRange.maxHp} 境界ズレあり (安全側 $cPct / 楽観側 $oPct)"
                        } else {
                            "実HP ${damageResult.defenderStartHpRange.minHp}〜${damageResult.defenderStartHpRange.maxHp} で確定数境界ズレあり"
                        }
                    } else {
                        null
                    }
                    DefenderHpGauge(
                        state = DefenderHpGaugeState(
                            startHpPercent = defenderHpPercent,
                            maxHp = damageResult.defenderMaxHp,
                            startHpMin = damageResult.defenderStartHpRange.minHp,
                            startHpMax = damageResult.defenderStartHpRange.maxHp,
                            remainingHpMinFraction = remMin,
                            remainingHpMaxFraction = remMax,
                            isRollKoZone = damageResult.koVerdict == KoVerdict.RANDOM_KO,
                            boundaryWarningText = boundaryWarning
                        ),
                        onHpPercentChange = callbacks::onDefenderHpPercentChange
                    )
                }

                // Defense Toggle Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpressiveMorphToggleChip(
                        label = "まもる",
                        selected = field.isProtectActive,
                        onToggle = callbacks::onToggleProtectActive
                    )
                    ExpressiveMorphToggleChip(
                        label = "リフレクター ($wallLabel)",
                        selected = field.defenderSide.reflect,
                        onToggle = callbacks::onToggleReflect
                    )
                    ExpressiveMorphToggleChip(
                        label = "ひかりのかべ ($wallLabel)",
                        selected = field.defenderSide.lightScreen,
                        onToggle = callbacks::onToggleLightScreen
                    )
                    ExpressiveMorphToggleChip(
                        label = "オーロラベール ($wallLabel)",
                        selected = field.defenderSide.auroraVeil,
                        onToggle = callbacks::onToggleAuroraVeil
                    )
                    ExpressiveMorphToggleChip(
                        label = "フレンドガード",
                        selected = field.defenderSide.friendGuard,
                        onToggle = callbacks::onToggleFriendGuard
                    )
                }

                // Fixed-Event Chips in FlowRow (ステロ/オボン: single ON/OFF toggle; others: repeatable +1 add)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "定数ダメージ・回復 (ステロ/オボン: ON/OFF ・ 他: 加算)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DEFAULT_QUICK_FIXED_EVENTS.take(6).forEach { chip ->
                            val count = fixedCounts[chip.type] ?: 0
                            val isSingle = chip.type.isSingleInstanceEvent()
                            val active = count > 0
                            val chipTone = if (chip.type.isRecovery) semantics.recoveryEvent else semantics.fixedDamageEvent
                            val spriteItemId = fixedEventItemId(chip.type)
                            val shape = if (active) RoundedCornerShape(10.dp) else CircleShape
                            val chipLabel = when {
                                isSingle && active -> "✓ ${chip.shortLabel}"
                                isSingle -> chip.shortLabel
                                count > 0 -> "${chip.shortLabel} ×$count"
                                else -> "+${chip.shortLabel}"
                            }
                            Surface(
                                shape = shape,
                                color = if (active) chipTone.container else MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = if (active) chipTone.onContainer else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    width = if (active) 1.4.dp else 0.8.dp,
                                    color = if (active) chipTone.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(shape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        callbacks.onToggleFixedEventInQueue(chip.type)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (spriteItemId != null) {
                                        ItemSpriteIcon(
                                            itemId = spriteItemId,
                                            category = if (chip.type.isRecovery) ItemCategory.SURVIVAL_BERRY else ItemCategory.FIXED_EVENT,
                                            size = 15.dp,
                                            tintFallback = if (active) chipTone.onContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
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
                // 対戦形式: [シングル | ダブル]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("対戦形式", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ExpressiveConnectedButtonGroup(
                        items = BattleFormat.entries,
                        selectedItem = field.format,
                        onSelect = callbacks::onSelectBattleFormat,
                        labelProvider = { it.labelJa },
                        minHeight = 40.dp
                    )
                }

                // 天候: [なし | あめ | はれ | すな | ゆき]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("天候", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ExpressiveConnectedButtonGroup(
                        items = weatherOrder,
                        selectedItem = field.weather,
                        onSelect = callbacks::onSelectWeather,
                        labelProvider = {
                            when (it) {
                                Weather.SANDSTORM -> "すな"
                                else -> it.labelJa
                            }
                        },
                        minHeight = 40.dp
                    )
                }

                // フィールド: [なし | エレキ | グラス | サイコ | ミスト]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("フィールド", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ExpressiveConnectedButtonGroup(
                        items = Terrain.entries,
                        selectedItem = field.terrain,
                        onSelect = callbacks::onSelectTerrain,
                        labelProvider = { it.labelJa },
                        minHeight = 40.dp
                    )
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
    timelineSteps: List<TimelineStep>,
    timelineResult: TimelineResult?,
    onOpenDetailDialog: () -> Unit,
    onOpenTimelineSheet: () -> Unit,
    onAddCurrentToQueue: () -> Unit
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

    val koTone = when {
        result == null -> semantics.safeSurvive
        result.koVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
        result.koVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
        result.hitsToKoMax <= 2 -> semantics.twoHitKo
        else -> semantics.safeSurvive
    }
    val barColor by animateColorAsState(
        targetValue = koTone.accent,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "floatingResultBarColor"
    )

    val shortVerdict = if (result != null) {
        when (result.koVerdict) {
            KoVerdict.GUARANTEED_KO -> "確1"
            KoVerdict.RANDOM_KO -> "乱1 ${(result.singleTurnKoProbability * 100.0).roundToInt()}%"
            KoVerdict.GUARANTEED_SURVIVE -> result.koSummaryJa
                .replace("確定", "確")
                .replace("乱数", "乱")
                .replace("発", "")
                .substringBefore("(")
                .trim()
        }
    } else {
        "—"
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
            // Top spacious 38dp row: Large キュー(N) button + Large + キュー追加 button
            val isMultiStep = timelineSteps.size >= 2
            val queueBg = if (isMultiStep) {
                when (timelineResult?.finalKoVerdict) {
                    KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo.container
                    KoVerdict.RANDOM_KO -> semantics.rollKo.container
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
            val queueFg = if (isMultiStep) {
                when (timelineResult?.finalKoVerdict) {
                    KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo.onContainer
                    KoVerdict.RANDOM_KO -> semantics.rollKo.onContainer
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
            } else {
                MaterialTheme.colorScheme.onSurface
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Large Queue Button (with combined KO summary when >= 2 steps)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = queueBg,
                    contentColor = queueFg,
                    border = BorderStroke(
                        width = if (isMultiStep) 1.dp else 0.8.dp,
                        color = if (isMultiStep) queueFg.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenTimelineSheet)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_queue_list),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        val queueText = if (isMultiStep && timelineResult != null) {
                            val summary = when (timelineResult.finalKoVerdict) {
                                KoVerdict.GUARANTEED_KO -> "確殺"
                                KoVerdict.RANDOM_KO -> "撃破${(timelineResult.finalKoProbability * 100.0).roundToInt()}%"
                                KoVerdict.GUARANTEED_SURVIVE -> "残${timelineResult.remainingPctMin}%"
                            }
                            "キュー(${timelineSteps.size}) $summary"
                        } else {
                            "キュー(${timelineSteps.size})"
                        }
                        Text(
                            text = queueText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Large + キュー追加 Primary Button
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onAddCurrentToQueue)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "+ キュー追加",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Main 64dp Result Row (Tap -> CalcDetailDialog) — enlarged bold readable numbers!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .clickable(onClick = onOpenDetailDialog)
                    .padding(horizontal = 8.dp),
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

                // Center: Large Damage Range (20sp Black) + HP Bar + Large % (14sp Bold) + Verdict Badge (13sp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (result != null) "${result.minDamage}〜${result.maxDamage}" else "—",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Black,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        Surface(
                            shape = CircleShape,
                            color = koTone.container,
                            contentColor = koTone.onContainer
                        ) {
                            Text(
                                text = shortVerdict,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Dual-tone remaining HP bar
                    val maxHpF = (result?.defenderMaxHp ?: 1).coerceAtLeast(1).toFloat()
                    val startHp = result?.defenderStartHpRange?.maxHp ?: 0
                    val remMaxFrac = if (result != null) ((startHp - result.minDamage).coerceAtLeast(0) / maxHpF).coerceIn(0f, 1f) else 1f
                    val remMinFrac = if (result != null) ((startHp - result.maxDamage).coerceAtLeast(0) / maxHpF).coerceIn(0f, 1f) else 1f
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

                    Text(
                        text = if (result != null) {
                            String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", result.minPercent, result.maxPercent)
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
    }
}

@Composable
private fun BaseStatsAndTypesStrip(
    side: BattleSide,
    onEditTypes: () -> Unit
) {
    val bs = side.species.baseStats
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "H${bs.hp} A${bs.atk} B${bs.def} C${bs.spa} D${bs.spd} S${bs.spe}",
            style = ExpressiveTextStyles.microNumeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        EffectiveTypeRow(
            types = side.effectiveTypes,
            compact = true,
            isCustomized = side.customTypes != null,
            onClick = onEditTypes
        )
    }
}

@Composable
private fun PokemonNameAndMegaRow(
    side: BattleSide,
    onOpenPokemonPicker: () -> Unit,
    onToggleMega: (String?) -> Unit
) {
    val hasMega = side.species.megaForms.isNotEmpty() || side.species.isMega

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenPokemonPicker),
            shape = RoundedCornerShape(14.dp),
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
                    size = 32.dp
                )
                Text(
                    text = side.species.nameJa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "▸",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (hasMega) {
            if (side.species.isMega) {
                InlineMegaChip(label = "⚡メガ中", active = true) { onToggleMega(null) }
            } else {
                side.species.megaForms.forEach { link ->
                    val shortTag = compactMegaLabel(link.labelJa, side.species.megaForms.size > 1)
                    InlineMegaChip(label = "⚡$shortTag", active = false) { onToggleMega(link.megaPokemonId) }
                }
            }
        }
    }
}

@Composable
private fun InlineMegaChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val shape = if (active) RoundedCornerShape(10.dp) else CircleShape
    Surface(
        shape = shape,
        color = if (active) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = if (active) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.tertiary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = if (active) 0.9f else 0.5f)),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun compactMegaLabel(rawLabel: String, hasMultiple: Boolean): String {
    if (!hasMultiple) return "メガ"
    return when {
        rawLabel.endsWith("X", ignoreCase = true) -> "メガX"
        rawLabel.endsWith("Y", ignoreCase = true) -> "メガY"
        rawLabel.endsWith("Z", ignoreCase = true) -> "メガZ"
        else -> rawLabel.take(4)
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
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = if (canClear && onClear != null) 4.dp else 10.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (canClear && onClear != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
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
                        modifier = Modifier.size(15.dp)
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
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = if (canClear && onClear != null) 4.dp else 10.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!itemId.isNullOrBlank()) {
                ItemSpriteIcon(
                    itemId = itemId,
                    category = itemCategory,
                    size = 22.dp
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (canClear && onClear != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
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
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PartyQuickLoadSheet(
    targetTitle: String,
    savedPokemon: List<SavedPokemonUiItem>,
    onSelect: (SavedPokemonUiItem) -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.70f)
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
                        text = "登録済みのマイポケモンがありません。下部ナビの「パーティ」タブから登録すると1タップで呼び出せます。",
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
                    itemsIndexed(savedPokemon, key = { _, it -> it.id }) { index, item ->
                        val sp = item.species
                        SegmentedListItem(
                            onClick = { onSelect(item) },
                            shapes = ListItemDefaults.segmentedShapes(index = index, count = savedPokemon.size),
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
                                    text = "${item.nature.labelJa} ・${item.itemNameJa ?: "なし"} ・$spStr",
                                    style = ExpressiveTextStyles.microNumeric,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            content = {
                                Text(
                                    text = item.nickname.ifBlank { sp?.nameJa ?: item.speciesId },
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun NatureModifier.toSign(): Int = when (this) {
    NatureModifier.UP -> 1
    NatureModifier.NEUTRAL -> 0
    NatureModifier.DOWN -> -1
}
