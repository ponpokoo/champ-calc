package com.pokechamp.calc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import kotlin.math.roundToInt

@Immutable
data class DefenderHpGaugeState(
    val startHpPercent: Int,
    val maxHp: Int,
    val startHpMin: Int,
    val startHpMax: Int,
    val hasRecoveryBerry: Boolean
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
    val thumbRadius = 9.dp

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
        DefenderHpReadout(state)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SlimPillButton(
                label = "−1%",
                modifier = Modifier.widthIn(min = 48.dp),
                enabled = percent > 1,
                onClick = { updatePercent(latestInput.intValue - 1) }
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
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
                    val y = center.y
                    val thumbX = inset + trackWidth * (percent - 1) / 99f
                    val halfX = inset + trackWidth * 49f / 99f
                    val thickness = 12.dp.toPx()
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
                        start = Offset(halfX, y - 10.dp.toPx()),
                        end = Offset(halfX, y + 10.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(colors.surfaceContainerLowest, thumbRadius.toPx(), Offset(thumbX, y))
                    drawCircle(barColor, (thumbRadius - 2.dp).toPx(), Offset(thumbX, y))
                }
                Text(
                    text = if (state.hasRecoveryBerry) "50% · きのみ発動目安" else "50%",
                    style = ExpressiveTextStyles.microNumeric,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            SlimPillButton(
                label = "+1%",
                modifier = Modifier.widthIn(min = 48.dp),
                enabled = percent < 100,
                onClick = { updatePercent(latestInput.intValue + 1) }
            )
        }
    }
}

@Composable
private fun DefenderHpReadout(state: DefenderHpGaugeState) {
    val percentStyle = ExpressiveTextStyles.damagePercentHero
    val hpStyle = ExpressiveTextStyles.statNumeric
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widestHp = state.maxHp.toString()
    val percentWidth = with(density) { textMeasurer.measure("100%", percentStyle).size.width.toDp() }
    val hpWidth = with(density) { textMeasurer.measure(widestHp, hpStyle).size.width.toDp() }
    val rangeWidth = with(density) { textMeasurer.measure("〜$widestHp", hpStyle).size.width.toDp() }
    val rangeEnd = if (state.startHpMin == state.startHpMax) "" else "〜${state.startHpMax}"

    Column {
        Text("開始HP", style = MaterialTheme.typography.labelMedium, color = secondaryColor)
        Row {
            Text(
                text = "${state.startHpPercent}%",
                modifier = Modifier.alignByBaseline().width(percentWidth),
                style = percentStyle,
                textAlign = TextAlign.End,
                maxLines = 1
            )
            Text(
                text = state.startHpMin.toString(),
                modifier = Modifier.alignByBaseline().padding(start = 8.dp).width(hpWidth),
                style = hpStyle,
                color = secondaryColor,
                textAlign = TextAlign.End,
                maxLines = 1
            )
            Text(
                text = rangeEnd,
                modifier = Modifier.alignByBaseline().width(rangeWidth),
                style = hpStyle,
                color = secondaryColor,
                maxLines = 1
            )
            Text(
                text = "/ ${state.maxHp}",
                modifier = Modifier.alignByBaseline().padding(start = 8.dp),
                style = hpStyle,
                color = secondaryColor,
                maxLines = 1
            )
        }
    }
}
