package com.pokechamp.calc.ui.party

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.TotalSpMeter
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.numericTextFieldValue
import com.pokechamp.calc.ui.components.resolveNumericTextFieldChange
import com.pokechamp.calc.ui.components.withAllSelected
import com.pokechamp.calc.ui.theme.ExpressiveSegmentedShapes
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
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
    var showNatureMenu by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showSlotSaveMenu by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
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
    val selectedItemObj = remember(allItems, editor.itemId) {
        allItems.firstOrNull { it.id == editor.itemId }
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
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = ::requestClose,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "閉じる"
                            )
                        }
                        Column {
                            Text(
                                text = if (editor.editingId == null) "マイポケモン登録" else "マイポケモン編集",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (isSlotAssignment) {
                                Text(
                                    text = "スロット ${editor.assignToSlotIndex + 1} に自動セット",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Main Scrollable Form Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1) Pokemon Summary Banner Card (Tap to change species)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                focusManager.clearFocus()
                                showSpeciesPicker = true
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PokemonSpriteIcon(
                                    species = editor.species,
                                    isMegaEvolved = editor.isMegaDefault || editor.species.isMega,
                                    size = 54.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = editor.species.nameJa,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        itemVerticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TypePillBadge(
                                            type = editor.species.primaryType.toVisualKey(),
                                            compact = true
                                        )
                                        val secondary = editor.species.secondaryType
                                        if (secondary != null && secondary != editor.species.primaryType) {
                                            TypePillBadge(
                                                type = secondary.toVisualKey(),
                                                compact = true
                                            )
                                        }
                                        Text(
                                            text = "種族計 ${editor.species.baseStats.total}",
                                            style = ExpressiveTextStyles.microNumeric,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Text(
                                        text = "種族変更",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            // Mega Evolution Selector Row (Base + all Mega forms directly switchable)
                            if (megaForms.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val isBaseSelected = !editor.species.isMega
                                    MegaFormOptionChip(
                                        label = "通常",
                                        stoneItemId = null,
                                        selected = isBaseSelected,
                                        onClick = { callbacks.onToggleEditorMega(null) }
                                    )
                                    megaForms.forEach { link ->
                                        val isThisMega = editor.species.id == link.megaPokemonId
                                        MegaFormOptionChip(
                                            label = compactMegaChipLabel(link.labelJa, megaForms.size > 1),
                                            stoneItemId = link.requiredItemId,
                                            selected = isThisMega,
                                            onClick = { callbacks.onToggleEditorMega(link.megaPokemonId) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2) Nature Dropdown + Ability + Item Selector Row
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Nature dropdown (All 21 practical natures synced with stat table +/-)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            focusManager.clearFocus()
                                            showNatureMenu = true
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = "性格",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = editor.nature.labelWithStatsJa,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                            contentDescription = "性格を選択",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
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

                            // Ability & Item two-column selector cards (spacious, no clipping)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EditorMetaFieldCard(
                                    label = "特性",
                                    value = abilityName,
                                    leadingIcon = null,
                                    onClick = {
                                        focusManager.clearFocus()
                                        showAbilityPicker = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                EditorMetaFieldCard(
                                    label = "道具",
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
                                    onClick = {
                                        focusManager.clearFocus()
                                        showItemPicker = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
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

                    // 5) 4 Saved Move Slots
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "保存技（最大4つ・計算画面の技ドックに反映）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            for (slot in 0 until 4) {
                                val moveId = editor.moveIds.getOrNull(slot)
                                val move = allMoves.firstOrNull { it.id == moveId }
                                SegmentedListItem(
                                    onClick = {
                                        focusManager.clearFocus()
                                        editingMoveSlot = slot
                                    },
                                    shapes = ListItemDefaults.segmentedShapes(index = slot, count = 4),
                                    colors = ListItemDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ),
                                    leadingContent = {
                                        if (move != null) {
                                            TypePillBadge(type = move.type.toVisualKey(), compact = true)
                                        } else {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${slot + 1}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    supportingContent = if (move != null) {
                                        {
                                            Text(
                                                text = "${move.category.labelJa} / 威力 ${if (move.basePower > 0) move.basePower else "—"}",
                                                style = ExpressiveTextStyles.microNumeric,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    trailingContent = {
                                        if (move != null) {
                                            IconButton(
                                                onClick = { callbacks.onSelectEditorMove(slot, null) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_close),
                                                    contentDescription = "技 ${slot + 1} を解除",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    },
                                    content = {
                                        Text(
                                            text = move?.nameJa ?: "技 ${slot + 1} を選択...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (move != null) FontWeight.Bold else FontWeight.Medium,
                                            color = if (move != null) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // 6) Optional Nickname / Memo
                    OutlinedTextField(
                        value = editor.nickname,
                        onValueChange = { next ->
                            callbacks.onUpdateEditor { it.copy(nickname = next) }
                        },
                        label = { Text("メモ名（任意）") },
                        placeholder = { Text("例: 耐久調整 / ${editor.species.nameJa}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))
                }

                // Bottom Sticky Action Bar (Thumb-reachable, >= 48dp touch height)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSlotAssignment) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { showSlotSaveMenu = true },
                                    enabled = canSave,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Text("計算へ", style = MaterialTheme.typography.labelLarge)
                                    Icon(
                                        painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                        contentDescription = "保存して計算へ送る",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSlotSaveMenu,
                                    onDismissRequest = { showSlotSaveMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("保存して攻撃側へロード") },
                                        onClick = {
                                            showSlotSaveMenu = false
                                            callbacks.onSaveEditor(LoadCalcTarget.ATTACKER)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("保存して防御側へロード") },
                                        onClick = {
                                            showSlotSaveMenu = false
                                            callbacks.onSaveEditor(LoadCalcTarget.DEFENDER)
                                        }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    callbacks.onSaveEditor(LoadCalcTarget.NONE)
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "保存してスロット ${editor.assignToSlotIndex + 1} にセット",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    callbacks.onSaveEditor(LoadCalcTarget.NONE)
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .weight(1.1f)
                                    .heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                AutoShrinkSingleLineText(
                                    text = "保存",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    callbacks.onSaveEditor(LoadCalcTarget.ATTACKER)
                                },
                                enabled = canSave,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = sectionTones.attack.headerContainer,
                                    contentColor = sectionTones.attack.headerOnContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                AutoShrinkSingleLineText(
                                    text = "保存→攻撃",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    callbacks.onSaveEditor(LoadCalcTarget.DEFENDER)
                                },
                                enabled = canSave,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = sectionTones.defense.headerContainer,
                                    contentColor = sectionTones.defense.headerOnContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                AutoShrinkSingleLineText(
                                    text = "保存→防御",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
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
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        callbacks.onDismissEditor()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("破棄する")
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
private fun MegaFormOptionChip(
    label: String,
    stoneItemId: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = if (selected) RoundedCornerShape(10.dp) else CircleShape
    val bg = if (selected) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = bg,
        contentColor = fg,
        border = if (selected) {
            BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f))
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (stoneItemId != null) {
                ItemSpriteIcon(
                    itemId = stoneItemId,
                    category = ItemCategory.MEGA_STONE,
                    size = 16.dp,
                    tintFallback = fg
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = fg
            )
        }
    }
}

@Composable
private fun EditorMetaFieldCard(
    label: String,
    value: String,
    leadingIcon: (@Composable () -> Unit)?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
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

            // Footer: Total SP Meter (0..66) + Reset button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TotalSpMeter(
                    totalSp = spread.total,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onResetSpread,
                    enabled = spread.total > 0,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text("リセット", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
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
