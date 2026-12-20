package com.pokechamp.calc.ui.testing

import com.pokechamp.calc.data.local.ThemeMode
import com.pokechamp.calc.data.local.UserPreferences
import com.pokechamp.calc.data.local.UserPreferencesRepository
import com.pokechamp.calc.data.local.VoiceSound
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class InMemoryUserPreferencesRepository : UserPreferencesRepository {
    private val state = MutableStateFlow(UserPreferences())
    override val preferences: Flow<UserPreferences> = state

    override suspend fun setBattleFormat(format: String) {
        val normalized = if (format.equals("DOUBLES", ignoreCase = true)) "DOUBLES" else "SINGLES"
        state.update { it.copy(battleFormat = normalized) }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.update { it.copy(themeMode = mode) }
    }

    override suspend fun setVoiceSound(sound: VoiceSound, enabled: Boolean) {
        state.update { it.copy(voiceSounds = if (enabled) it.voiceSounds + sound else it.voiceSounds - sound) }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        state.update { it.copy(dynamicColor = enabled) }
    }

    override suspend fun setRegulationFilter(regulationId: String) {
        state.update { it.copy(regulationFilter = regulationId) }
    }

    override suspend fun setLegalOnlyInCurrentReg(legalOnly: Boolean) {
        state.update { it.copy(legalOnlyInCurrentReg = legalOnly) }
    }

    override suspend fun setActivePartyId(partyId: Long?) {
        state.update { it.copy(activePartyId = partyId) }
    }

    override suspend fun recordRecentPokemon(pokemonId: String, maxEntries: Int) = Unit

    override suspend fun recordRecentMove(moveId: String, maxEntries: Int) = Unit
}
