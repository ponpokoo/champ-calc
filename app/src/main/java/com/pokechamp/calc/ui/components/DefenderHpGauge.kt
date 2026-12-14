package com.pokechamp.calc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class HpBoundaryInfo(
    val minHp: Int,
    val maxHp: Int,
    val conservativeKoProbability: Double,
    val optimisticKoProbability: Double
)

@Immutable
data class DefenderHpGaugeState(
    val startHpPercent: Int,
    val maxHp: Int,
    val startHpMin: Int,
    val startHpMax: Int,
    val hasRecoveryBerry: Boolean,
    val boundaryInfo: HpBoundaryInfo? = null
)

@Composable
fun DefenderHpGauge(
    state: DefenderHpGaugeState,
    onHpPercentChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val semantics = LocalBattleSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val currentOnHpPercentChange by rememberUpdatedState(onHpPercentChange)
    val latestInput = remember { mutableIntStateOf(state.startHpPercent) }
    SideEffect { latestInput.intValue = state.startHpPercent }

    val percent = state.startHpPercent
    val barColor = when {
        percent <= 20 -> semantics.hpLowDanger.accent
        percent <= 50 -> semantics.hpMidSitrus.accent
        else -> semantics.hpHigh.accent
    }
    val thumbRadius = 8.dp

    fun updatePercent(raw: Int): Boolean {
        val next = raw.coerceIn(1, 100)
        val previous = latestInput.intValue
        if (next == previous) return false
        if ((previous > 50) != (next > 50) || next == 100) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        latestInput.intValue = next
        currentOnHpPercentChange(next)
        return true
    }

    fun percentAt(x: Float, width: Float, inset: Float): Int {
        val fraction = (x - inset) / (width - 2 * inset).coerceAtLeast(1f)
        return (1f + 99f * fraction).roundToInt()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        DefenderHpReadout(
            state = state,
            onResetToFull = { updatePercent(100) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val minusEnabled = percent > 1
            SlimPillButton(
                label = "−1%",
                modifier = Modifier.widthIn(min = 48.dp),
                enabled = minusEnabled,
                border = BorderStroke(
                    0.9.dp,
                    colors.outlineVariant.copy(alpha = if (minusEnabled) 0.75f else 0.35f)
                ),
                onClick = { updatePercent(latestInput.intValue - 1) }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = "開始HP"
                            stateDescription = "$percent%"
                            progressBarRangeInfo = ProgressBarRangeInfo(percent.toFloat(), 1f..100f, 98)
                            setProgress { updatePercent(it.roundToInt()) }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                updatePercent(percentAt(offset.x, size.width.toFloat(), thumbRadius.toPx()))
                            }
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                    change.consume()
                                } ?: return@awaitEachGesture
                                val width = size.width.toFloat()
                                val inset = thumbRadius.toPx().coerceAtMost(width / 2f)
                                updatePercent(percentAt(drag.position.x, width, inset))
                                do {
                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == drag.id } ?: break
                                    if (change.isConsumed) break
                                    updatePercent(percentAt(change.position.x, width, inset))
                                    change.consume()
                                } while (change.pressed)
                            }
                        }
                ) {
                    val inset = thumbRadius.toPx().coerceAtMost(size.width / 2f)
                    val trackWidth = size.width - 2 * inset
                    val y = (center.y - 5.dp.toPx()).coerceAtLeast(thumbRadius.toPx())
                    val thumbX = inset + trackWidth * (percent - 1) / 99f
                    val halfX = inset + trackWidth * 49f / 99f
                    val thickness = 11.dp.toPx()
                    drawLine(
                        color = colors.surfaceContainerHighest,
                        start = Offset(inset, y),
                        end = Offset(size.width - inset, y),
                        strokeWidth = thickness,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = barColor,
                        start = Offset(inset, y),
                        end = Offset(thumbX, y),
                        strokeWidth = thickness,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = colors.onSurfaceVariant,
                        start = Offset(halfX, y - 8.dp.toPx()),
                        end = Offset(halfX, y + 8.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(colors.surfaceContainerLowest, thumbRadius.toPx(), Offset(thumbX, y))
                    drawCircle(barColor, (thumbRadius - 2.dp).toPx(), Offset(thumbX, y))
                }
                Text(
                    text = if (state.hasRecoveryBerry) "50% · きのみ" else "50%",
                    style = ExpressiveTextStyles.microNumeric,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 1.dp)
                )
            }
            val plusEnabled = percent < 100
            SlimPillButton(
                label = "+1%",
                modifier = Modifier.widthIn(min = 48.dp),
                enabled = plusEnabled,
                border = BorderStroke(
                    0.9.dp,
                    colors.outlineVariant.copy(alpha = if (plusEnabled) 0.75f else 0.35f)
                ),
                onClick = { updatePercent(latestInput.intValue + 1) }
            )
        }
    }
}

@Composable
private fun DefenderHpReadout(
    state: DefenderHpGaugeState,
    onResetToFull: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val percentStyle = ExpressiveTextStyles.damagePercentHero.copy(fontSize = 20.sp, lineHeight = 24.sp)
    val hpStyle = ExpressiveTextStyles.statNumeric.copy(fontSize = 14.sp, lineHeight = 18.sp)
    val secondaryColor = colors.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val percentWidth = with(density) { textMeasurer.measure("100%", percentStyle).size.width.toDp() }
    val widestHpSummary = "${state.maxHp}〜${state.maxHp}/${state.maxHp}"
    val hpSummaryWidth = with(density) { textMeasurer.measure(widestHpSummary, hpStyle).size.width.toDp() }
    val hpSummary = if (state.startHpMin == state.startHpMax) {
        "${state.startHpMin}/${state.maxHp}"
    } else {
        "${state.startHpMin}〜${state.startHpMax}/${state.maxHp}"
    }
    var showBoundaryDialog by remember { mutableStateOf(false) }

    val hasTrailingActions = state.boundaryInfo != null || state.startHpPercent < 100
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (hasTrailingActions) 48.dp else 30.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.weight(1f)) {
            Text(
                text = "開始",
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelMedium,
                color = secondaryColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "${state.startHpPercent}%",
                modifier = Modifier
                    .alignByBaseline()
                    .padding(start = 4.dp)
                    .width(percentWidth),
                style = percentStyle,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = hpSummary,
                modifier = Modifier
                    .alignByBaseline()
                    .padding(start = 5.dp)
                    .width(hpSummaryWidth),
                style = hpStyle,
                color = secondaryColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (state.boundaryInfo != null || state.startHpPercent < 100) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.boundaryInfo != null) {
                    SlimPillButton(
                        label = "境界",
                        iconRes = R.drawable.ic_warning,
                        iconSize = 14.dp,
                        horizontalPadding = 8.dp,
                        containerColor = colors.surfaceContainerHighest,
                        contentColor = colors.onSurface,
                        border = BorderStroke(0.9.dp, colors.outline.copy(alpha = 0.65f)),
                        onClickLabel = "開始HPの境界詳細を表示",
                        onClick = { showBoundaryDialog = true }
                    )
                }
                if (state.startHpPercent < 100) {
                    SlimPillButton(
                        label = "100%",
                        iconRes = R.drawable.ic_restart_alt,
                        iconSize = 14.dp,
                        horizontalPadding = 8.dp,
                        border = BorderStroke(0.9.dp, colors.outlineVariant.copy(alpha = 0.75f)),
                        onClickLabel = "開始HPを100%に戻す",
                        onClick = onResetToFull
                    )
                }
            }
        }
    }

    val boundaryInfo = state.boundaryInfo
    if (showBoundaryDialog && boundaryInfo != null) {
        val conservative = boundaryInfo.conservativeKoProbability
        val optimistic = boundaryInfo.optimisticKoProbability
        val detail = if (conservative > 1e-12 || optimistic > 1e-12) {
            String.format(Locale.JAPAN, "撃破率は上限側で %.1f%%、下限側で %.1f%% です。", conservative * 100, optimistic * 100)
        } else {
            "実HPによって撃破に必要な攻撃回数が変わります。"
        }
        AlertDialog(
            onDismissRequest = { showBoundaryDialog = false },
            title = { Text("開始HP%の境界") },
            text = {
                Text("このHP%に対応する実HPは ${boundaryInfo.minHp}〜${boundaryInfo.maxHp} です。\n\n$detail 計算結果は実HPの上限を基準に表示しています。")
            },
            confirmButton = { TextButton(onClick = { showBoundaryDialog = false }) { Text("閉じる") } }
        )
    }
}
