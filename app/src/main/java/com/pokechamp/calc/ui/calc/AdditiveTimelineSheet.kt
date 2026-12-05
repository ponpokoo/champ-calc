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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onSizeChanged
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

@Immutable
data class QuickFixedEventChip(
    val type: FixedEventType,
    val shortLabel: String
)

/** Ordered by live-battle frequency (ステロ/オボン single-trigger first, followed by repeatable events). */
val DEFAULT_QUICK_FIXED_EVENTS = listOf(
    QuickFixedEventChip(FixedEventType.STEALTH_ROCK, "ステロ"),
    QuickFixedEventChip(FixedEventType.SITRUS_BERRY, "オボン"),
    QuickFixedEventChip(FixedEventType.ROCKY_HELMET, "ゴツメ"),
    QuickFixedEventChip(FixedEventType.LEFTOVERS, "たべのこし"),
    QuickFixedEventChip(FixedEventType.SANDSTORM, "砂嵐"),
    QuickFixedEventChip(FixedEventType.SALT_CURE, "しおづけ"),
    QuickFixedEventChip(FixedEventType.BURN, "やけど"),
    QuickFixedEventChip(FixedEventType.POISON, "どく"),
    QuickFixedEventChip(FixedEventType.LIFE_ORB_RECOIL, "珠ダメ")
)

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
    var rowHeightPx by remember { mutableIntStateOf(180) }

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
                Text(
                    text = "加算タイムライン (${steps.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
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
                                        KoVerdict.GUARANTEED_KO -> "確定撃破 (100%)"
                                        KoVerdict.RANDOM_KO -> "累計撃破率 $koPctText"
                                        KoVerdict.GUARANTEED_SURVIVE -> "確定耐え"
                                    },
                                    style = ExpressiveTextStyles.koHero,
                                    color = tone.onContainer
                                )
                                Text(
                                    text = "最終残HP ${result.remainingHpMin}〜${result.remainingHpMax} / ${result.defenderMaxHp} (${result.remainingPctMin}%〜${result.remainingPctMax}%)",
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
                                    text = "⚠ 開始HP${result.startHpRange.percent}%の境界幅(${result.startHpRange.minHp}〜${result.startHpRange.maxHp})で撃破率が変動: 安全側 $cons / 楽観側 $opt",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "まだステップがありません。計算画面の「+ キュー加算」または下の固定イベントチップから追加してください。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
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
                        is TimelineStep.AttackSnapshot -> step.labelJa
                        is TimelineStep.FixedEvent -> step.effectiveLabelJa
                    }
                    val subtitle = buildString {
                        if (outcome != null && step.enabled) {
                            val pct = String.format(Locale.JAPAN, "%.1f%%", outcome.koProbability * 100.0)
                            append("累計撃破 $pct ・残HP ${outcome.remainingHpMin}〜${outcome.remainingHpMax}")
                            if (outcome.sitrusTriggerProbability > 0.0) {
                                append(" ・オボン${String.format(Locale.JAPAN, "%.0f%%", outcome.sitrusTriggerProbability * 100.0)}")
                            }
                            if (outcome.sashTriggerProbability > 0.0) {
                                append(" ・タスキ")
                            }
                        } else if (!step.enabled) {
                            append("無効化中")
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
                            .onSizeChanged { size ->
                                if (size.height > 0) rowHeightPx = size.height
                            }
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
                            SegmentedListItem(
                                onClick = { onToggleStep(step.id, !step.enabled) },
                                shapes = itemShape,
                                colors = ListItemDefaults.colors(
                                    containerColor = when {
                                        isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        step.enabled -> MaterialTheme.colorScheme.surfaceContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                                    }
                                ),
                                leadingContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                                            val threshold = (rowHeightPx * 0.72f).coerceAtLeast(48f)
                                                            val curList = latestSteps
                                                            val curIndex = curList.indexOfFirst { it.id == step.id }
                                                            if (curIndex >= 0) {
                                                                if (dragOffsetY > threshold && curIndex < curList.lastIndex) {
                                                                    latestOnMoveStep(curIndex, curIndex + 1)
                                                                    dragOffsetY -= rowHeightPx
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                } else if (dragOffsetY < -threshold && curIndex > 0) {
                                                                    latestOnMoveStep(curIndex, curIndex - 1)
                                                                    dragOffsetY += rowHeightPx
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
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

                                        TimelineStepLeadingIcon(
                                            step = step,
                                            orderNumber = index + 1
                                        )
                                    }
                                },
                                supportingContent = {
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = ExpressiveTextStyles.microNumeric,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                trailingContent = {
                                    Switch(
                                        checked = step.enabled,
                                        onCheckedChange = { onToggleStep(step.id, it) }
                                    )
                                },
                                content = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isLiveStep) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isLiveStep) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ) {
                                                Text(
                                                    text = "現在",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            )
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "定数ダメージ・回復 (ステロ/オボン: ON/OFF ・ 他: タップで加算)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DEFAULT_QUICK_FIXED_EVENTS.forEach { chip ->
                        val count = fixedCounts[chip.type] ?: 0
                        val isSingle = chip.type.isSingleInstanceEvent()
                        val active = count > 0
                        val tone = if (chip.type.isRecovery) semantics.recoveryEvent else semantics.fixedDamageEvent
                        val spriteItemId = fixedEventItemId(chip.type)
                        val shape = if (active) RoundedCornerShape(10.dp) else CircleShape
                        val chipLabel = when {
                            isSingle && active -> "✓ ${chip.shortLabel}"
                            isSingle -> chip.shortLabel
                            count > 0 -> "${chip.shortLabel} ×$count"
                            else -> "+${chip.shortLabel}"
                        }
                        Surface(
                            shape = shape,
                            color = if (active) tone.container else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (active) tone.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            border = BorderStroke(
                                width = if (active) 1.4.dp else 0.8.dp,
                                color = if (active) tone.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .clip(shape)
                                .clickable {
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
                                        category = if (chip.type.isRecovery) ItemCategory.SURVIVAL_BERRY else ItemCategory.FIXED_EVENT,
                                        size = 16.dp,
                                        tintFallback = if (active) tone.onContainer else MaterialTheme.colorScheme.onSurfaceVariant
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
        modifier = Modifier.size(38.dp),
        contentAlignment = Alignment.Center
    ) {
        when (step) {
            is TimelineStep.AttackSnapshot -> {
                PokemonSpriteIcon(
                    species = step.attacker.species,
                    isMegaEvolved = step.attacker.gimmick is GimmickState.MegaEvolved || step.attacker.species.isMega,
                    size = 36.dp
                )
            }

            is TimelineStep.FixedEvent -> {
                val tone = if (step.effectiveIsRecovery) semantics.recoveryEvent else semantics.fixedDamageEvent
                val itemId = fixedEventItemId(step.eventType)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(tone.container),
                    contentAlignment = Alignment.Center
                ) {
                    if (itemId != null) {
                        ItemSpriteIcon(
                            itemId = itemId,
                            category = if (step.effectiveIsRecovery) ItemCategory.SURVIVAL_BERRY else ItemCategory.FIXED_EVENT,
                            size = 22.dp,
                            tintFallback = tone.onContainer
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                if (step.effectiveIsRecovery) R.drawable.ic_healing else R.drawable.ic_warning
                            ),
                            contentDescription = null,
                            tint = tone.onContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(15.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$orderNumber",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 9.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}
