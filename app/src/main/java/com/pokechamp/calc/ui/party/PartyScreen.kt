package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.theme.ChampUiTokens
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
                            border = ChampUiTokens.subtleBorder(),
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
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
                    .padding(start = ChampUiTokens.ListScreenHorizontalPadding, end = ChampUiTokens.ListScreenHorizontalPadding, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(ChampUiTokens.CardSpacing)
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
                    minHeight = 40.dp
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
