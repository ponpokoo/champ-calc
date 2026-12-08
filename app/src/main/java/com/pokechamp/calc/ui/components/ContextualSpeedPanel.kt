package com.pokechamp.calc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme

@Immutable
data class ContextualSpeedState(
    val visible: Boolean,
    val attackerSpeed: Int,
    val defenderSpeed: Int,
    val attackerPresetLabel: String,
    val attackerPresetSpeed: Int,
    val isAttackerPresetActive: Boolean,
    val defenderPresetLabel: String,
    val defenderPresetSpeed: Int,
    val isDefenderPresetActive: Boolean,
    val resetKey: Any = Unit
)

private val SPEED_INPUT_RANGE = 1..10000
private const val SPEED_INPUT_MAX_DIGITS = 5

/**
 * Contextual Speed UI:
 * STRICT DESIGN RULE: Never display a permanent Speed comparison badge.
 * Expands automatically ONLY when a Speed-dependent move (ジャイロボール / エレキボール)
 * is selected, providing a slim bar with two Speed (S) inputs and 1-tap battle presets.
 */
@Composable
fun ContextualSpeedPanel(
    state: ContextualSpeedState,
    onAttackerSpeedChange: (Int?) -> Unit,
    onDefenderSpeedChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val tones = LocalSectionToneScheme.current

    AnimatedVisibility(
        visible = state.visible,
        enter = expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
        exit = shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects()),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactSpeedInput(
                    label = "自分S",
                    accessibilityLabel = "自分の素早さ実数値",
                    value = state.attackerSpeed,
                    accentColor = tones.attack.accent,
                    resetKey = state.resetKey,
                    onValueChange = { onAttackerSpeedChange(it) }
                )
                CompactSpeedInput(
                    label = "相手S",
                    accessibilityLabel = "相手の素早さ実数値",
                    value = state.defenderSpeed,
                    accentColor = tones.defense.accent,
                    resetKey = state.resetKey,
                    onValueChange = { onDefenderSpeedChange(it) }
                )
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpeedPresetChip(
                        label = state.attackerPresetLabel,
                        accessibilityLabel = if (state.isAttackerPresetActive) {
                            "${state.attackerPresetLabel}を解除して元に戻す"
                        } else {
                            "${state.attackerPresetLabel} ${state.attackerPresetSpeed} を入力"
                        },
                        selected = state.isAttackerPresetActive,
                        selectedContainerColor = tones.attack.headerContainer,
                        selectedContentColor = tones.attack.headerOnContainer,
                        onClick = {
                            onAttackerSpeedChange(
                                if (state.isAttackerPresetActive) null else state.attackerPresetSpeed
                            )
                        }
                    )
                    SpeedPresetChip(
                        label = state.defenderPresetLabel,
                        accessibilityLabel = if (state.isDefenderPresetActive) {
                            "${state.defenderPresetLabel}を解除して元に戻す"
                        } else {
                            "${state.defenderPresetLabel} ${state.defenderPresetSpeed} を入力"
                        },
                        selected = state.isDefenderPresetActive,
                        selectedContainerColor = tones.defense.headerContainer,
                        selectedContentColor = tones.defense.headerOnContainer,
                        onClick = {
                            onDefenderSpeedChange(
                                if (state.isDefenderPresetActive) null else state.defenderPresetSpeed
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSpeedInput(
    label: String,
    accessibilityLabel: String,
    value: Int,
    accentColor: Color,
    resetKey: Any,
    onValueChange: (Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    var draft by remember(resetKey) { mutableStateOf(numericTextFieldValue(value.toString())) }
    var focused by remember { mutableStateOf(false) }
    var absorbInitialSelectionChange by remember { mutableStateOf(false) }

    LaunchedEffect(resetKey) {
        draft = numericTextFieldValue(value.toString())
        absorbInitialSelectionChange = false
    }

    LaunchedEffect(value, focused) {
        if (!focused && draft.text != value.toString()) {
            draft = numericTextFieldValue(value.toString())
        }
    }

    fun commitDraft() {
        val parsed = draft.text.toIntOrNull()
        if (parsed != null) {
            val clamped = parsed.coerceIn(SPEED_INPUT_RANGE)
            onValueChange(clamped)
            draft = numericTextFieldValue(clamped.toString())
        } else {
            draft = numericTextFieldValue(value.toString())
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = "$accessibilityLabel $value" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { focusRequester.requestFocus() }
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = accentColor,
            maxLines = 1,
            softWrap = false
        )
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(
                width = if (focused) 1.5.dp else 0.8.dp,
                color = if (focused) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
            ),
            modifier = Modifier
                .width(56.dp)
                .height(34.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { incoming ->
                        val (next, nextAbsorb) = resolveNumericTextFieldChange(
                            current = draft,
                            incoming = incoming,
                            maxDigits = SPEED_INPUT_MAX_DIGITS,
                            absorbInitialSelectionChange = absorbInitialSelectionChange
                        )
                        draft = next
                        absorbInitialSelectionChange = nextAbsorb
                        next.text.toIntOrNull()
                            ?.takeIf { it in SPEED_INPUT_RANGE }
                            ?.let(onValueChange)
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
                        .onFocusChanged { focusState ->
                            val wasFocused = focused
                            focused = focusState.isFocused
                            if (!wasFocused && focusState.isFocused) {
                                draft = draft.withAllSelected()
                                absorbInitialSelectionChange = true
                            } else if (wasFocused && !focusState.isFocused) {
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
private fun SpeedPresetChip(
    label: String,
    accessibilityLabel: String,
    selected: Boolean,
    selectedContainerColor: Color,
    selectedContentColor: Color,
    onClick: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = accessibilityLabel }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    focusManager.clearFocus()
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.height(30.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
