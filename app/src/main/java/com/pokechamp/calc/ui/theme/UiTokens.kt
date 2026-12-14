package com.pokechamp.calc.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Shared layout, shape, border, and neutral-selection visual tokens
 * used across Calc, History, Party, Editor, Settings, and sheets/dialogs.
 */
object ChampUiTokens {
    // Corner radii
    val CardCorner = 20.dp
    val SubCardCorner = 14.dp
    val ControlCorner = 10.dp
    val SmallBadgeCorner = 8.dp

    val CardShape = RoundedCornerShape(CardCorner)
    val SubCardShape = RoundedCornerShape(SubCardCorner)
    val ControlShape = RoundedCornerShape(ControlCorner)
    val SmallBadgeShape = RoundedCornerShape(SmallBadgeCorner)

    // Spacing
    val CalcScreenHorizontalPadding = 10.dp
    val ListScreenHorizontalPadding = 12.dp
    val CardSpacing = 8.dp
    val CardInnerPadding = 10.dp
    val SectionRowSpacing = 7.dp
    val ListCardRowSpacing = 5.dp

    // Border widths
    val SubtleBorderWidth = 0.8.dp
    val EmphasizedBorderWidth = 1.2.dp

    @Composable
    fun subtleBorder(): BorderStroke = BorderStroke(
        width = SubtleBorderWidth,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    )

    @Composable
    fun neutralSelectedBorder(): BorderStroke = BorderStroke(
        width = EmphasizedBorderWidth,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
    )

    @Composable
    fun neutralBorder(selected: Boolean): BorderStroke =
        if (selected) neutralSelectedBorder() else subtleBorder()

    @Composable
    fun neutralContainer(selected: Boolean): Color =
        if (selected) MaterialTheme.colorScheme.surfaceContainerHighest
        else MaterialTheme.colorScheme.surfaceContainerLowest

    @Composable
    fun neutralContent(selected: Boolean): Color =
        if (selected) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurface
}
