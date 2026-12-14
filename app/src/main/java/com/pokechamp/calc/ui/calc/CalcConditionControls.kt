package com.pokechamp.calc.ui.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.HpPercentRangeCalculator
import com.pokechamp.calc.domain.engine.fixedHitOptions
import com.pokechamp.calc.domain.engine.variableHitCounts
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.numericTextFieldValue
import com.pokechamp.calc.ui.components.rememberFullTypePillBadgeWidth
import com.pokechamp.calc.ui.components.resolveNumericTextFieldChange
import com.pokechamp.calc.ui.components.withAllSelected
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveSegmentedShapes
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.toVisualKey
import kotlin.math.roundToInt

/**
 * Full-width single-row move selector with an inline trailing pill for multi-hit counts,
 * count-scaling moves (Rage Fist / Last Respects), or ×2 status-scaling moves (Hex / Venoshock / Facade),
 * followed by a compact inline HP slider only for user-HP scaling moves.
 */
@Composable
internal fun AttackMoveRow(
    move: MoveData,
    finalPower: Int,
    effectiveMoveType: PokemonType,
    attacker: BattleSide,
    defender: BattleSide,
    attackerMaxHp: Int,
    field: FieldState,
    tone: SectionCardTone,
    callbacks: CalcScreenCallbacks
) {
    val hitOptions = when (move.hitRule) {
        MoveHitRule.VARIABLE_2_TO_5 -> variableHitCounts(attacker).reversed().toList()
        MoveHitRule.TRIPLE_AXEL_SCALING -> (3 downTo 1).toList()
        MoveHitRule.FIXED_MULTI -> fixedHitOptions(move, attacker, field.format)
        else -> null
    }
    val isTargetStatusDouble = move.specialRule == MoveSpecialRule.TARGET_STATUS_DOUBLE ||
        move.specialRule == MoveSpecialRule.TARGET_POISON_DOUBLE
    val manualDoublePower = ManualDoublePower.fromRule(move.specialRule)
    val isFacade = move.specialRule == MoveSpecialRule.FACADE
    val isHpScaling = move.specialRule == MoveSpecialRule.HP_SCALING_USER ||
        move.specialRule == MoveSpecialRule.LOW_HP_SCALING_USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: Full-width Move Picker + compact trailing pill when applicable
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AttackMovePicker(
                move = move,
                power = finalPower,
                effectiveMoveType = effectiveMoveType,
                onClick = { callbacks.onOpenPicker(CalcPickerTarget.MOVE) },
                modifier = Modifier.weight(1f)
            )
            when {
                isTargetStatusDouble -> {
                    val poisonOnly = move.specialRule == MoveSpecialRule.TARGET_POISON_DOUBLE
                    val alreadyApplies = if (poisonOnly) {
                        defender.status in listOf(StatusCondition.POISON, StatusCondition.BADLY_POISONED)
                    } else {
                        defender.status != StatusCondition.NONE ||
                            (defender.abilityActive && defender.abilityId == BattleIds.COMATOSE)
                    }
                    val assumed = if (poisonOnly) {
                        field.powerConditions.targetIsPoisonedForMove
                    } else {
                        field.powerConditions.targetHasStatusForMove
                    }
                    InlineDoublePowerToggle(
                        selected = assumed || alreadyApplies,
                        autoApplied = alreadyApplies,
                        accessibilityLabel = if (poisonOnly) "相手がどく・もうどくで威力2倍" else "相手が状態異常で威力2倍",
                        onToggle = {
                            if (!alreadyApplies) callbacks.onToggleMoveTargetStatus()
                        }
                    )
                }

                isFacade -> {
                    val alreadyApplies = attacker.status == StatusCondition.BURN ||
                        attacker.status == StatusCondition.PARALYSIS
                    val manualDouble = attacker.status == StatusCondition.POISON ||
                        attacker.status == StatusCondition.BADLY_POISONED
                    InlineDoublePowerToggle(
                        selected = manualDouble || alreadyApplies,
                        autoApplied = alreadyApplies,
                        accessibilityLabel = "自分が状態異常で威力2倍",
                        onToggle = {
                            if (!alreadyApplies) {
                                callbacks.onSetAttackerStatus(
                                    if (manualDouble) StatusCondition.NONE else StatusCondition.POISON
                                )
                            }
                        }
                    )
                }

                manualDoublePower != null -> {
                    InlineDoublePowerToggle(
                        selected = manualDoublePower.isEnabled(field.powerConditions),
                        autoApplied = false,
                        accessibilityLabel = manualDoublePower.accessibilityLabel,
                        onToggle = callbacks::onToggleManualDoublePower
                    )
                }

                move.specialRule == MoveSpecialRule.RAGE_FIST -> {
                    key(move.id) {
                        InlineCountDropdownPill(
                            currentCount = field.powerConditions.hitsTakenSinceEntry.coerceIn(0, 6),
                            options = (6 downTo 0).toList(),
                            optionLabel = { "${it}回" },
                            accessibilityLabel = "登場後に攻撃を受けた回数を選択",
                            onSelect = callbacks::onSetMoveConditionValue
                        )
                    }
                }

                move.specialRule == MoveSpecialRule.LAST_RESPECTS -> {
                    key(move.id) {
                        InlineCountDropdownPill(
                            currentCount = field.powerConditions.alliedFaintCount.coerceIn(0, 100),
                            options = (5 downTo 0).toList(),
                            optionLabel = { "${it}回" },
                            accessibilityLabel = "味方がひんしになった回数を選択",
                            customRange = 0..100,
                            customLabel = "6回以上",
                            customTitle = "味方ひんし回数",
                            onSelect = callbacks::onSetMoveConditionValue
                        )
                    }
                }

                move.specialRule == MoveSpecialRule.SPIT_UP -> {
                    key(move.id) {
                        InlineCountDropdownPill(
                            currentCount = field.powerConditions.stockpileCount,
                            options = (3 downTo 0).toList(),
                            optionLabel = { "たくわえる ${it}回" },
                            accessibilityLabel = "たくわえる回数を選択",
                            onSelect = callbacks::onSetMoveConditionValue
                        )
                    }
                }

                move.specialRule == MoveSpecialRule.STORED_POWER -> {
                    key(move.id) {
                        val currentPower = (field.powerConditions.storedPowerBasePower
                            ?: move.basePower.coerceAtLeast(20)).coerceIn(20, 860)
                        InlinePowerInputPill(
                            power = currentPower,
                            range = 20..860,
                            accentColor = tone.accent,
                            accessibilityLabel = "${move.nameJa}の威力を直接入力",
                            onCommit = callbacks::onSetMoveConditionValue
                        )
                    }
                }

                hitOptions != null -> {
                    key(move.id, hitOptions) {
                        InlineCountDropdownPill(
                            currentCount = field.manualHitCount?.takeIf { it in hitOptions } ?: hitOptions.first(),
                            options = hitOptions,
                            optionLabel = { "${it}回ヒット" },
                            accessibilityLabel = "ヒット回数を選択",
                            onSelect = callbacks::onSetManualHitCount
                        )
                    }
                }
            }
        }

        if (move.isShellSideArm) {
            ShellSideArmCategoryPicker(
                effectiveCategory = move.category,
                selectedCategory = field.shellSideArmCategory,
                onSelect = callbacks::onSelectShellSideArmCategory
            )
        }

        // Row 2: Compact inline HP input + slider ONLY for user-HP scaling moves
        AnimatedVisibility(
            visible = isHpScaling,
            enter = expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
            exit = shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects())
        ) {
            key(move.id) {
                val safeMaxHp = attackerMaxHp.coerceAtLeast(1)
                val hp = field.powerConditions.attackerCurrentHp?.coerceIn(1, safeMaxHp)
                    ?: HpPercentRangeCalculator.hpRangeForPercent(attacker.currentHpPercent, safeMaxHp).maxHp
                        .coerceIn(1, safeMaxHp)
                AttackerHpConditionContent(
                    currentHp = hp,
                    maxHp = safeMaxHp,
                    accentColor = tone.accent,
                    onChange = callbacks::onSetMoveConditionValue
                )
            }
        }
    }
}

@Composable
private fun ShellSideArmCategoryPicker(
    effectiveCategory: MoveCategory,
    selectedCategory: MoveCategory?,
    onSelect: (MoveCategory?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectionLabel = selectedCategory?.labelJa ?: "自動（${effectiveCategory.labelJa}）"
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("分類  ${selectionLabel} ▾")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (category in listOf(null, MoveCategory.PHYSICAL, MoveCategory.SPECIAL)) {
                DropdownMenuItem(
                    text = { Text(category?.labelJa ?: "自動") },
                    onClick = {
                        expanded = false
                        onSelect(category)
                    }
                )
            }
        }
    }
}

@Composable
private fun AttackMovePicker(
    move: MoveData,
    power: Int,
    effectiveMoveType: PokemonType,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = effectiveMoveType.toVisualKey()
    val palette = LocalTypeColorScheme.current[type]
    val typeBadgeWidth = rememberFullTypePillBadgeWidth()

    Surface(
        modifier = modifier
            .clip(ChampUiTokens.SubCardShape)
            .clickable(onClick = onClick),
        shape = ChampUiTokens.SubCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.72f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                TypePillBadge(
                    type = type,
                    compact = false,
                    modifier = Modifier.width(typeBadgeWidth)
                )
                AutoShrinkSingleLineText(
                    text = move.nameJa,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.5.sp,
                        lineHeight = 20.sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    minFontSize = 12.5.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.container
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onContainer
                                )
                            ) {
                                append(move.category.labelJa)
                            }
                            withStyle(SpanStyle(fontSize = 11.sp)) {
                                append(" ")
                            }
                            withStyle(
                                SpanStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.onContainer
                                )
                            ) {
                                append("$power")
                            }
                        },
                        style = ExpressiveTextStyles.microNumeric,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
}

@Composable
private fun InlineCountDropdownPill(
    currentCount: Int,
    options: List<Int>,
    optionLabel: (Int) -> String,
    accessibilityLabel: String,
    customRange: IntRange? = null,
    customLabel: String? = null,
    customTitle: String? = null,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var customDraft by remember { mutableStateOf<String?>(null) }
    val canSelect = options.size > 1 || customRange != null
    val clickModifier = if (canSelect) {
        Modifier.clickable(onClickLabel = accessibilityLabel, onClick = { expanded = true })
    } else {
        Modifier
    }

    Box {
        Surface(
            shape = ChampUiTokens.ControlShape,
            color = ChampUiTokens.neutralContainer(selected = true),
            contentColor = ChampUiTokens.neutralContent(selected = true),
            border = ChampUiTokens.neutralSelectedBorder(),
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clip(ChampUiTokens.ControlShape)
                .then(clickModifier)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${currentCount}回" + if (canSelect) " ▾" else "",
                    style = ExpressiveTextStyles.statNumeric,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        if (expanded) {
            val density = LocalDensity.current
            val positionProvider = remember(density) {
                AboveAnchorPopupPositionProvider(
                    marginPx = with(density) { 8.dp.roundToPx() },
                    gapPx = with(density) { 4.dp.roundToPx() }
                )
            }
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = MenuDefaults.shape,
                    color = MenuDefaults.containerColor,
                    tonalElevation = MenuDefaults.TonalElevation,
                    shadowElevation = MenuDefaults.ShadowElevation
                ) {
                    Column(
                        modifier = Modifier
                            .width(IntrinsicSize.Max)
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        if (customRange != null) {
                            val maxPreset = options.maxOrNull() ?: 0
                            val isCustomSelected = currentCount > maxPreset
                            val itemText = customLabel ?: "${maxPreset + 1}回以上"
                            DropdownMenuItem(
                                modifier = Modifier.height(38.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                text = {
                                    Text(
                                        text = itemText,
                                        style = ExpressiveTextStyles.statNumeric,
                                        fontWeight = if (isCustomSelected) FontWeight.Black else FontWeight.SemiBold,
                                        color = if (isCustomSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                onClick = {
                                    expanded = false
                                    customDraft = currentCount.toString()
                                }
                            )
                        }
                        options.forEach { count ->
                            val selected = count == currentCount
                            val label = optionLabel(count)
                            DropdownMenuItem(
                                modifier = Modifier.height(38.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                text = {
                                    Text(
                                        text = label,
                                        style = ExpressiveTextStyles.statNumeric,
                                        fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                onClick = {
                                    expanded = false
                                    onSelect(count)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val draft = customDraft
    if (draft != null && customRange != null) {
        val number = draft.toIntOrNull()?.takeIf { it in customRange }
        val title = customTitle ?: "回数を入力"
        AlertDialog(
            onDismissRequest = { customDraft = null },
            title = { Text(title) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { entered ->
                        customDraft = entered.filter { it in '0'..'9' }.take(customRange.last.toString().length)
                    },
                    supportingText = { Text("${customRange.first}〜${customRange.last}") },
                    isError = draft.isNotEmpty() && number == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            confirmButton = {
                TextButton(
                    enabled = number != null,
                    onClick = {
                        number?.let(onSelect)
                        customDraft = null
                    }
                ) { Text("適用") }
            },
            dismissButton = {
                TextButton(onClick = { customDraft = null }) { Text("キャンセル") }
            }
        )
    }
}

@Composable
private fun InlineDoublePowerToggle(
    selected: Boolean,
    autoApplied: Boolean,
    accessibilityLabel: String,
    onToggle: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 10.dp else 21.dp,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "doublePowerCorner"
    )
    val isActive = selected || autoApplied
    val bgColor by animateColorAsState(
        targetValue = ChampUiTokens.neutralContainer(isActive),
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "doublePowerBg"
    )
    val fgColor by animateColorAsState(
        targetValue = ChampUiTokens.neutralContent(isActive),
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "doublePowerFg"
    )
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        shape = shape,
        color = bgColor,
        contentColor = fgColor,
        border = ChampUiTokens.neutralBorder(isActive),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .widthIn(min = 46.dp)
            .clip(shape)
            .clickable(
                onClickLabel = accessibilityLabel,
                onClick = {
                    if (!autoApplied) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggle()
                    }
                }
            )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "×2",
                style = ExpressiveTextStyles.statNumeric,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun AttackerHpConditionContent(
    currentHp: Int,
    maxHp: Int,
    accentColor: Color,
    onChange: (Int) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val hpPct = ((currentHp * 100.0) / maxHp.toDouble()).roundToInt().coerceIn(1, 100)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "自分HP",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            InlineNumericBox(
                value = currentHp,
                range = 1..maxHp,
                accentColor = accentColor,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                onCommit = onChange
            )
            Text(
                text = "/ $maxHp (${hpPct}%)",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            CompactStepButton(
                label = "−",
                enabled = currentHp > 1,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange((currentHp - 1).coerceIn(1, maxHp))
                }
            )
            CompactStepButton(
                label = "+",
                enabled = currentHp < maxHp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange((currentHp + 1).coerceIn(1, maxHp))
                }
            )
        }

        if (maxHp > 1) {
            Slider(
                value = currentHp.toFloat(),
                onValueChange = { onChange(it.roundToInt().coerceIn(1, maxHp)) },
                valueRange = 1f..maxHp.toFloat(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )
        }
    }
}

/**
 * Compact 1-row multiplier selector (1.0 .. 1.5) for Supreme Overlord (そうだいしょう),
 * styled to match the Nature multiplier row without extra explanatory chrome.
 */
@Composable
internal fun SupremeOverlordPanel(
    count: Int,
    onSelect: (Int) -> Unit
) {
    val clamped = count.coerceIn(0, 5)
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        (0..5).forEachIndexed { index, option ->
            val selected = option == clamped
            val shape = ExpressiveSegmentedShapes.horizontalGroupShape(index, 6, selected)
            val bg by animateColorAsState(
                targetValue = ChampUiTokens.neutralContainer(selected),
                animationSpec = ExpressiveMotion.fastEffects(),
                label = "overlordBg"
            )
            val fg by animateColorAsState(
                targetValue = ChampUiTokens.neutralContent(selected),
                animationSpec = ExpressiveMotion.fastEffects(),
                label = "overlordFg"
            )
            Surface(
                shape = shape,
                color = bg,
                contentColor = fg,
                border = ChampUiTokens.neutralBorder(selected),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp)
                    .clip(shape)
                    .clickable(
                        onClickLabel = "登場時に味方${option}匹ひんし 1.${option}倍",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(option)
                        }
                    )
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "1.$option",
                        style = ExpressiveTextStyles.statNumeric.copy(fontSize = 13.sp, lineHeight = 16.sp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun InlinePowerInputPill(
    power: Int,
    range: IntRange,
    accentColor: Color,
    accessibilityLabel: String,
    onCommit: (Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val maxDigits = range.last.toString().length
    var draft by remember { mutableStateOf(numericTextFieldValue(power.toString())) }
    var focused by remember { mutableStateOf(false) }
    var absorbInitialSelectionChange by remember { mutableStateOf(false) }

    LaunchedEffect(power, focused) {
        if (!focused && draft.text != power.toString()) {
            draft = numericTextFieldValue(power.toString())
        }
    }

    fun commitDraft() {
        val parsed = draft.text.toIntOrNull()
        if (parsed != null) {
            val clamped = parsed.coerceIn(range)
            onCommit(clamped)
            draft = numericTextFieldValue(clamped.toString())
        } else {
            draft = numericTextFieldValue(power.toString())
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (focused) 1.5.dp else 1.dp,
            color = if (focused) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .semantics { contentDescription = "$accessibilityLabel $power" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { focusRequester.requestFocus() }
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "威力",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Box(
                modifier = Modifier.width(38.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { incoming ->
                        val (next, nextAbsorb) = resolveNumericTextFieldChange(
                            current = draft,
                            incoming = incoming,
                            maxDigits = maxDigits,
                            absorbInitialSelectionChange = absorbInitialSelectionChange
                        )
                        draft = next
                        absorbInitialSelectionChange = nextAbsorb
                        next.text.toIntOrNull()
                            ?.takeIf { it in range }
                            ?.let(onCommit)
                    },
                    singleLine = true,
                    textStyle = ExpressiveTextStyles.statNumeric.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            commitDraft()
                            focusManager.clearFocus()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            val wasFocused = focused
                            focused = state.isFocused
                            if (!wasFocused && state.isFocused) {
                                draft = draft.withAllSelected()
                                absorbInitialSelectionChange = true
                            } else if (wasFocused && !state.isFocused) {
                                absorbInitialSelectionChange = false
                                commitDraft()
                            }
                        }
                )
            }
        }
    }
}

@Composable
private fun InlineNumericBox(
    value: Int,
    range: IntRange,
    accentColor: Color,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onCommit: (Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var text by remember { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(value, focused) {
        if (!focused) text = value.toString()
    }

    fun commitText() {
        val parsed = text.toIntOrNull()
        if (parsed != null) {
            val clamped = parsed.coerceIn(range)
            onCommit(clamped)
            text = clamped.toString()
        } else {
            text = value.toString()
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (focused) 1.5.dp else 0.8.dp,
            color = if (focused) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .widthIn(min = 52.dp)
            .height(36.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = text,
                onValueChange = { entered ->
                    val digits = entered.filter { it in '0'..'9' }.take(range.last.toString().length)
                    text = digits
                    digits.toIntOrNull()?.takeIf { it in range }?.let(onCommit)
                },
                singleLine = true,
                textStyle = ExpressiveTextStyles.statNumeric.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(accentColor),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        commitText()
                        focusManager.clearFocus()
                    }
                ),
                modifier = Modifier
                    .width(38.dp)
                    .onFocusChanged { state ->
                        if (focused && !state.isFocused) commitText()
                        focused = state.isFocused
                    }
            )
        }
    }
}

@Composable
private fun CompactStepButton(
    label: String,
    enabled: Boolean,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) {
            containerColor
        } else {
            containerColor.copy(alpha = 0.55f)
        },
        contentColor = if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        },
        modifier = Modifier
            .width(36.dp)
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private class AboveAnchorPopupPositionProvider(
    private val marginPx: Int,
    private val gapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val preferredX = anchorBounds.right - popupContentSize.width
        val x = preferredX.coerceIn(marginPx, maxX)

        val aboveY = anchorBounds.top - popupContentSize.height - gapPx
        val belowY = anchorBounds.bottom + gapPx
        val maxY = (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
        val spaceAbove = anchorBounds.top - marginPx
        val spaceBelow = windowSize.height - anchorBounds.bottom - marginPx
        val preferredY = if (aboveY >= marginPx || spaceAbove >= spaceBelow) aboveY else belowY
        val y = preferredY.coerceIn(marginPx, maxY)

        return IntOffset(x, y)
    }
}
