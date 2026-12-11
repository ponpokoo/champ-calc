package com.pokechamp.calc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

internal val edgeToEdgeSystemInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** Keeps the system navigation buttons readable over scrolling content. */
@Composable
internal fun SystemNavigationBarProtection(modifier: Modifier = Modifier) {
    val insets = WindowInsets.tappableElement
    val color = MaterialTheme.colorScheme.surface
    Canvas(modifier) {
        val bottom = insets.getBottom(this).toFloat()
        val left = insets.getLeft(this, layoutDirection).toFloat()
        val right = insets.getRight(this, layoutDirection).toFloat()
        if (bottom > 0f) {
            drawRect(color, Offset(0f, size.height - bottom), Size(size.width, bottom))
        }
        if (left > 0f) {
            drawRect(color, size = Size(left, size.height))
        }
        if (right > 0f) {
            drawRect(color, Offset(size.width - right, 0f), Size(right, size.height))
        }
    }
}
