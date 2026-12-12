package com.pokechamp.calc.ui.party

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.pokechamp.calc.R
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.SpPreset
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.SystemNavigationBarProtection
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme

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
    catalog: MasterDataSnapshot,
    callbacks: PartyScreenCallbacks
) {
    val allSpecies = catalog.pickerPokemonList
    var showSpeciesPicker by remember { mutableStateOf(false) }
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
    val abilityName = editor.abilityId?.let(catalog.abilityById::get)?.nameJa ?: "特性なし"
    val resolvedItemId = remember(editor.species, editor.itemId, allSpecies) {
        MegaItemSync.resolveConcreteMegaStoneId(editor.species, editor.itemId, allSpecies)
    }
    val selectedItemObj = resolvedItemId?.let(catalog.itemById::get)
    val itemName = selectedItemObj?.nameJa ?: "道具なし"
    val canSave = editor.spread.isValid
    val isSlotAssignment = editor.assignToPartyId != null && editor.assignToSlotIndex != null

    val megaForms = remember(editor.species, allSpecies) {
        MegaItemSync.megaFormsFor(editor.species, allSpecies)
    }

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
            Column(modifier = Modifier.fillMaxSize()) {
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
                        .fillMaxWidth()
                        .windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Horizontal))
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1) Pokemon Header Card (unified with CalcScreen's 2-row compact Pokemon card)
                    EditorPokemonHeaderCard(
                        species = editor.species,
                        isMegaEvolved = editor.isMegaDefault || editor.species.isMega,
                        megaForms = megaForms,
                        allSpecies = allSpecies,
                        itemId = editor.itemId,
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
                                overflow = TextOverflow.MiddleEllipsis,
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
                                        val move = moveId?.let(catalog.moveById::get)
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
                    Spacer(Modifier.windowInsetsBottomHeight(edgeToEdgeSystemInsets))
                }
            }
            SystemNavigationBarProtection(Modifier.fillMaxSize())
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
            title = "ポケモンを変更",
            catalog = catalog,
            format = battleFormat,
            onSelect = { sp ->
                showSpeciesPicker = false
                callbacks.onChangeEditorSpecies(sp)
            },
            onDismiss = { showSpeciesPicker = false }
        )
    }

    if (showAbilityPicker) {
        AbilityQuickPickerSheet(
            abilities = catalog.abilitiesList,
            speciesAbilityIds = editor.species.orderedAbilityIds(battleFormat),
            onSelect = { ab -> callbacks.onSelectEditorAbility(ab) },
            onDismiss = { showAbilityPicker = false }
        )
    }

    if (showItemPicker) {
        ItemQuickPickerSheet(
            items = catalog.itemsList,
            compatibleMegaStoneIds = megaForms.map { it.requiredItemId }.toSet(),
            onSelect = { item -> callbacks.onSelectEditorItem(item) },
            onDismiss = { showItemPicker = false }
        )
    }

    val moveSlot = editingMoveSlot
    if (moveSlot != null) {
        MoveQuickPickerSheet(
            title = "技 ${moveSlot + 1} を選択",
            catalog = catalog,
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
