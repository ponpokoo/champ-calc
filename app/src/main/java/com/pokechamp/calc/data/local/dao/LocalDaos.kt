package com.pokechamp.calc.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.pokechamp.calc.data.local.entity.PartyEntity
import com.pokechamp.calc.data.local.entity.PartySlotEntity
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedPokemonDao {
    @Query("SELECT * FROM saved_pokemon ORDER BY updatedAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<SavedPokemonEntity>>

    @Query("SELECT * FROM saved_pokemon WHERE id = :id")
    fun observeById(id: Long): Flow<SavedPokemonEntity?>

    @Query("SELECT * FROM saved_pokemon WHERE id = :id")
    suspend fun getById(id: Long): SavedPokemonEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SavedPokemonEntity): Long

    @Update
    suspend fun update(entity: SavedPokemonEntity): Int

    @Query("DELETE FROM saved_pokemon WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties ORDER BY updatedAtMillis DESC, id ASC")
    fun observeAllParties(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE id = :partyId")
    fun observePartyById(partyId: Long): Flow<PartyEntity?>

    @Query("SELECT * FROM parties WHERE id = :partyId")
    suspend fun getPartyById(partyId: Long): PartyEntity?

    @Query("SELECT COUNT(*) FROM parties")
    suspend fun getPartyCount(): Int

    @Query("SELECT id FROM parties ORDER BY id ASC LIMIT 1")
    suspend fun getFirstPartyId(): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertParty(party: PartyEntity): Long

    @Update
    suspend fun updateParty(party: PartyEntity)

    @Query("DELETE FROM parties WHERE id = :partyId")
    suspend fun deletePartyById(partyId: Long)

    @Query(
        """
        SELECT DISTINCT savedPokemonId FROM party_slots
        WHERE partyId = :partyId
        AND savedPokemonId NOT IN (
            SELECT savedPokemonId FROM party_slots WHERE partyId != :partyId
        )
        """
    )
    suspend fun getExclusivePokemonIdsForParty(partyId: Long): List<Long>

    @Query("SELECT * FROM party_slots ORDER BY partyId ASC, slotIndex ASC")
    fun observeAllSlots(): Flow<List<PartySlotEntity>>

    @Query("SELECT * FROM party_slots WHERE partyId = :partyId ORDER BY slotIndex ASC")
    fun observeSlotsForParty(partyId: Long): Flow<List<PartySlotEntity>>

    @Query("SELECT * FROM party_slots WHERE partyId = :partyId AND slotIndex = :slotIndex")
    suspend fun getSlot(partyId: Long, slotIndex: Int): PartySlotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlot(slot: PartySlotEntity)

    @Query("DELETE FROM party_slots WHERE partyId = :partyId AND slotIndex = :slotIndex")
    suspend fun clearSlot(partyId: Long, slotIndex: Int)

    @Query("DELETE FROM party_slots WHERE partyId = :partyId")
    suspend fun clearAllSlotsForParty(partyId: Long)

    @Query("UPDATE parties SET updatedAtMillis = :updatedAtMillis WHERE id = :partyId")
    suspend fun touchParty(partyId: Long, updatedAtMillis: Long)

    @Transaction
    suspend fun swapSlots(partyId: Long, indexA: Int, indexB: Int, nowMillis: Long) {
        if (indexA == indexB) return
        val slotA = getSlot(partyId, indexA)
        val slotB = getSlot(partyId, indexB)
        clearSlot(partyId, indexA)
        clearSlot(partyId, indexB)
        if (slotA != null) {
            upsertSlot(PartySlotEntity(partyId = partyId, slotIndex = indexB, savedPokemonId = slotA.savedPokemonId))
        }
        if (slotB != null) {
            upsertSlot(PartySlotEntity(partyId = partyId, slotIndex = indexA, savedPokemonId = slotB.savedPokemonId))
        }
        touchParty(partyId, nowMillis)
    }
}

@Dao
interface SavedCalcResultDao {
    @Query("SELECT * FROM saved_calc_results ORDER BY isPinned DESC, createdAtMillis DESC, id DESC")
    fun observeSavedResults(): Flow<List<SavedCalcResultEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: SavedCalcResultEntity): Long

    @Query("UPDATE saved_calc_results SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM saved_calc_results WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_calc_results")
    suspend fun clearAll()
}
