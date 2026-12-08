package com.pokechamp.calc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

@Immutable
data class PokemonNameLines(
    val primary: String,
    val formLabel: String?
)

/**
 * Splits a Japanese Pokémon display name at its semantic form boundary when single-line space
 * is insufficient:
 * - Parenthesized forms: `ケンタロス(パルデア炎)` -> `ケンタロス` + `(パルデア炎)`,
 *   `メガシャリタツ (そったすがた)` -> `メガシャリタツ` + `(そったすがた)`
 * - Mega forms (`isMega = true`): `メガリザードンY` -> `リザードン` + `メガY`,
 *   `メガグソクムシャ` -> `グソクムシャ` + `メガ`
 * - Non-Mega names starting with メガ (e.g. `メガニウム`, `メガヤンマ`) are never split at `メガ`.
 */
internal fun splitPokemonNameForWrap(nameJa: String, isMega: Boolean = false): PokemonNameLines {
    val trimmed = nameJa.trim()
    val parenIndex = trimmed.indexOfFirst { it == '(' || it == '（' }
    if (parenIndex > 0) {
        val primary = trimmed.substring(0, parenIndex).trimEnd()
        val form = trimmed.substring(parenIndex).trim()
        if (primary.isNotEmpty() && form.isNotEmpty()) {
            return PokemonNameLines(primary = primary, formLabel = form)
        }
    }

    if (isMega && trimmed.startsWith("メガ") && trimmed.length > 2) {
        val body = trimmed.removePrefix("メガ").trimStart()
        val lastChar = body.lastOrNull()
        val variantSuffix = when (lastChar) {
            'X', 'Ｘ' -> "X"
            'Y', 'Ｙ' -> "Y"
            'Z', 'Ｚ' -> "Z"
            else -> null
        }
        if (variantSuffix != null && body.length > 1) {
            val base = body.dropLast(1).trimEnd()
            if (base.isNotEmpty()) {
                return PokemonNameLines(primary = base, formLabel = "メガ$variantSuffix")
            }
        }
        if (body.isNotEmpty()) {
            return PokemonNameLines(primary = body, formLabel = "メガ")
        }
    }

    return PokemonNameLines(primary = trimmed, formLabel = null)
}

/**
 * Renders a Pokémon name on a single line when it fits the actual available width (respecting
 * system font scale); otherwise switches cleanly to a non-truncated wrapped layout at the
 * name/form boundary. Supports intrinsic height measurements (safe inside `IntrinsicSize.Max`).
 */
@Composable
fun AdaptivePokemonNameText(
    nameJa: String,
    isMega: Boolean,
    primaryStyle: TextStyle,
    secondaryStyle: TextStyle,
    primaryColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    val split = remember(nameJa, isMega) { splitPokemonNameForWrap(nameJa, isMega) }
    val measurePolicy = remember { AdaptivePokemonNameMeasurePolicy }

    Layout(
        modifier = modifier.clearAndSetSemantics {
            text = AnnotatedString(nameJa)
        },
        measurePolicy = measurePolicy,
        content = {
            Text(
                text = nameJa,
                style = primaryStyle,
                fontWeight = FontWeight.ExtraBold,
                color = primaryColor,
                maxLines = 1,
                softWrap = false
            )
            if (split.formLabel != null) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = split.primary,
                        style = primaryStyle,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryColor,
                        maxLines = 2
                    )
                    Text(
                        text = split.formLabel,
                        style = secondaryStyle,
                        fontWeight = FontWeight.Bold,
                        color = secondaryColor,
                        maxLines = 2
                    )
                }
            } else {
                Text(
                    text = split.primary,
                    style = primaryStyle,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryColor,
                    maxLines = 2
                )
            }
        }
    )
}

private object AdaptivePokemonNameMeasurePolicy : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints
    ): MeasureResult {
        val singleLineNatural = measurables[0].measure(
            constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity, minHeight = 0)
        )
        val fitsSingleLine = !constraints.hasBoundedWidth || singleLineNatural.width <= constraints.maxWidth
        val chosen = if (fitsSingleLine) {
            singleLineNatural
        } else {
            measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        }
        val width = chosen.width.coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = chosen.height.coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            chosen.placeRelative(0, 0)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int
    ): Int = measurables[1].minIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int
    ): Int = measurables[0].maxIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int
    ): Int {
        val singleWidth = measurables[0].maxIntrinsicWidth(Constraints.Infinity)
        return if (width == Constraints.Infinity || singleWidth <= width) {
            measurables[0].minIntrinsicHeight(width)
        } else {
            measurables[1].minIntrinsicHeight(width)
        }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int
    ): Int {
        val singleWidth = measurables[0].maxIntrinsicWidth(Constraints.Infinity)
        return if (width == Constraints.Infinity || singleWidth <= width) {
            measurables[0].maxIntrinsicHeight(width)
        } else {
            measurables[1].maxIntrinsicHeight(width)
        }
    }
}
