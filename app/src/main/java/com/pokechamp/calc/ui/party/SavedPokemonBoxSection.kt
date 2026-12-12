package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.toVisualKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SavedPokemonBoxSection(
    items: List<SavedPokemonUiItem>,
    listState: LazyListState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewPokemon: () -> Unit,
    onEdit: (SavedPokemonUiItem) -> Unit,
    onDuplicate: (SavedPokemonUiItem) -> Unit,
    onDelete: (SavedPokemonUiItem) -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    bottomInset: Dp,
    onSearchFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val sectionTones = LocalSectionToneScheme.current
    val filtered = remember(items, searchQuery) {
        filterSavedPokemon(items, searchQuery)
    }

    if (items.isEmpty()) {
        PartyEmptyState(bottomInset, modifier) {
            Text("登録済みのマイポケモンがありません", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "6ステータス・性格・特性・持ち物・4技を保存して、パーティ構築やダメージ計算にすぐ呼び出せます。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onNewPokemon,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("マイポケモンを登録")
            }
        }
        return
    }

    val latestOnSearchFocusChanged by rememberUpdatedState(onSearchFocusChanged)
    DisposableEffect(Unit) {
        onDispose { latestOnSearchFocusChanged(false) }
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PartyInlineSearchBar(
            query = searchQuery,
            placeholder = "名前・種族・特性・道具で検索",
            onQueryChange = onSearchQueryChange,
            onInputFocusChanged = onSearchFocusChanged
        )

        if (filtered.isEmpty()) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = bottomInset)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "「$searchQuery」に一致するマイポケモンが見つかりません。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp + bottomInset)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { _, item ->
                    val sp = item.species

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onEdit(item) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Top Row: Sprite + Name + Types + Item/Nature/Ability
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (sp != null) {
                                        PokemonSpriteWithItemBadge(
                                            poke = item,
                                            spriteSize = 46.dp,
                                            badgeSize = 19.dp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.nickname.ifBlank { sp?.nameJa ?: item.speciesId },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (sp != null) {
                                                TypePillBadge(type = sp.primaryType.toVisualKey(), compact = true)
                                                val sec = sp.secondaryType
                                                if (sec != null && sec != sp.primaryType) {
                                                    TypePillBadge(type = sec.toVisualKey(), compact = true)
                                                }
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (!item.itemId.isNullOrBlank()) {
                                                ItemSpriteIcon(
                                                    itemId = item.itemId,
                                                    category = item.itemCategory,
                                                    size = 14.dp
                                                )
                                            }
                                            Text(
                                                text = "${item.itemNameJa ?: "道具なし"}・${item.nature.labelJa}・${item.abilityNameJa ?: "特性なし"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Unified Compact SP Summary
                                Text(
                                    text = "${formatCompactSp(item)}  (${item.spread.total}/66)",
                                    style = ExpressiveTextStyles.statNumeric.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )

                                // 4 Moves with type dots
                                if (item.moves.isNotEmpty()) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        item.moves.take(4).forEach { move ->
                                            PartyMoveChip(move = move)
                                        }
                                    }
                                }
                            }

                            // Bottom Action Row unified with CalcHistoryCard: slim 32dp Attack/Defense pills + Edit/Duplicate/Delete icons
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SlimPillButton(
                                        label = "攻撃へ",
                                        visualHeight = 32.dp,
                                        touchHeight = 48.dp,
                                        horizontalPadding = 12.dp,
                                        containerColor = sectionTones.attack.headerContainer,
                                        contentColor = sectionTones.attack.headerOnContainer,
                                        onClickLabel = "攻撃側として計算画面へ送る",
                                        onClick = { onLoadToCalc(item, true) }
                                    )
                                    SlimPillButton(
                                        label = "防御へ",
                                        visualHeight = 32.dp,
                                        touchHeight = 48.dp,
                                        horizontalPadding = 12.dp,
                                        containerColor = sectionTones.defense.headerContainer,
                                        contentColor = sectionTones.defense.headerOnContainer,
                                        onClickLabel = "防御側として計算画面へ送る",
                                        onClick = { onLoadToCalc(item, false) }
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onEdit(item) }, modifier = Modifier.size(48.dp)) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_edit),
                                            contentDescription = "編集",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDuplicate(item) }, modifier = Modifier.size(48.dp)) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_content_copy),
                                            contentDescription = "複製",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(48.dp)) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_delete_outline),
                                            contentDescription = "削除",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
