package com.pokechamp.calc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.data.master.KanaSearchNormalizer
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.BattleFormat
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

@Composable
private fun pickerSheetInsets(): WindowInsets =
    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        .union(WindowInsets.ime.only(WindowInsetsSides.Bottom))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.EdgeToEdgePickerList(listState: LazyListState, content: LazyListScope.() -> Unit) {
    // The sheet already moves its content above the keyboard. Keep the rest of the bottom inset scrollable.
    val bottomInset = edgeToEdgeSystemInsets.exclude(WindowInsets.ime)
        .asPaddingValues().calculateBottomPadding()
    Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.matchParentSize(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            contentPadding = PaddingValues(bottom = 24.dp + bottomInset),
            content = content
        )
        Spacer(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.tappableElement)
                .background(BottomSheetDefaults.ContainerColor)
        )
    }
}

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
    catalog: MasterDataSnapshot,
    recentIds: List<String> = emptyList(),
    format: BattleFormat = BattleFormat.SINGLES,
    onSelect: (PokemonSpecies) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var selectedType by remember { mutableStateOf<PokemonType?>(null) }

    val searchIndex = catalog.pokemonSearchIndex
    val sections = remember(searchIndex, query, selectedType, recentIds, format) {
        pokemonPickerSections(searchIndex, query, selectedType, recentIds, format)
    }
    val filtered = remember(sections) { sections.recent + sections.catalog }
    val recentCount = sections.recent.size
    val typeBadgeWidth = rememberCompactTypePillBadgeWidth()

    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { pickerSheetInsets() }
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
                onQueryChange = {
                    query = it
                    listState.requestScrollToItem(0)
                }
            )

            TypeFilterRow(
                types = PokemonType.entries,
                selectedType = selectedType,
                onSelectType = { selectedType = if (selectedType == it) null else it }
            )

            EdgeToEdgePickerList(listState) {
                if (recentCount > 0) {
                    item(key = "picker:recent-heading") {
                        Text(
                            text = "最近選んだポケモン",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp).semantics { heading() }
                        )
                    }
                }
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, sp ->
                    val inRecent = index < recentCount
                    val sectionIndex = if (inRecent) index else index - recentCount
                    val sectionSize = if (inRecent) recentCount else sections.catalog.size
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(sectionIndex, sectionSize)
                    Column {
                        if (recentCount > 0 && index == recentCount) {
                            Text(
                                text = "ポケモン一覧",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp).semantics { heading() }
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .clickable { onSelect(sp) },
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
                                    size = 48.dp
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
                                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                                            ) {
                                                Text(
                                                    text = "メガ可",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    TypePillBadge(
                                        type = sp.primaryType.toVisualKey(),
                                        compact = true,
                                        modifier = Modifier.width(typeBadgeWidth)
                                    )
                                    val secondary = sp.secondaryType
                                    if (secondary != null && secondary != sp.primaryType) {
                                        TypePillBadge(
                                            type = secondary.toVisualKey(),
                                            compact = true,
                                            modifier = Modifier.width(typeBadgeWidth)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveQuickPickerSheet(
    title: String = "技を選択",
    catalog: MasterDataSnapshot,
    species: PokemonSpecies? = null,
    format: BattleFormat = BattleFormat.SINGLES,
    prioritizeDamaging: Boolean = true,
    recommendedIds: List<String> = emptyList(),
    initialLearnableOnly: Boolean = false,
    damageCalculableOnly: Boolean = false,
    onSelect: (MoveData) -> Unit,
    onDismiss: () -> Unit
) {
    val learnedIds = species?.learnableMoveIdSet.orEmpty()
    val speciesTypes = species?.types.orEmpty()
    val searchIndex = catalog.moveSearchIndex
    val options = remember(searchIndex, learnedIds, damageCalculableOnly, speciesTypes) {
        searchIndex.filterOptions(learnedIds, damageCalculableOnly, speciesTypes)
    }
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var selectedType by remember(species?.id) { mutableStateOf<PokemonType?>(null) }
    var learnableOnly by remember(species?.id, options.hasLearnableMoves, initialLearnableOnly) {
        mutableStateOf(options.startLearnableOnly(initialLearnableOnly))
    }

    val usageMap = species?.moveUsageFor(format).orEmpty()
    val typeBadgeWidth = rememberFullTypePillBadgeWidth()
    val visibleTypes = options.typesFor(learnableOnly)
    val effectiveType = options.selectedTypeFor(selectedType, learnableOnly)
    val filtered = remember(
        searchIndex, query, effectiveType, learnableOnly, species, format, prioritizeDamaging, recommendedIds, damageCalculableOnly
    ) {
        searchIndex.search(query, recommendedIds, effectiveType, species, format, learnableOnly, prioritizeDamaging, damageCalculableOnly)
    }

    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { pickerSheetInsets() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (species != null && options.hasLearnableMoves) {
                        Text(
                            text = if (learnableOnly) {
                                "${species.nameJa}の習得技"
                            } else {
                                "${species.nameJa}の習得技を優先"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (options.hasLearnableMoves) {
                    FilterChip(
                        selected = learnableOnly,
                        onClick = {
                            val next = !learnableOnly
                            selectedType = options.selectedTypeFor(effectiveType, next)
                            learnableOnly = next
                        },
                        label = { Text("習得技のみ (${options.learnableCount})") }
                    )
                }
            }

            CompactPillSearchBar(
                query = query,
                onQueryChange = {
                    query = it
                    listState.requestScrollToItem(0)
                }
            )

            TypeFilterRow(
                types = visibleTypes,
                selectedType = effectiveType,
                onSelectType = { selectedType = if (effectiveType == it) null else it }
            )

            EdgeToEdgePickerList(listState) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, move ->
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(index, filtered.size)
                    val isLearnable = learnedIds.isEmpty() || move.id in learnedIds
                    val usagePct = usageMap[move.id]
                    val isPopular = isLearnable && ((move.id in recommendedIds) || (usagePct != null && usagePct >= 10.0))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable {
                                onSelect(move)
                                onDismiss()
                            },
                        shape = shape,
                        color = when {
                            !isLearnable -> MaterialTheme.colorScheme.surfaceContainerLowest
                            isPopular && query.isBlank() -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TypePillBadge(
                                type = move.type.toVisualKey(),
                                modifier = Modifier.width(typeBadgeWidth)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = move.nameJa,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isLearnable) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!isLearnable) {
                                        UnlearnedTag()
                                    }
                                    if (move.isSpread) {
                                        MiniTag("範囲")
                                    }
                                    if (move.isSpeedDependent) {
                                        MiniTag("S依存")
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append("威力 ")
                                        append(if (move.basePower > 0) move.basePower else "変動")
                                        if (move.priority != 0) {
                                            append(" / 優先度 ")
                                            append(if (move.priority > 0) "+${move.priority}" else "${move.priority}")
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    val listState = rememberLazyListState()
    val noneAbility = remember(abilities) { abilities.firstOrNull { it.id == "none" } }
    val norm = normalizeJaSearch(query)
    val matchesNone = remember(noneAbility, norm) {
        val noneLabel = noneAbility?.nameJa ?: "特性なし"
        norm.isBlank() ||
            normalizeJaSearch(noneLabel).contains(norm) ||
            (noneAbility?.nameEn?.lowercase()?.contains(norm) == true) ||
            (noneAbility?.searchKeys?.any { normalizeJaSearch(it).contains(norm) } == true) ||
            "none".contains(norm)
    }
    val filtered = remember(abilities, norm, speciesAbilityIds) {
        val rankMap = speciesAbilityIds.withIndex().associate { (idx, id) -> id to idx }
        abilities.filter { ab ->
            ab.id != "none" && (
                norm.isBlank() ||
                    normalizeJaSearch(ab.nameJa).contains(norm) ||
                    ab.nameEn.lowercase().contains(norm) ||
                    ab.searchKeys.any { normalizeJaSearch(it).contains(norm) }
                )
        }.sortedWith(
            compareBy<AbilityData>(
                { if (it.id in rankMap) 0 else 1 },
                { rankMap[it.id] ?: Int.MAX_VALUE },
                { it.nameJa }
            )
        )
    }
    val listEntries: List<AbilityData?> = remember(filtered, matchesNone) {
        if (matchesNone) listOf<AbilityData?>(null) + filtered else filtered
    }

    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { pickerSheetInsets() }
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
                onQueryChange = {
                    query = it
                    listState.requestScrollToItem(0)
                }
            )

            EdgeToEdgePickerList(listState) {
                itemsIndexed(listEntries, key = { _, it -> it?.id ?: "__none_ability__" }) { index, ab ->
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(index, listEntries.size)
                    if (ab == null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .clickable {
                                    onSelect(null)
                                    onDismiss()
                                },
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = noneAbility?.nameJa ?: "特性なし",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = noneAbility?.shortDescJa?.ifBlank { "ダメージ計算に影響する特性なし" }
                                        ?: "ダメージ計算に影響する特性なし",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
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
}

private val ITEM_PICKER_DAMAGE_ORDER: List<String> = listOf(
    BattleIds.CHOICE_BAND,
    BattleIds.CHOICE_SPECS,
    BattleIds.LIFE_ORB,
    BattleIds.ASSAULT_VEST,
    BattleIds.GENERIC_TYPE_BOOST_ITEM,
    BattleIds.EXPERT_BELT,
    BattleIds.GENERIC_TYPE_RESIST_BERRY,
    BattleIds.MUSCLE_BAND,
    BattleIds.WISE_GLASSES,
    BattleIds.NORMAL_GEM,
    BattleIds.LIGHT_BALL,
    BattleIds.UTILITY_UMBRELLA
)

private val ITEM_PICKER_MEGA_ORDER: List<String> = listOf(
    BattleIds.MEGA_STONE_COMPATIBLE,
    BattleIds.MEGA_STONE_INCOMPATIBLE
)

private val ITEM_PICKER_SURVIVAL_UTILITY_ORDER: List<String> = listOf(
    BattleIds.FOCUS_SASH,
    BattleIds.SITRUS_BERRY,
    BattleIds.ORAN_BERRY,
    BattleIds.CHOICE_SCARF,
    BattleIds.AIR_BALLOON,
    BattleIds.IRON_BALL
)

private val ITEM_PICKER_PRIORITY_DEFAULT: Map<String, Int> =
    (ITEM_PICKER_DAMAGE_ORDER + ITEM_PICKER_MEGA_ORDER + ITEM_PICKER_SURVIVAL_UTILITY_ORDER)
        .withIndex()
        .associate { (idx, id) -> id to idx }

private val ITEM_PICKER_PRIORITY_MEGA: Map<String, Int> =
    (listOf(BattleIds.MEGA_STONE_COMPATIBLE) +
        ITEM_PICKER_DAMAGE_ORDER +
        listOf(BattleIds.MEGA_STONE_INCOMPATIBLE) +
        ITEM_PICKER_SURVIVAL_UTILITY_ORDER)
        .withIndex()
        .associate { (idx, id) -> id to idx }

internal fun filterAndSortPickerItems(
    items: List<ItemData>,
    query: String = "",
    compatibleMegaStoneIds: Set<String> = emptySet(),
    showConcreteTypeBoostItems: Boolean = false
): List<ItemData> {
    val norm = normalizeJaSearch(query)
    val priorityMap = if (compatibleMegaStoneIds.isNotEmpty()) ITEM_PICKER_PRIORITY_MEGA else ITEM_PICKER_PRIORITY_DEFAULT
    val consolidated = items.filter { item ->
        if (item.id == "none" || item.id == BattleIds.UNSPECIFIED_REMOVABLE_ITEM) return@filter false
        if (item.category == ItemCategory.MEGA_STONE &&
            item.id !in compatibleMegaStoneIds &&
            item.id != BattleIds.MEGA_STONE_INCOMPATIBLE
        ) return@filter false
        // Hide individual 18 type-resist berries; show unified 半減きのみ
        if (item.category == ItemCategory.TYPE_RESIST_BERRY &&
            item.id != BattleIds.GENERIC_TYPE_RESIST_BERRY
        ) return@filter false
        // Hide individual 18 1.2x type-boost items; show unified タイプ強化（1.2倍）
        if (showConcreteTypeBoostItems && item.id == BattleIds.GENERIC_TYPE_BOOST_ITEM) return@filter false
        if (item.category == ItemCategory.POWER_BOOST &&
            item.targetType != null &&
            !showConcreteTypeBoostItems &&
            item.id != BattleIds.NORMAL_GEM &&
            item.id != BattleIds.GENERIC_TYPE_BOOST_ITEM
        ) return@filter false
        true
    }
    val matchesMegaStone = normalizeJaSearch("メガストーン").contains(norm)
    return consolidated.filter { item ->
        norm.isBlank() ||
            (matchesMegaStone && item.id in compatibleMegaStoneIds) ||
            normalizeJaSearch(item.nameJa).contains(norm) ||
            item.nameEn.lowercase().contains(norm) ||
            item.searchKeys.any { normalizeJaSearch(it).contains(norm) }
    }.sortedWith(
        compareBy<ItemData>(
            { item -> if (item.id in compatibleMegaStoneIds) 0 else priorityMap[item.id] ?: Int.MAX_VALUE },
            { item -> normalizeJaSearch(item.nameJa) },
            { item -> item.nameJa }
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemQuickPickerSheet(
    title: String = "持ち物を選択",
    items: List<ItemData>,
    compatibleMegaStoneIds: Set<String>,
    onSelect: (ItemData?) -> Unit,
    onDismiss: () -> Unit,
    showConcreteTypeBoostItems: Boolean = false
) {
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val norm = normalizeJaSearch(query)
    val matchesNone = remember(norm) {
        norm.isBlank() ||
            normalizeJaSearch("道具なし").contains(norm) ||
            "none".contains(norm)
    }
    val filtered = remember(items, query, compatibleMegaStoneIds, showConcreteTypeBoostItems) {
        filterAndSortPickerItems(
            items = items,
            query = query,
            compatibleMegaStoneIds = compatibleMegaStoneIds,
            showConcreteTypeBoostItems = showConcreteTypeBoostItems
        )
    }
    val listEntries: List<ItemData?> = remember(filtered, matchesNone) {
        if (matchesNone) listOf<ItemData?>(null) + filtered else filtered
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
                onQueryChange = {
                    query = it
                    listState.requestScrollToItem(0)
                }
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(listEntries, key = { _, it -> it?.id ?: "__none_item__" }) { index, item ->
                    val shape = ExpressiveSegmentedShapes.verticalItemShape(index, listEntries.size)
                    if (item == null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .clickable {
                                    onSelect(null)
                                    onDismiss()
                                },
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "道具なし",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "ダメージ計算に影響する道具なし",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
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
                                    Text(text = item.nameJa, style = MaterialTheme.typography.titleMedium)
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
}

@Composable
private fun TypeFilterRow(
    types: List<PokemonType>,
    selectedType: PokemonType?,
    onSelectType: (PokemonType) -> Unit
) {
    val palette = LocalTypeColorScheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        types.forEach { type ->
            val vis = type.toVisualKey()
            val accent = palette[vis]
            val isSelected = selectedType == type
            val chipShape = if (isSelected) RoundedCornerShape(10.dp) else CircleShape
            Surface(
                onClick = { onSelectType(type) },
                shape = chipShape,
                color = if (isSelected) accent.accent else accent.container,
                contentColor = if (isSelected) MaterialTheme.colorScheme.surface else accent.onContainer,
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .widthIn(min = 56.dp)
                    .semantics { selected = isSelected }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = type.labelJa,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlearnedTag() {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = "習得外",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun MiniTag(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}
