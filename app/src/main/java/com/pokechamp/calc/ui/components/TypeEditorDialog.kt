package com.pokechamp.calc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey

/**
 * Compact Type Override Dialog supporting 18 types for Slot 1 & Slot 2,
 * plus "タイプなし" (emptyList) and "元のタイプに戻す" (null).
 */
@OptIn(ExperimentalLayoutApi::class)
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
                .heightIn(max = 640.dp),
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Slot 1: タイプ1 (タイプなし + 18タイプ)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "タイプ 1",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TypeOptionChip(
                                label = "タイプなし",
                                selected = slot1 == null,
                                type = null,
                                onClick = {
                                    slot1 = null
                                    slot2 = null
                                }
                            )
                            PokemonType.entries.forEach { type ->
                                TypeOptionChip(
                                    label = type.labelJa,
                                    selected = slot1 == type,
                                    type = type,
                                    onClick = {
                                        slot1 = type
                                        if (slot2 == type) slot2 = null
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Slot 2: タイプ2 (なし + 18タイプ; only active when slot1 != null)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (slot1 == null) "タイプ 2 (タイプ1を選ぶと指定可能)" else "タイプ 2",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TypeOptionChip(
                                label = "なし",
                                selected = slot2 == null,
                                type = null,
                                enabled = slot1 != null,
                                onClick = { slot2 = null }
                            )
                            PokemonType.entries.forEach { type ->
                                val isDuplicateOfSlot1 = slot1 == type
                                TypeOptionChip(
                                    label = type.labelJa,
                                    selected = slot2 == type,
                                    type = type,
                                    enabled = slot1 != null && !isDuplicateOfSlot1,
                                    onClick = { slot2 = type }
                                )
                            }
                        }
                    }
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
private fun TypeOptionChip(
    label: String,
    selected: Boolean,
    type: PokemonType?,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = type?.let { LocalTypeColorScheme.current[it.toVisualKey()] }
    val shape = if (selected) RoundedCornerShape(10.dp) else CircleShape
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
        selected && palette != null -> palette.accent
        selected -> MaterialTheme.colorScheme.primary
        palette != null -> palette.container
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        selected && palette != null -> MaterialTheme.colorScheme.surface
        selected -> MaterialTheme.colorScheme.onPrimary
        palette != null -> palette.onContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        selected -> fgColor.copy(alpha = 0.35f)
        palette != null -> palette.accent.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = shape,
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (selected) 1.5.dp else 0.8.dp, borderColor),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
