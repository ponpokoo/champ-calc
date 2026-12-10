package com.pokechamp.calc.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.PokemonTypeShapes
import com.pokechamp.calc.ui.theme.TypeVisualKey
import com.pokechamp.calc.ui.theme.toVisualKey

/**
 * Official-artwork-free Pokémon identity badge using Material 3 Expressive geometric shapes
 * and dual-type duotone tonal fills. Shows an energetic SoftBurst halo when Mega Evolved.
 */
@Composable
fun PokemonTypeEmblem(
    pokemonName: String,
    primaryType: TypeVisualKey,
    secondaryType: TypeVisualKey? = null,
    isMegaEvolved: Boolean = false,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val typeColors = LocalTypeColorScheme.current
    val primaryPalette = typeColors[primaryType]
    val secondaryPalette = secondaryType?.let { typeColors[it] }

    val scale by animateFloatAsState(
        targetValue = if (isMegaEvolved) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "megaEmblemScale"
    )

    val containerShape = if (isMegaEvolved) {
        PokemonTypeShapes.SoftBurst
    } else {
        PokemonTypeShapes.forType(primaryType)
    }

    val backgroundBrush = if (secondaryPalette != null) {
        Brush.linearGradient(
            colors = listOf(primaryPalette.container, secondaryPalette.container)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(primaryPalette.container, primaryPalette.container)
        )
    }

    val borderColor = if (isMegaEvolved) {
        MaterialTheme.colorScheme.tertiary
    } else {
        primaryPalette.accent.copy(alpha = 0.55f)
    }

    val monogram = pokemonName
        .removePrefix("メガ")
        .firstOrNull()
        ?.toString()
        ?: primaryType.shortLabel

    Box(
        modifier = modifier
            .size(size)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(containerShape)
                .background(backgroundBrush)
                .border(
                    width = if (isMegaEvolved) 2.dp else 1.2.dp,
                    color = borderColor,
                    shape = containerShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = monogram,
                color = primaryPalette.onContainer,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.40f).sp
            )
        }

        if (isMegaEvolved) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary)
                    .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "M",
                    color = MaterialTheme.colorScheme.onTertiary,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    lineHeight = 9.sp
                )
            }
        }
    }
}

private val typePillHorizontalPadding = 8.dp
private val typePillMarkerSize = 8.dp
private val typePillCompactHorizontalPadding = 6.dp
private val typePillCompactMarkerSize = 6.dp
private val typePillMarkerGap = 4.dp
private val effectiveTypeColumnHorizontalPadding = 8.dp
private val effectiveTypeColumnMarkerSize = 7.dp
private val effectiveTypeColumnMarkerGap = 4.dp
private val effectiveTypeColumnMinWidth = 76.dp

@Composable
internal fun rememberTypePillBadgeWidth(compact: Boolean = false): Dp {
    val baseStyle = if (compact) {
        MaterialTheme.typography.labelSmall
    } else {
        MaterialTheme.typography.labelMedium
    }
    val labelStyle = baseStyle.copy(fontWeight = FontWeight.Bold)
    val horizontalPadding = if (compact) typePillCompactHorizontalPadding else typePillHorizontalPadding
    val markerSize = if (compact) typePillCompactMarkerSize else typePillMarkerSize
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labelStyle, horizontalPadding, markerSize, textMeasurer, density) {
        val labelWidth = TypeVisualKey.entries.maxOf { type ->
            textMeasurer.measure(type.jpLabel, style = labelStyle, maxLines = 1, softWrap = false).size.width
        }
        with(density) {
            val decorationsWidth = 2 * horizontalPadding.roundToPx() +
                markerSize.roundToPx() + typePillMarkerGap.roundToPx()
            (labelWidth + decorationsWidth).toDp()
        }
    }
}

@Composable
internal fun rememberFullTypePillBadgeWidth(): Dp = rememberTypePillBadgeWidth(compact = false)

@Composable
internal fun rememberCompactTypePillBadgeWidth(): Dp = rememberTypePillBadgeWidth(compact = true)

@Composable
private fun rememberEffectiveTypeColumnWidth(): Dp {
    val typeLabelStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
    val emptyLabelStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(typeLabelStyle, emptyLabelStyle, textMeasurer, density) {
        val maxTypeLabelWidth = TypeVisualKey.entries.maxOf { type ->
            textMeasurer.measure(type.jpLabel, style = typeLabelStyle, maxLines = 1, softWrap = false).size.width
        }
        val emptyLabelWidth = textMeasurer.measure(
            "タイプなし",
            style = emptyLabelStyle,
            maxLines = 1,
            softWrap = false
        ).size.width
        with(density) {
            val horizontalPaddingPx = 2 * effectiveTypeColumnHorizontalPadding.roundToPx()
            val typeDecorationsPx = horizontalPaddingPx +
                effectiveTypeColumnMarkerSize.roundToPx() +
                effectiveTypeColumnMarkerGap.roundToPx()
            val requiredPx = maxOf(
                maxTypeLabelWidth + typeDecorationsPx,
                emptyLabelWidth + horizontalPaddingPx
            )
            maxOf(effectiveTypeColumnMinWidth, requiredPx.toDp())
        }
    }
}

/**
 * Places the geometric type marker at the start and centers the label text within
 * the remaining horizontal area when the badge has extra width; wraps tightly otherwise.
 */
@Composable
internal fun TypeBadgeContent(
    type: TypeVisualKey,
    markerSize: Dp,
    markerGap: Dp,
    textStyle: TextStyle,
    fontWeight: FontWeight,
    markerColor: Color = LocalTypeColorScheme.current[type].accent,
    textColor: Color = LocalTypeColorScheme.current[type].onContainer,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier,
        content = {
            Box(
                modifier = Modifier
                    .size(markerSize)
                    .clip(PokemonTypeShapes.forType(type))
                    .background(markerColor)
            )
            Text(
                text = type.jpLabel,
                style = textStyle,
                fontWeight = fontWeight,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    ) { measurables, constraints ->
        val markerPlaceable = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val gapPx = markerGap.roundToPx()
        val textMaxWidth = if (constraints.hasBoundedWidth) {
            (constraints.maxWidth - markerPlaceable.width - gapPx).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val textPlaceable = measurables[1].measure(
            constraints.copy(minWidth = 0, maxWidth = textMaxWidth, minHeight = 0)
        )
        val contentWidth = markerPlaceable.width + gapPx + textPlaceable.width
        val width = contentWidth.coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = maxOf(markerPlaceable.height, textPlaceable.height)
            .coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(width, height) {
            markerPlaceable.placeRelative(
                x = 0,
                y = (height - markerPlaceable.height) / 2
            )
            val textAreaStart = markerPlaceable.width + gapPx
            val textAreaWidth = (width - textAreaStart).coerceAtLeast(textPlaceable.width)
            val textX = textAreaStart + (textAreaWidth - textPlaceable.width) / 2
            textPlaceable.placeRelative(
                x = textX,
                y = (height - textPlaceable.height) / 2
            )
        }
    }
}

@Composable
fun TypePillBadge(
    type: TypeVisualKey,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalTypeColorScheme.current[type]
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = palette.container,
        contentColor = palette.onContainer
    ) {
        TypeBadgeContent(
            type = type,
            markerSize = if (compact) typePillCompactMarkerSize else typePillMarkerSize,
            markerGap = typePillMarkerGap,
            textStyle = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(
                horizontal = if (compact) typePillCompactHorizontalPadding else typePillHorizontalPadding,
                vertical = if (compact) 2.dp else 3.dp
            )
        )
    }
}

@Composable
fun DualTypeRow(
    primaryType: TypeVisualKey,
    secondaryType: TypeVisualKey?,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TypePillBadge(type = primaryType, compact = compact)
        if (secondaryType != null && secondaryType != primaryType) {
            TypePillBadge(type = secondaryType, compact = compact)
        }
    }
}

/**
 * Displays effective Pokémon types (0 = タイプなし, 1 or 2 types).
 * When [onClick] is provided, renders as an interactive pill with a compact edit hint.
 */
@Composable
fun EffectiveTypeRow(
    types: List<PokemonType>,
    compact: Boolean = false,
    isCustomized: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val typeColors = LocalTypeColorScheme.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (onClick != null) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (types.isEmpty()) {
            val shape = if (onClick != null) RoundedCornerShape(12.dp) else CircleShape
            Surface(
                shape = shape,
                color = if (isCustomized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (isCustomized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(
                    width = if (isCustomized) 1.4.dp else 0.9.dp,
                    color = if (isCustomized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = if (onClick != null) {
                    Modifier
                        .heightIn(min = 36.dp)
                        .clip(shape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ) {
                Box(
                    modifier = Modifier.padding(
                        horizontal = if (onClick != null) 12.dp else if (compact) 7.dp else 9.dp,
                        vertical = if (onClick != null) 6.dp else if (compact) 2.dp else 3.dp
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "タイプなし",
                        style = if (onClick != null || !compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else if (onClick != null) {
            types.distinct().take(2).forEach { type ->
                val visualKey = type.toVisualKey()
                val palette = typeColors[visualKey]
                val shape = RoundedCornerShape(12.dp)
                Surface(
                    shape = shape,
                    color = palette.container,
                    contentColor = palette.onContainer,
                    border = BorderStroke(
                        width = if (isCustomized) 1.6.dp else 1.dp,
                        color = if (isCustomized) palette.accent else palette.accent.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(shape)
                        .clickable(onClick = onClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(PokemonTypeShapes.forType(visualKey))
                                .background(palette.accent)
                        )
                        Text(
                            text = visualKey.jpLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.onContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        } else {
            val badgeWidth = rememberTypePillBadgeWidth(compact = compact)
            types.distinct().take(2).forEach { type ->
                TypePillBadge(
                    type = type.toVisualKey(),
                    compact = compact,
                    modifier = Modifier.width(badgeWidth)
                )
            }
        }
    }
}

/**
 * Vertically stacked interactive effective-type pills (for compact 2-row Pokémon header).
 * Uniform pill width keeps single- and dual-type Pokémon cleanly aligned.
 */
@Composable
fun EffectiveTypeColumn(
    types: List<PokemonType>,
    isCustomized: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val typeColors = LocalTypeColorScheme.current
    val pillWidth = rememberEffectiveTypeColumnWidth()
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.End
    ) {
        if (types.isEmpty()) {
            val shape = RoundedCornerShape(10.dp)
            Surface(
                shape = shape,
                color = if (isCustomized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (isCustomized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(
                    width = if (isCustomized) 1.4.dp else 0.9.dp,
                    color = if (isCustomized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .width(pillWidth)
                    .heightIn(min = 30.dp)
                    .clip(shape)
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            ) {
                Box(
                    modifier = Modifier.padding(
                        horizontal = effectiveTypeColumnHorizontalPadding,
                        vertical = 4.dp
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "タイプなし",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            types.distinct().take(2).forEach { type ->
                val visualKey = type.toVisualKey()
                val palette = typeColors[visualKey]
                val shape = RoundedCornerShape(10.dp)
                Surface(
                    shape = shape,
                    color = palette.container,
                    contentColor = palette.onContainer,
                    border = BorderStroke(
                        width = if (isCustomized) 1.5.dp else 1.dp,
                        color = if (isCustomized) palette.accent else palette.accent.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .width(pillWidth)
                        .heightIn(min = 30.dp)
                        .clip(shape)
                        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                ) {
                    TypeBadgeContent(
                        type = visualKey,
                        markerSize = effectiveTypeColumnMarkerSize,
                        markerGap = effectiveTypeColumnMarkerGap,
                        textStyle = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(
                            horizontal = effectiveTypeColumnHorizontalPadding,
                            vertical = 4.dp
                        )
                    )
                }
            }
        }
    }
}
