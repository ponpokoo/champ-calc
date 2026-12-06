package com.pokechamp.calc.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * ダークモードは一時的に無効化している（常にライトテーマを適用）。
 * ダーク配色の定義は Color.kt に残しており、再設計後に [themeMode] の分岐を戻して復活させる。
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun ChampionsCalcTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicLightColorScheme(context)
    } else {
        ChampionsLightColorScheme
    }

    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val motionScheme = if (reduceMotion) {
        MotionScheme.standard()
    } else {
        MotionScheme.expressive()
    }

    CompositionLocalProvider(
        LocalTypeColorScheme provides LightPokemonTypeColors,
        LocalBattleSemanticColors provides LightBattleSemanticColors,
        LocalSectionToneScheme provides LightSectionTones
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = ChampionsShapes,
            typography = ChampionsTypography,
            content = content
        )
    }
}
