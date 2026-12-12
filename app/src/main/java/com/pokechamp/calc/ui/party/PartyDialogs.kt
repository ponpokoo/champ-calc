package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.toVisualKey

@Composable
internal fun PartyMetaDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialFormatTag: String,
    placeholderName: String,
    onConfirm: (name: String, formatTag: String) -> Unit,
    onDismiss: () -> Unit,
    onImport: (() -> Unit)? = null
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var format by remember(initialFormatTag) { mutableStateOf(initialFormatTag) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("パーティ名") },
                    placeholder = { Text(placeholderName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExpressiveConnectedButtonGroup(
                    items = listOf("シングル", "ダブル"),
                    selectedItem = format,
                    onSelect = { format = it },
                    labelProvider = { it },
                    minHeight = 44.dp
                )
                if (onImport != null) {
                    TextButton(
                        onClick = onImport,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("テキストから取り込む")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), format) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("キャンセル")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PartySlotActionSheet(
    slotIndex: Int,
    pokemon: SavedPokemonUiItem,
    onEdit: () -> Unit,
    onChangePokemon: () -> Unit,
    onStartSwap: () -> Unit,
    onClearSlot: () -> Unit,
    onLoadToCalc: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = pokemon.species
    val displayName = pokemon.nickname.ifBlank { sp?.nameJa ?: pokemon.speciesId }

    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Sprite with item badge + Name + Full Type Pills + Spec summary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sp != null) {
                    PokemonSpriteWithItemBadge(
                        poke = pokemon,
                        spriteSize = 48.dp,
                        badgeSize = 20.dp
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
                            text = displayName,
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
                    Text(
                        text = "${pokemon.itemNameJa ?: "道具なし"}・${pokemon.nature.labelJa}・${pokemon.abilityNameJa ?: "特性なし"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCompactSp(pokemon),
                        style = ExpressiveTextStyles.statNumeric.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Focused slot actions (Load & Reorder are handled directly on the card)
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SegmentedListItem(
                    onClick = onEdit,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    content = { Text("ステータス・技を編集", style = MaterialTheme.typography.titleSmall) }
                )
                SegmentedListItem(
                    onClick = onChangePokemon,
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Icon(
                            painter = painterResource(R.drawable.ic_groups),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    content = { Text("別のマイポケモンに差し替え", style = MaterialTheme.typography.titleSmall) }
                )
                SegmentedListItem(
                    onClick = onClearSlot,
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete_outline),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    content = {
                        Text(
                            text = "スロット ${slotIndex + 1} から外す",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PartySlotAssignSheet(
    slotIndex: Int,
    currentSlotPokemonId: Long?,
    assignedSlotByPokemonId: Map<Long, Int>,
    savedPokemon: List<SavedPokemonUiItem>,
    onAssign: (Long?) -> Unit,
    onCreateNewForSlot: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val filtered = remember(savedPokemon, searchQuery) {
        filterSavedPokemon(savedPokemon, searchQuery)
    }

    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.80f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Header Row: Title + Slim "新規作成" pill (+ "空にする" if assigned)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "スロット ${slotIndex + 1} を選択",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (currentSlotPokemonId != null) {
                        SlimPillButton(
                            label = "外す",
                            horizontalPadding = 9.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.error,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClickLabel = "このスロットを空にする",
                            onClick = { onAssign(null) }
                        )
                    }
                    SlimPillButton(
                        label = "新規作成",
                        iconRes = R.drawable.ic_add,
                        iconSize = 15.dp,
                        horizontalPadding = 10.dp,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClickLabel = "新規マイポケモンを作成してセット",
                        onClick = onCreateNewForSlot
                    )
                }
            }

            if (savedPokemon.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "マイポケモンがまだ登録されていません。右上の「新規作成」から登録するとそのままスロット ${slotIndex + 1} にセットされます。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                PartyInlineSearchBar(
                    query = searchQuery,
                    placeholder = "マイポケモンを検索",
                    onQueryChange = {
                        searchQuery = it
                        listState.requestScrollToItem(0)
                    }
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = "一致するマイポケモンがありません。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, it -> it.id }) { index, item ->
                            val sp = item.species
                            val assignedSlot = assignedSlotByPokemonId[item.id]
                            val isCurrent = assignedSlot == slotIndex
                            val isOtherSlot = assignedSlot != null && assignedSlot != slotIndex

                            SegmentedListItem(
                                onClick = { onAssign(item.id) },
                                shapes = ListItemDefaults.segmentedShapes(index = index, count = filtered.size),
                                colors = ListItemDefaults.colors(
                                    containerColor = if (isCurrent) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    }
                                ),
                                leadingContent = {
                                    if (sp != null) {
                                        PokemonSpriteWithItemBadge(
                                            poke = item,
                                            spriteSize = 44.dp,
                                            badgeSize = 18.dp
                                        )
                                    }
                                },
                                supportingContent = {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${item.itemNameJa ?: "道具なし"}・${item.nature.labelJa}・${item.abilityNameJa ?: "特性なし"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatCompactSp(item),
                                            style = ExpressiveTextStyles.microNumeric,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                trailingContent = {
                                    when {
                                        isCurrent -> {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "設定中",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }

                                        isOtherSlot -> {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    text = "枠${assignedSlot + 1}と入替",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                },
                                content = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = item.nickname.ifBlank { sp?.nameJa ?: item.speciesId },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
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
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
