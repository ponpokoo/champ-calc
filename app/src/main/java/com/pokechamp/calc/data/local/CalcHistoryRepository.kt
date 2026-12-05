package com.pokechamp.calc.data.local

import com.pokechamp.calc.data.local.dao.SavedCalcResultDao
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import kotlinx.coroutines.flow.Flow

interface CalcHistoryRepository {
    fun observeSavedResults(): Flow<List<SavedCalcResultEntity>>
    suspend fun saveResult(entry: SavedCalcResultEntity): Long
    suspend fun setPinned(id: Long, pinned: Boolean)
    suspend fun deleteResult(id: Long)
    suspend fun clearAll()
}

class RoomCalcHistoryRepository(
    private val savedCalcResultDao: SavedCalcResultDao
) : CalcHistoryRepository {

    override fun observeSavedResults(): Flow<List<SavedCalcResultEntity>> =
        savedCalcResultDao.observeSavedResults()

    override suspend fun saveResult(entry: SavedCalcResultEntity): Long {
        val sanitized = entry.copy(
            id = 0L,
            battleFormat = if (entry.battleFormat.equals("DOUBLES", ignoreCase = true)) {
                "DOUBLES"
            } else {
                "SINGLES"
            },
            defenderStartHpPercent = entry.defenderStartHpPercent.coerceIn(1, 100)
        )
        return savedCalcResultDao.insert(sanitized)
    }

    override suspend fun setPinned(id: Long, pinned: Boolean) {
        savedCalcResultDao.setPinned(id, pinned)
    }

    override suspend fun deleteResult(id: Long) {
        savedCalcResultDao.deleteById(id)
    }

    override suspend fun clearAll() {
        savedCalcResultDao.clearAll()
    }
}
