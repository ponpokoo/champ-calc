package com.pokechamp.calc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveSegmentedShapes
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import kotlin.math.roundToInt

/**
 * Champions SP Total Meter (max 66 SP across 6 stats).
 * Highlights in error container when total exceeds 66.
 */
@Composable
fun TotalSpMeter(
    totalSp: Int,
    maxTotalSp: Int = 66,
    modifier: Modifier = Modifier
) {
    val isOver = totalSp > maxTotalSp
    val remaining = (maxTotalSp - totalSp).coerceAtLeast(0)
    val fraction by animateFloatAsState(
        targetValue = (totalSp.toFloat() / maxTotalSp.toFloat()).coerceIn(0f, 1f),
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "spTotalFraction"
    )
    val barColor by animateColorAsState(
        targetValue = when {
            isOver -> MaterialTheme.colorScheme.error
            totalSp == maxTotalSp -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.secondary
        },
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "spTotalColor"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isOver) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "合計 SP $totalSp / $maxTotalSp",
                    style = ExpressiveTextStyles.statNumeric,
                    color = if (isOver) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isOver) "上限超過 (+${totalSp - maxTotalSp})" else "残り $remaining SP",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
    }
}

/**
 * Full 6-stat slider control row (used in PartyScreen My Pokemon editor & ContextualSpeedPanel).
 */
@Composable
fun StatSpControlRow(
    statLabel: String,
    sp: Int,
    actualStat: Int,
    onSpChange: (Int) -> Unit,
    natureSign: Int? = null,
    onNatureSignChange: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = statLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$actualStat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "SP $sp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SpQuickChip("0", selected = sp == 0) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSpChange(0)
            }
            SpQuickChip("32", selected = sp == 32) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSpChange(32)
            }

            if (natureSign != null && onNatureSignChange != null) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        listOf(-1 to "↓", 0 to "無", 1 to "↑").forEachIndexed { idx, (sign, text) ->
                            val checked = natureSign == sign
                            val shape = ExpressiveSegmentedShapes.horizontalGroupShape(idx, 3, checked)
                            val (bg, fg) = if (checked) {
                                when (sign) {
                                    1 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                    -1 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                shape = shape,
                                color = bg,
                                contentColor = fg,
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .widthIn(min = 42.dp)
                                    .clip(shape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNatureSignChange(sign)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (checked) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpNudgeButton("−") {
                if (sp > 0) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSpChange(sp - 1)
                }
            }
            @Suppress("DEPRECATION")
            Slider(
                value = sp.toFloat(),
                onValueChange = { next ->
                    val rounded = next.roundToInt().coerceIn(0, 32)
                    if (rounded != sp) onSpChange(rounded)
                },
                valueRange = 0f..32f,
                modifier = Modifier.weight(1f)
            )
            SpNudgeButton("+") {
                if (sp < 32) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSpChange(sp + 1)
                }
            }
        }
    }
}

@Composable
fun StatStageStepper(
    label: String,
    stage: Int,
    onStageChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SpNudgeButton("-1") {
                focusManager.clearFocus()
                if (stage > -6) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onStageChange(stage - 1)
                }
            }
            Surface(
                shape = CircleShape,
                color = when {
                    stage > 0 -> MaterialTheme.colorScheme.tertiaryContainer
                    stage < 0 -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .widthIn(min = 52.dp)
                    .clip(CircleShape)
                    .clickable {
                        focusManager.clearFocus()
                        if (stage != 0) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onStageChange(0)
                        }
                    }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (stage > 0) "+$stage" else "$stage",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = when {
                            stage > 0 -> MaterialTheme.colorScheme.onTertiaryContainer
                            stage < 0 -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
            SpNudgeButton("+1") {
                focusManager.clearFocus()
                if (stage < 6) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onStageChange(stage + 1)
                }
            }
        }
    }
}

/**
 * Compact 1-row (~46dp) Stat & Champions SP (0..32) input row for CalcScreen:
 * - Left: Stat label + Direct numeric BasicTextField for Actual Stat (reverse-calculates SP on Done/blur)
 * - Center: `P` + Direct numeric BasicTextField for SP (0..32) + compact connected [0|32] quick chips
 * - Right: Connected pill [▼][▲] stepper (40dp height) stepping actual stat reliably
 */
@Composable
fun StatAndSpStepperRow(
    statLabel: String,
    actualStat: Int,
    sp: Int,
    onSetActualStat: (Int) -> Unit,
    onStepActualStat: (delta: Int) -> Unit,
    onSpChange: (Int) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    resetKey: Any = statLabel,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    var actualDraft by remember(resetKey) { mutableStateOf(numericTextFieldValue(actualStat.toString())) }
    var actualFocused by remember { mutableStateOf(false) }
    var actualDirty by remember(resetKey) { mutableStateOf(false) }
    var actualAbsorbTapSelection by remember(resetKey) { mutableStateOf(false) }

    var spDraft by remember(resetKey) { mutableStateOf(numericTextFieldValue(sp.toString())) }
    var spFocused by remember { mutableStateOf(false) }
    var spDirty by remember(resetKey) { mutableStateOf(false) }
    var spAbsorbTapSelection by remember(resetKey) { mutableStateOf(false) }

    LaunchedEffect(resetKey) {
        actualDraft = numericTextFieldValue(actualStat.toString())
        actualDirty = false
        actualAbsorbTapSelection = false
        spDraft = numericTextFieldValue(sp.toString())
        spDirty = false
        spAbsorbTapSelection = false
        if (actualFocused || spFocused) {
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(actualStat) {
        actualDraft = numericTextFieldValue(actualStat.toString())
        actualDirty = false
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

    fun commitActualDraft() {
        actualDirty = false
        val parsed = actualDraft.text.toIntOrNull()
        if (parsed != null) {
            onSetActualStat(parsed)
        } else {
            actualDraft = numericTextFieldValue(actualStat.toString())
        }
    }

    fun commitSpDraft() {
        spDirty = false
        val parsed = spDraft.text.toIntOrNull()
        if (parsed != null) {
            val clamped = parsed.coerceIn(0, 32)
            onSpChange(clamped)
            spDraft = numericTextFieldValue(clamped.toString())
        } else {
            spDraft = numericTextFieldValue(sp.toString())
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1) Stat Label
        Text(
            text = statLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 34.dp)
        )

        // 2) Direct-Editable Actual Stat Field
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(
                width = if (actualFocused) 1.5.dp else 0.8.dp,
                color = if (actualFocused) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            ),
            modifier = Modifier
                .width(50.dp)
                .height(38.dp)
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
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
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

        // 3) `P` + Direct-Editable SP Field (0..32)
        Text(
            text = "P",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(
                width = if (spFocused) 1.5.dp else 0.8.dp,
                color = if (spFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            ),
            modifier = Modifier
                .width(38.dp)
                .height(38.dp)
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
                            if (parsed != null && parsed in 0..32) {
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

        // 4) Compact Connected [0 | 32] Quick Chips
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            CompactConnectedPill(
                label = "0",
                selected = sp == 0,
                shape = ExpressiveSegmentedShapes.horizontalGroupShape(0, 2, sp == 0),
                minWidth = 28.dp
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actualDirty = false
                spDirty = false
                focusManager.clearFocus()
                onSpChange(0)
            }
            CompactConnectedPill(
                label = "32",
                selected = sp == 32,
                shape = ExpressiveSegmentedShapes.horizontalGroupShape(1, 2, sp == 32),
                minWidth = 34.dp
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actualDirty = false
                spDirty = false
                focusManager.clearFocus()
                onSpChange(32)
            }
        }

        Spacer(Modifier.weight(1f))

        // 5) Compact Connected [▼ | ▲] Stepper (40dp height)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            ConnectedTriangleStepButton(
                symbol = "▼",
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actualDirty = false
                spDirty = false
                focusManager.clearFocus()
                onStepActualStat(-1)
            }
            ConnectedTriangleStepButton(
                symbol = "▲",
                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actualDirty = false
                spDirty = false
                focusManager.clearFocus()
                onStepActualStat(+1)
            }
        }
    }
}

/**
 * Sleek 1-row (~42dp) Nature [0.9 | 1.0 | 1.1] + Rank Stage [±0 ▼ ▲] row.
 * Fits cleanly on 360dp devices without wrapping while keeping ~40dp touch height.
 */
@Composable
fun NatureAndStageRow(
    natureSign: Int,
    onNatureSignChange: (Int) -> Unit,
    stage: Int,
    onStageChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: 性格 [0.9 | 1.0 | 1.1]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "性格",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(-1 to "0.9", 0 to "1.0", 1 to "1.1").forEachIndexed { idx, (sign, text) ->
                    val checked = natureSign == sign
                    val shape = ExpressiveSegmentedShapes.horizontalGroupShape(idx, 3, checked)
                    val (bg, fg) = if (checked) {
                        when (sign) {
                            1 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            -1 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest to MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        shape = shape,
                        color = bg,
                        contentColor = fg,
                        modifier = Modifier
                            .height(38.dp)
                            .widthIn(min = 36.dp)
                            .clip(shape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                focusManager.clearFocus()
                                onNatureSignChange(sign)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = text,
                                style = ExpressiveTextStyles.microNumeric,
                                fontWeight = if (checked) FontWeight.Black else FontWeight.SemiBold,
                                color = fg,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Right: ランク ±0 ▾ (dropdown direct picker) + [▼][▲]
        var stageMenuExpanded by remember { mutableStateOf(false) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "ランク",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Box {
                val stageText = when {
                    stage > 0 -> "+$stage"
                    stage < 0 -> "$stage"
                    else -> "±0"
                }
                val pillBg = when {
                    stage > 0 -> MaterialTheme.colorScheme.tertiaryContainer
                    stage < 0 -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLowest
                }
                val pillFg = when {
                    stage > 0 -> MaterialTheme.colorScheme.onTertiaryContainer
                    stage < 0 -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = pillBg,
                    contentColor = pillFg,
                    modifier = Modifier
                        .height(40.dp)
                        .widthIn(min = 58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            focusManager.clearFocus()
                            stageMenuExpanded = true
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$stageText ▾",
                            style = ExpressiveTextStyles.statNumeric,
                            fontWeight = FontWeight.Black,
                            color = pillFg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                DropdownMenu(
                    expanded = stageMenuExpanded,
                    onDismissRequest = { stageMenuExpanded = false },
                    modifier = Modifier
                        .width(88.dp)
                        .heightIn(max = 300.dp)
                ) {
                    (6 downTo -6).forEach { value ->
                        val label = when {
                            value > 0 -> "+$value"
                            value < 0 -> "$value"
                            else -> "±0"
                        }
                        val selected = value == stage
                        DropdownMenuItem(
                            modifier = Modifier.height(38.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            text = {
                                Text(
                                    text = if (selected) "✓ $label" else label,
                                    style = ExpressiveTextStyles.statNumeric,
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                    color = when {
                                        value > 0 -> MaterialTheme.colorScheme.tertiary
                                        value < 0 -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            onClick = {
                                stageMenuExpanded = false
                                if (value != stage) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onStageChange(value)
                                }
                            }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ConnectedTriangleStepButton(
                    symbol = "▼",
                    shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
                ) {
                    focusManager.clearFocus()
                    if (stage > -6) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStageChange(stage - 1)
                    }
                }
                ConnectedTriangleStepButton(
                    symbol = "▲",
                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                ) {
                    focusManager.clearFocus()
                    if (stage < 6) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStageChange(stage + 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactConnectedPill(
    label: String,
    selected: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    minWidth: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .height(38.dp)
            .widthIn(min = minWidth)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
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
private fun ConnectedTriangleStepButton(
    symbol: String,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .height(40.dp)
            .width(34.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SpQuickChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = if (selected) CircleShape else RoundedCornerShape(10.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .widthIn(min = 44.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun SpNudgeButton(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .widthIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun Spacer(modifier: Modifier) {
    androidx.compose.foundation.layout.Spacer(modifier = modifier)
}

internal fun numericTextFieldValue(text: String): TextFieldValue =
    TextFieldValue(text = text, selection = TextRange(text.length))

internal fun TextFieldValue.withAllSelected(): TextFieldValue =
    copy(selection = TextRange(0, text.length))

internal fun resolveNumericTextFieldChange(
    current: TextFieldValue,
    incoming: TextFieldValue,
    maxDigits: Int,
    absorbInitialSelectionChange: Boolean
): Pair<TextFieldValue, Boolean> {
    if (absorbInitialSelectionChange && incoming.text == current.text) {
        return current.withAllSelected() to false
    }
    val digits = incoming.text.filter { it.isDigit() }.take(maxDigits)
    if (digits == incoming.text) {
        return incoming to false
    }
    val start = incoming.selection.start.coerceIn(0, digits.length)
    val end = incoming.selection.end.coerceIn(0, digits.length)
    return TextFieldValue(
        text = digits,
        selection = TextRange(start, end)
    ) to false
}
