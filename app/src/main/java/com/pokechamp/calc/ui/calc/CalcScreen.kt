package com.pokechamp.calc.ui.calc

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonTypeEditorDialog
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.VoiceInputCallbacks
import com.pokechamp.calc.ui.components.VoiceInputSheet
import com.pokechamp.calc.ui.components.rememberReduceMotion
import com.pokechamp.calc.ui.components.sharePlainText
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CalcScreen(
    state: CalcUiState,
    callbacks: CalcScreenCallbacks,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    bottomNavPadding: Dp = 0.dp
) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val sectionTones = LocalSectionToneScheme.current
    val catalog = state.catalog

    if (state.isLoading || catalog == null || state.attacker == null || state.defender == null || state.selectedMove == null) {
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

    LaunchedEffect(catalog) {
        withContext(Dispatchers.Default) { catalog.voiceParser }
    }
    val attacker = state.attacker
    val defender = state.defender
    val move = state.damageResult?.move ?: state.selectedMove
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

    val voiceMessages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val voiceOpen = state.isVoiceInputSheetOpen

    // Keep the last active voice sheet snapshot during exit animation so it doesn't flash empty 0/3 cards while sliding out.
    var lastOpenVoiceState by remember { mutableStateOf<CalcUiState?>(null) }
    if (voiceOpen) {
        lastOpenVoiceState = state
    }
    val voiceSheetState = if (voiceOpen) state else (lastOpenVoiceState ?: state)

    val bgScale by animateFloatAsState(
        targetValue = if (voiceOpen && !reduceMotion) 0.955f else 1f,
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.defaultSpatial(),
        label = "calcBgScale"
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (voiceOpen) 0.22f else 1f,
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastEffects(),
        label = "calcBgAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Vertical))
                .padding(bottom = bottomNavPadding)
                .graphicsLayer {
                    scaleX = bgScale
                    scaleY = bgScale
                    alpha = bgAlpha
                }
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
                .verticalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AttackSectionCard(
                tone = sectionTones.attack,
                attacker = attacker,
                defender = defender,
                move = move,
                quickMoves = state.attackerQuickMoves.filter { it.isDamageCalculable },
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
                damageResult = state.damageResult,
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
            timelineSteps = state.timelineSteps,
            timelineResult = state.timelineResult,
            canAddAttack = move.isDamageCalculable &&
                (state.hasDifferentQueueTarget || !state.timelineSteps.hasReachedManualAttackLimit()),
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
                voiceMessages.currentSnackbarData?.dismiss()
                callbacks.onOpenVoiceInputSheet()
            }
        )
        }

        // Lightweight floating toast banner overlaid below the top header (never pushes layout)
        SnackbarHost(
            hostState = voiceMessages,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 52.dp, start = 12.dp, end = 12.dp)
        ) { message ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
                tonalElevation = 1.dp,
                shadowElevation = 3.dp,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = message.visuals.message,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "通知を閉じる",
                                    onClick = { message.dismiss() }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "閉じる",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClick = { message.performAction() })
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "元に戻す",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        message.dismiss()
                                        callbacks.onOpenVoiceInputSheet(followUp = true)
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "続けて話す",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = voiceOpen,
            enter = if (reduceMotion) {
                fadeIn(ExpressiveMotion.reducedMotionSpec())
            } else {
                slideInVertically(
                    animationSpec = ExpressiveMotion.defaultSpatial(),
                    initialOffsetY = { (it * 0.22f).toInt() }
                ) + fadeIn(ExpressiveMotion.fastEffects()) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = ExpressiveMotion.defaultSpatial()
                )
            },
            exit = if (reduceMotion) {
                fadeOut(ExpressiveMotion.reducedMotionSpec())
            } else {
                slideOutVertically(
                    animationSpec = ExpressiveMotion.fastSpatial(),
                    targetOffsetY = { (it * 0.18f).toInt() }
                ) + fadeOut(ExpressiveMotion.fastEffects())
            },
            modifier = Modifier.fillMaxSize()
        ) {
            VoiceInputSheet(
                state = voiceSheetState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {},
                callbacks = VoiceInputCallbacks(
                    onSwap = callbacks::onSwapSides,
                    onBeginEdit = callbacks::onBeginVoiceEdit,
                    onUndoEdit = callbacks::onUndoVoiceEdit,
                    onApplyCommand = callbacks::onApplyVoiceCommand,
                    onApplied = { summary ->
                        scope.launch {
                            voiceMessages.currentSnackbarData?.dismiss()
                            if (voiceMessages.showSnackbar(summary, "元に戻す", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                                callbacks.onUndoVoiceCommand()
                            }
                        }
                    },
                    onDismiss = callbacks::onDismissVoiceInputSheet,
                    onOpenDetailDialog = callbacks::onOpenDetailDialog,
                    calcCallbacks = callbacks
                )
            )
        }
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
                    sharePlainText(context, text)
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
            catalog = catalog,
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
            catalog = catalog,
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
            catalog = catalog,
            species = attacker.species,
            format = state.field.format,
            prioritizeDamaging = true,
            recommendedIds = state.attackerQuickMoves.map { it.id },
            initialLearnableOnly = true,
            damageCalculableOnly = true,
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
            onDismiss = callbacks::onDismissPicker,
            showConcreteTypeBoostItems = move.specialRule == MoveSpecialRule.FLING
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
                    sharePlainText(context, text, "加算タイムラインを共有")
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
    onReset: () -> Unit,
    onOpenSettings: () -> Unit
) {
    AppTopHeaderBar(
        edgeToEdge = false,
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
