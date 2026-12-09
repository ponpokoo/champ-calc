package com.pokechamp.calc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class DefenderHpGaugeState(
    val startHpPercent: Int,
    val maxHp: Int,
    val startHpMin: Int,
    val startHpMax: Int,
    val remainingHpMinFraction: Float,
    val remainingHpMaxFraction: Float,
    val isRollKoZone: Boolean,
    val boundaryWarningText: String? = null
)

/**
 * Clean, jitter-free draggable Expressive HP% wave gauge (NO % preset chips!):
 * - Row 1 (strictly fixed 26dp): `残HP XX%` + `実HP min〜max/max` + inline `⚠ ズレ` pill (tap -> dialog).
 * - Row 2 (strictly fixed 34dp): Compact `-1` + directly draggable/tappable wavy HP bar (50% Sitrus tick) + `+1`.
 * Uses `rememberUpdatedState` inside `pointerInput(Unit)` so drag/tap closures never go stale.
 */
@Composable
fun DefenderHpGauge(
    state: DefenderHpGaugeState,
    onHpPercentChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalBattleSemanticColors.current
    val haptics = LocalHapticFeedback.current
    var lastHapticPercent by remember { mutableIntStateOf(state.startHpPercent) }
    var showBoundaryDialog by remember { mutableStateOf(false) }

    val currentPercent by rememberUpdatedState(state.startHpPercent)
    val currentOnHpPercentChange by rememberUpdatedState(onHpPercentChange)

    val startFraction by animateFloatAsState(
        targetValue = (state.startHpPercent / 100f).coerceIn(0.01f, 1f),
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "hpStartFraction"
    )
    val remMinFraction by animateFloatAsState(
        targetValue = state.remainingHpMinFraction.coerceIn(0f, 1f),
        animationSpec = ExpressiveMotion.defaultSpatial(),
        label = "hpRemMinFraction"
    )
    val remMaxFraction by animateFloatAsState(
        targetValue = state.remainingHpMaxFraction.coerceIn(0f, 1f),
        animationSpec = ExpressiveMotion.defaultSpatial(),
        label = "hpRemMaxFraction"
    )

    val barTone = when {
        state.isRollKoZone || state.remainingHpMinFraction <= 0f -> semantics.hpLowDanger
        state.remainingHpMaxFraction <= 0.50f -> semantics.hpMidSitrus
        else -> semantics.hpHigh
    }
    val activeBarColor by animateColorAsState(
        targetValue = barTone.accent,
        animationSpec = ExpressiveMotion.defaultEffects(),
        label = "hpBarColor"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val damageZoneColor = semantics.guaranteedKo.accent.copy(alpha = 0.28f)
    val rollZoneColor = semantics.rollKo.accent.copy(alpha = 0.55f)
    val sitrusTickColor = semantics.hpMidSitrus.accent

    val showWave = state.isRollKoZone || (state.remainingHpMaxFraction in 0.001f..0.25f)
    val waveAmplitude by animateFloatAsState(
        targetValue = if (showWave) 1f else 0f,
        animationSpec = ExpressiveMotion.defaultSpatial(),
        label = "hpWaveAmplitude"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "hpWavePhase")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hpWavePhaseValue"
    )

    fun updatePercentWithHaptic(raw: Int) {
        val clamped = raw.coerceIn(1, 100)
        if (clamped != currentPercent) {
            if ((lastHapticPercent > 50 && clamped <= 50) ||
                (lastHapticPercent < 50 && clamped >= 50) ||
                clamped == 100
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            lastHapticPercent = clamped
            currentOnHpPercentChange(clamped)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Row 1: 残HP 実数主表示 + % 補助表示 + optional inline ⚠ ズレ pill
        @OptIn(ExperimentalLayoutApi::class)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val hpRangeLabel = if (state.startHpMin == state.startHpMax) {
                "残HP ${state.startHpMax} / ${state.maxHp}"
            } else {
                "残HP ${state.startHpMin}〜${state.startHpMax} / ${state.maxHp}"
            }
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = hpRangeLabel,
                    style = ExpressiveTextStyles.statNumeric,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "${state.startHpPercent}%",
                    style = ExpressiveTextStyles.microNumeric,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (!state.boundaryWarningText.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = semantics.boundaryWarning.container,
                    contentColor = semantics.boundaryWarning.onContainer,
                    modifier = Modifier
                        .height(24.dp)
                        .clip(CircleShape)
                        .clickable { showBoundaryDialog = true }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⚠ ズレ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Row 2 (Fixed 34dp): [-1] + Draggable Expressive Wave HP Bar + [+1]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactHpStepPill("-1") { updatePercentWithHaptic(currentPercent - 1) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val pct = ((offset.x / size.width.toFloat()) * 100f).roundToInt()
                            updatePercentWithHaptic(pct)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val pct = ((change.position.x / size.width.toFloat()) * 100f).roundToInt()
                            updatePercentWithHaptic(pct)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val radius = CornerRadius(h / 2f, h / 2f)

                    drawRoundRect(color = trackColor, cornerRadius = radius)

                    val startX = w * startFraction
                    drawRoundRect(
                        color = damageZoneColor,
                        size = Size(startX.coerceAtLeast(0f), h),
                        cornerRadius = radius
                    )

                    val remMaxX = w * remMaxFraction
                    if (remMaxX > 0f) {
                        drawRoundRect(
                            color = rollZoneColor,
                            size = Size(remMaxX, h),
                            cornerRadius = radius
                        )
                    }

                    val remMinX = w * remMinFraction
                    if (remMinX > 0f) {
                        drawRoundRect(
                            color = activeBarColor,
                            size = Size(remMinX, h),
                            cornerRadius = radius
                        )
                    }

                    if (waveAmplitude > 0.02f) {
                        val waveStart = remMinX.coerceIn(0f, w)
                        val waveEnd = remMaxX.coerceAtLeast(startX.coerceAtMost(w * 0.25f)).coerceIn(waveStart, w)
                        if (waveEnd - waveStart > 6f) {
                            val wavePath = Path()
                            val ampPx = (h * 0.24f) * waveAmplitude
                            val wavelength = 18f
                            val cy = h / 2f
                            var x = waveStart
                            var first = true
                            while (x <= waveEnd) {
                                val y = cy + ampPx * sin((x / wavelength) * 2f * PI.toFloat() + wavePhase)
                                if (first) {
                                    wavePath.moveTo(x, y)
                                    first = false
                                } else {
                                    wavePath.lineTo(x, y)
                                }
                                x += 2f
                            }
                            drawPath(
                                path = wavePath,
                                color = activeBarColor,
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    // 50% Sitrus Berry threshold tick
                    val halfX = w * 0.5f
                    drawLine(
                        color = sitrusTickColor,
                        start = Offset(halfX, -2.dp.toPx()),
                        end = Offset(halfX, h + 2.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Draggable start HP thumb
                    drawCircle(
                        color = activeBarColor,
                        radius = 6.5.dp.toPx(),
                        center = Offset(startX.coerceIn(6.5.dp.toPx(), w - 6.5.dp.toPx()), h / 2f)
                    )
                }
            }

            CompactHpStepPill("+1") { updatePercentWithHaptic(currentPercent + 1) }
        }
    }

    if (showBoundaryDialog && !state.boundaryWarningText.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { showBoundaryDialog = false },
            title = { Text("残HP% 境界ズレの詳細") },
            text = {
                Text(
                    text = "${state.boundaryWarningText}\n\nChampions 実機の残HP%は小数切り捨て（1%未満のみ1%切り上げ）のため、同じ%表示でも実HPに 1〜2 の幅が生じます。デフォルトでは倒しにくい安全側（上限実HP）で判定しています。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showBoundaryDialog = false }) {
                    Text("閉じる")
                }
            }
        )
    }
}

@Composable
private fun CompactHpStepPill(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .height(34.dp)
            .widthIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = ExpressiveTextStyles.microNumeric,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
