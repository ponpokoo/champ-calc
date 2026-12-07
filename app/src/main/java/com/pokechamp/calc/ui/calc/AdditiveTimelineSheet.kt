package com.pokechamp.calc.ui.calc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.fixedEventItemId
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import java.util.Locale
import kotlin.math.abs

@Immutable
data class QuickFixedEventChip(
    val type: FixedEventType,
    val shortLabel: String
)

/** Fixed damage chips grouped separately from recovery chips. */
val DAMAGE_QUICK_FIXED_EVENTS = listOf(
    QuickFixedEventChip(FixedEventType.STEALTH_ROCK, "ステロ"),
    QuickFixedEventChip(FixedEventType.ROCKY_HELMET, "ゴツメ"),
    QuickFixedEventChip(FixedEventType.FRACTION_1_16, "1/16"),
    QuickFixedEventChip(FixedEventType.FRACTION_1_8, "1/8"),
    QuickFixedEventChip(FixedEventType.FRACTION_1_6, "1/6"),
    QuickFixedEventChip(FixedEventType.FRACTION_1_4, "1/4"),
    QuickFixedEventChip(FixedEventType.SANDSTORM, "砂嵐"),
    QuickFixedEventChip(FixedEventType.SALT_CURE, "しおづけ"),
    QuickFixedEventChip(FixedEventType.BURN, "やけど"),
    QuickFixedEventChip(FixedEventType.POISON, "どく"),
    QuickFixedEventChip(FixedEventType.LIFE_ORB_RECOIL, "珠ダメ")
)

/** Recovery chips grouped separately from fixed damage chips. */
val RECOVERY_QUICK_FIXED_EVENTS = listOf(
    QuickFixedEventChip(FixedEventType.SITRUS_BERRY, "オボン"),
    QuickFixedEventChip(FixedEventType.LEFTOVERS, "たべのこし"),
    QuickFixedEventChip(FixedEventType.RECOVER_HALF, "1/2回復")
)

/** Combined list kept for compatibility. */
val DEFAULT_QUICK_FIXED_EVENTS = DAMAGE_QUICK_FIXED_EVENTS + RECOVERY_QUICK_FIXED_EVENTS

private fun remainingHpLabel(minPercent: Int, maxPercent: Int, minHp: Int, maxHp: Int, totalHp: Int): String {
    val percent = if (minPercent == maxPercent) "$minPercent" else "$minPercent〜$maxPercent"
    val hp = if (minHp == maxHp) "$minHp" else "$minHp〜$maxHp"
    return "残りHP $percent%（$hp / $totalHp）"
}

private fun remainingHpCompactParts(
    minPercent: Int,
    maxPercent: Int,
    minHp: Int,
    maxHp: Int,
    totalHp: Int
): Pair<String, String> {
    val percent = if (minPercent == maxPercent) "$minPercent" else "$minPercent〜$maxPercent"
    val hp = if (minHp == maxHp) "$minHp" else "$minHp〜$maxHp"
    return "残りHP $percent%" to "($hp/$totalHp)"
}

/**
 * Additive Timeline ModalBottomSheet:
 * - Drag handle (`ic_drag_handle`) vertical drag-to-reorder with lift elevation & haptics
 * - Right-to-left `SwipeToDismissBox` delete with red trash backdrop
 * - Save & Share buttons for timeline results
 * - Non-destructive per-step ON/OFF switch
 * - Fixed-event chips toggle ON/OFF cleanly (no duplicate single-trigger events)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdditiveTimelineSheet(
    steps: List<TimelineStep>,
    result: TimelineResult?,
    onMoveStep: (fromIndex: Int, toIndex: Int) -> Unit,
    onToggleStep: (stepId: String, enabled: Boolean) -> Unit,
    onRemoveStep: (stepId: String) -> Unit,
    onToggleFixedEvent: (FixedEventType) -> Unit,
    onSaveTimeline: () -> Unit,
    onShareTimeline: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalBattleSemanticColors.current
    val haptics = LocalHapticFeedback.current
    var savedFlash by remember { mutableStateOf(false) }

    var draggingStepId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val timelineListState = rememberLazyListState()

    val latestSteps by rememberUpdatedState(steps)
    val latestOnMoveStep by rememberUpdatedState(onMoveStep)

    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + Save + Share + Clear All
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "加算タイムライン",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "追加済みの技 ${steps.manualAttackCount()}件",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (steps.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (result != null) {
                            IconButton(
                                onClick = {
                                    onSaveTimeline()
                                    savedFlash = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (savedFlash) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border
                                    ),
                                    contentDescription = "タイムラインを保存",
                                    tint = if (savedFlash) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onShareTimeline,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_share),
                                    contentDescription = "タイムラインを共有",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        TextButton(
                            onClick = onClearAll,
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("全消去", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (result != null && steps.isNotEmpty()) {
                val tone = when (result.finalKoVerdict) {
                    KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
                    KoVerdict.RANDOM_KO -> semantics.rollKo
                    KoVerdict.GUARANTEED_SURVIVE -> semantics.safeSurvive
                }
                val koPctText = String.format(Locale.JAPAN, "%.1f%%", result.finalKoProbability * 100.0)
                val maxHpF = result.defenderMaxHp.coerceAtLeast(1).toFloat()
                val remFrac = (result.remainingHpMax / maxHpF).coerceIn(0f, 1f)

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = tone.container,
                    contentColor = tone.onContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = when (result.finalKoVerdict) {
                                        KoVerdict.GUARANTEED_KO -> "確定 (100%)"
                                        KoVerdict.RANDOM_KO -> "撃破の割合 $koPctText"
                                        KoVerdict.GUARANTEED_SURVIVE -> "確定耐え"
                                    },
                                    style = ExpressiveTextStyles.koHero,
                                    color = tone.onContainer
                                )
                                Text(
                                    text = remainingHpLabel(
                                        minPercent = result.remainingPctMin,
                                        maxPercent = result.remainingPctMax,
                                        minHp = result.remainingHpMin,
                                        maxHp = result.remainingHpMax,
                                        totalHp = result.defenderMaxHp
                                    ),
                                    style = ExpressiveTextStyles.microNumeric,
                                    color = tone.onContainer.copy(alpha = 0.85f)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (result.sitrusTriggerProbability > 0.0) {
                                    Text(
                                        text = "オボン発動 ${String.format(Locale.JAPAN, "%.0f%%", result.sitrusTriggerProbability * 100.0)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantics.recoveryEvent.accent
                                    )
                                }
                                if (result.sashTriggerProbability > 0.0) {
                                    Text(
                                        text = "タスキ発動 ${String.format(Locale.JAPAN, "%.0f%%", result.sashTriggerProbability * 100.0)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tone.accent
                                    )
                                }
                            }
                        }

                        LinearWavyProgressIndicator(
                            progress = { remFrac },
                            color = tone.accent,
                            trackColor = tone.onContainer.copy(alpha = 0.14f),
                            amplitude = { if (result.finalKoVerdict == KoVerdict.RANDOM_KO) 1f else 0f },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (result.hasHpBoundaryDivergence) {
                            val cons = String.format(Locale.JAPAN, "%.1f%%", result.conservativeKoProbability * 100.0)
                            val opt = String.format(Locale.JAPAN, "%.1f%%", result.optimisticKoProbability * 100.0)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantics.boundaryWarning.container,
                                contentColor = semantics.boundaryWarning.onContainer
                            ) {
                                Text(
                                    text = "⚠ 開始HP${result.startHpRange.percent}%の境界幅(${result.startHpRange.minHp}〜${result.startHpRange.maxHp})で撃破の割合が変動: 安全側 $cons / 楽観側 $opt",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (steps.isNotEmpty()) {
                Text(
                    text = "≡ を上下ドラッグで並び替え ・ 左スワイプで削除",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val outcomeById = result?.stepOutcomes?.associateBy { it.stepId }.orEmpty()
            LazyColumn(
                state = timelineListState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(steps, key = { _, step -> step.id }) { index, step ->
                    val outcome = outcomeById[step.id]
                    val isDragging = draggingStepId == step.id
                    val isLiveStep = step.id == LIVE_CURRENT_STEP_ID
                    val canSwipeDelete = !(steps.size == 1 && isLiveStep)
                    val title = when (step) {
                        is TimelineStep.AttackSnapshot -> step.move.nameJa
                        is TimelineStep.FixedEvent -> step.effectiveLabelJa
                    }
                    val outcomeLabels = buildList {
                        if (outcome != null && result != null && step.enabled) {
                            val (pctPart, hpPart) = remainingHpCompactParts(
                                minPercent = outcome.remainingPctMin,
                                maxPercent = outcome.remainingPctMax,
                                minHp = outcome.remainingHpMin,
                                maxHp = outcome.remainingHpMax,
                                totalHp = result.defenderMaxHp
                            )
                            add(pctPart)
                            add(hpPart)
                            if (outcome.sitrusTriggerProbability > 0.0) {
                                add("オボン ${String.format(Locale.JAPAN, "%.0f%%", outcome.sitrusTriggerProbability * 100.0)}")
                            }
                            if (outcome.sashTriggerProbability > 0.0) {
                                add("タスキ")
                            }
                        } else if (!step.enabled) {
                            add("無効化中")
                        }
                    }

                    val itemShape = ListItemDefaults.segmentedShapes(index = index, count = steps.size)
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRemoveStep(step.id)
                                true
                            } else {
                                false
                            }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    shadowElevation = 12f
                                }
                            }
                    ) {
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = draggingStepId == null && canSwipeDelete,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(itemShape.shape)
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = "削除",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        ) {
                            Surface(
                                onClick = { onToggleStep(step.id, !step.enabled) },
                                shape = itemShape.shape,
                                color = when {
                                    isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    step.enabled -> MaterialTheme.colorScheme.surfaceContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 8.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Drag handle for vertical reorder
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .pointerInput(step.id) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggingStepId = step.id
                                                        dragOffsetY = 0f
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDragEnd = {
                                                        draggingStepId = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggingStepId = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffsetY += dragAmount.y
                                                        val curList = latestSteps
                                                        val curIndex = curList.indexOfFirst { it.id == step.id }
                                                        if (curIndex < 0) return@detectDragGestures
                                                        val direction = if (dragOffsetY > 0f) 1 else -1
                                                        val targetIndex = curIndex + direction
                                                        val target = curList.getOrNull(targetIndex) ?: return@detectDragGestures
                                                        val layout = timelineListState.layoutInfo
                                                        val rowSize = layout.visibleItemsInfo.firstOrNull { it.key == step.id }?.size
                                                            ?: return@detectDragGestures
                                                        val targetSize = layout.visibleItemsInfo.firstOrNull { it.key == target.id }?.size
                                                            ?: rowSize
                                                        val distance = targetSize + layout.mainAxisItemSpacing
                                                        if (abs(dragOffsetY) > (distance * 0.72f).coerceAtLeast(48f)) {
                                                            latestOnMoveStep(curIndex, targetIndex)
                                                            dragOffsetY -= direction * distance
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_drag_handle),
                                            contentDescription = "ドラッグして並び替え",
                                            tint = if (isDragging) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Spacer(Modifier.size(4.dp))

                                    TimelineStepLeadingIcon(
                                        step = step,
                                        orderNumber = index + 1
                                    )

                                    Spacer(Modifier.size(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (isLiveStep) FontWeight.ExtraBold else FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (step is TimelineStep.AttackSnapshot) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                itemVerticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = step.attacker.species.nameJa,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isLiveStep) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                    ) {
                                                        Text(
                                                            text = "現在",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                            fontWeight = FontWeight.Black,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (outcomeLabels.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                outcomeLabels.forEach { label ->
                                                    Text(
                                                        text = label,
                                                        style = ExpressiveTextStyles.microNumeric.copy(
                                                            fontSize = 12.5.sp,
                                                            lineHeight = 16.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(Modifier.size(10.dp))

                                    Switch(
                                        checked = step.enabled,
                                        onCheckedChange = { onToggleStep(step.id, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quick fixed-event chips (FlowRow — single-instance ON/OFF vs repeatable +1 add)
            val fixedCounts = remember(steps) {
                steps.filterIsInstance<TimelineStep.FixedEvent>()
                    .groupingBy { it.eventType }
                    .eachCount()
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "定数ダメージ（ステロは切替）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DAMAGE_QUICK_FIXED_EVENTS.forEach { chip ->
                        val count = fixedCounts[chip.type] ?: 0
                        val isSingle = chip.type.isSingleInstanceEvent()
                        val active = count > 0
                        val atLimit = !isSingle && count >= MAX_REPEATED_FIXED_EVENTS_PER_TYPE
                        val highlighted = active && !atLimit
                        val tone = semantics.fixedDamageEvent
                        val spriteItemId = fixedEventItemId(chip.type)
                        val shape = if (active) RoundedCornerShape(10.dp) else CircleShape
                        val chipLabel = when {
                            isSingle && active -> "✓ ${chip.shortLabel}"
                            isSingle -> chip.shortLabel
                            count > 0 -> "${chip.shortLabel} ×$count"
                            else -> chip.shortLabel
                        }
                        Surface(
                            shape = shape,
                            color = if (highlighted) tone.container else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (highlighted) tone.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            border = BorderStroke(
                                width = if (highlighted) 1.4.dp else 0.8.dp,
                                color = if (highlighted) tone.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .clip(shape)
                                .clickable(enabled = !atLimit) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFixedEvent(chip.type)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (spriteItemId != null) {
                                    ItemSpriteIcon(
                                        itemId = spriteItemId,
                                        category = ItemCategory.FIXED_EVENT,
                                        size = 16.dp,
                                        tintFallback = if (highlighted) tone.onContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "回復（オボンは切替）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RECOVERY_QUICK_FIXED_EVENTS.forEach { chip ->
                        val count = fixedCounts[chip.type] ?: 0
                        val isSingle = chip.type.isSingleInstanceEvent()
                        val active = count > 0
                        val atLimit = !isSingle && count >= MAX_REPEATED_FIXED_EVENTS_PER_TYPE
                        val highlighted = active && !atLimit
                        val tone = semantics.recoveryEvent
                        val spriteItemId = fixedEventItemId(chip.type)
                        val shape = if (active) RoundedCornerShape(10.dp) else CircleShape
                        val chipLabel = when {
                            isSingle && active -> "✓ ${chip.shortLabel}"
                            isSingle -> chip.shortLabel
                            count > 0 -> "${chip.shortLabel} ×$count"
                            else -> chip.shortLabel
                        }
                        Surface(
                            shape = shape,
                            color = if (highlighted) tone.container else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (highlighted) tone.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            border = BorderStroke(
                                width = if (highlighted) 1.4.dp else 0.8.dp,
                                color = if (highlighted) tone.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .clip(shape)
                                .clickable(enabled = !atLimit) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFixedEvent(chip.type)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (spriteItemId != null) {
                                    ItemSpriteIcon(
                                        itemId = spriteItemId,
                                        category = ItemCategory.SURVIVAL_BERRY,
                                        size = 16.dp,
                                        tintFallback = if (highlighted) tone.onContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TimelineStepLeadingIcon(
    step: TimelineStep,
    orderNumber: Int
) {
    val semantics = LocalBattleSemanticColors.current

    Box(
        modifier = Modifier.size(50.dp),
        contentAlignment = Alignment.Center
    ) {
        when (step) {
            is TimelineStep.AttackSnapshot -> {
                PokemonSpriteIcon(
                    species = step.attacker.species,
                    isMegaEvolved = step.attacker.gimmick is GimmickState.MegaEvolved || step.attacker.species.isMega,
                    size = 48.dp
                )
            }

            is TimelineStep.FixedEvent -> {
                val tone = if (step.effectiveIsRecovery) semantics.recoveryEvent else semantics.fixedDamageEvent
                val itemId = fixedEventItemId(step.eventType)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(tone.container),
                    contentAlignment = Alignment.Center
                ) {
                    if (itemId != null) {
                        ItemSpriteIcon(
                            itemId = itemId,
                            category = if (step.effectiveIsRecovery) ItemCategory.SURVIVAL_BERRY else ItemCategory.FIXED_EVENT,
                            size = 30.dp,
                            tintFallback = tone.onContainer
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                if (step.effectiveIsRecovery) R.drawable.ic_healing else R.drawable.ic_warning
                            ),
                            contentDescription = null,
                            tint = tone.onContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$orderNumber",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 10.5.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}
