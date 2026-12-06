package com.pokechamp.calc.ui.history

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.ui.calc.CalcShareFormatter
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.TypeVisualKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CalcHistoryScreen(
    state: CalcHistoryUiState,
    onBackToCalc: () -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onBuildShareAllText: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<CalcHistoryUiItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Header: ← 計算 + Title + Share All + Clear All
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onBackToCalc)
                ) {
                    Text(
                        text = "← 計算",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = "計算履歴 (${state.items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (state.items.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val text = onBuildShareAllText()
                            if (text.isNotBlank()) {
                                CalcShareFormatter.sharePlainText(context, text, "計算履歴をまとめて共有")
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text("まとめて共有", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "履歴を全消去",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        if (state.items.isEmpty()) {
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
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(state.items, key = { it.entity.id }) { item ->
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDeleteItem(item.entity.id)
                                true
                            } else {
                                false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        enableDismissFromEndToStart = true,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = "削除",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    ) {
                        CalcHistoryCard(
                            item = item,
                            onTogglePin = { onTogglePin(item.entity.id, item.entity.isPinned) },
                            onShare = {
                                CalcShareFormatter.sharePlainText(context, item.entity.shareTextJa)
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
                Button(
                    onClick = {
                        pendingDeleteItem = null
                        onDeleteItem(e.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("削除")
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
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    }
                ) {
                    Text("全消去")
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

@Composable
private fun CalcHistoryCard(
    item: CalcHistoryUiItem,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val e = item.entity
    val dateStr = remember(e.createdAtMillis) {
        SimpleDateFormat("MM/dd HH:mm", Locale.JAPAN).format(Date(e.createdAtMillis))
    }
    val moveTypeKey = remember(e.moveTypeName) { TypeVisualKey.fromName(e.moveTypeName) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (e.isPinned) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (e.isPinned) 1.4.dp else 0.8.dp,
            color = if (e.isPinned) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Attacker -> Defender Sprites + Move + Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (item.attackerSpecies != null) {
                        PokemonSpriteIcon(
                            species = item.attackerSpecies,
                            isMegaEvolved = e.attackerIsMega,
                            size = 34.dp
                        )
                    }
                    Text("→", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                    if (item.defenderSpecies != null) {
                        PokemonSpriteIcon(
                            species = item.defenderSpecies,
                            isMegaEvolved = e.defenderIsMega,
                            size = 34.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${e.attackerNameJa} → ${e.defenderNameJa}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TypePillBadge(type = moveTypeKey, compact = true)
                            Text(
                                text = e.moveNameJa,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (e.battleFormat == "DOUBLES") "ダブル" else "シングル",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = dateStr,
                    style = ExpressiveTextStyles.microNumeric,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Middle Row: KO Summary Badge + Damage % + Integer Range
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = e.koSummaryJa,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", e.minPercent, e.maxPercent),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${e.minDamage}〜${e.maxDamage} / ${e.defenderMaxHp}" +
                            if (e.defenderStartHpPercent < 100) " (開始${e.defenderStartHpPercent}%)" else "",
                        style = ExpressiveTextStyles.microNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Conditions Summary
            if (e.conditionsSummaryJa.isNotBlank()) {
                Text(
                    text = e.conditionsSummaryJa,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Action Row: Pin / Share / Copy / Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_push_pin),
                        contentDescription = if (e.isPinned) "ピン解除" else "ピン留め",
                        tint = if (e.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_content_copy),
                        contentDescription = "コピー",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = "共有",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "削除",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
