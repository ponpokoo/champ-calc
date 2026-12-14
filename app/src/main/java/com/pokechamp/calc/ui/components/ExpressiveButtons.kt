package com.pokechamp.calc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveSegmentedShapes

/**
 * Material 3 Expressive Connected Button Group with spring expansion on press
 * and shape-morphing (connected corners -> full pill when selected).
 */
@Composable
fun <T> ExpressiveConnectedButtonGroup(
    items: List<T>,
    selectedItem: T,
    onSelect: (T) -> Unit,
    labelProvider: (T) -> String,
    badgeCountProvider: ((T) -> Int)? = null,
    minHeight: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            val selected = item == selectedItem
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()

            val weight by animateFloatAsState(
                targetValue = when {
                    pressed -> 1.15f
                    selected -> 1.08f
                    else -> 1.0f
                },
                animationSpec = ExpressiveMotion.fastSpatial(),
                label = "groupItemWeight"
            )
            val containerColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = ExpressiveMotion.fastEffects(),
                label = "groupItemBg"
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = ExpressiveMotion.fastEffects(),
                label = "groupItemFg"
            )
            val shape = if (pressed) {
                RoundedCornerShape(12.dp)
            } else {
                ExpressiveSegmentedShapes.horizontalGroupShape(index, items.size, selected)
            }
            val badgeCount = badgeCountProvider?.invoke(item) ?: 0

            Surface(
                modifier = Modifier
                    .weight(weight)
                    .heightIn(min = minHeight)
                    .clip(shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(item) }
                    ),
                shape = shape,
                color = containerColor,
                contentColor = contentColor
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = labelProvider(item),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badgeCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ) {
                            Text(badgeCount.toString())
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shape-morphing toggle chip (Pill when unselected -> crisp 8dp squircle when selected)
 * so ON/OFF state is communicated by BOTH shape and tonal color.
 */
@Composable
fun ExpressiveMorphToggleChip(
    label: String,
    selected: Boolean,
    onToggle: () -> Unit,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primary,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    selectedBorderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 8.dp else 20.dp,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "chipCorner"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surfaceContainerLowest,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "chipBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "chipFg"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(shape)
            .clickable(onClick = onToggle),
        shape = shape,
        color = bgColor,
        contentColor = fgColor,
        border = if (selected) {
            BorderStroke(1.2.dp, selectedBorderColor ?: fgColor.copy(alpha = 0.25f))
        } else {
            BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Material 3 Expressive Floating Toolbar container (pill-shaped elevated action bar).
 */
@Composable
fun ExpressiveFloatingToolbarContainer(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentPadding: PaddingValues = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = containerColor,
        tonalElevation = 3.dp,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}

/**
 * Material 3 Expressive Split Button CTA:
 * Leading primary action button + 2dp gap + trailing menu button with shared pill outer silhouette
 * and crisp inner corners.
 */
@Composable
fun ExpressiveSplitCtaButton(
    leadingLabel: String,
    onLeadingClick: () -> Unit,
    onTrailingClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    trailingSymbol: String = "▾",
    modifier: Modifier = Modifier
) {
    val leadInteraction = remember { MutableInteractionSource() }
    val leadPressed by leadInteraction.collectIsPressedAsState()
    val leadScale by animateFloatAsState(
        targetValue = if (leadPressed) 0.96f else 1f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "splitLeadScale"
    )

    val leadingShape = RoundedCornerShape(
        topStart = 24.dp, bottomStart = 24.dp,
        topEnd = 6.dp, bottomEnd = 6.dp
    )
    val trailingShape = RoundedCornerShape(
        topStart = 6.dp, bottomStart = 6.dp,
        topEnd = 24.dp, bottomEnd = 24.dp
    )

    Row(
        modifier = modifier
            .height(48.dp)
            .scale(leadScale),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(leadingShape)
                .clickable(
                    interactionSource = leadInteraction,
                    indication = null,
                    onClick = onLeadingClick
                ),
            shape = leadingShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = 2.dp
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = leadingLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            modifier = Modifier
                .widthIn(min = 38.dp)
                .height(48.dp)
                .clip(trailingShape)
                .clickable(onClick = onTrailingClick),
            shape = trailingShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = 2.dp
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = trailingSymbol,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
