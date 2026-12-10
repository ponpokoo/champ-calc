package com.pokechamp.calc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey

private const val TYPE_GRID_COLUMNS = 3

/**
 * Compact Type Override Dialog supporting 18 types in a uniform 3x6 grid for Slot 1 & Slot 2,
 * plus "タイプなし" (emptyList) and "元のタイプに戻す" (null).
 */
@Composable
fun PokemonTypeEditorDialog(
    pokemonName: String,
    defaultTypes: List<PokemonType>,
    currentTypes: List<PokemonType>,
    onApply: (List<PokemonType>?) -> Unit,
    onDismiss: () -> Unit
) {
    var slot1 by remember(currentTypes) { mutableStateOf(currentTypes.getOrNull(0)) }
    var slot2 by remember(currentTypes) { mutableStateOf(currentTypes.getOrNull(1)) }
    val typeRows = remember { PokemonType.entries.chunked(TYPE_GRID_COLUMNS) }

    val previewTypes = remember(slot1, slot2) {
        buildList {
            slot1?.let { add(it) }
            if (slot1 != null && slot2 != null && slot2 != slot1) {
                add(slot2!!)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Title & Live Preview (stacked vertically so long Mega names + 2 full type pills never overflow on 360dp)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$pokemonName のタイプ変更",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "現在:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                        EffectiveTypeRow(
                            types = previewTypes,
                            compact = false
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Slot 1: タイプ1 (タイプなし + 18タイプを3x6グリッドで整列)
                    TypeSlotSection(
                        title = "タイプ 1",
                        noneLabel = "タイプなし",
                        noneSelected = slot1 == null,
                        sectionEnabled = true,
                        onSelectNone = {
                            slot1 = null
                            slot2 = null
                        },
                        typeRows = typeRows,
                        selectedType = slot1,
                        disabledType = null,
                        onSelectType = { type ->
                            slot1 = type
                            if (slot2 == type) slot2 = null
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Slot 2: タイプ2 (なし + 18タイプ; only active when slot1 != null)
                    TypeSlotSection(
                        title = if (slot1 == null) "タイプ 2（タイプ 1 選択後）" else "タイプ 2",
                        noneLabel = "なし",
                        noneSelected = slot2 == null,
                        sectionEnabled = slot1 != null,
                        onSelectNone = { slot2 = null },
                        typeRows = typeRows,
                        selectedType = slot2,
                        disabledType = slot1,
                        onSelectType = { type -> slot2 = type }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            onApply(null)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = "元のタイプに戻す",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Text("閉じる", maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                val normalized = if (previewTypes == defaultTypes) null else previewTypes
                                onApply(normalized)
                                onDismiss()
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("適用", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeSlotSection(
    title: String,
    noneLabel: String,
    noneSelected: Boolean,
    sectionEnabled: Boolean,
    onSelectNone: () -> Unit,
    typeRows: List<List<PokemonType>>,
    selectedType: PokemonType?,
    disabledType: PokemonType?,
    onSelectType: (PokemonType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TypeNoneOptionChip(
                label = noneLabel,
                isSelected = noneSelected,
                enabled = sectionEnabled,
                onClick = onSelectNone
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            typeRows.forEach { rowTypes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowTypes.forEach { type ->
                        val enabled = sectionEnabled && type != disabledType
                        TypeGridOptionChip(
                            type = type,
                            isSelected = selectedType == type,
                            enabled = enabled,
                            onClick = { onSelectType(type) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeNoneOptionChip(
    label: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = if (isSelected) RoundedCornerShape(10.dp) else CircleShape
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
        isSelected -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        isSelected -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        isSelected -> fgColor.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 0.8.dp, borderColor),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .widthIn(min = 56.dp)
            .semantics { selected = isSelected }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun TypeGridOptionChip(
    type: PokemonType,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualKey = type.toVisualKey()
    val palette = LocalTypeColorScheme.current[visualKey]
    val shape = if (isSelected) RoundedCornerShape(10.dp) else CircleShape
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
        isSelected -> palette.accent
        else -> palette.container
    }
    val fgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        isSelected -> MaterialTheme.colorScheme.surface
        else -> palette.onContainer
    }
    val markerColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        isSelected -> MaterialTheme.colorScheme.surface
        else -> palette.accent
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        isSelected -> fgColor.copy(alpha = 0.35f)
        else -> palette.accent.copy(alpha = 0.4f)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 0.8.dp, borderColor),
        modifier = modifier
            .heightIn(min = 40.dp)
            .semantics { selected = isSelected }
    ) {
        TypeBadgeContent(
            type = visualKey,
            markerSize = 7.dp,
            markerGap = 4.dp,
            textStyle = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
            markerColor = markerColor,
            textColor = fgColor,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}
