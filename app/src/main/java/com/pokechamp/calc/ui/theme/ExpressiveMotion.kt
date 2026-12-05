package com.pokechamp.calc.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntSize

/**
 * Material 3 Expressive physics-based spring motion tokens.
 * Spatial tokens use slight spring overshoot for tactile liveliness;
 * Effects tokens use critically damped / non-overshooting specs for color & alpha.
 */
object ExpressiveMotion {
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.68f,
        stiffness = 700f
    )

    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 380f
    )

    fun <T> slowSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 200f
    )

    fun <T> fastEffects(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 900f
    )

    fun <T> defaultEffects(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 450f
    )

    fun expandVerticalSpec(): FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.76f,
        stiffness = 380f
    )

    fun <T> reducedMotionSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 120)
}
