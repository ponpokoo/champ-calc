package com.pokechamp.calc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.data.master.KanaSearchNormalizer
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.ui.theme.ExpressiveSegmentedShapes
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey

@Immutable
data class QuickPickerEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val primaryType: PokemonType? = null,
    val secondaryType: PokemonType? = null,
    val isMega: Boolean = false,
    val trailingBadge: String? = null,
    val searchTokens: List<String> = emptyList()
)

private fun normalizeJaSearch(input: String): String =
    KanaSearchNormalizer.normalize(input)

/**
 * Slim 40dp pill search bar using BasicTextField with NO inner placeholder text.
 */
@Composable
private fun CompactPillSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = "検索",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "クリア",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PokemonQuickPickerSheet(
    title: String,
    speciesList: List<PokemonSpecies>,
    recentIds: List<String> = emptyList(),
    onSelect: (PokemonSpecies) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<PokemonType?>(null) }

    val filtered = remember(speciesList, query, selectedType, recentIds) {
        val norm = normalizeJaSearch(query)
        val base = speciesList.filter { sp ->
            val typeOk = selectedType == null || selectedType in sp.types
            val queryOk = norm.isBlank() ||
                normalizeJaSearch(sp.nameJa).contains(norm) ||
                sp.nameEn.lowercase().contains(norm) ||
                sp.searchKeys.any { normalizeJaSearch(it).contains(norm) }
            typeOk && queryOk
        }
        if (norm.isBlank() && selectedType == null && recentIds.isNotEmpty()) {
            val recentMap = recentIds.withIndex().associate { it.value to it.index }
            base.sortedWith(
                compareBy<PokemonSpecies>(
                    { recentMap[it.id] ?: Int.MAX_VALUE },
                    { it.metaRankSingle ?: 999 },
                    { it.dexNumber }
                )
            )
        } else {
            base.sortedWith(compareBy({ it.metaRankSingle ?: 999 }, { it.dexNumber }))
        }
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
                .fillMaxHeight(0.84f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            CompactPillSearchBar(
                query = query,
                onQueryChange = { query = it }
            )

            TypeFilterRow(
                selectedType = selectedType,
                onSelectType = { selectedType = if (selectedType == it) null else it }
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, sp ->
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(index, filtered.size)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable {
                                onSelect(sp)
                                onDismiss()
                            },
                        shape = shape,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PokemonSpriteIcon(
                                species = sp,
                                isMegaEvolved = sp.isMega,
                                size = 40.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = sp.nameJa,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (sp.megaForms.isNotEmpty() && !sp.isMega) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = "メガ可",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                val bs = sp.baseStats
                                Text(
                                    text = "H${bs.hp} A${bs.atk} B${bs.def} C${bs.spa} D${bs.spd} S${bs.spe}",
                                    style = ExpressiveTextStyles.microNumeric,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DualTypeRow(
                                primaryType = sp.primaryType.toVisualKey(),
                                secondaryType = sp.secondaryType?.toVisualKey(),
                                compact = true
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveQuickPickerSheet(
    title: String = "技を選択",
    moves: List<MoveData>,
    recommendedIds: List<String> = emptyList(),
    onSelect: (MoveData) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<PokemonType?>(null) }

    val filtered = remember(moves, query, selectedType, recommendedIds) {
        val norm = normalizeJaSearch(query)
        val recRank = recommendedIds.withIndex().associate { it.value to it.index }
        moves.filter { m ->
            val typeOk = selectedType == null || m.type == selectedType
            val queryOk = norm.isBlank() ||
                normalizeJaSearch(m.nameJa).contains(norm) ||
                m.nameEn.lowercase().contains(norm) ||
                m.searchKeys.any { normalizeJaSearch(it).contains(norm) }
            typeOk && queryOk
        }.sortedWith(
            compareBy<MoveData>(
                { recRank[it.id] ?: Int.MAX_VALUE },
                { -it.basePower },
                { it.nameJa }
            )
        )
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
                .fillMaxHeight(0.84f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            CompactPillSearchBar(
                query = query,
                onQueryChange = { query = it }
            )

            TypeFilterRow(
                selectedType = selectedType,
                onSelectType = { selectedType = if (selectedType == it) null else it }
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, move ->
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(index, filtered.size)
                    val isRec = move.id in recommendedIds
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable {
                                onSelect(move)
                                onDismiss()
                            },
                        shape = shape,
                        color = if (isRec && query.isBlank()) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TypePillBadge(type = move.type.toVisualKey(), compact = false)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = move.nameJa,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (move.isSpread) {
                                        MiniTag("範囲")
                                    }
                                    if (move.isSpeedDependent) {
                                        MiniTag("S依存")
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(move.category.labelJa)
                                        append(" / 威力 ")
                                        append(if (move.basePower > 0) move.basePower else "変動")
                                        if (move.priority != 0) {
                                            append(" / 優先度 ")
                                            append(if (move.priority > 0) "+${move.priority}" else "${move.priority}")
                                        }
                                        if (!move.championsNoteJa.isNullOrBlank()) {
                                            append(" ・")
                                            append(move.championsNoteJa)
                                        }
                                    },
                                    style = ExpressiveTextStyles.microNumeric,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = move.category.labelJa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when (move.category) {
                                    MoveCategory.PHYSICAL -> MaterialTheme.colorScheme.tertiary
                                    MoveCategory.SPECIAL -> MaterialTheme.colorScheme.primary
                                    MoveCategory.STATUS -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbilityQuickPickerSheet(
    title: String = "特性を選択",
    abilities: List<AbilityData>,
    speciesAbilityIds: List<String>,
    onSelect: (AbilityData?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(abilities, query, speciesAbilityIds) {
        val norm = normalizeJaSearch(query)
        abilities.filter { ab ->
            norm.isBlank() ||
                normalizeJaSearch(ab.nameJa).contains(norm) ||
                ab.nameEn.lowercase().contains(norm) ||
                ab.searchKeys.any { normalizeJaSearch(it).contains(norm) }
        }.sortedWith(
            compareBy<AbilityData>(
                { if (it.id in speciesAbilityIds) 0 else 1 },
                { it.nameJa }
            )
        )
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
                .fillMaxHeight(0.75f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            CompactPillSearchBar(
                query = query,
                onQueryChange = { query = it }
            )

            // Always-visible fixed button directly below search bar (never hidden by scroll/filter)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onSelect(null)
                        onDismiss()
                    },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "特性なしにする",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, ab ->
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(index, filtered.size)
                    val isNative = ab.id in speciesAbilityIds
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable {
                                onSelect(ab)
                                onDismiss()
                            },
                        shape = shape,
                        color = if (isNative) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = ab.nameJa, style = MaterialTheme.typography.titleMedium)
                                if (isNative) MiniTag("固有")
                                if (ab.introducedInChampions) MiniTag("Champions新")
                            }
                            if (ab.shortDescJa.isNotBlank()) {
                                Text(
                                    text = ab.shortDescJa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemQuickPickerSheet(
    title: String = "持ち物を選択",
    items: List<ItemData>,
    onSelect: (ItemData?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) {
        val norm = normalizeJaSearch(query)
        items.filter { item ->
            norm.isBlank() ||
                normalizeJaSearch(item.nameJa).contains(norm) ||
                item.nameEn.lowercase().contains(norm) ||
                item.searchKeys.any { normalizeJaSearch(it).contains(norm) }
        }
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
                .fillMaxHeight(0.75f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            CompactPillSearchBar(
                query = query,
                onQueryChange = { query = it }
            )

            // Always-visible fixed button directly below search bar (never hidden by scroll/filter)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onSelect(null)
                        onDismiss()
                    },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "持ち物なしにする",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, item ->
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(index, filtered.size)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable {
                                onSelect(item)
                                onDismiss()
                            },
                        shape = shape,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ItemSpriteIcon(
                                itemId = item.id,
                                category = item.category,
                                size = 28.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(text = item.nameJa, style = MaterialTheme.typography.titleMedium)
                                    if (item.unlockedInReg == "M-D") MiniTag("M-D解禁")
                                }
                                if (item.shortDescJa.isNotBlank()) {
                                    Text(
                                        text = item.shortDescJa,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun TypeFilterRow(
    selectedType: PokemonType?,
    onSelectType: (PokemonType) -> Unit
) {
    val palette = LocalTypeColorScheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PokemonType.entries.forEach { type ->
            val vis = type.toVisualKey()
            val accent = palette[vis]
            val selected = selectedType == type
            Surface(
                shape = if (selected) RoundedCornerShape(8.dp) else CircleShape,
                color = if (selected) accent.accent else accent.container,
                contentColor = if (selected) MaterialTheme.colorScheme.surface else accent.onContainer,
                modifier = Modifier
                    .clip(if (selected) RoundedCornerShape(8.dp) else CircleShape)
                    .clickable { onSelectType(type) }
            ) {
                Text(
                    text = type.labelJa,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniTag(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}
