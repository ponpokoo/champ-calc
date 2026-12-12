package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.data.master.KanaSearchNormalizer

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
