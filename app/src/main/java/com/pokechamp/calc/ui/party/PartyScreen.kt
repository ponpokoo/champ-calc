package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.data.master.KanaSearchNormalizer
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun PartyScreen(
    state: PartyUiState,
    callbacks: PartyScreenCallbacks,
    openedPartyId: Long? = null,
    onOpenPartyDetail: (Long) -> Unit = { callbacks.onSelectParty(it) },
    onClosePartyDetail: () -> Unit = {},
    modifier: Modifier = Modifier,
    scrollToTopRequests: Flow<Unit> = emptyFlow(),
    bottomInset: Dp = 0.dp,
    onBoxSearchFocusChanged: (Boolean) -> Unit = {}
) {
    var showCreatePartyDialog by remember { mutableStateOf(false) }
    var editingPartyMeta by remember { mutableStateOf<PartyUiItem?>(null) }
    var pendingDeleteParty by remember { mutableStateOf<PartyUiItem?>(null) }
    var pendingDeletePokemon by remember { mutableStateOf<SavedPokemonUiItem?>(null) }
    var actionSlotIndex by remember { mutableStateOf<Int?>(null) }
    var swapSourceSlotIndex by remember { mutableStateOf<Int?>(null) }
    var boxSearchQuery by rememberSaveable { mutableStateOf("") }
    val partyListState = rememberLazyListState()
    val pokemonBoxListState = rememberLazyListState()
    val activeListState = when (state.activeSection) {
        PartySectionTab.PARTIES -> partyListState
        PartySectionTab.BOX -> pokemonBoxListState
    }
    LaunchedEffect(scrollToTopRequests, activeListState, openedPartyId) {
        if (openedPartyId == null) {
            scrollToTopRequests.collectLatest {
                if (activeListState.canScrollBackward) activeListState.animateScrollToItem(0)
            }
        }
    }

    val openedParty = remember(state.parties, openedPartyId) {
        openedPartyId?.let { id -> state.parties.firstOrNull { it.id == id } }
    }
    LaunchedEffect(openedPartyId, state.isLoading, openedParty) {
        if (openedPartyId != null && !state.isLoading && openedParty == null) {
            swapSourceSlotIndex = null
            onClosePartyDetail()
        }
    }

    if (openedParty != null) {
        PartyDetailScreenContent(
            party = openedParty,
            swapSourceSlotIndex = swapSourceSlotIndex,
            onBack = {
                swapSourceSlotIndex = null
                onClosePartyDetail()
            },
            onEditPartyMeta = { editingPartyMeta = openedParty },
            onDeleteParty = { pendingDeleteParty = openedParty },
            onCancelSwap = { swapSourceSlotIndex = null },
            onSwapSlots = callbacks::onSwapPartySlots,
            onClearSlot = { slotIndex -> callbacks.onAssignPokemonToSlot(slotIndex, null) },
            onSlotCardTap = { slot ->
                val swapFrom = swapSourceSlotIndex
                if (swapFrom != null) {
                    if (swapFrom != slot.slotIndex) {
                        callbacks.onSwapPartySlots(swapFrom, slot.slotIndex)
                    }
                    swapSourceSlotIndex = null
                } else if (slot.pokemon == null) {
                    callbacks.onOpenSlotPicker(slot.slotIndex)
                } else {
                    actionSlotIndex = slot.slotIndex
                }
            },
            onEditPokemon = callbacks::onOpenEditPokemon,
            onLoadToCalc = callbacks::onLoadToCalc,
            bottomInset = bottomInset,
            modifier = modifier
        )
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            // Shared 48dp Top Header: Title + Import / New Party (or Register Pokemon)
            AppTopHeaderBar {
                AutoShrinkSingleLineText(
                    text = "パーティ管理",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                if (state.activeSection == PartySectionTab.PARTIES) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SlimPillButton(
                            label = "インポート",
                            iconRes = R.drawable.ic_description,
                            iconSize = 14.dp,
                            horizontalPadding = 9.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClickLabel = "テキストからパーティをインポート",
                            onClick = {
                                swapSourceSlotIndex = null
                                callbacks.onOpenPartyImport()
                            }
                        )
                        SlimPillButton(
                            label = "新規",
                            iconRes = R.drawable.ic_add,
                            iconSize = 15.dp,
                            horizontalPadding = 9.dp,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClickLabel = "新規パーティを作成",
                            onClick = {
                                swapSourceSlotIndex = null
                                showCreatePartyDialog = true
                            }
                        )
                    }
                } else {
                    SlimPillButton(
                        label = "個体登録",
                        iconRes = R.drawable.ic_add,
                        iconSize = 15.dp,
                        horizontalPadding = 10.dp,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClickLabel = "新しいマイポケモンを登録",
                        onClick = {
                            swapSourceSlotIndex = null
                            callbacks.onOpenPokemonRegistration()
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Horizontal))
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveConnectedButtonGroup(
                    items = PartySectionTab.entries,
                    selectedItem = state.activeSection,
                    onSelect = { tab ->
                        swapSourceSlotIndex = null
                        callbacks.onSelectSection(tab)
                    },
                    labelProvider = { tab ->
                        when (tab) {
                            PartySectionTab.PARTIES -> "${tab.labelJa} (${state.parties.size})"
                            PartySectionTab.BOX -> "${tab.labelJa} (${state.savedPokemon.size})"
                        }
                    },
                    minHeight = 42.dp
                )

                if (state.isLoading) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = bottomInset + 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    when (state.activeSection) {
                        PartySectionTab.PARTIES -> {
                            PartyDeckListSection(
                                parties = state.parties,
                                listState = partyListState,
                                onOpenPartyDetail = { partyId ->
                                    swapSourceSlotIndex = null
                                    onOpenPartyDetail(partyId)
                                },
                                onCreatePartyClick = { showCreatePartyDialog = true },
                                onImportClick = callbacks::onOpenPartyImport,
                                onEditPartyMeta = { editingPartyMeta = it },
                                onDeleteParty = { pendingDeleteParty = it },
                                bottomInset = bottomInset + 8.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        PartySectionTab.BOX -> {
                            SavedPokemonBoxSection(
                                items = state.savedPokemon,
                                listState = pokemonBoxListState,
                                searchQuery = boxSearchQuery,
                                onSearchQueryChange = {
                                    boxSearchQuery = it
                                    pokemonBoxListState.requestScrollToItem(0)
                                },
                                onNewPokemon = { callbacks.onOpenPokemonRegistration() },
                                onEdit = callbacks::onOpenEditPokemon,
                                onDuplicate = { callbacks.onDuplicateSavedPokemon(it.id) },
                                onDelete = { pendingDeletePokemon = it },
                                onLoadToCalc = callbacks::onLoadToCalc,
                                bottomInset = bottomInset + 8.dp,
                                onSearchFocusChanged = onBoxSearchFocusChanged,
                                modifier = Modifier.weight(1f).imePadding()
                            )
                        }
                    }
                }
            }
        }
    }

    // Delete Saved Pokemon Confirmation Dialog
    val deleteTarget = pendingDeletePokemon
    if (deleteTarget != null) {
        val displayName = deleteTarget.nickname.ifBlank {
            deleteTarget.species?.nameJa ?: deleteTarget.speciesId
        }
        AlertDialog(
            onDismissRequest = { pendingDeletePokemon = null },
            title = { Text("マイポケモンを削除しますか？") },
            text = {
                Text("「${displayName}」を削除します。パーティに登録されている場合はスロットからも外れます。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeletePokemon = null
                        callbacks.onDeleteSavedPokemon(deleteTarget.id)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("削除", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePokemon = null }) {
                    Text("キャンセル")
                }
            }
        )
    }

    // Delete Party Confirmation Dialog
    val deletePartyTarget = pendingDeleteParty
    if (deletePartyTarget != null) {
        val otherPartyPokemonIds = remember(state.parties, deletePartyTarget.id) {
            state.parties
                .filter { it.id != deletePartyTarget.id }
                .flatMap { party -> party.slots.mapNotNull { it.pokemon?.id } }
                .toSet()
        }
        val exclusivePokemonCount = remember(deletePartyTarget.slots, otherPartyPokemonIds) {
            deletePartyTarget.slots
                .mapNotNull { it.pokemon?.id }
                .distinct()
                .count { it !in otherPartyPokemonIds }
        }
        var deleteExclusivePokemon by remember(deletePartyTarget.id) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { pendingDeleteParty = null },
            title = { Text("パーティを削除しますか？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (deleteExclusivePokemon && exclusivePokemonCount > 0) {
                            "「${deletePartyTarget.name}」と、このパーティ専用のマイポケモン${exclusivePokemonCount}体を削除します。"
                        } else {
                            "「${deletePartyTarget.name}」を削除します。登録済みのマイポケモン自体はマイポケモンBOXに残ります。"
                        }
                    )
                    if (exclusivePokemonCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .toggleable(
                                    value = deleteExclusivePokemon,
                                    role = Role.Checkbox,
                                    onValueChange = { deleteExclusivePokemon = it }
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = deleteExclusivePokemon,
                                onCheckedChange = null
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "このパーティ専用のマイポケモンも削除（${exclusivePokemonCount}体）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "他のパーティで使われている個体は残ります。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteParty = null
                        swapSourceSlotIndex = null
                        if (openedPartyId == deletePartyTarget.id) {
                            onClosePartyDetail()
                        }
                        callbacks.onDeleteParty(deletePartyTarget.id, deleteExclusivePokemon)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("削除", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteParty = null }) {
                    Text("キャンセル")
                }
            }
        )
    }

    // Create Party Dialog
    if (showCreatePartyDialog) {
        PartyMetaDialog(
            title = "新規マイパーティ",
            confirmLabel = "作成",
            initialName = "",
            initialFormatTag = "シングル",
            placeholderName = "例: マイパーティ ${state.parties.size + 1}",
            onConfirm = { name, format ->
                showCreatePartyDialog = false
                callbacks.onCreateParty(name, format)
            },
            onDismiss = { showCreatePartyDialog = false },
            onImport = {
                showCreatePartyDialog = false
                callbacks.onOpenPartyImport()
            }
        )
    }

    state.partyImport?.let { PartyImportDialog(it, callbacks) }

    // Edit Party Meta Dialog
    val editParty = editingPartyMeta
    if (editParty != null) {
        PartyMetaDialog(
            title = "パーティ設定を編集",
            confirmLabel = "更新",
            initialName = editParty.name,
            initialFormatTag = editParty.formatTag,
            placeholderName = editParty.name,
            onConfirm = { name, format ->
                editingPartyMeta = null
                callbacks.onUpdatePartyMeta(editParty.id, name, format)
            },
            onDismiss = { editingPartyMeta = null }
        )
    }

    // Occupied Slot Action Bottom Sheet
    val activeActionSlotIdx = actionSlotIndex
    val selectedParty = state.selectedParty
    if (activeActionSlotIdx != null && selectedParty != null) {
        val slotItem = selectedParty.slots.firstOrNull { it.slotIndex == activeActionSlotIdx }
        val pokemon = slotItem?.pokemon
        if (pokemon != null) {
            PartySlotActionSheet(
                slotIndex = activeActionSlotIdx,
                pokemon = pokemon,
                onEdit = {
                    actionSlotIndex = null
                    callbacks.onOpenEditPokemon(pokemon)
                },
                onChangePokemon = {
                    actionSlotIndex = null
                    callbacks.onOpenSlotPicker(activeActionSlotIdx)
                },
                onStartSwap = {
                    actionSlotIndex = null
                    swapSourceSlotIndex = activeActionSlotIdx
                },
                onClearSlot = {
                    actionSlotIndex = null
                    callbacks.onAssignPokemonToSlot(activeActionSlotIdx, null)
                },
                onLoadToCalc = { asAttacker ->
                    actionSlotIndex = null
                    callbacks.onLoadToCalc(pokemon, asAttacker)
                },
                onDismiss = { actionSlotIndex = null }
            )
        } else {
            actionSlotIndex = null
        }
    }

    // Slot Assignment Bottom Sheet
    val slotIdx = state.slotPickerSlotIndex
    if (slotIdx != null && selectedParty != null) {
        val currentSlotPokemonId = selectedParty.slots.firstOrNull { it.slotIndex == slotIdx }?.pokemon?.id
        val assignedSlotByPokemonId = remember(selectedParty) {
            selectedParty.slots.mapNotNull { slot ->
                slot.pokemon?.id?.let { id -> id to slot.slotIndex }
            }.toMap()
        }
        PartySlotAssignSheet(
            slotIndex = slotIdx,
            currentSlotPokemonId = currentSlotPokemonId,
            assignedSlotByPokemonId = assignedSlotByPokemonId,
            savedPokemon = state.savedPokemon,
            onAssign = { pokemonId ->
                callbacks.onAssignPokemonToSlot(slotIdx, pokemonId)
                callbacks.onDismissSlotPicker()
            },
            onCreateNewForSlot = {
                callbacks.onDismissSlotPicker()
                callbacks.onOpenPokemonRegistration(
                    assignToPartyId = selectedParty.id,
                    assignToSlotIndex = slotIdx
                )
            },
            onDismiss = callbacks::onDismissSlotPicker
        )
    }

    val catalog = state.catalog
    if (state.pokemonRegistration != null && catalog != null) {
        PokemonQuickPickerSheet(
            title = "登録するポケモンを選択",
            catalog = catalog,
            format = state.selectedPartyFormat,
            onSelect = callbacks::onSelectPokemonForRegistration,
            onDismiss = callbacks::onDismissPokemonRegistration
        )
    }

    // Full-Screen My Pokemon Editor Dialog
    val editor = state.editor
    if (editor != null && catalog != null) {
        MyPokemonEditorDialog(
            editor = editor,
            battleFormat = state.selectedPartyFormat,
            catalog = catalog,
            callbacks = callbacks
        )
    }
}

@Composable
private fun PartyGridSection(
    parties: List<PartyUiItem>,
    selectedParty: PartyUiItem?,
    swapSourceSlotIndex: Int?,
    onSelectParty: (Long) -> Unit,
    onCreatePartyClick: () -> Unit,
    onEditPartyMeta: (PartyUiItem) -> Unit,
    onDeleteParty: (PartyUiItem) -> Unit,
    onCancelSwap: () -> Unit,
    onSlotCardTap: (PartySlotUiItem) -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var partyMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (parties.isNotEmpty()) {
            // Party Selector Chips + Manage Button (Edit / Delete)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    parties.forEach { party ->
                        val selected = party.id == selectedParty?.id
                        ExpressiveMorphToggleChip(
                            label = "${party.name} ${party.filledCount}/6",
                            selected = selected,
                            onToggle = { onSelectParty(party.id) },
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.heightIn(min = 40.dp)
                        )
                    }
                }

                if (selectedParty != null) {
                    Box {
                        IconButton(
                            onClick = { partyMenuExpanded = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tune),
                                contentDescription = "選択中パーティの設定",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = partyMenuExpanded,
                            onDismissRequest = { partyMenuExpanded = false }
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
                                    partyMenuExpanded = false
                                    onEditPartyMeta(selectedParty)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "このパーティを削除",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete_outline),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    partyMenuExpanded = false
                                    onDeleteParty(selectedParty)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (selectedParty == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("マイパーティがまだありません", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "最大6体の構築を登録しておくと、ダメージ計算画面から1タップで呼び出せます。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onCreatePartyClick,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("最初のパーティを作成")
                    }
                }
            }
            return
        }

        // Swap Mode Instruction Banner
        if (swapSourceSlotIndex != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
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

        // 2x3 Expressive Party Grid with equal-height rows
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val slots = (0 until 6).map { idx ->
                selectedParty.slots.firstOrNull { it.slotIndex == idx }
                    ?: PartySlotUiItem(idx, null)
            }
            for (rowIndex in 0 until 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (colIndex in 0 until 2) {
                        val slot = slots[rowIndex * 2 + colIndex]
                        PartySlotCard(
                            slot = slot,
                            isSwapSource = swapSourceSlotIndex == slot.slotIndex,
                            isSwapModeActive = swapSourceSlotIndex != null,
                            onCardTap = { onSlotCardTap(slot) },
                            onLoadToCalc = onLoadToCalc,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PartySlotCard(
    slot: PartySlotUiItem,
    isSwapSource: Boolean,
    isSwapModeActive: Boolean,
    onCardTap: () -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val poke = slot.pokemon
    val species = poke?.species
    val sectionTones = LocalSectionToneScheme.current

    val borderColor = when {
        isSwapSource -> MaterialTheme.colorScheme.tertiary
        isSwapModeActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        poke != null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }
    val borderWidth = if (isSwapSource) 2.dp else 1.dp

    Surface(
        modifier = modifier
            .heightIn(min = 136.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onCardTap),
        shape = RoundedCornerShape(18.dp),
        color = when {
            isSwapSource -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
            poke != null -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(borderWidth, borderColor)
    ) {
        when {
            poke == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "スロット ${slot.slotIndex + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isSwapModeActive) "ここへ移動" else "+ ポケモンを設定",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            species == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = poke.nickname.ifBlank { poke.speciesId },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "種族データ不明（タップして変更）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            PokemonSpriteIcon(
                                species = species,
                                isMegaEvolved = poke.isMegaDefault || species.isMega,
                                size = 38.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = poke.nickname.ifBlank { species.nameJa },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TypePillBadge(type = species.primaryType.toVisualKey(), compact = true)
                                    val sec = species.secondaryType
                                    if (sec != null && sec != species.primaryType) {
                                        TypePillBadge(type = sec.toVisualKey(), compact = true)
                                    }
                                }
                            }
                        }

                        // Item + Nature
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!poke.itemId.isNullOrBlank()) {
                                ItemSpriteIcon(
                                    itemId = poke.itemId,
                                    category = poke.itemCategory,
                                    size = 14.dp
                                )
                            }
                            Text(
                                text = "${poke.itemNameJa ?: "道具なし"}・${poke.nature.labelJa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Ability + Compact SP spread
                        Text(
                            text = poke.abilityNameJa ?: "特性なし",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatCompactSp(poke),
                            style = ExpressiveTextStyles.microNumeric,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Full 4-move 2x2 mini grid with type dots
                        if (poke.moves.isNotEmpty()) {
                            PartyMoveMiniGrid(moves = poke.moves)
                        }
                    }

                    // Bottom slim Attack / Defense row (transparent vertical padding absorbs card bottom spacing)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isSwapModeActive) { onLoadToCalc(poke, true) },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = sectionTones.attack.headerContainer,
                                    contentColor = sectionTones.attack.headerOnContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AutoShrinkSingleLineText(
                                            text = "攻撃へ",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = sectionTones.attack.headerOnContainer
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isSwapModeActive) { onLoadToCalc(poke, false) },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = sectionTones.defense.headerContainer,
                                    contentColor = sectionTones.defense.headerOnContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AutoShrinkSingleLineText(
                                            text = "防御へ",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = sectionTones.defense.headerOnContainer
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
internal fun PartyMoveMiniGrid(
    moves: List<MoveData>,
    modifier: Modifier = Modifier
) {
    val visibleMoves = moves.take(4)
    val rows = visibleMoves.chunked(2)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        rows.forEach { rowMoves ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rowMoves.forEach { move ->
                    PartyMoveChip(
                        move = move,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowMoves.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun PartyMoveChip(
    move: MoveData,
    modifier: Modifier = Modifier
) {
    val typeColors = LocalTypeColorScheme.current
    val dotColor = typeColors[move.type.toVisualKey()].accent
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = move.nameJa,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedPokemonBoxSection(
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

@Composable
private fun PartyMetaDialog(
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
private fun PartySlotActionSheet(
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
private fun PartySlotAssignSheet(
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

@Composable
internal fun PartyInlineSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onInputFocusChanged: ((Boolean) -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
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
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().then(
                        if (onInputFocusChanged == null) Modifier
                        else Modifier.onFocusChanged { onInputFocusChanged(it.isFocused) }
                    )
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .size(40.dp)
                        .semantics { contentDescription = "検索文字をクリア" }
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

internal fun filterSavedPokemon(
    items: List<SavedPokemonUiItem>,
    query: String
): List<SavedPokemonUiItem> {
    val tokens = KanaSearchNormalizer.tokenize(query)
    if (tokens.isEmpty()) return items
    return items.filter { item ->
        val sp = item.species
        val primary = KanaSearchNormalizer.normalize(item.nickname.ifBlank { sp?.nameJa ?: item.speciesId })
        val keys = buildList {
            if (sp != null) {
                add(KanaSearchNormalizer.normalize(sp.nameJa))
                add(KanaSearchNormalizer.normalize(sp.nameEn))
                sp.searchKeys.forEach { add(KanaSearchNormalizer.normalize(it)) }
            }
            item.itemNameJa?.let { add(KanaSearchNormalizer.normalize(it)) }
            item.abilityNameJa?.let { add(KanaSearchNormalizer.normalize(it)) }
            add(KanaSearchNormalizer.normalize(item.nature.labelJa))
        }
        KanaSearchNormalizer.matchScore(tokens, primary, keys) != null
    }
}

internal fun formatCompactSp(poke: SavedPokemonUiItem): String =
    buildList {
        if (poke.spread.hp > 0) add("H${poke.spread.hp}")
        if (poke.spread.atk > 0) add("A${poke.spread.atk}")
        if (poke.spread.def > 0) add("B${poke.spread.def}")
        if (poke.spread.spa > 0) add("C${poke.spread.spa}")
        if (poke.spread.spd > 0) add("D${poke.spread.spd}")
        if (poke.spread.spe > 0) add("S${poke.spread.spe}")
    }.joinToString(" ").ifBlank { "SP無振り" }
