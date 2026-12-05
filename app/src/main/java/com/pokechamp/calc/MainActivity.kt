package com.pokechamp.calc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.pokechamp.calc.ui.navigation.PokeChampAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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
