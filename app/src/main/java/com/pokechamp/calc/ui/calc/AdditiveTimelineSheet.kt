package com.pokechamp.calc.ui.calc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.SlimPillButton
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

private fun remainingHpParts(
    minHp: Int,
    maxHp: Int,
    totalHp: Int,
    minPercent: Int,
    maxPercent: Int
): Pair<String, String> {
    val hp = if (minHp == maxHp) "$minHp" else "$minHp〜$maxHp"
    val percent = if (minPercent == maxPercent) "$minPercent%" else "$minPercent〜$maxPercent%"
    return "残りHP $hp / $totalHp" to percent
}

/**
 * Additive Timeline ModalBottomSheet:
 * - Drag handle (`ic_drag_handle`) vertical drag-to-reorder with lift elevation & haptics
 * - Right-to-left `SwipeToDismissBox` delete
 * - Save & Share buttons for timeline results
 * - Non-destructive per-step ON/OFF switch
 * - Fixed-event chips toggle ON/OFF cleanly (no duplicate single-trigger events)
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdditiveTimelineSheet(
    start: TimelineStart?,
    steps: List<TimelineStep>,
    result: TimelineResult?,
    allAbilities: List<AbilityData> = emptyList(),
    allItems: List<ItemData> = emptyList(),
    onMoveStep: (fromIndex: Int, toIndex: Int) -> Unit,
    onToggleStep: (stepId: String, enabled: Boolean) -> Unit,
    onRemoveStep: (stepId: String) -> Unit,
    onToggleFixedEvent: (FixedEventType) -> Unit,
    onEditHp: (maxHp: Int, startHp: Int) -> Unit,
    onSaveTimeline: () -> Unit,
    onShareTimeline: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalBattleSemanticColors.current
    val haptics = LocalHapticFeedback.current
    var savedFlash by remember { mutableStateOf(false) }
    var inspectedAttackStep by remember { mutableStateOf<TimelineStep.AttackSnapshot?>(null) }
    var editingHp by remember { mutableStateOf(false) }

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
                                modifier = Modifier.size(48.dp)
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
                                modifier = Modifier.size(48.dp)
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

            if (start != null && result != null) {
                val range = result.startHpRange
                val hpText = if (range.hasMultipleCandidates) "${range.minHp}〜${range.maxHp}" else "${range.maxHp}"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(start.defender.species.nameJa, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "開始HP $hpText / ${start.maxHp}（${range.percent}%）",
                            style = ExpressiveTextStyles.microNumeric
                        )
                    }
                    SlimPillButton(onClick = { editingHp = true }, label = "HPを編集")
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
                val remMinFrac = (result.remainingHpMin / maxHpF).coerceIn(0f, 1f)
                val remMaxFrac = (result.remainingHpMax / maxHpF).coerceIn(0f, 1f)
                val (finalHpText, finalPctText) = remainingHpParts(
                    minHp = result.remainingHpMin,
                    maxHp = result.remainingHpMax,
                    totalHp = result.defenderMaxHp,
                    minPercent = result.remainingPctMin,
                    maxPercent = result.remainingPctMax
                )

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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when (result.finalKoVerdict) {
                                        KoVerdict.GUARANTEED_KO -> "確定 (100%)"
                                        KoVerdict.RANDOM_KO -> "撃破の割合 $koPctText"
                                        KoVerdict.GUARANTEED_SURVIVE -> "確定耐え"
                                    },
                                    style = ExpressiveTextStyles.koHero,
                                    color = tone.onContainer
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = finalHpText,
                                        style = ExpressiveTextStyles.statNumeric.copy(fontWeight = FontWeight.ExtraBold),
                                        color = tone.onContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = finalPctText,
                                        style = ExpressiveTextStyles.microNumeric,
                                        color = tone.onContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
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

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(tone.onContainer.copy(alpha = 0.14f))
                        ) {
                            if (remMaxFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMaxFrac)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(tone.accent.copy(alpha = 0.35f))
                                )
                            }
                            if (remMinFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMinFrac)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(tone.accent)
                                )
                            }
                        }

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
                    text = "≡ を上下ドラッグで並び替え ・ 長押しで攻撃詳細 ・ 左スワイプで削除",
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
                    val title = when (step) {
                        is TimelineStep.AttackSnapshot -> step.move.nameJa
                        is TimelineStep.FixedEvent -> step.effectiveLabelJa
                    }
                    val hpParts = if (outcome != null && result != null && step.enabled) {
                        remainingHpParts(
                            minHp = outcome.remainingHpMin,
                            maxHp = outcome.remainingHpMax,
                            totalHp = result.defenderMaxHp,
                            minPercent = outcome.remainingPctMin,
                            maxPercent = outcome.remainingPctMax
                        )
                    } else null
                    val extraOutcomeLabels = buildList {
                        if (outcome != null && result != null && step.enabled) {
                            val berry = when (outcome.recoveryBerryItemId) {
                                BattleIds.SITRUS_BERRY -> "オボン"
                                BattleIds.ORAN_BERRY -> "オレン"
                                else -> null
                            }
                            val probability = outcome.recoveryBerryTriggerProbability
                            if (berry != null && probability > 1e-12) {
                                if (probability >= 1.0 - 1e-12) {
                                    add("${berry}発動")
                                } else {
                                    add("${berry}一部発動 ${String.format(Locale.JAPAN, "%.1f%%", probability * 100.0)}")
                                }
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
                            enableDismissFromEndToStart = draggingStepId == null,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(itemShape.shape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete_outline),
                                        contentDescription = "削除",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        ) {
                            Surface(
                                shape = itemShape.shape,
                                color = when {
                                    isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    step.enabled -> MaterialTheme.colorScheme.surfaceContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(itemShape.shape)
                                    .combinedClickable(
                                        onClick = { onToggleStep(step.id, !step.enabled) },
                                        onLongClick = if (step is TimelineStep.AttackSnapshot) {
                                            {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inspectedAttackStep = step
                                            }
                                        } else {
                                            null
                                        }
                                    )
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
                                            fontWeight = FontWeight.Bold,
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
                                            }
                                        }
                                        if (hpParts != null) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                itemVerticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = hpParts.first,
                                                    style = ExpressiveTextStyles.microNumeric.copy(
                                                        fontSize = 13.sp,
                                                        lineHeight = 17.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Text(
                                                    text = hpParts.second,
                                                    style = ExpressiveTextStyles.microNumeric.copy(
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        if (extraOutcomeLabels.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                extraOutcomeLabels.forEach { label ->
                                                    Text(
                                                        text = label,
                                                        style = ExpressiveTextStyles.microNumeric.copy(
                                                            fontSize = 12.sp,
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
                    text = "回復",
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

    inspectedAttackStep?.let { targetStep ->
        AttackSnapshotDetailDialog(
            step = targetStep,
            fallbackDefender = start?.defender,
            allAbilities = allAbilities,
            allItems = allItems,
            onDismiss = { inspectedAttackStep = null }
        )
    }
    if (editingHp && start != null && result != null) {
        QueueHpEditDialog(
            start = start,
            result = result,
            onSave = { maxHp, hp ->
                onEditHp(maxHp, hp)
                editingHp = false
            },
            onDismiss = { editingHp = false }
        )
    }
}

@Composable
private fun QueueHpEditDialog(
    start: TimelineStart,
    result: TimelineResult,
    onSave: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val initialHp = if (result.boundaryMode == HpBoundaryMode.OPTIMISTIC_MIN) {
        result.startHpRange.minHp
    } else result.startHpRange.maxHp
    var maxText by remember(start) { mutableStateOf(start.maxHp.toString()) }
    var hpText by remember(start) { mutableStateOf(initialHp.toString()) }
    val maxHp = maxText.toIntOrNull()?.takeIf { it in 1..MAX_EDITABLE_QUEUE_HP }
    val hp = hpText.toIntOrNull()?.takeIf { maxHp != null && it in 0..maxHp }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("キューのHPを編集") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { maxText = it.filter { char -> char in '0'..'9' }.take(3) },
                    label = { Text("最大HP") },
                    singleLine = true,
                    isError = maxText.isNotEmpty() && maxHp == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = hpText,
                    onValueChange = { hpText = it.filter { char -> char in '0'..'9' }.take(3) },
                    label = { Text("開始HP") },
                    singleLine = true,
                    isError = hpText.isNotEmpty() && hp == null,
                    supportingText = { Text("開始HPは最大HP以下に設定") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = maxHp != null && hp != null,
                onClick = {
                    if (maxHp != null && hp != null) {
                        if (maxHp == start.maxHp && hp == initialHp) {
                            onDismiss()
                        } else onSave(maxHp, hp)
                    }
                }
            ) { Text("適用") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } }
    )
}

@Composable
private fun AttackSnapshotDetailDialog(
    step: TimelineStep.AttackSnapshot,
    fallbackDefender: BattleSide?,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    onDismiss: () -> Unit
) {
    val atk = step.attacker
    val move = step.move
    val field = step.field
    val stats = StatCalculator.calculateAll(atk)
    val atkStatType = when {
        move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPA
        else -> StatType.ATK
    }
    val abilityName = if (atk.abilityId.isNullOrBlank()) {
        "特性なし"
    } else {
        val baseName = allAbilities.firstOrNull { it.id == atk.abilityId }?.nameJa ?: atk.abilityId
        when {
            !atk.abilityActive -> "$baseName（無効）"
            atk.isAbilityBoosted -> "$baseName（発動）"
            else -> baseName
        }
    }
    val atkItemName = if (!atk.itemActive || atk.itemId.isNullOrBlank()) {
        "道具なし"
    } else {
        allItems.firstOrNull { it.id == atk.itemId }?.nameJa ?: atk.itemId
    }
    val defender = step.defender ?: fallbackDefender?.let(step::defenderFor)
    val stageEntries = StatType.entries.mapNotNull { st ->
        val v = atk.stages[st]
        if (v != 0 || st == atkStatType) {
            val sign = if (v > 0) "+$v" else "$v"
            "${st.shortLabel} $sign"
        } else null
    }.joinToString(" / ")

    val gimmickText = when (val g = atk.gimmick) {
        is GimmickState.MegaEvolved -> "メガシンカ"
        is GimmickState.Terastallized -> if (g.isStellar) "テラス: ステラ" else "テラス: ${g.teraType.labelJa}"
        GimmickState.None -> null
    }
    val typeOverrideText = atk.customTypes?.let { types ->
        if (types.isEmpty()) "タイプなし" else types.joinToString("/") { it.labelJa }
    }

    val conditionTags = buildList {
        add(field.format.labelJa)
        if (field.weather != Weather.NONE) add(field.weather.labelJa)
        if (field.terrain != Terrain.NONE) add(field.terrain.labelJa)
        if (field.gravity) add("じゅうりょく")
        if (field.isCriticalHit) add("急所")
        if (field.attackerSide.helpingHand) add("てだすけ")
        if (field.format == BattleFormat.DOUBLES) {
            if (field.attackerSide.powerSpot) add("味方:パワースポット")
            if (field.attackerSide.battery) add("味方:バッテリー")
            if (field.attackerSide.steelySpirit) add("味方:はがねのせいしん")
            if (field.attackerSide.plusMinus) add("味方:プラス/マイナス")
            if (field.attackerSide.flowerGift) add("味方:フラワーギフト")
            if (move.isSpread && field.isSingleTargetOverride) add("単体当て")
        }
        if (field.defenderSide.reflect) add("リフレクター")
        if (field.defenderSide.lightScreen) add("ひかりのかべ")
        if (field.defenderSide.auroraVeil) add("オーロラベール")
        if (field.defenderSide.friendGuard) add("フレンドガード")
        if (field.isProtectActive) add("相手まもる")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${atk.species.nameJa} の ${move.nameJa}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SnapshotDetailRow("攻撃側", buildString {
                    append(atk.species.nameJa)
                    if (gimmickText != null) append("（$gimmickText）")
                    if (typeOverrideText != null) append(" [$typeOverrideText]")
                })
                SnapshotDetailRow(
                    "能力値・ランク",
                    "${atkStatType.labelJa} ${stats[atkStatType]}（SP ${atk.spread[atkStatType]} / ${atk.nature.labelJa}）\nランク: $stageEntries"
                )
                SnapshotDetailRow("攻撃側特性", abilityName)
                SnapshotDetailRow("攻撃側持ち物", atkItemName)
                if (atk.status != StatusCondition.NONE) {
                    SnapshotDetailRow("状態異常", atk.status.labelJa)
                }
                val powerLabel = if (move.basePower > 0) "威力 ${move.basePower}" else "威力 変動"
                val hitLabel = step.hitCountOverride?.let { " / ${it}回ヒット指定" }.orEmpty()
                SnapshotDetailRow(
                    "技",
                    "${move.nameJa}（${move.type.labelJa} / ${move.category.labelJa} / $powerLabel$hitLabel）"
                )
                if (defender != null) {
                    val defenderStats = StatCalculator.calculateAll(defender)
                    SnapshotDetailRow("防御側", defender.species.nameJa)
                    SnapshotDetailRow(
                        "防御側の能力値・ランク",
                        listOf(StatType.DEF, StatType.SPD).joinToString(" / ") { stat ->
                            val rank = defender.stages[stat]
                            val rankText = if (rank > 0) "+$rank" else rank.toString()
                            "${stat.labelJa} ${defenderStats[stat]}（ランク $rankText）"
                        }
                    )
                    val ability = defender.abilityId?.let { id ->
                        val name = allAbilities.firstOrNull { it.id == id }?.nameJa ?: id
                        when {
                            !defender.abilityActive -> "$name（無効）"
                            defender.isAbilityBoosted -> "$name（発動）"
                            else -> name
                        }
                    } ?: "特性なし"
                    SnapshotDetailRow("防御側特性", ability)
                    val item = defender.itemId?.takeIf { defender.itemActive }?.let { id ->
                        allItems.firstOrNull { it.id == id }?.nameJa ?: id
                    } ?: "道具なし"
                    SnapshotDetailRow("防御側持ち物", item)
                    if (defender.status != StatusCondition.NONE) {
                        SnapshotDetailRow("防御側の状態異常", defender.status.labelJa)
                    }
                }
                SnapshotDetailRow("場・条件", conditionTags.joinToString("・"))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("閉じる")
            }
        }
    )
}

@Composable
private fun SnapshotDetailRow(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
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
