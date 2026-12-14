package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.toVisualKey

@Composable
internal fun PokemonSpriteWithItemBadge(
    poke: SavedPokemonUiItem,
    spriteSize: Dp,
    badgeSize: Dp,
    modifier: Modifier = Modifier
) {
    val species = poke.species ?: return
    val isMega = poke.isMegaDefault || species.isMega
    val showItemBadge = !poke.itemId.isNullOrBlank() && !(isMega && isMegaStoneItem(poke))

    Box(
        modifier = modifier.size(spriteSize),
        contentAlignment = Alignment.Center
    ) {
        PokemonSpriteIcon(
            species = species,
            isMegaEvolved = isMega,
            size = spriteSize
        )
        if (showItemBadge) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                shadowElevation = 1.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ItemSpriteIcon(
                        itemId = poke.itemId,
                        category = poke.itemCategory,
                        size = (badgeSize - 4.dp).coerceAtLeast(10.dp)
                    )
                }
            }
        }
    }
}

private fun isMegaStoneItem(poke: SavedPokemonUiItem): Boolean {
    if (poke.itemCategory == ItemCategory.MEGA_STONE) return true
    val name = poke.itemNameJa.orEmpty()
    return name.endsWith("ナイト") ||
        name.endsWith("ナイトX") ||
        name.endsWith("ナイトY") ||
        name.endsWith("ナイトZ") ||
        name == "べにいろのたま" ||
        name == "あいいろのたま"
}

@Composable
internal fun PartyDeckListSection(
    parties: List<PartyUiItem>,
    listState: LazyListState,
    onOpenPartyDetail: (Long) -> Unit,
    onCreatePartyClick: () -> Unit,
    onImportClick: () -> Unit,
    onEditPartyMeta: (PartyUiItem) -> Unit,
    onDeleteParty: (PartyUiItem) -> Unit,
    bottomInset: Dp,
    modifier: Modifier = Modifier
) {
    if (parties.isEmpty()) {
        PartyEmptyState(bottomInset, modifier) {
            Text("マイパーティがまだありません", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "最大6体の構築を登録しておくと、ダメージ計算画面から1タップで呼び出せます。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onCreatePartyClick,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("パーティを作成")
                }
                OutlinedButton(
                    onClick = onImportClick,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("インポート")
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChampUiTokens.CardSpacing),
        contentPadding = PaddingValues(bottom = 16.dp + bottomInset)
    ) {
        items(parties, key = { it.id }) { party ->
            PartyDeckCard(
                party = party,
                onClick = { onOpenPartyDetail(party.id) },
                onEditMeta = { onEditPartyMeta(party) },
                onDelete = { onDeleteParty(party) }
            )
        }
    }
}

@Composable
internal fun PartyEmptyState(
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val minCardHeight = (maxHeight - bottomInset).coerceAtLeast(0.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomInset)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = minCardHeight)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun PartyDeckCard(
    party: PartyUiItem,
    onClick: () -> Unit,
    onEditMeta: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(party.id) { mutableStateOf(false) }
    val slots = remember(party.slots) {
        (0 until 6).map { idx ->
            party.slots.firstOrNull { it.slotIndex == idx } ?: PartySlotUiItem(idx, null)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ChampUiTokens.CardShape)
            .clickable(onClick = onClick),
        shape = ChampUiTokens.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = ChampUiTokens.subtleBorder()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header Row: Party Name + Format Badge + Count + Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = party.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Text(
                            text = party.formatTag,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "${party.filledCount}/6",
                    style = ExpressiveTextStyles.microNumeric,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_tune),
                            contentDescription = "${party.name}の設定",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("パーティ名・ルールを編集") },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_edit),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onEditMeta()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("このパーティを削除", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete_outline),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            // 6-Pokemon Horizontal Sprite Strip with overlaid item badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                slots.forEach { slot ->
                    val poke = slot.pokemon
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (poke != null && poke.species != null) {
                            PokemonSpriteWithItemBadge(
                                poke = poke,
                                spriteSize = 44.dp,
                                badgeSize = 18.dp
                            )
                        } else {
                            Surface(
                                modifier = Modifier.size(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(
                                    width = 0.8.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "+",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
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

@Composable
internal fun PartyDetailScreenContent(
    party: PartyUiItem,
    swapSourceSlotIndex: Int?,
    onBack: () -> Unit,
    onEditPartyMeta: () -> Unit,
    onDeleteParty: () -> Unit,
    onCancelSwap: () -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onClearSlot: (Int) -> Unit,
    onSlotCardTap: (PartySlotUiItem) -> Unit,
    onEditPokemon: (SavedPokemonUiItem) -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    bottomInset: Dp,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember(party.id) { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    var draggingSlotIndex by remember(party.id) { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember(party.id) { mutableFloatStateOf(0f) }
    val latestOnSwapSlots by rememberUpdatedState(onSwapSlots)
    val slots = remember(party.slots) {
        (0 until 6).map { idx ->
            party.slots.firstOrNull { it.slotIndex == idx } ?: PartySlotUiItem(idx, null)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Shared 48dp Top Header: Back + Party Name + Format Tag + Manage Menu
        AppTopHeaderBar(
            contentPadding = PaddingValues(horizontal = 6.dp),
            horizontalSpacing = 4.dp
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "パーティ一覧に戻る",
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = "一覧へ戻る",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutoShrinkSingleLineText(
                    text = party.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = party.formatTag,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_tune),
                        contentDescription = "パーティ設定",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("パーティ名・ルールを編集") },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onEditPartyMeta()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("このパーティを削除", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete_outline),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteParty()
                        }
                    )
                }
            }
        }

        // Swap Mode Instruction Banner
        if (swapSourceSlotIndex != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "スロット ${swapSourceSlotIndex + 1} と入れ替える先をタップ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onCancelSwap,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("キャンセル", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Pattern A: Full-width 1-column rich cards with long-press vertical drag reorder
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Horizontal)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 20.dp + bottomInset)
        ) {
            items(slots, key = { it.slotIndex }) { slot ->
                val isDragging = draggingSlotIndex == slot.slotIndex
                PartyDetailSlotCard(
                    slot = slot,
                    isDragging = isDragging,
                    isSwapSource = swapSourceSlotIndex == slot.slotIndex,
                    isSwapModeActive = swapSourceSlotIndex != null || draggingSlotIndex != null,
                    onCardTap = { onSlotCardTap(slot) },
                    onEditPokemon = onEditPokemon,
                    onClearSlot = { onClearSlot(slot.slotIndex) },
                    onLoadToCalc = onLoadToCalc,
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                            shadowElevation = if (isDragging) 12.dp.toPx() else 0f
                        }
                        .pointerInput(party.id, slot.slotIndex) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingSlotIndex = slot.slotIndex
                                    dragOffsetY = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = {
                                    draggingSlotIndex = null
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingSlotIndex = null
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val curIndex = draggingSlotIndex ?: return@detectDragGesturesAfterLongPress
                                    dragOffsetY += dragAmount.y
                                    val direction = if (dragOffsetY > 0f) 1 else -1
                                    val targetIndex = curIndex + direction
                                    if (targetIndex !in 0 until 6) return@detectDragGesturesAfterLongPress
                                    val layout = listState.layoutInfo
                                    val curSize = layout.visibleItemsInfo.firstOrNull { it.key == curIndex }?.size
                                        ?: return@detectDragGesturesAfterLongPress
                                    val targetSize = layout.visibleItemsInfo.firstOrNull { it.key == targetIndex }?.size
                                        ?: curSize
                                    val distance = targetSize + layout.mainAxisItemSpacing
                                    if (abs(dragOffsetY) > (distance * 0.55f).coerceAtLeast(44f)) {
                                        latestOnSwapSlots(curIndex, targetIndex)
                                        draggingSlotIndex = targetIndex
                                        dragOffsetY -= direction * distance
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            )
                        }
                )
            }
        }
    }
}

@Composable
private fun PartyDetailSlotCard(
    slot: PartySlotUiItem,
    isDragging: Boolean,
    isSwapSource: Boolean,
    isSwapModeActive: Boolean,
    onCardTap: () -> Unit,
    onEditPokemon: (SavedPokemonUiItem) -> Unit,
    onClearSlot: () -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val poke = slot.pokemon
    val species = poke?.species
    val sectionTones = LocalSectionToneScheme.current

    val borderColor = when {
        isDragging -> MaterialTheme.colorScheme.primary
        isSwapSource -> MaterialTheme.colorScheme.tertiary
        isSwapModeActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        poke != null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    val borderWidth = if (isDragging || isSwapSource) 1.6.dp else ChampUiTokens.SubtleBorderWidth

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(ChampUiTokens.CardShape)
            .clickable(onClick = onCardTap),
        shape = ChampUiTokens.CardShape,
        color = when {
            isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
            isSwapSource -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
            poke != null -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(borderWidth, borderColor)
    ) {
        when {
            poke == null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${slot.slotIndex + 1}",
                                style = ExpressiveTextStyles.microNumeric,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (isSwapModeActive) "ここへ移動" else "+ ポケモンを設定",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            species == null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = poke.nickname.ifBlank { poke.speciesId },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "種族データ不明（タップして変更）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = ChampUiTokens.CardInnerPadding, end = ChampUiTokens.CardInnerPadding, top = 8.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(ChampUiTokens.ListCardRowSpacing)
                    ) {
                        // Top Row: Sprite + Overlaid Item Badge | Name + Full Type Pills + Item/Nature/Ability + SP
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            PokemonSpriteWithItemBadge(
                                poke = poke,
                                spriteSize = 44.dp,
                                badgeSize = 18.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = poke.nickname.ifBlank { species.nameJa },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    TypePillBadge(type = species.primaryType.toVisualKey(), compact = true)
                                    val sec = species.secondaryType
                                    if (sec != null && sec != species.primaryType) {
                                        TypePillBadge(type = sec.toVisualKey(), compact = true)
                                    }
                                }

                                Text(
                                    text = "${poke.itemNameJa ?: "道具なし"}・${poke.nature.labelJa}・${poke.abilityNameJa ?: "特性なし"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = formatCompactSp(poke),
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

                        // Full 4-move 2x2 Grid (full width so move names never truncate unnecessarily)
                        if (poke.moves.isNotEmpty()) {
                            PartyMoveMiniGrid(moves = poke.moves)
                        }
                    }

                    // Bottom Action Row unified with CalcHistoryCard & BOX Card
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
                                onClick = {
                                    if (!isSwapModeActive) onLoadToCalc(poke, true)
                                }
                            )
                            SlimPillButton(
                                label = "防御へ",
                                visualHeight = 32.dp,
                                touchHeight = 48.dp,
                                horizontalPadding = 12.dp,
                                containerColor = sectionTones.defense.headerContainer,
                                contentColor = sectionTones.defense.headerOnContainer,
                                onClickLabel = "防御側として計算画面へ送る",
                                onClick = {
                                    if (!isSwapModeActive) onLoadToCalc(poke, false)
                                }
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onEditPokemon(poke) },
                                enabled = !isSwapModeActive,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_edit),
                                    contentDescription = "個体編集",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = onClearSlot,
                                enabled = !isSwapModeActive,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete_outline),
                                    contentDescription = "このスロットから外す",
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
