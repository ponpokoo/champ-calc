package com.pokechamp.calc.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.ui.theme.ChampUiTokens

private val HeaderButtonVisualHeight = 36.dp
private val HeaderButtonTouchSize = 48.dp
private val HeaderPillIconSize = 16.dp
private val HeaderCircleIconSize = 20.dp

/**
 * Shared 48dp top header bar used across Calc, History, Party, and Settings screens
 * so switching tabs or opening settings keeps a consistent elevation, tone, and height.
 */
@Composable
fun AppTopHeaderBar(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp),
    horizontalSpacing: Dp = 6.dp,
    edgeToEdge: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable RowScope.() -> Unit
) {
    val insets = if (edgeToEdge) {
        Modifier.windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    } else {
        Modifier.statusBarsPadding()
    }
    Surface(
        color = containerColor,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(insets)
                .height(48.dp)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
            content = content
        )
    }
}

/**
 * Visually slim pill button (default 32dp) wrapped in an accessible 48dp touch target.
 */
@Composable
fun SlimPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes iconRes: Int? = null,
    iconSize: Dp = 15.dp,
    visualHeight: Dp = 32.dp,
    touchHeight: Dp = 48.dp,
    horizontalPadding: Dp = 10.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = null,
    onClickLabel: String? = null
) {
    val effectiveContainerColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    val effectiveContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
    Box(
        modifier = modifier
            .height(touchHeight)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = effectiveContainerColor,
            contentColor = effectiveContentColor,
            border = border,
            modifier = Modifier.height(visualHeight)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(iconSize)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Unified top-header pill button (36dp visual height inside a 48dp touch target)
 * with consistent typography, icon size, horizontal padding, and subtle border.
 */
@Composable
fun HeaderPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes iconRes: Int? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = ChampUiTokens.subtleBorder(),
    onClickLabel: String? = null
) {
    val effectiveContainerColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    val effectiveContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
    val startPadding = if (iconRes != null) 10.dp else 12.dp
    Box(
        modifier = modifier
            .height(HeaderButtonTouchSize)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = effectiveContainerColor,
            contentColor = effectiveContentColor,
            border = border,
            modifier = Modifier.height(HeaderButtonVisualHeight)
        ) {
            Row(
                modifier = Modifier.padding(start = startPadding, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(HeaderPillIconSize)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Unified top-header circular icon button (36dp circle inside a 48dp touch target)
 * matching [HeaderPillButton] height, surface tone, and subtle border.
 */
@Composable
fun HeaderIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = ChampUiTokens.subtleBorder(),
    onClickLabel: String? = null
) {
    val effectiveContainerColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    val effectiveContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
    Box(
        modifier = modifier
            .size(HeaderButtonTouchSize)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = onClickLabel ?: contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = effectiveContainerColor,
            contentColor = effectiveContentColor,
            border = border,
            modifier = Modifier.size(HeaderButtonVisualHeight)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    modifier = Modifier.size(HeaderCircleIconSize)
                )
            }
        }
    }
}
