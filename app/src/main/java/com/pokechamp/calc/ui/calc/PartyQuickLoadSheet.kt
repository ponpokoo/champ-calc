package com.pokechamp.calc.ui.calc

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.party.PartyInlineSearchBar
import com.pokechamp.calc.ui.party.PartyUiItem
import com.pokechamp.calc.ui.party.SavedPokemonUiItem
import com.pokechamp.calc.ui.party.filterSavedPokemon
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles

@Composable
internal fun PartyQuickLoadSheet(
    targetTitle: String,
    parties: List<PartyUiItem>,
    savedPokemon: List<SavedPokemonUiItem>,
    onSelect: (SavedPokemonUiItem) -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialPartyId = remember(parties) {
        parties.firstOrNull { it.filledCount > 0 }?.id
    }
    var selectedPartyId by remember(parties) { mutableStateOf<Long?>(initialPartyId) }
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val baseItems = remember(parties, savedPokemon, selectedPartyId) {
        if (selectedPartyId == null) {
            savedPokemon
        } else {
            parties.firstOrNull { it.id == selectedPartyId }
                ?.slots
                ?.mapNotNull { it.pokemon }
                .orEmpty()
        }
    }
    val displayedItems = remember(baseItems, searchQuery) {
        filterSavedPokemon(baseItems, searchQuery)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(ChampUiTokens.CardSpacing)
        ) {
            Text(
                text = targetTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            if (savedPokemon.isEmpty()) {
                Surface(
                    shape = ChampUiTokens.SubCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "マイポケモンが未登録です。「パーティ」タブから登録できます。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                // Party Filter Chips + All BOX Chip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parties.forEach { party ->
                        ExpressiveMorphToggleChip(
                            label = "${party.name} (${party.filledCount}/6)",
                            selected = selectedPartyId == party.id,
                            onToggle = { selectedPartyId = party.id },
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    ExpressiveMorphToggleChip(
                        label = "マイポケモン一覧 (${savedPokemon.size})",
                        selected = selectedPartyId == null,
                        onToggle = { selectedPartyId = null },
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                PartyInlineSearchBar(
                    query = searchQuery,
                    placeholder = "名前・種族・特性・道具で検索",
                    onQueryChange = {
                        searchQuery = it
                        listState.requestScrollToItem(0)
                    }
                )

                if (displayedItems.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "「$searchQuery」に一致するポケモンが見つかりません。"
                            } else {
                                "このパーティにはまだポケモンが割り当てられていません。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(displayedItems, key = { idx, it -> "${it.id}_$idx" }) { index, item ->
                            val sp = item.species
                            SegmentedListItem(
                                onClick = { onSelect(item) },
                                shapes = ListItemDefaults.segmentedShapes(index = index, count = displayedItems.size),
                                colors = ListItemDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                leadingContent = {
                                    if (sp != null) {
                                        PokemonSpriteIcon(
                                            species = sp,
                                            isMegaEvolved = item.isMegaDefault || sp.isMega,
                                            size = 40.dp
                                        )
                                    }
                                },
                                supportingContent = {
                                    val spStr = "H${item.spread.hp} A${item.spread.atk} B${item.spread.def} C${item.spread.spa} D${item.spread.spd} S${item.spread.spe}"
                                    Text(
                                        text = "${item.nature.labelJa}・${item.itemNameJa ?: "道具なし"}・${item.abilityNameJa ?: "特性なし"}・$spStr",
                                        style = ExpressiveTextStyles.microNumeric,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                content = {
                                    Text(
                                        text = item.nickname.ifBlank { sp?.nameJa ?: item.speciesId },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
