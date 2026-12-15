package com.pokechamp.calc.ui.history

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.ui.components.sharePlainText
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.TypeVisualKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalcHistoryScreen(
    state: CalcHistoryUiState,
    onSendToCalc: (CalcHistoryUiItem) -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onBuildShareAllText: () -> String,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    bottomInset: Dp = 0.dp
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<CalcHistoryUiItem?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Shared 48dp Top Header: 計算履歴 (N) | まとめて共有 | 全消去
        AppTopHeaderBar {
            AutoShrinkSingleLineText(
                text = "計算履歴 (${state.items.size})",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (state.items.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SlimPillButton(
                        label = "まとめて共有",
                        iconRes = R.drawable.ic_share,
                        iconSize = 14.dp,
                        horizontalPadding = 9.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = ChampUiTokens.subtleBorder(),
                        onClickLabel = "計算履歴をまとめて共有",
                        onClick = {
                            val text = onBuildShareAllText()
                            if (text.isNotBlank()) {
                                sharePlainText(context, text, "計算履歴をまとめて共有")
                            }
                        }
                    )

                    SlimPillButton(
                        label = "全消去",
                        horizontalPadding = 9.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        border = ChampUiTokens.subtleBorder(),
                        onClickLabel = "履歴をすべて削除",
                        onClick = { showClearConfirm = true }
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Horizontal)),
            verticalArrangement = Arrangement.spacedBy(ChampUiTokens.CardSpacing),
            contentPadding = PaddingValues(
                start = ChampUiTokens.ListScreenHorizontalPadding,
                top = 8.dp,
                end = ChampUiTokens.ListScreenHorizontalPadding,
                bottom = 14.dp + bottomInset
            )
        ) {
            if (state.items.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_history),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Text("保存済みの計算結果がありません", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "計算結果や加算タイムラインの保存ボタンから履歴に追加できます。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            items(state.items, key = { it.entity.id }) { item ->
                @Suppress("DEPRECATION")
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            pendingDeleteItem = item
                        }
                        false
                    }
                )

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    enableDismissFromEndToStart = true,
                    backgroundContent = {
                        if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "削除",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = "削除",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                ) {
                    CalcHistoryCard(
                        item = item,
                        onSendToCalc = { onSendToCalc(item) },
                        onTogglePin = { onTogglePin(item.entity.id, item.entity.isPinned) },
                        onShare = {
                            sharePlainText(context, item.entity.shareTextJa)
                        },
                        onCopy = {
                            clipboard.setText(AnnotatedString(item.entity.shareTextJa))
                            Toast.makeText(context, "計算結果をコピーしました", Toast.LENGTH_SHORT).show()
                        },
                        onDelete = { pendingDeleteItem = item }
                    )
                }
            }
        }
    }

    val deleteTarget = pendingDeleteItem
    if (deleteTarget != null) {
        val e = deleteTarget.entity
        val summary = buildString {
            append("${e.attackerNameJa} → ${e.defenderNameJa}")
            if (e.moveNameJa.isNotBlank()) {
                append("（${e.moveNameJa}）")
            }
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("この履歴を削除しますか？") },
            text = { Text("${summary} の計算結果を削除します。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteItem = null
                        onDeleteItem(e.id)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("削除", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("キャンセル")
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("履歴をすべて削除しますか？") },
            text = { Text("保存済みの計算結果（ピン留め含む）がすべて削除されます。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("全消去", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("キャンセル")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalcHistoryCard(
    item: CalcHistoryUiItem,
    onSendToCalc: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val e = item.entity
    val semantics = LocalBattleSemanticColors.current
    val sectionTones = LocalSectionToneScheme.current
    val dateStr = remember(e.createdAtMillis) {
        SimpleDateFormat("MM/dd HH:mm", Locale.JAPAN).format(Date(e.createdAtMillis))
    }
    val moveTypeKey = remember(e.moveTypeName) { TypeVisualKey.fromName(e.moveTypeName) }
    val conditionGroups = remember(e.conditionsSummaryJa, e.attackerIsMega, e.defenderIsMega, e.isTimeline) {
        if (e.isTimeline) {
            HistoryConditionGroups()
        } else {
            parseHistoryConditionGroups(
                conditionsSummaryJa = e.conditionsSummaryJa,
                attackerIsMega = e.attackerIsMega,
                defenderIsMega = e.defenderIsMega
            )
        }
    }

    // Always use opaque card surfaces so swipe backdrop never bleeds through.
    val cardContainerColor = if (e.isPinned) {
        MaterialTheme.colorScheme.secondaryContainer
            .copy(alpha = 0.28f)
            .compositeOver(MaterialTheme.colorScheme.surfaceContainerLowest)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    val koTone = when {
        e.koVerdictName == KoVerdict.GUARANTEED_KO.name -> semantics.guaranteedKo
        e.koVerdictName == KoVerdict.RANDOM_KO.name -> semantics.rollKo
        !e.isTimeline && e.hitsToKoMax in 1..2 -> semantics.twoHitKo
        else -> semantics.safeSurvive
    }
    val (atkSpreadLabel, defSpreadLabel) = remember(e.spreadSummaryJa, e.isTimeline, e.timelineStepCount, e.defenderMaxHp) {
        val parts = e.spreadSummaryJa.split("→").map { it.trim() }
        if (parts.size >= 2) {
            parts[0] to parts[1]
        } else {
            val left = if (e.isTimeline) "${e.timelineStepCount}手順" else ""
            val right = "H${e.defenderMaxHp}"
            left to right
        }
    }

    Surface(
        shape = ChampUiTokens.CardShape,
        color = cardContainerColor,
        border = BorderStroke(
            width = if (e.isPinned) ChampUiTokens.EmphasizedBorderWidth else ChampUiTokens.SubtleBorderWidth,
            color = if (e.isPinned) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ChampUiTokens.CardInnerPadding, end = ChampUiTokens.CardInnerPadding, top = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(ChampUiTokens.ListCardRowSpacing)
            ) {
            // 1. Compact Header Row: Pin + Move/Timeline + Battle format & Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (e.isPinned) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Box(
                                modifier = Modifier.padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_push_pin),
                                    contentDescription = "ピン留め中",
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    if (!e.isTimeline) {
                        TypePillBadge(type = moveTypeKey, compact = true)
                        Text(
                            text = e.moveNameJa,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = "加算 ${e.timelineStepCount}手順",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (e.conditionsSummaryJa.isNotBlank()) {
                            Text(
                                text = e.conditionsSummaryJa,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Text(
                            text = if (e.battleFormat == "DOUBLES") "ダブル" else "シングル",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = dateStr,
                        style = ExpressiveTextStyles.microNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 2. Reused BottomFloatingResultBar-style Hero Result Card (Left Attacker | Center Result | Right Defender)
            Surface(
                shape = ChampUiTokens.SubCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(ChampUiTokens.EmphasizedBorderWidth, koTone.accent.copy(alpha = 0.36f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Left: Attacker Sprite + Spread
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                    ) {
                        if (item.attackerSpecies != null) {
                            PokemonSpriteIcon(
                                species = item.attackerSpecies,
                                isMegaEvolved = e.attackerIsMega,
                                size = 38.dp
                            )
                        }
                        if (atkSpreadLabel.isNotBlank()) {
                            Text(
                                text = atkSpreadLabel,
                                style = ExpressiveTextStyles.microNumeric.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Center: Damage Range + KO Verdict Pill + Dual-tone Remaining HP Bar + % (& Start HP%)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${e.minDamage}〜${e.maxDamage}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    lineHeight = 21.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = koTone.container,
                                contentColor = koTone.onContainer,
                                border = BorderStroke(0.8.dp, koTone.accent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = e.koSummaryJa,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Dual-tone remaining HP bar matching CalcScreen
                        val maxHpF = e.defenderMaxHp.coerceAtLeast(1).toFloat()
                        val startHp = ((e.defenderMaxHp * e.defenderStartHpPercent) / 100).coerceIn(0, e.defenderMaxHp)
                        val remMaxFrac = ((startHp - e.minDamage).coerceAtLeast(0) / maxHpF).coerceIn(0f, 1f)
                        val remMinFrac = ((startHp - e.maxDamage).coerceAtLeast(0) / maxHpF).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (remMaxFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMaxFrac)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(koTone.accent.copy(alpha = 0.42f))
                                )
                            }
                            if (remMinFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMinFrac)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(koTone.accent)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", e.minPercent, e.maxPercent),
                                style = ExpressiveTextStyles.statNumeric.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (e.defenderStartHpPercent < 100) {
                                Text(
                                    text = "開始${e.defenderStartHpPercent}%",
                                    style = ExpressiveTextStyles.microNumeric,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Right: Defender Sprite + Spread / HP
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                    ) {
                        if (item.defenderSpecies != null) {
                            PokemonSpriteIcon(
                                species = item.defenderSpecies,
                                isMegaEvolved = e.defenderIsMega,
                                size = 38.dp
                            )
                        }
                        if (defSpreadLabel.isNotBlank()) {
                            Text(
                                text = defSpreadLabel,
                                style = ExpressiveTextStyles.microNumeric.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 4. Conditions Summary: Color-coded compact chips (Attack=Red, Defense=Blue, Field=Neutral)
            if (!conditionGroups.isEmpty) {
                val neutralFieldTone = SectionCardTone(
                    cardContainer = MaterialTheme.colorScheme.surfaceContainerLowest,
                    headerContainer = MaterialTheme.colorScheme.surfaceContainerHigh,
                    headerOnContainer = MaterialTheme.colorScheme.onSurfaceVariant,
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = MaterialTheme.colorScheme.outlineVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (conditionGroups.attacker.isNotEmpty()) {
                        HistoryConditionGroupChip(
                            roleLabel = "攻",
                            items = conditionGroups.attacker,
                            tone = sectionTones.attack
                        )
                    }
                    if (conditionGroups.defender.isNotEmpty()) {
                        HistoryConditionGroupChip(
                            roleLabel = "防",
                            items = conditionGroups.defender,
                            tone = sectionTones.defense
                        )
                    }
                    if (conditionGroups.field.isNotEmpty()) {
                        HistoryConditionGroupChip(
                            roleLabel = "場",
                            items = conditionGroups.field,
                            tone = neutralFieldTone
                        )
                    }
                }
            }

            }

            // 5. Action Row: Slim 32dp pill inside 48dp touch height (transparent vertical padding absorbs card bottom spacing)
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = ChampUiTokens.CardInnerPadding),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ChampUiTokens.CardInnerPadding, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SlimPillButton(
                    label = if (e.isTimeline) "キューへ" else "計算へ送る",
                    iconRes = if (e.isTimeline) R.drawable.ic_queue_list else R.drawable.ic_calculate,
                    iconSize = 15.dp,
                    visualHeight = 32.dp,
                    touchHeight = 48.dp,
                    horizontalPadding = 11.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClickLabel = if (e.isTimeline) "キューを復元" else "この履歴を計算画面へ送る",
                    onClick = onSendToCalc
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(48.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_push_pin),
                            contentDescription = if (e.isPinned) "ピン解除" else "ピン留め",
                            tint = if (e.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_content_copy),
                            contentDescription = "コピー",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = "共有",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete_outline),
                            contentDescription = "この履歴を削除",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

internal data class HistoryConditionGroups(
    val attacker: List<String> = emptyList(),
    val defender: List<String> = emptyList(),
    val field: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = attacker.isEmpty() && defender.isEmpty() && this.field.isEmpty()
}

private val ATTACK_STAGE_REGEX = Regex("^攻撃([ABCDS][+-]\\d+)$")
private val DEFENSE_STAGE_REGEX = Regex("^防御([ABCDS][+-]\\d+)$")

internal fun parseHistoryConditionGroups(
    conditionsSummaryJa: String,
    attackerIsMega: Boolean,
    defenderIsMega: Boolean
): HistoryConditionGroups {
    if (conditionsSummaryJa.isBlank()) return HistoryConditionGroups()
    val attacker = mutableListOf<String>()
    val defender = mutableListOf<String>()
    val field = mutableListOf<String>()

    conditionsSummaryJa
        .split("・")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .forEach { token ->
            val atkStageMatch = ATTACK_STAGE_REGEX.matchEntire(token)
            val defStageMatch = DEFENSE_STAGE_REGEX.matchEntire(token)
            when {
                atkStageMatch != null -> attacker += atkStageMatch.groupValues[1]
                defStageMatch != null -> defender += defStageMatch.groupValues[1]
                token == "攻撃側接地" -> attacker += "接地"
                token == "防御側接地" -> defender += "接地"
                token == "攻撃側やけど" -> attacker += "やけど"
                token == "相手まもる" -> defender += "まもる"
                token.startsWith("攻撃特性:") -> {
                    val ability = token.removePrefix("攻撃特性:").trim()
                    if (ability.isNotEmpty()) attacker += ability
                }
                token.startsWith("防御特性:") -> {
                    val ability = token.removePrefix("防御特性:").trim()
                    if (ability.isNotEmpty()) defender += ability
                }
                token.startsWith("攻撃タイプ:") -> {
                    val types = token.removePrefix("攻撃タイプ:").trim()
                    if (types.isNotEmpty()) attacker += "タイプ:$types"
                }
                token.startsWith("防御タイプ:") -> {
                    val types = token.removePrefix("防御タイプ:").trim()
                    if (types.isNotEmpty()) defender += "タイプ:$types"
                }
                token.startsWith("攻撃:") -> {
                    val item = token.removePrefix("攻撃:").trim()
                    if (item.isNotEmpty() && !(attackerIsMega && isLikelyMegaStoneName(item))) {
                        attacker += item
                    }
                }
                token.startsWith("防御:") -> {
                    val value = token.removePrefix("防御:").trim()
                    if (value.isNotEmpty() && !(defenderIsMega && isLikelyMegaStoneName(value))) {
                        defender += value
                    }
                }
                token.endsWith("発動") -> attacker += token
                else -> field += token
            }
        }

    return HistoryConditionGroups(
        attacker = deduplicateActivatedAbilities(attacker),
        defender = deduplicateActivatedAbilities(defender),
        field = field.distinct()
    )
}

private fun isLikelyMegaStoneName(name: String): Boolean {
    return name.endsWith("ナイト") ||
        name.endsWith("ナイトX") ||
        name.endsWith("ナイトY") ||
        name.endsWith("ナイトZ") ||
        name == "べにいろのたま" ||
        name == "あいいろのたま"
}

private fun deduplicateActivatedAbilities(items: List<String>): List<String> {
    val activatedBases = items
        .filter { it.endsWith("発動") }
        .map { it.removeSuffix("発動") }
        .toSet()
    return items
        .distinct()
        .filterNot { it in activatedBases }
}

@Composable
private fun HistoryConditionGroupChip(
    roleLabel: String,
    items: List<String>,
    tone: SectionCardTone
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tone.cardContainer,
        border = BorderStroke(0.8.dp, tone.border.copy(alpha = 0.75f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = tone.headerContainer,
                contentColor = tone.headerOnContainer
            ) {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            Text(
                text = items.joinToString("・"),
                style = MaterialTheme.typography.labelMedium,
                color = tone.headerOnContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
