package com.pokechamp.calc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.model.MegaFormLink
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.toVisualKey

@Composable
internal fun MegaFormPicker(
    species: PokemonSpecies,
    itemId: String?,
    forms: List<MegaFormLink>,
    allSpecies: List<PokemonSpecies>,
    onToggleMega: (String?) -> Unit,
    content: @Composable (canChoose: Boolean, stateDescription: String, clickLabel: String, onClick: () -> Unit) -> Unit
) {
    var showMenu by remember(species.id, itemId, forms) { mutableStateOf(false) }
    val hasMatchedMegaStone = itemId != null && forms.any { it.requiredItemId == itemId }
    val canChoose = !species.isMega && !hasMatchedMegaStone && forms.size > 1
    val nextForm = if (species.isMega) null else MegaItemSync.preferredMegaForm(forms, itemId)
    val speciesById = remember(forms, allSpecies) {
        val ids = forms.mapTo(HashSet(forms.size)) { it.megaPokemonId }
        allSpecies.filter { it.id in ids }.associateBy { it.id }
    }
    val stateDescription = if (species.isMega) {
        val formName = forms.firstOrNull { it.megaPokemonId == species.id }?.labelJa ?: species.nameJa
        "メガシンカ中（$formName）"
    } else {
        "通常"
    }
    val clickLabel = when {
        canChoose -> "メガシンカ先を選択"
        species.isMega -> "通常の姿に戻す"
        nextForm != null -> "${nextForm.labelJa}に切り替え"
        else -> "メガシンカに切り替え"
    }

    Box {
        content(canChoose, stateDescription, clickLabel) {
            if (canChoose) showMenu = true else onToggleMega(nextForm?.megaPokemonId)
        }
        DropdownMenu(
            expanded = showMenu && canChoose,
            onDismissRequest = { showMenu = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        ) {
            forms.forEach { form ->
                val megaSpecies = speciesById[form.megaPokemonId]
                DropdownMenuItem(
                    leadingIcon = megaSpecies?.let { target ->
                        {
                            PokemonSpriteIcon(
                                species = target,
                                isMegaEvolved = true,
                                size = 36.dp
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = form.labelJa,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (megaSpecies != null && megaSpecies.types.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    megaSpecies.types.forEach { type ->
                                        TypePillBadge(
                                            type = type.toVisualKey(),
                                            compact = true
                                        )
                                    }
                                }
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 56.dp),
                    onClick = {
                        showMenu = false
                        onToggleMega(form.megaPokemonId)
                    }
                )
            }
        }
    }
}

@Composable
internal fun MegaToggleChip(
    active: Boolean,
    canChoose: Boolean,
    stateDesc: String,
    clickLabel: String,
    onClick: () -> Unit,
    tone: SectionCardTone? = null
) {
    val shape = if (active) RoundedCornerShape(12.dp) else CircleShape
    val containerColor = when {
        tone != null && active -> tone.headerContainer
        tone != null -> MaterialTheme.colorScheme.surfaceContainerLowest
        active -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val contentColor = when {
        tone != null && active -> tone.headerOnContainer
        tone != null -> tone.accent
        active -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (tone != null) {
        tone.accent.copy(alpha = if (active) 0.85f else 0.7f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = if (active) 0.85f else 0.7f)
    }
    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(width = 1.3.dp, color = borderColor),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .widthIn(min = 56.dp)
            .clip(shape)
            .semantics { stateDescription = stateDesc }
            .clickable(
                role = Role.Button,
                onClickLabel = clickLabel,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (canChoose) 10.dp else 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (canChoose) "メガ ▾" else "メガ",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    lineHeight = 16.sp
                ),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
