package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.TotalSpMeter
import com.pokechamp.calc.ui.components.numericTextFieldValue
import com.pokechamp.calc.ui.components.resolveNumericTextFieldChange
import com.pokechamp.calc.ui.components.withAllSelected
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveSegmentedShapes
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles

/**
 * Clean, single-glance 6-stat input table (H/A/B/C/D/S).
 * Every row shows Base stat, SP direct input + smart [0|32] pills, red(+)/blue(-) nature toggle,
 * and bidirectional Actual Stat [-][input][+] stepper, fitting cleanly on 360dp phones.
 */
@Composable
internal fun PartySixStatInputCard(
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
        shape = ChampUiTokens.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = ChampUiTokens.subtleBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = ChampUiTokens.CardInnerPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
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

    val modifierTint = MaterialTheme.colorScheme.onSurface
    val statHeaderText = when (natureModifier) {
        NatureModifier.UP -> "${stat.shortLabel}↑"
        NatureModifier.DOWN -> "${stat.shortLabel}↓"
        NatureModifier.NEUTRAL -> stat.shortLabel
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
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
                text = statHeaderText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (natureModifier != NatureModifier.NEUTRAL) FontWeight.Black else FontWeight.ExtraBold,
                color = if (natureModifier == NatureModifier.DOWN) MaterialTheme.colorScheme.onSurfaceVariant else modifierTint,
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
                    color = ChampUiTokens.neutralContainer(isUp),
                    contentColor = if (isUp) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    border = ChampUiTokens.neutralBorder(isUp),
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
                            fontWeight = if (isUp) FontWeight.Black else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    color = ChampUiTokens.neutralContainer(isDown),
                    contentColor = if (isDown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    border = ChampUiTokens.neutralBorder(isDown),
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
                            fontWeight = if (isDown) FontWeight.Black else FontWeight.SemiBold,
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
        selected -> MaterialTheme.colorScheme.surfaceContainerHighest
        enabled -> MaterialTheme.colorScheme.surfaceContainerLowest
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val fg = when {
        selected -> MaterialTheme.colorScheme.onSurface
        enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    }
    val border = when {
        selected -> ChampUiTokens.neutralSelectedBorder()
        enabled -> ChampUiTokens.subtleBorder()
        else -> null
    }
    Surface(
        shape = shape,
        color = bg,
        contentColor = fg,
        border = border,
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
