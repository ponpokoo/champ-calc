package com.pokechamp.calc.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pokechamp_user_preferences"
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class VoiceSound(val key: String) {
    RESULT("voice_result"), GUIDANCE("voice_guidance"), READY("voice_ready")
}

data class UserPreferences(
    val battleFormat: String = "SINGLES",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColor: Boolean = true,
    val regulationFilter: String = "M-D",
    val legalOnlyInCurrentReg: Boolean = true,
    val activePartyId: Long? = null,
    val recentPokemonIds: List<String> = emptyList(),
    val recentMoveIds: List<String> = emptyList(),
    val voiceSounds: Set<VoiceSound> = VoiceSound.entries.toSet()
)

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>

    suspend fun setBattleFormat(format: String)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setVoiceSound(sound: VoiceSound, enabled: Boolean)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setRegulationFilter(regulationId: String)
    suspend fun setLegalOnlyInCurrentReg(legalOnly: Boolean)
    suspend fun setActivePartyId(partyId: Long?)
    suspend fun recordRecentPokemon(pokemonId: String, maxEntries: Int = 8)
    suspend fun recordRecentMove(moveId: String, maxEntries: Int = 8)
}

class DataStoreUserPreferencesRepository(
    context: Context
) : UserPreferencesRepository {

    private val dataStore = context.applicationContext.userPreferencesDataStore

    private object Keys {
        val BATTLE_FORMAT = stringPreferencesKey("battle_format")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val REGULATION_FILTER = stringPreferencesKey("regulation_filter")
        val LEGAL_ONLY = booleanPreferencesKey("legal_only_in_current_reg")
        val ACTIVE_PARTY_ID = longPreferencesKey("active_party_id")
        val RECENT_POKEMON_IDS = stringPreferencesKey("recent_pokemon_ids")
        val RECENT_MOVE_IDS = stringPreferencesKey("recent_move_ids")
    }

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE]
            val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.LIGHT
            UserPreferences(
                battleFormat = prefs[Keys.BATTLE_FORMAT] ?: "SINGLES",
                themeMode = themeMode,
                voiceSounds = VoiceSound.entries.filterTo(mutableSetOf()) { prefs[booleanPreferencesKey(it.key)] != false },
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
                regulationFilter = prefs[Keys.REGULATION_FILTER] ?: "M-D",
                legalOnlyInCurrentReg = prefs[Keys.LEGAL_ONLY] ?: true,
                activePartyId = prefs[Keys.ACTIVE_PARTY_ID],
                recentPokemonIds = decodeIdList(prefs[Keys.RECENT_POKEMON_IDS]),
                recentMoveIds = decodeIdList(prefs[Keys.RECENT_MOVE_IDS])
            )
        }

    override suspend fun setBattleFormat(format: String) {
        val normalized = if (format.equals("DOUBLES", ignoreCase = true)) "DOUBLES" else "SINGLES"
        dataStore.edit { it[Keys.BATTLE_FORMAT] = normalized }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setVoiceSound(sound: VoiceSound, enabled: Boolean) {
        dataStore.edit { it[booleanPreferencesKey(sound.key)] = enabled }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setRegulationFilter(regulationId: String) {
        dataStore.edit { it[Keys.REGULATION_FILTER] = regulationId }
    }

    override suspend fun setLegalOnlyInCurrentReg(legalOnly: Boolean) {
        dataStore.edit { it[Keys.LEGAL_ONLY] = legalOnly }
    }

    override suspend fun setActivePartyId(partyId: Long?) {
        dataStore.edit { prefs ->
            if (partyId == null) {
                prefs.remove(Keys.ACTIVE_PARTY_ID)
            } else {
                prefs[Keys.ACTIVE_PARTY_ID] = partyId
            }
        }
    }

    override suspend fun recordRecentPokemon(pokemonId: String, maxEntries: Int) {
        if (pokemonId.isBlank()) return
        dataStore.edit { prefs ->
            val updated = prependUnique(decodeIdList(prefs[Keys.RECENT_POKEMON_IDS]), pokemonId, maxEntries)
            prefs[Keys.RECENT_POKEMON_IDS] = updated.joinToString(",")
        }
    }

    override suspend fun recordRecentMove(moveId: String, maxEntries: Int) {
        if (moveId.isBlank()) return
        dataStore.edit { prefs ->
            val updated = prependUnique(decodeIdList(prefs[Keys.RECENT_MOVE_IDS]), moveId, maxEntries)
            prefs[Keys.RECENT_MOVE_IDS] = updated.joinToString(",")
        }
    }

    private fun decodeIdList(raw: String?): List<String> =
        raw.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }

    private fun prependUnique(current: List<String>, id: String, maxEntries: Int): List<String> =
        (listOf(id) + current.filterNot { it == id }).take(maxEntries.coerceAtLeast(1))
}
