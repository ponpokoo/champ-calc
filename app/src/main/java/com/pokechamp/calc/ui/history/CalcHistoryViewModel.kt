package com.pokechamp.calc.ui.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.CalcHistoryRepository
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.domain.model.PokemonSpecies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class CalcHistoryUiItem(
    val entity: SavedCalcResultEntity,
    val attackerSpecies: PokemonSpecies?,
    val defenderSpecies: PokemonSpecies?
)

@Immutable
data class CalcHistoryUiState(
    val isLoading: Boolean = true,
    val items: List<CalcHistoryUiItem> = emptyList()
)

class CalcHistoryViewModel(
    private val calcHistoryRepository: CalcHistoryRepository,
    private val masterDataRepository: MasterDataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalcHistoryUiState(isLoading = true))
    val uiState: StateFlow<CalcHistoryUiState> = _uiState.asStateFlow()

    private val speciesMapFlow = MutableStateFlow<Map<String, PokemonSpecies>>(emptyMap())

    init {
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.Default) { masterDataRepository.load() }
            speciesMapFlow.value = snapshot.pokemonById
        }

        viewModelScope.launch {
            combine(
                calcHistoryRepository.observeSavedResults(),
                speciesMapFlow
            ) { entries, speciesById ->
                entries.map { entry ->
                    CalcHistoryUiItem(
                        entity = entry,
                        attackerSpecies = speciesById[entry.attackerSpeciesId],
                        defenderSpecies = speciesById[entry.defenderSpeciesId]
                    )
                }
            }.collect { mapped ->
                _uiState.update { it.copy(isLoading = false, items = mapped) }
            }
        }
    }

    fun togglePinned(id: Long, currentPinned: Boolean) {
        viewModelScope.launch {
            calcHistoryRepository.setPinned(id, !currentPinned)
        }
    }

    fun deleteResult(id: Long) {
        viewModelScope.launch {
            calcHistoryRepository.deleteResult(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            calcHistoryRepository.clearAll()
        }
    }

    fun buildShareAllText(): String {
        val current = _uiState.value.items
        if (current.isEmpty()) return ""
        return buildString {
            appendLine("【Pokémon Champions ダメージ計算メモ (${current.size}件)】")
            current.forEachIndexed { idx, item ->
                val pinMark = if (item.entity.isPinned) "★ " else ""
                appendLine("${idx + 1}. $pinMark${item.entity.shareTextJa}")
            }
        }.trim()
    }

    class Factory(
        private val calcHistoryRepository: CalcHistoryRepository,
        private val masterDataRepository: MasterDataRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalcHistoryViewModel(calcHistoryRepository, masterDataRepository) as T
        }
    }
}
