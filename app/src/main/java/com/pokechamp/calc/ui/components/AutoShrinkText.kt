package com.pokechamp.calc.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * Single-line text that keeps its base style when it fits and gently shrinks down to
 * [minFontSize] before falling back to ellipsis when horizontal space is tight.
 */
@Composable
fun AutoShrinkSingleLineText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    minFontSize: TextUnit = 10.5.sp,
    overflow: TextOverflow = TextOverflow.Ellipsis
) {
    val baseFontSize = if (style.fontSize.isSpecified) style.fontSize else 14.sp
    var currentFontSize by remember(text, baseFontSize) { mutableStateOf(baseFontSize) }
    var readyToDraw by remember(text, baseFontSize) { mutableStateOf(false) }

    Text(
        text = text,
        style = style.copy(fontSize = currentFontSize),
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = overflow,
        onTextLayout = { result ->
            val ellipsized = result.lineCount > 0 && result.isLineEllipsized(0)
            if ((result.didOverflowWidth || ellipsized) && currentFontSize > minFontSize) {
                val nextSize = (currentFontSize.value - 0.5f).coerceAtLeast(minFontSize.value).sp
                currentFontSize = nextSize
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        }
    )
}
