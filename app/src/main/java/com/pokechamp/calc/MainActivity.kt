package com.pokechamp.calc

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.pokechamp.calc.ui.navigation.PokeChampAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // ダークモードは一時無効化中: 端末設定に関わらずライト用のシステムバー（暗いアイコン）を使う
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
            )
        )

        val appContainer = (application as PokeChampApp).container

        setContent {
            PokeChampAppRoot(
                localPartyRepository = appContainer.localPartyRepository,
                calcHistoryRepository = appContainer.calcHistoryRepository,
                userPreferencesRepository = appContainer.userPreferencesRepository,
                masterDataRepository = appContainer.masterDataRepository
            )
        }
    }
}
