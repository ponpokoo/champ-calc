package com.pokechamp.calc.ui.party

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.MoveQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonQuickPickerSheet
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.StatSpControlRow
import com.pokechamp.calc.ui.components.TotalSpMeter
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.toVisualKey

interface PartyScreenCallbacks {
    fun onSelectSection(tab: PartySectionTab)
    fun onSelectParty(partyId: Long)
    fun onCreateParty(name: String, formatTag: String)
    fun onDeleteParty(partyId: Long)
    fun onOpenNewPokemonEditor(assignToPartyId: Long? = null, assignToSlotIndex: Int? = null)
    fun onOpenEditPokemon(item: SavedPokemonUiItem)
    fun onDismissEditor()
    fun onUpdateEditor(transform: (PokemonEditorState) -> PokemonEditorState)
    fun onSaveEditor(loadTarget: LoadCalcTarget = LoadCalcTarget.NONE)
    fun onDeleteSavedPokemon(id: Long)
    fun onOpenSlotPicker(slotIndex: Int)
    fun onDismissSlotPicker()
    fun onAssignPokemonToSlot(slotIndex: Int, savedPokemonId: Long?)
    fun onLoadToCalc(item: SavedPokemonUiItem, asAttacker: Boolean)
}

enum class LoadCalcTarget {
    NONE,
    ATTACKER,
    DEFENDER
}

@Composable
fun PartyScreen(
    state: PartyUiState,
    callbacks: PartyScreenCallbacks,
    onBackToCalc: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatePartyDialog by remember { mutableStateOf(false) }
    var pendingDeletePokemon by remember { mutableStateOf<SavedPokemonUiItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header with "← 計算" back button + Title + New Party/Pokemon CTA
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
                    text = "パーティ管理",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            FilledTonalButton(
                onClick = {
                    if (state.activeSection == PartySectionTab.PARTIES) {
                        showCreatePartyDialog = true
                    } else {
                        callbacks.onOpenNewPokemonEditor()
                    }
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    text = if (state.activeSection == PartySectionTab.PARTIES) "新規パーティ" else "個体登録",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        ExpressiveConnectedButtonGroup(
            items = PartySectionTab.entries,
            selectedItem = state.activeSection,
            onSelect = callbacks::onSelectSection,
            labelProvider = { it.labelJa },
            minHeight = 40.dp
        )

        when (state.activeSection) {
            PartySectionTab.PARTIES -> {
                PartyGridSection(
                    parties = state.parties,
                    selectedParty = state.selectedParty,
                    onSelectParty = callbacks::onSelectParty,
                    onCreatePartyClick = { showCreatePartyDialog = true },
                    onSlotClick = callbacks::onOpenSlotPicker,
                    onEditPokemon = callbacks::onOpenEditPokemon,
                    onLoadToCalc = callbacks::onLoadToCalc,
                    modifier = Modifier.weight(1f)
                )
            }

            PartySectionTab.BOX -> {
                SavedPokemonBoxSection(
                    items = state.savedPokemon,
                    onNewPokemon = { callbacks.onOpenNewPokemonEditor() },
                    onEdit = callbacks::onOpenEditPokemon,
                    onDelete = { pendingDeletePokemon = it },
                    onLoadToCalc = callbacks::onLoadToCalc,
                    modifier = Modifier.weight(1f)
                )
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

    // Create Party Dialog
    if (showCreatePartyDialog) {
        CreatePartyDialog(
            onConfirm = { name, format ->
                showCreatePartyDialog = false
                callbacks.onCreateParty(name, format)
            },
            onDismiss = { showCreatePartyDialog = false }
        )
    }

    // Slot Assignment Bottom Sheet
    val slotIdx = state.slotPickerSlotIndex
    val selectedParty = state.selectedParty
    if (slotIdx != null && selectedParty != null) {
        PartySlotAssignSheet(
            slotIndex = slotIdx,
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

    // Full 6-Stat SP + 4-Move My Pokemon Editor Bottom Sheet
    val editor = state.editor
    if (editor != null) {
        MyPokemonEditorSheet(
            editor = editor,
            allSpecies = state.allSpecies,
            allMoves = state.allMoves,
            allAbilities = state.allAbilities,
            allItems = state.allItems,
            onUpdate = callbacks::onUpdateEditor,
            onSave = callbacks::onSaveEditor,
            onDismiss = callbacks::onDismissEditor
        )
    }
}

@Composable
private fun PartyGridSection(
    parties: List<PartyUiItem>,
    selectedParty: PartyUiItem?,
    onSelectParty: (Long) -> Unit,
    onCreatePartyClick: () -> Unit,
    onSlotClick: (Int) -> Unit,
    onEditPokemon: (SavedPokemonUiItem) -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Party Selector Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            parties.forEach { party ->
                val selected = party.id == selectedParty?.id
                ExpressiveMorphToggleChip(
                    label = "${party.name} (${party.formatTag})",
                    selected = selected,
                    onToggle = { onSelectParty(party.id) },
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onCreatePartyClick)
            ) {
                Text(
                    text = "+ 追加",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        if (selectedParty == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("マイパーティがまだありません", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onCreatePartyClick) {
                        Text("最初のパーティを作成")
                    }
                }
            }
            return
        }

        // 2x3 Expressive Party Grid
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (colIndex in 0 until 2) {
                        val slot = slots[rowIndex * 2 + colIndex]
                        PartySlotCard(
                            slot = slot,
                            onSlotClick = { onSlotClick(slot.slotIndex) },
                            onEditPokemon = onEditPokemon,
                            onLoadToCalc = onLoadToCalc,
                            modifier = Modifier.weight(1f)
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
    onSlotClick: () -> Unit,
    onEditPokemon: (SavedPokemonUiItem) -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val poke = slot.pokemon
    val species = poke?.species

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSlotClick),
        shape = RoundedCornerShape(20.dp),
        color = if (poke != null) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (poke != null) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        )
    ) {
        if (poke == null || species == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "スロット ${slot.slotIndex + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "+ ポケモンを設定",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PokemonSpriteIcon(
                        species = species,
                        isMegaEvolved = poke.isMegaDefault || species.isMega,
                        size = 38.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = poke.nickname.ifBlank { species.nameJa },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!poke.itemId.isNullOrBlank()) {
                                ItemSpriteIcon(
                                    itemId = poke.itemId,
                                    size = 14.dp
                                )
                            }
                            Text(
                                text = "${poke.itemNameJa ?: "持ち物なし"} / ${poke.nature.labelJa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Compact SP spread tag
                val spSummary = buildList {
                    if (poke.spread.hp > 0) add("H${poke.spread.hp}")
                    if (poke.spread.atk > 0) add("A${poke.spread.atk}")
                    if (poke.spread.def > 0) add("B${poke.spread.def}")
                    if (poke.spread.spa > 0) add("C${poke.spread.spa}")
                    if (poke.spread.spd > 0) add("D${poke.spread.spd}")
                    if (poke.spread.spe > 0) add("S${poke.spread.spe}")
                }.joinToString(" ").ifBlank { "SP無振り" }

                Text(
                    text = spSummary,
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

                // 1-tap Load to Calc buttons + Edit
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onLoadToCalc(poke, true) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "攻撃へ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onLoadToCalc(poke, false) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "防御へ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onEditPokemon(poke) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "編集",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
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
    onNewPokemon: () -> Unit,
    onEdit: (SavedPokemonUiItem) -> Unit,
    onDelete: (SavedPokemonUiItem) -> Unit,
    onLoadToCalc: (SavedPokemonUiItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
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
                Button(onClick = onNewPokemon) {
                    Text("マイポケモンを登録")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
            val sp = item.species
            SegmentedListItem(
                onClick = { onEdit(item) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
                colors = ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                leadingContent = {
                    if (sp != null) {
                        PokemonSpriteIcon(
                            species = sp,
                            isMegaEvolved = item.isMegaDefault || sp.isMega,
                            size = 42.dp
                        )
                    }
                },
                supportingContent = {
                    val spreadText = "H${item.spread.hp} A${item.spread.atk} B${item.spread.def} C${item.spread.spa} D${item.spread.spd} S${item.spread.spe} (${item.spread.total}/66)"
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!item.itemId.isNullOrBlank()) {
                                ItemSpriteIcon(itemId = item.itemId, size = 14.dp)
                            }
                            Text(
                                text = "${item.nature.labelJa} ・${item.itemNameJa ?: "持ち物なし"}",
                                style = ExpressiveTextStyles.microNumeric,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = spreadText,
                            style = ExpressiveTextStyles.microNumeric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                trailingContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = { onLoadToCalc(item, true) },
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("攻撃へ", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            onClick = { onLoadToCalc(item, false) },
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("防御へ", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            onClick = { onDelete(item) },
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text("×", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                content = {
                    Text(
                        text = item.nickname.ifBlank { sp?.nameJa ?: item.speciesId },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            )
        }
    }
}

@Composable
private fun CreatePartyDialog(
    onConfirm: (name: String, formatTag: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("シングル") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新規マイパーティ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("パーティ名") },
                    placeholder = { Text("例: Reg M-D メガヒードラン軸") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExpressiveConnectedButtonGroup(
                    items = listOf("シングル", "ダブル"),
                    selectedItem = format,
                    onSelect = { format = it },
                    labelProvider = { it },
                    minHeight = 36.dp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(name.ifBlank { "マイパーティ" }, format)
                }
            ) {
                Text("作成")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        }
    )
}

@Composable
private fun PartySlotAssignSheet(
    slotIndex: Int,
    savedPokemon: List<SavedPokemonUiItem>,
    onAssign: (Long?) -> Unit,
    onCreateNewForSlot: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.70f)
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
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = { onAssign(null) }) {
                    Text("空にする", color = MaterialTheme.colorScheme.error)
                }
            }

            Button(
                onClick = onCreateNewForSlot,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+ 新規マイポケモンを作成してセット")
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(savedPokemon, key = { _, it -> it.id }) { index, item ->
                    val sp = item.species
                    SegmentedListItem(
                        onClick = { onAssign(item.id) },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = savedPokemon.size),
                        colors = ListItemDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        leadingContent = {
                            if (sp != null) {
                                PokemonSpriteIcon(
                                    species = sp,
                                    isMegaEvolved = item.isMegaDefault || sp.isMega,
                                    size = 38.dp
                                )
                            }
                        },
                        supportingContent = {
                            Text(
                                text = "${item.nature.labelJa} / ${item.itemNameJa ?: "持ち物なし"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        content = {
                            Text(
                                text = item.nickname.ifBlank { sp?.nameJa ?: item.speciesId },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyPokemonEditorSheet(
    editor: PokemonEditorState,
    allSpecies: List<PokemonSpecies>,
    allMoves: List<MoveData>,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    onUpdate: ((PokemonEditorState) -> PokemonEditorState) -> Unit,
    onSave: (LoadCalcTarget) -> Unit,
    onDismiss: () -> Unit
) {
    var showSpeciesPicker by remember { mutableStateOf(false) }
    var showAbilityPicker by remember { mutableStateOf(false) }
    var showItemPicker by remember { mutableStateOf(false) }
    var editingMoveSlot by remember { mutableStateOf<Int?>(null) }
    var saveMenuExpanded by remember { mutableStateOf(false) }

    val stats = StatCalculator.calculateAll(editor.species, editor.spread, editor.nature)
    val abilityName = allAbilities.firstOrNull { it.id == editor.abilityId }?.nameJa ?: "なし"
    val itemName = allItems.firstOrNull { it.id == editor.itemId }?.nameJa ?: "なし"
    val canSave = editor.spread.isValid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (editor.editingId == null) "マイポケモン登録" else "マイポケモン編集",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )

            // Sticky Total SP Meter (0..66)
            TotalSpMeter(totalSp = editor.spread.total)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Species Picker Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showSpeciesPicker = true },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PokemonSpriteIcon(
                            species = editor.species,
                            isMegaEvolved = editor.isMegaDefault || editor.species.isMega,
                            size = 44.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(editor.species.nameJa, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "タップして種族を変更",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("変更 ▸", color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Mega Evolution Toggle Chips (when base species has megaForms or is currently Mega)
                if (editor.species.megaForms.isNotEmpty() || editor.species.isMega) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (editor.species.isMega) {
                            ExpressiveMorphToggleChip(
                                label = "メガシンカ中 (通常へ戻す)",
                                selected = true,
                                onToggle = {
                                    val baseSpecies = allSpecies.firstOrNull { it.id == editor.species.baseSpeciesId }
                                    if (baseSpecies != null) {
                                        onUpdate { cur ->
                                            cur.copy(
                                                species = baseSpecies,
                                                isMegaDefault = false,
                                                abilityId = baseSpecies.abilityIds.firstOrNull(),
                                                itemId = null
                                            )
                                        }
                                    }
                                },
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        } else {
                            editor.species.megaForms.forEach { link ->
                                ExpressiveMorphToggleChip(
                                    label = "⚡ ${link.labelJa}",
                                    selected = false,
                                    onToggle = {
                                        val megaSpecies = allSpecies.firstOrNull { it.id == link.megaPokemonId }
                                        if (megaSpecies != null) {
                                            onUpdate { cur ->
                                                cur.copy(
                                                    species = megaSpecies,
                                                    isMegaDefault = true,
                                                    abilityId = megaSpecies.abilityIds.firstOrNull(),
                                                    itemId = link.requiredItemId
                                                )
                                            }
                                        }
                                    },
                                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    selectedContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = editor.nickname,
                    onValueChange = { next -> onUpdate { it.copy(nickname = next) } },
                    label = { Text("メモ名（任意）") },
                    placeholder = { Text(editor.species.nameJa) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Ability & Item
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAbilityPicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("特性: $abilityName", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showItemPicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        val selectedItemObj = allItems.firstOrNull { it.id == editor.itemId }
                        if (selectedItemObj != null) {
                            ItemSpriteIcon(
                                itemId = selectedItemObj.id,
                                category = selectedItemObj.category,
                                size = 18.dp
                            )
                            Spacer(Modifier.size(6.dp))
                        }
                        Text("持ち物: $itemName", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Nature Quick Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("性格 (${editor.nature.labelJa})", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Nature.SERIOUS,
                            Nature.ADAMANT,
                            Nature.JOLLY,
                            Nature.MODEST,
                            Nature.TIMID,
                            Nature.BOLD,
                            Nature.IMPISH,
                            Nature.CALM,
                            Nature.CAREFUL,
                            Nature.BRAVE,
                            Nature.QUIET
                        ).forEach { nat ->
                            ExpressiveMorphToggleChip(
                                label = nat.labelJa,
                                selected = editor.nature == nat,
                                onToggle = { onUpdate { it.copy(nature = nat) } }
                            )
                        }
                    }
                }

                // Full 6-Stat SP Editor (H / A / B / C / D / S)
                Text("6ステータス SP 配分 (各0〜32 / 合計最大66)", style = MaterialTheme.typography.titleSmall)
                StatType.entries.forEach { stat ->
                    StatSpControlRow(
                        statLabel = "${stat.labelJa} (${stat.shortLabel})",
                        sp = editor.spread[stat],
                        actualStat = stats[stat],
                        onSpChange = { newSp ->
                            onUpdate { cur ->
                                cur.copy(spread = cur.spread.withStat(stat, newSp, enforceTotalCap = false))
                            }
                        }
                    )
                }

                // 4 Saved Move Slots (SegmentedListItem)
                Text("保存技 (最大4つ — 計算画面の技ドックに即反映)", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    for (slot in 0 until 4) {
                        val moveId = editor.moveIds.getOrNull(slot)
                        val move = allMoves.firstOrNull { it.id == moveId }
                        SegmentedListItem(
                            onClick = { editingMoveSlot = slot },
                            shapes = ListItemDefaults.segmentedShapes(index = slot, count = 4),
                            colors = ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            leadingContent = {
                                if (move != null) {
                                    TypePillBadge(type = move.type.toVisualKey(), compact = true)
                                } else {
                                    Text("${slot + 1}", style = MaterialTheme.typography.labelLarge)
                                }
                            },
                            trailingContent = {
                                if (move != null) {
                                    TextButton(
                                        onClick = {
                                            onUpdate { cur ->
                                                val mutable = cur.moveIds.toMutableList()
                                                while (mutable.size < 4) mutable.add(null)
                                                mutable[slot] = null
                                                cur.copy(moveIds = mutable)
                                            }
                                        }
                                    ) {
                                        Text("解除")
                                    }
                                }
                            },
                            content = {
                                Text(
                                    text = move?.nameJa ?: "技 ${slot + 1} を選択...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (move != null) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Bottom Save + 1-Tap Load SplitButtonLayout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (canSave) onSave(LoadCalcTarget.NONE) },
                    enabled = canSave
                ) {
                    Text("保存のみ")
                }

                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    SplitButtonLayout(
                        leadingButton = {
                            SplitButtonDefaults.LeadingButton(
                                onClick = { if (canSave) onSave(LoadCalcTarget.ATTACKER) },
                                enabled = canSave
                            ) {
                                Text("保存して攻撃へ", style = MaterialTheme.typography.labelLarge)
                            }
                        },
                        trailingButton = {
                            SplitButtonDefaults.TrailingButton(
                                checked = saveMenuExpanded,
                                onCheckedChange = { saveMenuExpanded = it },
                                enabled = canSave
                            ) {
                                val rot by animateFloatAsState(
                                    targetValue = if (saveMenuExpanded) 180f else 0f,
                                    animationSpec = ExpressiveMotion.fastSpatial(),
                                    label = "editorSplitRot"
                                )
                                Icon(
                                    painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                    contentDescription = "保存オプション",
                                    modifier = Modifier
                                        .size(SplitButtonDefaults.TrailingIconSize)
                                        .graphicsLayer { rotationZ = rot }
                                )
                            }
                        }
                    )

                    DropdownMenu(
                        expanded = saveMenuExpanded,
                        onDismissRequest = { saveMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("保存して防御側へロード") },
                            onClick = {
                                saveMenuExpanded = false
                                onSave(LoadCalcTarget.DEFENDER)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("保存して攻撃側へロード") },
                            onClick = {
                                saveMenuExpanded = false
                                onSave(LoadCalcTarget.ATTACKER)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSpeciesPicker) {
        PokemonQuickPickerSheet(
            title = "ポケモンを選択",
            speciesList = allSpecies,
            onSelect = { sp ->
                onUpdate {
                    it.copy(
                        species = sp,
                        abilityId = sp.abilityIds.firstOrNull(),
                        itemId = MegaItemSync.resolveDefaultItemForSpecies(
                            species = sp,
                            presetItemId = it.itemId,
                            allSpecies = allSpecies
                        ),
                        isMegaDefault = sp.isMega
                    )
                }
            },
            onDismiss = { showSpeciesPicker = false }
        )
    }

    if (showAbilityPicker) {
        AbilityQuickPickerSheet(
            abilities = allAbilities,
            speciesAbilityIds = editor.species.abilityIds,
            onSelect = { ab -> onUpdate { it.copy(abilityId = ab?.id) } },
            onDismiss = { showAbilityPicker = false }
        )
    }

    if (showItemPicker) {
        ItemQuickPickerSheet(
            items = allItems,
            onSelect = { item ->
                onUpdate { cur ->
                    val resolved = MegaItemSync.resolveItemSelection(
                        currentSpecies = cur.species,
                        currentAbilityId = cur.abilityId,
                        selectedItem = item,
                        allSpecies = allSpecies
                    )
                    cur.copy(
                        species = resolved.species,
                        abilityId = resolved.abilityId,
                        itemId = resolved.itemId,
                        isMegaDefault = resolved.isMega
                    )
                }
            },
            onDismiss = { showItemPicker = false }
        )
    }

    val moveSlot = editingMoveSlot
    if (moveSlot != null) {
        MoveQuickPickerSheet(
            title = "技 ${moveSlot + 1} を選択",
            moves = allMoves,
            species = editor.species,
            prioritizeDamaging = false,
            recommendedIds = editor.species.signatureMoveIds,
            onSelect = { mv ->
                onUpdate { cur ->
                    val mutable = cur.moveIds.toMutableList()
                    while (mutable.size < 4) mutable.add(null)
                    mutable[moveSlot] = mv.id
                    cur.copy(moveIds = mutable)
                }
            },
            onDismiss = { editingMoveSlot = null }
        )
    }
}
