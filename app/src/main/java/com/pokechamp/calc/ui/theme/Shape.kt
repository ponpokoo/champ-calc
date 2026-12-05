package com.pokechamp.calc.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val ChampionsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Connected segmented list item shapes matching M3 Expressive SegmentedListItem geometry.
 */
object ExpressiveSegmentedShapes {
    private val outer = 20.dp
    private val inner = 6.dp

    fun verticalItemShape(index: Int, count: Int): Shape = when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(
            topStart = outer, topEnd = outer,
            bottomStart = inner, bottomEnd = inner
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = inner, topEnd = inner,
            bottomStart = outer, bottomEnd = outer
        )
        else -> RoundedCornerShape(inner)
    }

    fun horizontalGroupShape(index: Int, count: Int, checked: Boolean): Shape {
        if (checked) return CircleShape
        return when {
            count <= 1 -> CircleShape
            index == 0 -> RoundedCornerShape(
                topStart = 24.dp, bottomStart = 24.dp,
                topEnd = 8.dp, bottomEnd = 8.dp
            )
            index == count - 1 -> RoundedCornerShape(
                topStart = 8.dp, bottomStart = 8.dp,
                topEnd = 24.dp, bottomEnd = 24.dp
            )
            else -> RoundedCornerShape(8.dp)
        }
    }
}

/**
 * 18 Pokémon type geometric emblem shapes (official artwork free).
 * Built using smooth polar/scallop/starburst paths that closely embody
 * Material 3 Expressive `MaterialShapes` (Sunny, SoftBurst, Cookie, Clover, Gem, Arch, etc.).
 */
object PokemonTypeShapes {
    val SoftBurst: Shape = scallopedShape(lobes = 10, innerRatio = 0.80f, smoothness = 0.45f)
    val Sunny: Shape = scallopedShape(lobes = 8, innerRatio = 0.78f, smoothness = 0.50f)
    val Cookie7: Shape = scallopedShape(lobes = 7, innerRatio = 0.86f, smoothness = 0.65f)
    val Cookie9: Shape = scallopedShape(lobes = 9, innerRatio = 0.88f, smoothness = 0.65f)
    val Cookie6: Shape = scallopedShape(lobes = 6, innerRatio = 0.85f, smoothness = 0.60f)
    val Cookie4: Shape = scallopedShape(lobes = 4, innerRatio = 0.86f, smoothness = 0.60f, phaseRad = PI / 4)
    val Clover4: Shape = scallopedShape(lobes = 4, innerRatio = 0.72f, smoothness = 0.72f, phaseRad = PI / 4)
    val Gem: Shape = polygonShape(sides = 6, cornerRound = 0.16f, phaseRad = PI / 2)
    val Pentagon: Shape = polygonShape(sides = 5, cornerRound = 0.22f, phaseRad = -PI / 2)
    val Diamond: Shape = polygonShape(sides = 4, cornerRound = 0.26f, phaseRad = 0.0)
    val Squircle: Shape = RoundedCornerShape(percent = 30)
    val Arch: Shape = RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomStartPercent = 18,
        bottomEndPercent = 18
    )
    val Slanted: Shape = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val skew = w * 0.14f
        moveTo(skew, h * 0.08f)
        lineTo(w * 0.96f, h * 0.08f)
        lineTo(w - skew, h * 0.92f)
        lineTo(w * 0.04f, h * 0.92f)
        close()
    }
    val GhostWave: Shape = scallopedShape(lobes = 5, innerRatio = 0.82f, smoothness = 0.68f, phaseRad = -PI / 2)
    val DragonBurst: Shape = scallopedShape(lobes = 12, innerRatio = 0.82f, smoothness = 0.35f)
    val DarkOctagon: Shape = polygonShape(sides = 8, cornerRound = 0.14f, phaseRad = PI / 8)

    fun forType(key: TypeVisualKey): Shape = when (key) {
        TypeVisualKey.NORMAL -> CircleShape
        TypeVisualKey.FIRE -> Sunny
        TypeVisualKey.WATER -> Cookie7
        TypeVisualKey.ELECTRIC -> SoftBurst
        TypeVisualKey.GRASS -> Clover4
        TypeVisualKey.ICE -> Gem
        TypeVisualKey.FIGHTING -> Pentagon
        TypeVisualKey.POISON -> Diamond
        TypeVisualKey.GROUND -> Squircle
        TypeVisualKey.FLYING -> Arch
        TypeVisualKey.PSYCHIC -> CircleShape
        TypeVisualKey.BUG -> Cookie6
        TypeVisualKey.ROCK -> Slanted
        TypeVisualKey.GHOST -> GhostWave
        TypeVisualKey.DRAGON -> DragonBurst
        TypeVisualKey.DARK -> DarkOctagon
        TypeVisualKey.STEEL -> Cookie4
        TypeVisualKey.FAIRY -> Cookie9
    }

    private fun scallopedShape(
        lobes: Int,
        innerRatio: Float,
        smoothness: Float,
        phaseRad: Double = 0.0
    ): Shape = GenericShape { size: Size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = min(cx, cy)
        val innerR = outerR * innerRatio
        val midR = (outerR + innerR) / 2f
        val amp = (outerR - innerR) / 2f
        val steps = lobes * 12
        val path: Path = this
        for (i in 0..steps) {
            val theta = (2.0 * PI * i / steps) + phaseRad
            val wave = cos(lobes * (theta - phaseRad))
            val shapedWave = if (smoothness >= 0.5f) {
                wave
            } else {
                // Slightly sharper peaks for Electric / Dragon bursts
                val sign = if (wave >= 0.0) 1.0 else -1.0
                sign * Math.pow(kotlin.math.abs(wave), 0.72)
            }
            val r = midR + amp * shapedWave.toFloat()
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun polygonShape(
        sides: Int,
        cornerRound: Float,
        phaseRad: Double
    ): Shape = GenericShape { size: Size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = min(cx, cy) * 0.96f
        val pts = Array(sides) { idx ->
            val a = phaseRad + 2.0 * PI * idx / sides
            Pair(cx + radius * cos(a).toFloat(), cy + radius * sin(a).toFloat())
        }
        val t = cornerRound.coerceIn(0.05f, 0.42f)
        for (i in 0 until sides) {
            val prev = pts[(i + sides - 1) % sides]
            val curr = pts[i]
            val next = pts[(i + 1) % sides]
            val startX = curr.first + (prev.first - curr.first) * t
            val startY = curr.second + (prev.second - curr.second) * t
            val endX = curr.first + (next.first - curr.first) * t
            val endY = curr.second + (next.second - curr.second) * t
            if (i == 0) moveTo(startX, startY) else lineTo(startX, startY)
            quadraticTo(curr.first, curr.second, endX, endY)
        }
        close()
    }
}
