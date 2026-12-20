package com.pokechamp.calc.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.UserPreferences
import com.pokechamp.calc.data.local.UserPreferencesRepository
import com.pokechamp.calc.data.local.VoiceSound
import com.pokechamp.calc.domain.model.BattleFormat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val defaultDoubles: Boolean = false,
    val dynamicColor: Boolean = true,
    val voiceSounds: Set<VoiceSound> = emptySet(),
    val versionInfo: AppVersionInfo = AppLicenseCatalog.currentVersion()
)

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val onDefaultBattleFormatChanged: (BattleFormat) -> Unit = {},
    private val versionInfo: AppVersionInfo = AppLicenseCatalog.currentVersion()
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = userPreferencesRepository.preferences
        .map { prefs -> prefs.toSettingsUiState(versionInfo) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(versionInfo = versionInfo)
        )

    fun setDefaultDoubles(enabled: Boolean) {
        val format = if (enabled) BattleFormat.DOUBLES else BattleFormat.SINGLES
        viewModelScope.launch {
            runCatching { userPreferencesRepository.setBattleFormat(format.name) }
            onDefaultBattleFormatChanged(format)
        }
    }

    fun setVoiceSound(sound: VoiceSound, enabled: Boolean) {
        viewModelScope.launch {
            runCatching { userPreferencesRepository.setVoiceSound(sound, enabled) }
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { userPreferencesRepository.setDynamicColor(enabled) }
        }
    }

    class Factory(
        private val userPreferencesRepository: UserPreferencesRepository,
        private val onDefaultBattleFormatChanged: (BattleFormat) -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                userPreferencesRepository = userPreferencesRepository,
                onDefaultBattleFormatChanged = onDefaultBattleFormatChanged
            ) as T
        }
    }
}

private fun UserPreferences.toSettingsUiState(versionInfo: AppVersionInfo): SettingsUiState =
    SettingsUiState(
        defaultDoubles = battleFormat.equals("DOUBLES", ignoreCase = true),
        dynamicColor = dynamicColor,
        voiceSounds = voiceSounds,
        versionInfo = versionInfo
    )
