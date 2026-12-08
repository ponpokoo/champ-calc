package com.pokechamp.calc.ui.party

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MegaFormLink
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.SpPreset
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.AdaptivePokemonNameText
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.TotalSpMeter
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.numericTextFieldValue
import com.pokechamp.calc.ui.components.resolveNumericTextFieldChange
import com.pokechamp.calc.ui.components.withAllSelected
import com.pokechamp.calc.ui.theme.ExpressiveSegmentedShapes
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey

/**
 * Full-screen My Pokemon registration & editing dialog.
 * Designed around a clean, single-glance 6-stat input table (H/A/B/C/D/S) with:
 * - Bidirectional Nature dropdown <-> per-stat red(+)/blue(-) modifier toggles
 * - Direct SP input + smart [0 | 32] buttons that clamp cleanly to the 66 SP total cap
 * - Direct actual-stat input + [- / +] steppers that reverse-calculate SP
 * - Safe discard confirmation when closing with unsaved edits
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyPokemonEditorDialog(
    editor: PokemonEditorState,
    battleFormat: BattleFormat,
    allSpecies: List<PokemonSpecies>,
    allMoves: List<MoveData>,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    callbacks: PartyScreenCallbacks
) {
    var showSpeciesPicker by remember(editor.editingId, editor.openSpeciesPickerOnStart) {
        mutableStateOf(editor.openSpeciesPickerOnStart)
    }
    var showAbilityPicker by remember { mutableStateOf(false) }
    var showItemPicker by remember { mutableStateOf(false) }
    var editingMoveSlot by remember { mutableStateOf<Int?>(null) }
    var swapSourceMoveSlot by remember { mutableStateOf<Int?>(null) }
    var showNatureMenu by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val sectionTones = LocalSectionToneScheme.current

    fun requestClose() {
        focusManager.clearFocus()
        if (editor.isDirty) {
            showDiscardConfirm = true
        } else {
            callbacks.onDismissEditor()
        }
    }

    val stats = remember(editor.species, editor.spread, editor.nature) {
        StatCalculator.calculateAll(editor.species, editor.spread, editor.nature)
    }
    val abilityName = remember(allAbilities, editor.abilityId) {
        allAbilities.firstOrNull { it.id == editor.abilityId }?.nameJa ?: "特性なし"
    }
    val resolvedItemId = remember(editor.species, editor.itemId, allSpecies) {
        MegaItemSync.resolveConcreteMegaStoneId(editor.species, editor.itemId, allSpecies)
    }
    val selectedItemObj = remember(allItems, resolvedItemId) {
        allItems.firstOrNull { it.id == resolvedItemId }
    }
    val itemName = selectedItemObj?.nameJa ?: "道具なし"
    val canSave = editor.spread.isValid
    val isSlotAssignment = editor.assignToPartyId != null && editor.assignToSlotIndex != null

    val baseSpecies = remember(editor.species, allSpecies) {
        if (editor.species.isMega) {
            allSpecies.firstOrNull { it.id == editor.species.baseSpeciesId } ?: editor.species
        } else {
            editor.species
        }
    }
    val megaForms = remember(baseSpecies) { orderedMegaFormsForEditor(baseSpecies.megaForms) }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, dialogView)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }

        BackHandler {
            requestClose()
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Shared 48dp Top Header Bar: Close | Title | Top-Right Save button
                AppTopHeaderBar(
                    contentPadding = PaddingValues(start = 4.dp, end = 12.dp),
                    horizontalSpacing = 4.dp
                ) {
                    IconButton(
                        onClick = ::requestClose,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "閉じる",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AutoShrinkSingleLineText(
                            text = if (editor.editingId == null) "マイポケモン登録" else "マイポケモン編集",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isSlotAssignment) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ) {
                                Text(
                                    text = "枠${editor.assignToSlotIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = canSave,
                                role = Role.Button,
                                onClickLabel = "マイポケモンを保存",
                                onClick = {
                                    focusManager.clearFocus()
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val slotNum = editor.assignToSlotIndex?.plus(1)
                                    callbacks.onSaveEditor(LoadCalcTarget.NONE)
                                    val msg = if (isSlotAssignment && slotNum != null) {
                                        "保存してスロット $slotNum にセットしました"
                                    } else {
                                        "保存しました"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (canSave) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            },
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shadowElevation = if (canSave) 2.dp else 0.dp,
                            modifier = Modifier.height(38.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_save),
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (isSlotAssignment) "保存してセット" else "保存",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Main Scrollable Form Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1) Pokemon Header Card (unified with CalcScreen's 2-row compact Pokemon card)
                    EditorPokemonHeaderCard(
                        species = editor.species,
                        isMegaEvolved = editor.isMegaDefault || editor.species.isMega,
                        megaForms = megaForms,
                        onOpenSpeciesPicker = {
                            focusManager.clearFocus()
                            showSpeciesPicker = true
                        },
                        onToggleMega = { nextTargetId ->
                            focusManager.clearFocus()
                            callbacks.onToggleEditorMega(nextTargetId)
                        }
                    )

                    // 2) Nature (full-width slim row) + Ability & Item (2-column single-line chips matching CalcScreen)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        focusManager.clearFocus()
                                        showNatureMenu = true
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "性格",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = editor.nature.labelJa,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (editor.nature.boosted != null && editor.nature.lowered != null) {
                                            Text(
                                                text = "${editor.nature.boosted.shortLabel}↑",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = sectionTones.attack.accent
                                            )
                                            Text(
                                                text = "${editor.nature.lowered.shortLabel}↓",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = sectionTones.defense.accent
                                            )
                                        } else {
                                            Text(
                                                text = "無補正",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                        contentDescription = "性格を選択",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showNatureMenu,
                                onDismissRequest = { showNatureMenu = false },
                                modifier = Modifier.heightIn(max = 360.dp)
                            ) {
                                Nature.PRACTICAL_LIST.forEach { nat ->
                                    val isSelected = nat == editor.nature
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = nat.labelJa,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                                if (nat.boosted != null && nat.lowered != null) {
                                                    Text(
                                                        text = "${nat.boosted.shortLabel}↑",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = sectionTones.attack.accent
                                                    )
                                                    Text(
                                                        text = "${nat.lowered.shortLabel}↓",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = sectionTones.defense.accent
                                                    )
                                                } else {
                                                    Text(
                                                        text = "無補正",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            showNatureMenu = false
                                            callbacks.onSelectEditorNature(nat)
                                        }
                                    )
                                }
                            }
                        }

                        // Ability & Item single-line picker chips matching CalcScreen
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorSingleLinePickerChip(
                                prefix = "特性",
                                value = abilityName,
                                leadingIcon = null,
                                canClear = !editor.abilityId.isNullOrBlank(),
                                onClear = { callbacks.onSelectEditorAbility(null) },
                                onClick = {
                                    focusManager.clearFocus()
                                    showAbilityPicker = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                            EditorSingleLinePickerChip(
                                prefix = "道具",
                                value = itemName,
                                leadingIcon = if (selectedItemObj != null) {
                                    {
                                        ItemSpriteIcon(
                                            itemId = selectedItemObj.id,
                                            category = selectedItemObj.category,
                                            size = 18.dp
                                        )
                                    }
                                } else {
                                    null
                                },
                                canClear = selectedItemObj != null,
                                onClear = { callbacks.onSelectEditorItem(null) },
                                onClick = {
                                    focusManager.clearFocus()
                                    showItemPicker = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 3) Quick SP Preset Chips (if master data provides presets for this species)
                    if (editor.species.spPresets.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "よく使う配分プリセット",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                editor.species.spPresets.forEach { preset: SpPreset ->
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                focusManager.clearFocus()
                                                callbacks.onApplyEditorPreset(preset)
                                            },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = preset.labelJa,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4) Single-Glance 6-Stat Input Table (inspired by compact stat calculator UX)
                    PartySixStatInputCard(
                        species = editor.species,
                        spread = editor.spread,
                        nature = editor.nature,
                        calculatedStats = stats,
                        onSpChange = callbacks::onSetEditorStatSp,
                        onStepActualStat = callbacks::onStepEditorActualStat,
                        onSetActualStat = callbacks::onSetEditorActualStat,
                        onToggleBoost = callbacks::onToggleEditorNatureBoost,
                        onToggleLower = callbacks::onToggleEditorNatureLower,
                        onResetSpread = callbacks::onResetEditorSpread
                    )

                    // 5) 4 Saved Move Slots in compact 2x2 grid (long-press to swap slots)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "保存技",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val swapFrom = swapSourceMoveSlot
                            if (swapFrom != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "枠${swapFrom + 1}の入替先をタップ",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "キャンセル",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { swapSourceMoveSlot = null }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "長押しで入替",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (row in 0 until 2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    for (col in 0 until 2) {
                                        val slot = row * 2 + col
                                        val moveId = editor.moveIds.getOrNull(slot)
                                        val move = allMoves.firstOrNull { it.id == moveId }
                                        EditorMoveSlotCard(
                                            slotIndex = slot,
                                            move = move,
                                            isSwapSource = swapSourceMoveSlot == slot,
                                            isSwapActive = swapSourceMoveSlot != null,
                                            onClick = {
                                                focusManager.clearFocus()
                                                val swapFrom = swapSourceMoveSlot
                                                if (swapFrom != null) {
                                                    if (swapFrom != slot) {
                                                        callbacks.onSwapEditorMoves(swapFrom, slot)
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    swapSourceMoveSlot = null
                                                } else {
                                                    editingMoveSlot = slot
                                                }
                                            },
                                            onLongClick = {
                                                focusManager.clearFocus()
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                swapSourceMoveSlot = if (swapSourceMoveSlot == slot) null else slot
                                            },
                                            onClear = {
                                                swapSourceMoveSlot = null
                                                callbacks.onSelectEditorMove(slot, null)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6) Optional Memo (multi-line supported, section header aligned with above)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "メモ（任意）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = editor.nickname,
                            onValueChange = { next ->
                                callbacks.onUpdateEditor { it.copy(nickname = next) }
                            },
                            placeholder = { Text("例: 耐久調整 / ${editor.species.nameJa}（複数行可）") },
                            singleLine = false,
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("編集内容を破棄しますか？") },
            text = { Text("保存していないステータスや技の変更は失われます。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        callbacks.onDismissEditor()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("破棄する", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("編集を続ける")
                }
            }
        )
    }

    if (showSpeciesPicker) {
        PokemonQuickPickerSheet(
            title = if (editor.openSpeciesPickerOnStart) "登録するポケモンを選択" else "ポケモンを変更",
            speciesList = allSpecies,
            format = battleFormat,
            onSelect = { sp ->
                showSpeciesPicker = false
                callbacks.onChangeEditorSpecies(sp)
            },
            onDismiss = {
                showSpeciesPicker = false
                if (editor.openSpeciesPickerOnStart) {
                    callbacks.onDismissEditor()
                }
            }
        )
    }

    if (showAbilityPicker) {
        AbilityQuickPickerSheet(
            abilities = allAbilities,
            speciesAbilityIds = editor.species.abilityIds,
            onSelect = { ab -> callbacks.onSelectEditorAbility(ab) },
            onDismiss = { showAbilityPicker = false }
        )
    }

    if (showItemPicker) {
        ItemQuickPickerSheet(
            items = allItems,
            onSelect = { item -> callbacks.onSelectEditorItem(item) },
            onDismiss = { showItemPicker = false }
        )
    }

    val moveSlot = editingMoveSlot
    if (moveSlot != null) {
        MoveQuickPickerSheet(
            title = "技 ${moveSlot + 1} を選択",
            moves = allMoves,
            species = editor.species,
            format = battleFormat,
            prioritizeDamaging = false,
            recommendedIds = editor.species.signatureMoveIds,
            onSelect = { mv ->
                callbacks.onSelectEditorMove(moveSlot, mv.id)
            },
            onDismiss = { editingMoveSlot = null }
        )
    }
}

@Composable
private fun EditorPokemonHeaderCard(
    species: PokemonSpecies,
    isMegaEvolved: Boolean,
    megaForms: List<MegaFormLink>,
    onOpenSpeciesPicker: () -> Unit,
    onToggleMega: (String?) -> Unit
) {
    val bs = species.baseStats
    val hasMega = megaForms.isNotEmpty() || species.isMega

    // Unified single card: Left 56dp Sprite | Center Name + Mega + Base Stats | Right Stacked Type Pills (inside card)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenSpeciesPicker),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PokemonSpriteIcon(
                species = species,
                isMegaEvolved = isMegaEvolved,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AdaptivePokemonNameText(
                        nameJa = species.nameJa,
                        isMega = species.isMega,
                        primaryStyle = nameStyle,
                        secondaryStyle = formSubStyle,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasMega) {
                        val isCurrentlyMega = species.isMega
                        val currentIdx = if (isCurrentlyMega) {
                            megaForms.indexOfFirst { it.megaPokemonId == species.id }
                        } else {
                            -1
                        }
                        val nextForm = when {
                            !isCurrentlyMega -> megaForms.firstOrNull()
                            currentIdx >= 0 && currentIdx + 1 < megaForms.size -> megaForms[currentIdx + 1]
                            else -> null
                        }
                        val nextTargetId = nextForm?.megaPokemonId
                        val currentForm = megaForms.getOrNull(currentIdx)
                        val megaStateDesc = if (isCurrentlyMega) {
                            "メガシンカ中（${currentForm?.labelJa ?: species.nameJa}）"
                        } else {
                            "通常"
                        }
                        val megaClickLabel = when {
                            nextForm != null -> "${nextForm.labelJa}に切り替え"
                            isCurrentlyMega -> "通常の姿に戻す"
                            else -> "メガシンカに切り替え"
                        }
                        val chipShape = if (isCurrentlyMega) RoundedCornerShape(12.dp) else CircleShape
                        Surface(
                            shape = chipShape,
                            color = if (isCurrentlyMega) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            contentColor = if (isCurrentlyMega) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            border = BorderStroke(
                                width = 1.3.dp,
                                color = MaterialTheme.colorScheme.tertiary.copy(
                                    alpha = if (isCurrentlyMega) 0.85f else 0.7f
                                )
                            ),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .widthIn(min = 54.dp)
                                .clip(chipShape)
                                .semantics { stateDescription = megaStateDesc }
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = megaClickLabel,
                                    onClick = { onToggleMega(nextTargetId) }
                                )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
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
                    } else {
                        Text(
                            text = "▸",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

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

            // Inside Right: Stacked Type Pills
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.End
            ) {
                TypePillBadge(type = species.primaryType.toVisualKey(), compact = true)
                val secondary = species.secondaryType
                if (secondary != null && secondary != species.primaryType) {
                    TypePillBadge(type = secondary.toVisualKey(), compact = true)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditorMoveSlotCard(
    slotIndex: Int,
    move: MoveData?,
    isSwapSource: Boolean,
    isSwapActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeColors = LocalTypeColorScheme.current
    val borderColor = when {
        isSwapSource -> MaterialTheme.colorScheme.primary
        isSwapActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        move != null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    Surface(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        color = when {
            isSwapSource -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            move != null -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (isSwapSource) 1.8.dp else 0.8.dp,
            color = borderColor
        )
    ) {
        if (move == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${slotIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "技 ${slotIndex + 1} を選択",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            val dotColor = typeColors[move.type.toVisualKey()].accent
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = move.nameJa,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${move.category.labelJa} / ${if (move.basePower > 0) "威力${move.basePower}" else "変化"}",
                        style = ExpressiveTextStyles.microNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "技 ${slotIndex + 1} を解除",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorSingleLinePickerChip(
    prefix: String,
    value: String,
    leadingIcon: (@Composable () -> Unit)?,
    canClear: Boolean,
    onClear: () -> Unit,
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
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(
                start = 8.dp,
                end = if (canClear) 3.dp else 8.dp,
                top = 7.dp,
                bottom = 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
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
                modifier = Modifier.weight(1f)
            )
            if (canClear) {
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

/**
 * Clean, single-glance 6-stat input table (H/A/B/C/D/S).
 * Every row shows Base stat, SP direct input + smart [0|32] pills, red(+)/blue(-) nature toggle,
 * and bidirectional Actual Stat [-][input][+] stepper, fitting cleanly on 360dp phones.
 */
@Composable
private fun PartySixStatInputCard(
    species: PokemonSpecies,
    spread: StatSpread,
    nature: Nature,
    calculatedStats: com.pokechamp.calc.domain.model.CalculatedStats,
    onSpChange: (StatType, Int) -> Unit,
    onStepActualStat: (StatType, Int) -> Unit,
    onSetActualStat: (StatType, Int) -> Unit,
    onToggleBoost: (StatType) -> Unit,
    onToggleLower: (StatType) -> Unit,
    onResetSpread: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Table Column Headers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "種族",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(42.dp)
                )
                Text(
                    text = "SP (0〜32)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(102.dp)
                )
                Text(
                    text = "補正",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(34.dp)
                )
                Text(
                    text = "実数値 (Lv.50)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            StatType.entries.forEach { stat ->
                PartyStatTableRow(
                    stat = stat,
                    baseStat = species.baseStats[stat],
                    sp = spread[stat],
                    maxAssignableSp = spread.maxAssignableFor(stat),
                    actualStat = calculatedStats[stat],
                    natureModifier = nature.modifierFor(stat),
                    resetKey = species.id,
                    onSpChange = { onSpChange(stat, it) },
                    onStepActualStat = { delta -> onStepActualStat(stat, delta) },
                    onSetActualStat = { target -> onSetActualStat(stat, target) },
                    onToggleBoost = { onToggleBoost(stat) },
                    onToggleLower = { onToggleLower(stat) }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // Footer: Total SP Meter (0..66) + Slim Reset pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TotalSpMeter(
                    totalSp = spread.total,
                    modifier = Modifier.weight(1f)
                )
                SlimPillButton(
                    label = "リセット",
                    enabled = spread.total > 0,
                    visualHeight = 32.dp,
                    touchHeight = 48.dp,
                    horizontalPadding = 11.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    onClickLabel = "SP振りをリセット",
                    onClick = onResetSpread
                )
            }
        }
    }
}

@Composable
private fun PartyStatTableRow(
    stat: StatType,
    baseStat: Int,
    sp: Int,
    maxAssignableSp: Int,
    actualStat: Int,
    natureModifier: NatureModifier,
    resetKey: Any,
    onSpChange: (Int) -> Unit,
    onStepActualStat: (Int) -> Unit,
    onSetActualStat: (Int) -> Unit,
    onToggleBoost: () -> Unit,
    onToggleLower: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val sectionTones = LocalSectionToneScheme.current

    var spDraft by remember(resetKey, stat) { mutableStateOf(numericTextFieldValue(sp.toString())) }
    var spFocused by remember { mutableStateOf(false) }
    var spDirty by remember(resetKey, stat) { mutableStateOf(false) }
    var spAbsorbTapSelection by remember(resetKey, stat) { mutableStateOf(false) }

    var actualDraft by remember(resetKey, stat) { mutableStateOf(numericTextFieldValue(actualStat.toString())) }
    var actualFocused by remember { mutableStateOf(false) }
    var actualDirty by remember(resetKey, stat) { mutableStateOf(false) }
    var actualAbsorbTapSelection by remember(resetKey, stat) { mutableStateOf(false) }

    LaunchedEffect(sp) {
        if (!spFocused || spDraft.text.toIntOrNull() != sp) {
            spDraft = numericTextFieldValue(sp.toString())
            spDirty = false
        }
    }
    LaunchedEffect(spFocused) {
        if (spFocused) {
            if (spDraft.text.isNotEmpty()) {
                spDraft = spDraft.withAllSelected()
            }
            withFrameNanos { }
            spAbsorbTapSelection = false
        } else {
            spAbsorbTapSelection = false
            spDraft = numericTextFieldValue(sp.toString())
            spDirty = false
        }
    }
    LaunchedEffect(actualStat) {
        if (!actualFocused) {
            actualDraft = numericTextFieldValue(actualStat.toString())
            actualDirty = false
        }
    }
    LaunchedEffect(actualFocused) {
        if (actualFocused) {
            if (actualDraft.text.isNotEmpty()) {
                actualDraft = actualDraft.withAllSelected()
            }
            withFrameNanos { }
            actualAbsorbTapSelection = false
        } else {
            actualAbsorbTapSelection = false
            actualDraft = numericTextFieldValue(actualStat.toString())
            actualDirty = false
        }
    }

    fun commitSpDraft() {
        spDirty = false
        val parsed = spDraft.text.toIntOrNull()
        if (parsed != null) {
            onSpChange(parsed.coerceIn(0, StatSpread.MAX_PER_STAT))
        } else {
            spDraft = numericTextFieldValue(sp.toString())
        }
    }

    fun commitActualDraft() {
        actualDirty = false
        val parsed = actualDraft.text.toIntOrNull()
        if (parsed != null) {
            onSetActualStat(parsed)
        } else {
            actualDraft = numericTextFieldValue(actualStat.toString())
        }
    }

    val modifierTint = when (natureModifier) {
        NatureModifier.UP -> sectionTones.attack.accent
        NatureModifier.DOWN -> sectionTones.defense.accent
        NatureModifier.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1) Stat Short Label + Base Stat
        Column(
            modifier = Modifier.width(42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stat.shortLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = modifierTint,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "$baseStat",
                style = ExpressiveTextStyles.microNumeric,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }

        // 2) Direct SP Input + Smart [0 | 32] Quick Buttons (Total 102dp)
        Row(
            modifier = Modifier.width(102.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    width = if (spFocused) 1.5.dp else 0.8.dp,
                    color = if (spFocused) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    }
                ),
                modifier = Modifier
                    .width(37.dp)
                    .height(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = spDraft,
                        onValueChange = { incoming ->
                            val prevText = spDraft.text
                            val (next, nextAbsorb) = resolveNumericTextFieldChange(
                                current = spDraft,
                                incoming = incoming,
                                maxDigits = 2,
                                absorbInitialSelectionChange = spAbsorbTapSelection
                            )
                            spDraft = next
                            spAbsorbTapSelection = nextAbsorb
                            if (next.text != prevText) {
                                spDirty = true
                                val parsed = next.text.toIntOrNull()
                                if (parsed != null && parsed in 0..StatSpread.MAX_PER_STAT) {
                                    onSpChange(parsed)
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (spDirty) commitSpDraft()
                                focusManager.clearFocus()
                            }
                        ),
                        textStyle = ExpressiveTextStyles.statNumeric.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .onFocusChanged { fs ->
                                if (!spFocused && fs.isFocused) {
                                    spAbsorbTapSelection = true
                                    if (spDraft.text.isNotEmpty()) {
                                        spDraft = spDraft.withAllSelected()
                                    }
                                } else if (spFocused && !fs.isFocused) {
                                    spAbsorbTapSelection = false
                                    if (spDirty) commitSpDraft()
                                }
                                spFocused = fs.isFocused
                            }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val isZero = sp == 0
                val isFullMax = sp == StatSpread.MAX_PER_STAT
                val canFillMore = sp < maxAssignableSp
                StatMiniPillButton(
                    label = "0",
                    selected = isZero,
                    enabled = true,
                    shape = ExpressiveSegmentedShapes.horizontalGroupShape(0, 2, isZero),
                    contentDesc = "${stat.labelJa}のSPを0にする",
                    modifier = Modifier
                        .width(28.dp)
                        .height(42.dp)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    focusManager.clearFocus()
                    onSpChange(0)
                }
                StatMiniPillButton(
                    label = "32",
                    selected = isFullMax,
                    enabled = isFullMax || canFillMore,
                    shape = ExpressiveSegmentedShapes.horizontalGroupShape(1, 2, isFullMax),
                    contentDesc = "${stat.labelJa}のSPを最大(${maxAssignableSp})にする",
                    modifier = Modifier
                        .width(32.dp)
                        .height(42.dp)
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    focusManager.clearFocus()
                    onSpChange(StatSpread.MAX_PER_STAT)
                }
            }
        }

        // 3) Nature +/- Bidirectional Toggle Column (34dp)
        if (stat == StatType.HP) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            val isUp = natureModifier == NatureModifier.UP
            val isDown = natureModifier == NatureModifier.DOWN
            Column(
                modifier = Modifier.width(34.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp),
                    color = if (isUp) sectionTones.attack.accent else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (isUp) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(21.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                        .semantics { contentDescription = "${stat.labelJa}を上昇補正にする" }
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            focusManager.clearFocus()
                            onToggleBoost()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    color = if (isDown) sectionTones.defense.accent else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (isDown) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(21.dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                        .semantics { contentDescription = "${stat.labelJa}を下降補正にする" }
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            focusManager.clearFocus()
                            onToggleLower()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "−",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 4) Actual Stat [-] [Direct Input] [+] (weight 1f)
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val canStepDown = sp > 0
            val canStepUp = sp < maxAssignableSp
            StatStepperSquareButton(
                symbol = "−",
                enabled = canStepDown,
                shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                contentDesc = "${stat.labelJa}の実数値を下げる"
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actualDirty = false
                focusManager.clearFocus()
                onStepActualStat(-1)
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    width = if (actualFocused) 1.5.dp else 0.8.dp,
                    color = if (actualFocused) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = actualDraft,
                        onValueChange = { incoming ->
                            val prevText = actualDraft.text
                            val (next, nextAbsorb) = resolveNumericTextFieldChange(
                                current = actualDraft,
                                incoming = incoming,
                                maxDigits = 3,
                                absorbInitialSelectionChange = actualAbsorbTapSelection
                            )
                            actualDraft = next
                            actualAbsorbTapSelection = nextAbsorb
                            if (next.text != prevText) {
                                actualDirty = true
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (actualDirty) commitActualDraft()
                                focusManager.clearFocus()
                            }
                        ),
                        textStyle = ExpressiveTextStyles.statNumeric.copy(
                            color = modifierTint,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .onFocusChanged { fs ->
                                if (!actualFocused && fs.isFocused) {
                                    actualAbsorbTapSelection = true
                                    if (actualDraft.text.isNotEmpty()) {
                                        actualDraft = actualDraft.withAllSelected()
                                    }
                                } else if (actualFocused && !fs.isFocused) {
                                    actualAbsorbTapSelection = false
                                    if (actualDirty) commitActualDraft()
                                }
                                actualFocused = fs.isFocused
                            }
                    )
                }
            }

            StatStepperSquareButton(
                symbol = "+",
                enabled = canStepUp,
                shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                contentDesc = "${stat.labelJa}の実数値を上げる"
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actualDirty = false
                focusManager.clearFocus()
                onStepActualStat(+1)
            }
        }
    }
}

@Composable
private fun StatMiniPillButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    shape: Shape,
    contentDesc: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        enabled -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val fg = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    }
    Surface(
        shape = shape,
        color = bg,
        contentColor = fg,
        modifier = modifier
            .clip(shape)
            .semantics { contentDescription = contentDesc }
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = ExpressiveTextStyles.microNumeric,
                fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun StatStepperSquareButton(
    symbol: String,
    enabled: Boolean,
    shape: RoundedCornerShape,
    contentDesc: String,
    onClick: () -> Unit
) {
    val bg = if (enabled) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val fg = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    Surface(
        shape = shape,
        color = bg,
        contentColor = fg,
        modifier = Modifier
            .widthIn(min = 28.dp)
            .height(42.dp)
            .clip(shape)
            .semantics { contentDescription = contentDesc }
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun orderedMegaFormsForEditor(forms: List<MegaFormLink>): List<MegaFormLink> {
    if (forms.size <= 1) return forms
    val zForms = forms.filter {
        it.labelJa.endsWith("Z", ignoreCase = true) || it.megaPokemonId.endsWith("_z", ignoreCase = true)
    }
    if (zForms.isEmpty()) return forms
    return zForms + forms.filterNot { it in zForms }
}

private fun compactMegaChipLabel(rawLabel: String, hasMultiple: Boolean): String {
    if (!hasMultiple) return "メガ"
    return when {
        rawLabel.endsWith("X", ignoreCase = true) -> "メガX"
        rawLabel.endsWith("Y", ignoreCase = true) -> "メガY"
        rawLabel.endsWith("Z", ignoreCase = true) -> "メガZ"
        else -> rawLabel.removePrefix("メガ").ifBlank { "メガ" }.let { "メガ$it" }
    }
}
