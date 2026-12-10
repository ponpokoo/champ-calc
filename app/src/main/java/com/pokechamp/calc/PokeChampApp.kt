package com.pokechamp.calc

import android.app.Application
import com.pokechamp.calc.di.AppContainer
import com.pokechamp.calc.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PokeChampApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this, appScope)
        // Warm up offline master data & default party asynchronously for instant cold start
        appScope.launch {
            runCatching { container.masterDataRepository.load() }
        }
        appScope.launch {
            runCatching { container.localPartyRepository.ensureDefaultPartyExists() }
        }
    }
}
