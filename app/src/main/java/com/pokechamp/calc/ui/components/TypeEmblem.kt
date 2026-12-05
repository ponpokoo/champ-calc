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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 3.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 6.dp else 8.dp)
                    .clip(PokemonTypeShapes.forType(type))
                    .background(palette.accent)
            )
            Text(
                text = if (compact) type.shortLabel else type.jpLabel,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onContainer,
                maxLines = 1,
                softWrap = false
            )
        }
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
    val content: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (types.isEmpty()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "タイプなし",
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(
                            horizontal = if (compact) 7.dp else 9.dp,
                            vertical = if (compact) 2.dp else 3.dp
                        )
                    )
                }
            } else {
                types.distinct().take(2).forEach { type ->
                    TypePillBadge(type = type.toVisualKey(), compact = compact)
                }
            }
            if (onClick != null) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = "タイプ変更",
                    tint = if (isCustomized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isCustomized) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                Color.Transparent
            },
            border = if (isCustomized) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
            } else {
                BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            },
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
        ) {
            Box(modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)) {
                content()
            }
        }
    } else {
        Box(modifier = modifier) {
            content()
        }
    }
}
