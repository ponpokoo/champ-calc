package com.pokechamp.calc.ui.calc

import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.pokechamp.calc.ui.components.VoiceInputSheet
import com.pokechamp.calc.ui.components.sharePlainText
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme

@Composable
fun CalcScreen(
    state: CalcUiState,
    callbacks: CalcScreenCallbacks,
    onOpenSettings: () -> Unit = {},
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
