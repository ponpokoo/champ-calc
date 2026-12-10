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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.pokechamp.calc.domain.model.TimelineStepOutcome
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.fixedEventItemId
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.toVisualKey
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

            val sectionTones = LocalSectionToneScheme.current
            if (start != null && result != null) {
                val defTone = sectionTones.defense
                val range = result.startHpRange
                val hpText = if (range.hasMultipleCandidates) "${range.minHp}〜${range.maxHp}" else "${range.maxHp}"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = defTone.cardContainer,
                    border = BorderStroke(1.dp, defTone.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PokemonSpriteIcon(
                            species = start.defender.species,
                            isMegaEvolved = start.defender.gimmick is GimmickState.MegaEvolved || start.defender.species.isMega,
                            size = 40.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = start.defender.species.nameJa,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "開始HP $hpText/${start.maxHp}（${range.percent}%）",
                                style = ExpressiveTextStyles.microNumeric.copy(fontSize = 12.sp, lineHeight = 15.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        SlimPillButton(
                            onClick = { editingHp = true },
                            label = "HP編集",
                            border = BorderStroke(0.9.dp, defTone.border)
                        )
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
                val remMinFrac = (result.remainingHpMin / maxHpF).coerceIn(0f, 1f)
                val remMaxFrac = (result.remainingHpMax / maxHpF).coerceIn(0f, 1f)
                val remHpRangeText = if (result.remainingHpMin == result.remainingHpMax) {
                    "${result.remainingHpMin}"
                } else {
                    "${result.remainingHpMin}〜${result.remainingHpMax}"
                }
                val remPctRangeText = if (result.remainingPctMin == result.remainingPctMax) {
                    "(${result.remainingPctMin}%)"
                } else {
                    "(${result.remainingPctMin}〜${result.remainingPctMax}%)"
                }
                val verdictLabel = when (result.finalKoVerdict) {
                    KoVerdict.GUARANTEED_KO -> "確定撃破"
                    KoVerdict.RANDOM_KO -> "撃破率 $koPctText"
                    KoVerdict.GUARANTEED_SURVIVE -> "確定耐え"
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.3.dp, tone.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = "残りHP",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = remHpRangeText,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = 20.sp,
                                            lineHeight = 24.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.alignByBaseline()
                                    )
                                    Text(
                                        text = "/ ${result.defenderMaxHp}",
                                        style = ExpressiveTextStyles.statNumeric.copy(fontSize = 13.sp, lineHeight = 16.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.alignByBaseline()
                                    )
                                    Text(
                                        text = remPctRangeText,
                                        style = ExpressiveTextStyles.microNumeric.copy(fontSize = 12.sp, lineHeight = 15.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.alignByBaseline()
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = tone.container,
                                contentColor = tone.onContainer,
                                border = BorderStroke(0.9.dp, tone.accent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = verdictLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (remMaxFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMaxFrac)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(tone.accent.copy(alpha = 0.38f))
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

                        val hasExtras = result.hasHpBoundaryDivergence ||
                            result.sitrusTriggerProbability > 0.0 ||
                            result.sashTriggerProbability > 0.0
                        if (hasExtras) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (result.hasHpBoundaryDivergence) {
                                    val cons = String.format(Locale.JAPAN, "%.1f%%", result.conservativeKoProbability * 100.0)
                                    val opt = String.format(Locale.JAPAN, "%.1f%%", result.optimisticKoProbability * 100.0)
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ) {
                                        Text(
                                            text = "⚠ 境界 ${result.startHpRange.minHp}〜${result.startHpRange.maxHp}：上限 $cons / 下限 $opt",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (result.sitrusTriggerProbability > 0.0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = "オボン発動 ${String.format(Locale.JAPAN, "%.0f%%", result.sitrusTriggerProbability * 100.0)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (result.sashTriggerProbability > 0.0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = "タスキ発動 ${String.format(Locale.JAPAN, "%.0f%%", result.sashTriggerProbability * 100.0)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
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
                            color = if (highlighted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = if (highlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            border = BorderStroke(
                                width = if (highlighted) 1.4.dp else 0.8.dp,
                                color = if (highlighted) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(shape)
                                .clickable(enabled = !atLimit) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFixedEvent(chip.type)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (spriteItemId != null) {
                                    ItemSpriteIcon(
                                        itemId = spriteItemId,
                                        category = ItemCategory.FIXED_EVENT,
                                        size = 16.dp,
                                        tintFallback = MaterialTheme.colorScheme.onSurfaceVariant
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
                            color = if (highlighted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = if (highlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            border = BorderStroke(
                                width = if (highlighted) 1.4.dp else 0.8.dp,
                                color = if (highlighted) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(shape)
                                .clickable(enabled = !atLimit) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFixedEvent(chip.type)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (spriteItemId != null) {
                                    ItemSpriteIcon(
                                        itemId = spriteItemId,
                                        category = ItemCategory.SURVIVAL_BERRY,
                                        size = 16.dp,
                                        tintFallback = MaterialTheme.colorScheme.onSurfaceVariant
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
            outcome = result?.stepOutcomes?.firstOrNull { it.stepId == targetStep.id },
            defenderMaxHp = result?.defenderMaxHp ?: start?.maxHp,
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
    val defTone = LocalSectionToneScheme.current.defense
    val initialHp = if (result.boundaryMode == HpBoundaryMode.OPTIMISTIC_MIN) {
        result.startHpRange.minHp
    } else result.startHpRange.maxHp
    var maxText by remember(start) { mutableStateOf(start.maxHp.toString()) }
    var hpText by remember(start) { mutableStateOf(initialHp.toString()) }
    val maxHpLimit = StatCalculator.maxPossibleHp(start.defender.species)
    val maxHp = maxText.toIntOrNull()?.takeIf { it in 1..maxHpLimit }
    val hp = hpText.toIntOrNull()?.takeIf { maxHp != null && it in 0..maxHp }
    val maxHpError = maxText.isNotEmpty() && maxHp == null
    val hpError = maxHp != null && hpText.isNotEmpty() && hp == null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PokemonSpriteIcon(
                    species = start.defender.species,
                    isMegaEvolved = start.defender.gimmick is GimmickState.MegaEvolved || start.defender.species.isMega,
                    size = 36.dp
                )
                Column {
                    Text(
                        text = "HPを編集",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = start.defender.species.nameJa,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = defTone.cardContainer,
                border = BorderStroke(1.dp, defTone.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QueueHpNumericInputRow(
                        label = "最大HP",
                        helperText = "上限 $maxHpLimit",
                        value = maxText,
                        isError = maxHpError,
                        accentColor = defTone.accent,
                        onValueChange = { maxText = it.filter { char -> char in '0'..'9' }.take(3) }
                    )
                    HorizontalDivider(color = defTone.border.copy(alpha = 0.55f))
                    QueueHpNumericInputRow(
                        label = "開始HP",
                        helperText = if (maxHp != null) "0〜$maxHp" else "最大HP以下",
                        value = hpText,
                        isError = hpError,
                        accentColor = defTone.accent,
                        onValueChange = { hpText = it.filter { char -> char in '0'..'9' }.take(3) }
                    )
                }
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
private fun QueueHpNumericInputRow(
    label: String,
    helperText: String,
    value: String,
    isError: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onValueChange: (String) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        focused -> accentColor
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = helperText,
                style = ExpressiveTextStyles.microNumeric,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(if (focused || isError) 1.5.dp else 1.dp, borderColor),
            modifier = Modifier
                .width(88.dp)
                .height(42.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = ExpressiveTextStyles.statNumeric.copy(
                        fontSize = 17.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttackSnapshotDetailDialog(
    step: TimelineStep.AttackSnapshot,
    outcome: TimelineStepOutcome?,
    defenderMaxHp: Int?,
    fallbackDefender: BattleSide?,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    onDismiss: () -> Unit
) {
    val sectionTones = LocalSectionToneScheme.current
    val atk = step.attacker
    val move = step.move
    val field = step.field
    val atkStats = StatCalculator.calculateAll(atk)
    val atkStatType = when {
        move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPA
        else -> StatType.ATK
    }
    val abilityName = if (atk.abilityId.isNullOrBlank()) {
        "なし"
    } else {
        val baseName = allAbilities.firstOrNull { it.id == atk.abilityId }?.nameJa ?: atk.abilityId
        when {
            !atk.abilityActive -> "$baseName（無効）"
            atk.isAbilityBoosted -> "$baseName（発動）"
            else -> baseName
        }
    }
    val atkItemName = if (!atk.itemActive || atk.itemId.isNullOrBlank()) {
        "なし"
    } else {
        allItems.firstOrNull { it.id == atk.itemId }?.nameJa ?: atk.itemId
    }
    val defender = step.defender ?: fallbackDefender?.let(step::defenderFor)
    val atkStage = atk.stages[atkStatType]
    val atkStageText = if (atkStage != 0) {
        " (${if (atkStage > 0) "+$atkStage" else "$atkStage"})"
    } else ""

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
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text(
                text = "攻撃スナップショット",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Side-by-side Attacker & Defender Mini Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val atkStatLines = buildList {
                        add("${atkStatType.labelJa} ${atkStats[atkStatType]}$atkStageText")
                        if (atk.status != StatusCondition.NONE) add("状態: ${atk.status.labelJa}")
                    }
                    SnapshotSideMiniCard(
                        roleLabel = "攻撃",
                        tone = sectionTones.attack,
                        side = atk,
                        statLines = atkStatLines,
                        abilityName = abilityName,
                        itemName = atkItemName,
                        modifier = Modifier.weight(1f)
                    )
                    if (defender != null) {
                        val defStats = StatCalculator.calculateAll(defender)
                        val defAbility = defender.abilityId?.let { id ->
                            val name = allAbilities.firstOrNull { it.id == id }?.nameJa ?: id
                            when {
                                !defender.abilityActive -> "$name（無効）"
                                defender.isAbilityBoosted -> "$name（発動）"
                                else -> name
                            }
                        } ?: "なし"
                        val defItem = defender.itemId?.takeIf { defender.itemActive }?.let { id ->
                            allItems.firstOrNull { it.id == id }?.nameJa ?: id
                        } ?: "なし"
                        val primaryDefStat = when {
                            move.specialRule == MoveSpecialRule.PSYSHOCK -> StatType.DEF
                            move.category == MoveCategory.SPECIAL -> StatType.SPD
                            else -> StatType.DEF
                        }
                        val defRank = defender.stages[primaryDefStat]
                        val defRankText = if (defRank != 0) {
                            " (${if (defRank > 0) "+$defRank" else "$defRank"})"
                        } else ""
                        val defStatLines = buildList {
                            add("${primaryDefStat.labelJa} ${defStats[primaryDefStat]}$defRankText")
                            if (defender.status != StatusCondition.NONE) add("状態: ${defender.status.labelJa}")
                        }
                        SnapshotSideMiniCard(
                            roleLabel = "防御",
                            tone = sectionTones.defense,
                            side = defender,
                            statLines = defStatLines,
                            abilityName = defAbility,
                            itemName = defItem,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. Move Card
                val powerLabel = if (move.basePower > 0) "威力 ${move.basePower}" else "威力 変動"
                val hitLabel = step.hitCountOverride?.let { "・${it}回ヒット" }.orEmpty()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TypePillBadge(type = move.type.toVisualKey(), compact = false)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = move.nameJa,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${move.category.labelJa}・$powerLabel$hitLabel",
                                style = ExpressiveTextStyles.microNumeric.copy(fontSize = 12.sp, lineHeight = 15.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // 3. Remaining HP after this step (when available)
                if (outcome != null && defenderMaxHp != null) {
                    val (remHpText, remPctText) = remainingHpParts(
                        minHp = outcome.remainingHpMin,
                        maxHp = outcome.remainingHpMax,
                        totalHp = defenderMaxHp,
                        minPercent = outcome.remainingPctMin,
                        maxPercent = outcome.remainingPctMax
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "この攻撃後",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$remHpText ($remPctText)",
                                style = ExpressiveTextStyles.microNumeric.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // 4. Field & Condition Pills
                if (conditionTags.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "場・条件",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            conditionTags.forEach { tag ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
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
private fun SnapshotSideMiniCard(
    roleLabel: String,
    tone: SectionCardTone,
    side: BattleSide,
    statLines: List<String>,
    abilityName: String,
    itemName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tone.cardContainer,
        border = BorderStroke(0.9.dp, tone.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PokemonSpriteIcon(
                    species = side.species,
                    isMegaEvolved = side.gimmick is GimmickState.MegaEvolved || side.species.isMega,
                    size = 34.dp
                )
                Surface(
                    shape = CircleShape,
                    color = tone.accent,
                    contentColor = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = side.species.nameJa,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            statLines.forEach { line ->
                Text(
                    text = line,
                    style = ExpressiveTextStyles.microNumeric.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "特性: $abilityName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "道具: $itemName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimelineStepLeadingIcon(
    step: TimelineStep,
    orderNumber: Int
) {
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
                val itemId = fixedEventItemId(step.eventType)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (itemId != null) {
                        ItemSpriteIcon(
                            itemId = itemId,
                            category = if (step.effectiveIsRecovery) ItemCategory.SURVIVAL_BERRY else ItemCategory.FIXED_EVENT,
                            size = 30.dp,
                            tintFallback = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                if (step.effectiveIsRecovery) R.drawable.ic_healing else R.drawable.ic_warning
                            ),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
