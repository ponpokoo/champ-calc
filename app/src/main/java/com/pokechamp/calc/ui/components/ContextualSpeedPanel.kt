package com.pokechamp.calc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles

@Immutable
data class ContextualSpeedState(
    val visible: Boolean,
    val moveName: String,
    val computedBasePower: Int,
    val attackerSpeedSp: Int,
    val attackerActualSpeed: Int,
    val attackerEffectiveSpeed: Int,
    val attackerNatureSign: Int,
    val attackerSpeedStage: Int,
    val attackerParalyzed: Boolean,
    val attackerTailwind: Boolean,
    val defenderSpeedSp: Int,
    val defenderActualSpeed: Int,
    val defenderEffectiveSpeed: Int,
    val defenderNatureSign: Int,
    val defenderSpeedStage: Int,
    val defenderParalyzed: Boolean,
    val defenderTailwind: Boolean
)

/**
 * Contextual Speed UI:
 * STRICT DESIGN RULE: Never display a permanent Speed comparison badge.
 * This section expands automatically with expressive spring motion ONLY when
 * a Speed-dependent move (ジャイロボール / エレキボール) is currently selected.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContextualSpeedPanel(
    state: ContextualSpeedState,
    onAttackerSpChange: (Int) -> Unit,
    onAttackerNatureChange: (Int) -> Unit,
    onAttackerStageChange: (Int) -> Unit,
    onAttackerParalyzedToggle: () -> Unit,
    onAttackerTailwindToggle: () -> Unit,
    onDefenderSpChange: (Int) -> Unit,
    onDefenderNatureChange: (Int) -> Unit,
    onDefenderStageChange: (Int) -> Unit,
    onDefenderParalyzedToggle: () -> Unit,
    onDefenderTailwindToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.visible,
        enter = expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
        exit = shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects()),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.moveName} 威力計算",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiary
                    ) {
                        Text(
                            text = "算出威力 ${state.computedBasePower}",
                            style = ExpressiveTextStyles.statNumeric,
                            color = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                // Attacker Speed
                StatSpControlRow(
                    statLabel = "攻撃S (実効 ${state.attackerEffectiveSpeed})",
                    sp = state.attackerSpeedSp,
                    actualStat = state.attackerActualSpeed,
                    onSpChange = onAttackerSpChange,
                    natureSign = state.attackerNatureSign,
                    onNatureSignChange = onAttackerNatureChange
                )
                StatStageStepper(
                    label = "攻撃Sランク",
                    stage = state.attackerSpeedStage,
                    onStageChange = onAttackerStageChange
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpeedToggleChip("まひ (0.5x)", state.attackerParalyzed, onAttackerParalyzedToggle)
                    SpeedToggleChip("おいかぜ (2x)", state.attackerTailwind, onAttackerTailwindToggle)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Defender Speed
                StatSpControlRow(
                    statLabel = "防御S (実効 ${state.defenderEffectiveSpeed})",
                    sp = state.defenderSpeedSp,
                    actualStat = state.defenderActualSpeed,
                    onSpChange = onDefenderSpChange,
                    natureSign = state.defenderNatureSign,
                    onNatureSignChange = onDefenderNatureChange
                )
                StatStageStepper(
                    label = "防御Sランク",
                    stage = state.defenderSpeedStage,
                    onStageChange = onDefenderStageChange
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpeedToggleChip("まひ (0.5x)", state.defenderParalyzed, onDefenderParalyzedToggle)
                    SpeedToggleChip("おいかぜ (2x)", state.defenderTailwind, onDefenderTailwindToggle)
                }
            }
        }
    }
}

@Composable
private fun SpeedToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = if (selected) RoundedCornerShape(8.dp) else CircleShape
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
