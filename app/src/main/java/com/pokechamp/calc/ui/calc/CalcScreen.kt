package com.pokechamp.calc.ui.calc

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import com.pokechamp.calc.ui.components.VoiceInputCallbacks
import com.pokechamp.calc.ui.components.VoiceInputSheet
import com.pokechamp.calc.ui.components.VoiceModelDialog
import kotlinx.coroutines.launch
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.HeaderIconButton
import com.pokechamp.calc.ui.components.HeaderPillButton
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonTypeEditorDialog
import com.pokechamp.calc.ui.components.sharePlainText
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme

@Composable
fun CalcScreen(
    state: CalcUiState,
    callbacks: CalcScreenCallbacks,
    onOpenSettings: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onFinishEdit: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState()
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

    var checkModel by rememberSaveable { mutableStateOf(false) }
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    if (checkModel && state.queueEdit == null) {
        VoiceModelDialog(
            onReady = {
                checkModel = false
                messages.currentSnackbarData?.dismiss()
                callbacks.onOpenVoiceInputSheet()
            },
            onDismiss = { checkModel = false }
        )
    }
    if (state.isVoiceInputSheetOpen && state.queueEdit == null) {
        VoiceInputSheet(
            committed = state,
            modifier = modifier,
            callbacks = VoiceInputCallbacks(
                onSwap = callbacks::onSwapSides,
                onBeginEdit = callbacks::onBeginVoiceEdit,
                onUndoEdit = callbacks::onUndoVoiceEdit,
                onApplyCommand = callbacks::onApplyVoiceCommand,
                onApplied = { summary ->
                    scope.launch {
                        if (messages.showSnackbar(summary, "元に戻す", duration = SnackbarDuration.Short) ==
                            SnackbarResult.ActionPerformed) callbacks.onUndoVoiceCommand()
                    }
                },
                onDismiss = callbacks::onDismissVoiceInputSheet,
                onOpenDetailDialog = callbacks::onOpenDetailDialog,
                calcCallbacks = callbacks
            )
        )
    } else Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // ============================================================
        // 1. ULTRA-SIMPLE TOP HEADER BAR (~48dp): 攻防交代 | ChampCalc | リセット | 設定
        // ============================================================
        SimpleTopHeaderBar(
            queueEditNumber = state.queueEdit?.number,
            onOpenVoice = { checkModel = true },
            onSwapSides = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                callbacks.onSwapSides()
            },
            onCancelEdit = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onFinishEdit(false)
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
                .padding(horizontal = ChampUiTokens.CalcScreenHorizontalPadding, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(ChampUiTokens.CardSpacing)
        ) {
            AttackSectionCard(
                tone = sectionTones.attack,
                attacker = attacker,
                defender = defender,
                move = move,
                state = state,
                callbacks = callbacks
            )

            DefenseSectionCard(
                tone = sectionTones.defense,
                defender = defender,
                move = move,
                state = state,
                callbacks = callbacks
            )

            FieldSectionCard(
                tone = sectionTones.field,
                field = state.field,
                callbacks = callbacks
            )

            Spacer(Modifier.height(4.dp))
        }

        // ============================================================
        // 3. BOTTOM FLOATING RESULT & QUEUE BAR (Fixed Height, Zero Jitter!)
        //    Tap main row -> CalcDetailDialog (Normal + Crit + 16 Rolls + Trace)
        // ============================================================
        SnackbarHost(messages)
        BottomFloatingResultBar(
            attacker = attacker,
            defender = defender,
            move = move,
            result = state.damageResult,
            state = state,
            onOpenDetailDialog = callbacks::onOpenDetailDialog,
            onOpenQueue = onOpenQueue,
            onFinishEdit = onFinishEdit,
            onAddCurrentToQueue = {
                if (callbacks.onAddCurrentToQueue()) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "現在の技を追加しました", Toast.LENGTH_SHORT).show()
                }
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

}

@Composable
private fun SimpleTopHeaderBar(
    queueEditNumber: Int?,
    onOpenVoice: () -> Unit,
    onSwapSides: () -> Unit,
    onCancelEdit: () -> Unit,
    onReset: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val editing = queueEditNumber != null
    val compact = LocalConfiguration.current.screenWidthDp < 380 || LocalDensity.current.fontScale > 1.1f
    AppTopHeaderBar(
        edgeToEdge = false,
        contentPadding = PaddingValues(start = 12.dp, end = 6.dp),
        horizontalSpacing = 6.dp,
        containerColor = if (editing) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        if (queueEditNumber != null) {
            HeaderPillButton(
                label = if (compact) "中止" else "キャンセル",
                iconRes = R.drawable.ic_close,
                onClick = onCancelEdit,
                onClickLabel = "キュー行の編集をキャンセル"
            )

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                AutoShrinkSingleLineText(
                    text = if (compact) "#$queueEditNumber 編集中" else "キュー #$queueEditNumber を編集中",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            HeaderIconButton(
                iconRes = R.drawable.ic_restart_alt,
                contentDescription = "入力リセット",
                onClickLabel = "入力をリセット",
                onClick = onReset
            )
        } else {
            HeaderPillButton(
                label = if (compact) "交代" else "攻防交代",
                iconRes = R.drawable.ic_swap_vert,
                onClick = onSwapSides,
                onClickLabel = "攻撃側と防御側を入れ替える"
            )

            BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val showTitle = maxWidth >= 48.dp + 62.dp * LocalDensity.current.fontScale
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showTitle) {
                        AutoShrinkSingleLineText(
                            text = "ChampCalc",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HeaderIconButton(
                        iconRes = R.drawable.ic_mic,
                        contentDescription = "音声入力",
                        onClickLabel = "音声入力を開く",
                        onClick = onOpenVoice
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                HeaderPillButton(
                    label = if (compact) "リセット" else "入力リセット",
                    iconRes = if (compact) null else R.drawable.ic_restart_alt,
                    onClick = onReset,
                    onClickLabel = "選択中のポケモンとキューを残して計算入力をリセット"
                )

                HeaderIconButton(
                    iconRes = R.drawable.ic_settings,
                    contentDescription = "設定",
                    onClickLabel = "設定画面を開く",
                    onClick = onOpenSettings
                )
            }
        }
    }
}
