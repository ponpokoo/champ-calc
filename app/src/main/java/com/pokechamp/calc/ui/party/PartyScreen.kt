package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.data.master.KanaSearchNormalizer
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.toVisualKey

@Composable
fun PartyScreen(
    state: PartyUiState,
    callbacks: PartyScreenCallbacks,
    onBackToCalc: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatePartyDialog by remember { mutableStateOf(false) }
    var editingPartyMeta by remember { mutableStateOf<PartyUiItem?>(null) }
    var pendingDeleteParty by remember { mutableStateOf<PartyUiItem?>(null) }
    var pendingDeletePokemon by remember { mutableStateOf<SavedPokemonUiItem?>(null) }
    var actionSlotIndex by remember { mutableStateOf<Int?>(null) }
    var swapSourceSlotIndex by remember { mutableStateOf<Int?>(null) }
    var boxSearchQuery by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header: ← 計算 + Title + Section Primary CTA (single non-duplicated CTA)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBackToCalc)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AutoShrinkSingleLineText(
                            text = "← 計算",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                AutoShrinkSingleLineText(
                    text = "パーティ管理",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
            }

            FilledTonalButton(
                onClick = {
                    swapSourceSlotIndex = null
                    if (state.activeSection == PartySectionTab.PARTIES) {
                        showCreatePartyDialog = true
                    } else {
                        callbacks.onOpenNewPokemonEditor()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(4.dp))
                AutoShrinkSingleLineText(
                    text = if (state.activeSection == PartySectionTab.PARTIES) "新規パーティ" else "個体登録",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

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
            minHeight = 48.dp
        )

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            when (state.activeSection) {
                PartySectionTab.PARTIES -> {
                    PartyGridSection(
                        parties = state.parties,
                        selectedParty = state.selectedParty,
                        swapSourceSlotIndex = swapSourceSlotIndex,
                        onSelectParty = { partyId ->
                            swapSourceSlotIndex = null
                            callbacks.onSelectParty(partyId)
                        },
                        onCreatePartyClick = { showCreatePartyDialog = true },
                        onEditPartyMeta = { editingPartyMeta = it },
                        onDeleteParty = { pendingDeleteParty = it },
                        onCancelSwap = { swapSourceSlotIndex = null },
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
                        onLoadToCalc = callbacks::onLoadToCalc,
                        modifier = Modifier.weight(1f)
                    )
                }

                PartySectionTab.BOX -> {
                    SavedPokemonBoxSection(
                        items = state.savedPokemon,
                        searchQuery = boxSearchQuery,
                        onSearchQueryChange = { boxSearchQuery = it },
                        onNewPokemon = { callbacks.onOpenNewPokemonEditor() },
                        onEdit = callbacks::onOpenEditPokemon,
                        onDuplicate = { callbacks.onDuplicateSavedPokemon(it.id) },
                        onDelete = { pendingDeletePokemon = it },
                        onLoadToCalc = callbacks::onLoadToCalc,
                        modifier = Modifier.weight(1f)
                    )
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
                Button(
                    onClick = {
                        pendingDeletePokemon = null
                        callbacks.onDeleteSavedPokemon(deleteTarget.id)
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
                TextButton(onClick = { pendingDeletePokemon = null }) {
                    Text("キャンセル")
                }
            }
        )
    }

    // Delete Party Confirmation Dialog
    val deletePartyTarget = pendingDeleteParty
    if (deletePartyTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteParty = null },
            title = { Text("パーティを削除しますか？") },
            text = {
                Text("「${deletePartyTarget.name}」を削除します。登録済みのマイポケモン自体はマイポケモンBOXに残ります。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteParty = null
                        swapSourceSlotIndex = null
                        callbacks.onDeleteParty(deletePartyTarget.id)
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
            onDismiss = { showCreatePartyDialog = false }
        )
    }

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
                callbacks.onOpenNewPokemonEditor(
                    assignToPartyId = selectedParty.id,
                    assignToSlotIndex = slotIdx
                )
            },
            onDismiss = callbacks::onDismissSlotPicker
        )
    }

    // Full-Screen My Pokemon Editor Dialog
    val editor = state.editor
    if (editor != null) {
        MyPokemonEditorDialog(
            editor = editor,
            battleFormat = state.selectedPartyFormat,
            allSpecies = state.allSpecies,
            allMoves = state.allMoves,
            allAbilities = state.allAbilities,
            allItems = state.allItems,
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
                            label = "${party.name} (${party.formatTag} ${party.filledCount}/6)",
                            selected = selected,
                            onToggle = { onSelectParty(party.id) },
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.heightIn(min = 44.dp)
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
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PokemonSpriteIcon(
                                species = species,
                                isMegaEvolved = poke.isMegaDefault || species.isMega,
                                size = 40.dp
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

                        // Item + Nature + Ability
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
                                text = "${poke.itemNameJa ?: "道具なし"} / ${poke.nature.labelJa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = "特性: ${poke.abilityNameJa ?: "特性なし"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Compact SP spread tag
                        Text(
                            text = formatCompactSp(poke),
                            style = ExpressiveTextStyles.microNumeric,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Saved 4-move preview
                        if (poke.moves.isNotEmpty()) {
                            Text(
                                text = poke.moves.joinToString("・") { it.nameJa },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // 2 spacious Attack / Defense load buttons using LocalSectionToneScheme
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isSwapModeActive) { onLoadToCalc(poke, true) },
                            shape = RoundedCornerShape(12.dp),
                            color = sectionTones.attack.headerContainer,
                            contentColor = sectionTones.attack.headerOnContainer
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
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
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isSwapModeActive) { onLoadToCalc(poke, false) },
                            shape = RoundedCornerShape(12.dp),
                            color = sectionTones.defense.headerContainer,
                            contentColor = sectionTones.defense.headerOnContainer
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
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

@Composable
private fun SavedPokemonBoxSection(
    items: List<SavedPokemonUiItem>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNewPokemon: () -> Unit,
    onEdit: (SavedPokemonUiItem) -> Unit,
    onDuplicate: (SavedPokemonUiItem) -> Unit,
    onDelete: (SavedPokemonUiItem) -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val sectionTones = LocalSectionToneScheme.current
    val filtered = remember(items, searchQuery) {
        filterSavedPokemon(items, searchQuery)
    }

    if (items.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PartyInlineSearchBar(
            query = searchQuery,
            placeholder = "名前・種族・特性・道具で検索",
            onQueryChange = onSearchQueryChange
        )

        if (filtered.isEmpty()) {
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
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { _, item ->
                    val sp = item.species
                    var menuExpanded by remember(item.id) { mutableStateOf(false) }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onEdit(item) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Top Row: Sprite + Name + Types + Overflow Actions (Edit / Duplicate / Delete)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (sp != null) {
                                    PokemonSpriteIcon(
                                        species = sp,
                                        isMegaEvolved = item.isMegaDefault || sp.isMega,
                                        size = 46.dp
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
                                            text = "${item.nature.labelJa}・${item.itemNameJa ?: "道具なし"}・${item.abilityNameJa ?: "特性なし"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
                                            contentDescription = "${item.nickname.ifBlank { sp?.nameJa ?: item.speciesId }}の操作メニュー",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("編集") },
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_edit),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onEdit(item)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("複製") },
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_content_copy),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onDuplicate(item)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text("削除", color = MaterialTheme.colorScheme.error)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_delete),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onDelete(item)
                                            }
                                        )
                                    }
                                }
                            }

                            // SP & Moves Summary
                            Text(
                                text = "H${item.spread.hp} A${item.spread.atk} B${item.spread.def} C${item.spread.spa} D${item.spread.spd} S${item.spread.spe}  (${item.spread.total}/66)",
                                style = ExpressiveTextStyles.microNumeric,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (item.moves.isNotEmpty()) {
                                Text(
                                    text = item.moves.joinToString("・") { it.nameJa },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Bottom Action Bar: Attack / Defense / Edit (>= 48dp touch height, never cramped)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { onLoadToCalc(item, true) },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = sectionTones.attack.headerContainer,
                                        contentColor = sectionTones.attack.headerOnContainer
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    AutoShrinkSingleLineText(
                                        text = "攻撃へ",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onLoadToCalc(item, false) },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = sectionTones.defense.headerContainer,
                                        contentColor = sectionTones.defense.headerOnContainer
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    AutoShrinkSingleLineText(
                                        text = "防御へ",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onEdit(item) },
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    AutoShrinkSingleLineText(
                                        text = "編集",
                                        style = MaterialTheme.typography.labelLarge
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
private fun PartyMetaDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialFormatTag: String,
    placeholderName: String,
    onConfirm: (name: String, formatTag: String) -> Unit,
    onDismiss: () -> Unit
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
    val sectionTones = LocalSectionToneScheme.current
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sp != null) {
                    PokemonSpriteIcon(
                        species = sp,
                        isMegaEvolved = pokemon.isMegaDefault || sp.isMega,
                        size = 48.dp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "スロット ${slotIndex + 1}: $displayName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pokemon.nature.labelJa}・${pokemon.itemNameJa ?: "道具なし"}・${pokemon.abilityNameJa ?: "特性なし"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onLoadToCalc(true) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = sectionTones.attack.headerContainer,
                        contentColor = sectionTones.attack.headerOnContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("攻撃側へロード", fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = { onLoadToCalc(false) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = sectionTones.defense.headerContainer,
                        contentColor = sectionTones.defense.headerOnContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("防御側へロード", fontWeight = FontWeight.Bold)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SegmentedListItem(
                    onClick = onEdit,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Icon(painter = painterResource(R.drawable.ic_edit), contentDescription = null)
                    },
                    content = { Text("ステータス・技を編集", style = MaterialTheme.typography.titleSmall) }
                )
                SegmentedListItem(
                    onClick = onChangePokemon,
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 4),
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Icon(painter = painterResource(R.drawable.ic_groups), contentDescription = null)
                    },
                    content = { Text("別のマイポケモンに変更", style = MaterialTheme.typography.titleSmall) }
                )
                SegmentedListItem(
                    onClick = onStartSwap,
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 4),
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Icon(painter = painterResource(R.drawable.ic_swap_vert), contentDescription = null)
                    },
                    content = { Text("別のスロットと入れ替え", style = MaterialTheme.typography.titleSmall) }
                )
                SegmentedListItem(
                    onClick = onClearSlot,
                    shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    content = {
                        Text(
                            text = "このスロットから外す",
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
                .fillMaxHeight(0.78f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "スロット ${slotIndex + 1} に割り当て",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                if (currentSlotPokemonId != null) {
                    TextButton(
                        onClick = { onAssign(null) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("空にする", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Button(
                onClick = onCreateNewForSlot,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("新規マイポケモンを作成してセット", fontWeight = FontWeight.Bold)
            }

            if (savedPokemon.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "マイポケモンがまだ登録されていません。上のボタンから新規作成するとそのままスロット ${slotIndex + 1} にセットされます。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                PartyInlineSearchBar(
                    query = searchQuery,
                    placeholder = "マイポケモンを検索",
                    onQueryChange = { searchQuery = it }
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
                                        PokemonSpriteIcon(
                                            species = sp,
                                            isMegaEvolved = item.isMegaDefault || sp.isMega,
                                            size = 40.dp
                                        )
                                    }
                                },
                                supportingContent = {
                                    Text(
                                        text = "${item.nature.labelJa}・${item.itemNameJa ?: "道具なし"}・${formatCompactSp(item)}",
                                        style = ExpressiveTextStyles.microNumeric,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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

@Composable
internal fun PartyInlineSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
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
                    modifier = Modifier.fillMaxWidth()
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

private fun formatCompactSp(poke: SavedPokemonUiItem): String =
    buildList {
        if (poke.spread.hp > 0) add("H${poke.spread.hp}")
        if (poke.spread.atk > 0) add("A${poke.spread.atk}")
        if (poke.spread.def > 0) add("B${poke.spread.def}")
        if (poke.spread.spa > 0) add("C${poke.spread.spa}")
        if (poke.spread.spd > 0) add("D${poke.spread.spd}")
        if (poke.spread.spe > 0) add("S${poke.spread.spe}")
    }.joinToString(" ").ifBlank { "SP無振り" }
