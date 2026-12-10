package com.pokechamp.calc.data.local

import androidx.room.withTransaction
import com.pokechamp.calc.data.local.dao.PartyDao
import com.pokechamp.calc.data.local.dao.SavedPokemonDao
import com.pokechamp.calc.data.local.entity.PartyEntity
import com.pokechamp.calc.data.local.entity.PartySlotEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PartySlotWithPokemon(
    val slotIndex: Int,
    val pokemon: SavedPokemonEntity
)

data class PartyWithSlots(
    val party: PartyEntity,
    val slots: List<PartySlotWithPokemon>
) {
    /** Returns a fixed 6-element list indexed 0..5, with null for empty slots. */
    fun fixedSixSlots(): List<SavedPokemonEntity?> {
        val byIndex = slots.associate { it.slotIndex to it.pokemon }
        return List(PartySlotEntity.MAX_SLOTS) { idx -> byIndex[idx] }
    }

    fun pokemonAt(slotIndex: Int): SavedPokemonEntity? =
        slots.firstOrNull { it.slotIndex == slotIndex }?.pokemon
}

interface LocalPartyRepository {
    fun observeSavedPokemon(): Flow<List<SavedPokemonEntity>>
    fun observeSavedPokemonById(id: Long): Flow<SavedPokemonEntity?>
    suspend fun getSavedPokemonById(id: Long): SavedPokemonEntity?
    suspend fun savePokemon(pokemon: SavedPokemonEntity): Long
    suspend fun duplicatePokemon(id: Long): Long?
    suspend fun deletePokemon(id: Long)

    fun observePartiesWithSlots(): Flow<List<PartyWithSlots>>
    fun observePartyWithSlots(partyId: Long): Flow<PartyWithSlots?>
    suspend fun createParty(
        name: String,
        format: String = "SINGLES",
        regulationId: String = "M-D"
    ): Long
    suspend fun importParty(
        name: String,
        format: String,
        regulationId: String,
        pokemon: List<SavedPokemonEntity>
    ): Long
    suspend fun updatePartyMeta(
        partyId: Long,
        name: String,
        format: String? = null,
        regulationId: String? = null
    )
    suspend fun deleteParty(partyId: Long, deleteExclusivePokemon: Boolean = false)

    suspend fun assignSlot(partyId: Long, slotIndex: Int, savedPokemonId: Long)
    suspend fun clearSlot(partyId: Long, slotIndex: Int)
    suspend fun swapSlots(partyId: Long, indexA: Int, indexB: Int)
    suspend fun ensureDefaultPartyExists(defaultName: String = "マイパーティ 1"): Long
}

class RoomLocalPartyRepository(
    private val database: PokeChampDatabase,
    private val savedPokemonDao: SavedPokemonDao,
    private val partyDao: PartyDao,
    scope: CoroutineScope
) : LocalPartyRepository {

    private val defaultPartyMutex = Mutex()
    private val sharing = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)
    private val savedPokemon = savedPokemonDao.observeAll().shareIn(scope, sharing, replay = 1)

    override fun observeSavedPokemon(): Flow<List<SavedPokemonEntity>> = savedPokemon

    override fun observeSavedPokemonById(id: Long): Flow<SavedPokemonEntity?> =
        savedPokemonDao.observeById(id)

    override suspend fun getSavedPokemonById(id: Long): SavedPokemonEntity? =
        savedPokemonDao.getById(id)

    override suspend fun savePokemon(pokemon: SavedPokemonEntity): Long {
        val sanitized = pokemon.sanitizeSp()
            .copy(updatedAtMillis = System.currentTimeMillis())
        return if (sanitized.id == 0L) {
            savedPokemonDao.insert(sanitized)
        } else {
            val rowsUpdated = savedPokemonDao.update(sanitized)
            if (rowsUpdated > 0) {
                sanitized.id
            } else {
                savedPokemonDao.insert(sanitized.copy(id = 0L))
            }
        }
    }

    override suspend fun duplicatePokemon(id: Long): Long? {
        val existing = savedPokemonDao.getById(id) ?: return null
        val copyName = if (existing.nickname.isBlank()) "" else "${existing.nickname} (コピー)"
        val copy = existing.copy(
            id = 0L,
            nickname = copyName,
            updatedAtMillis = System.currentTimeMillis()
        )
        return savedPokemonDao.insert(copy)
    }

    override suspend fun deletePokemon(id: Long) {
        savedPokemonDao.deleteById(id)
    }

    private val partiesWithSlots =
        combine(
            partyDao.observeAllParties(),
            partyDao.observeAllSlots(),
            savedPokemon
        ) { parties, allSlots, allPokemon ->
            val pokemonById = allPokemon.associateBy { it.id }
            val slotsByParty = allSlots.groupBy { it.partyId }
            parties.map { party ->
                val resolved = slotsByParty[party.id].orEmpty()
                    .mapNotNull { slot ->
                        pokemonById[slot.savedPokemonId]?.let { mon ->
                            PartySlotWithPokemon(slotIndex = slot.slotIndex, pokemon = mon)
                        }
                    }
                    .sortedBy { it.slotIndex }
                PartyWithSlots(party = party, slots = resolved)
            }
        }.shareIn(scope, sharing, replay = 1)

    override fun observePartiesWithSlots(): Flow<List<PartyWithSlots>> = partiesWithSlots

    override fun observePartyWithSlots(partyId: Long): Flow<PartyWithSlots?> =
        combine(
            partyDao.observePartyById(partyId),
            partyDao.observeSlotsForParty(partyId),
            savedPokemon
        ) { party, slots, allPokemon ->
            if (party == null) return@combine null
            val pokemonById = allPokemon.associateBy { it.id }
            val resolved = slots.mapNotNull { slot ->
                pokemonById[slot.savedPokemonId]?.let { mon ->
                    PartySlotWithPokemon(slotIndex = slot.slotIndex, pokemon = mon)
                }
            }.sortedBy { it.slotIndex }
            PartyWithSlots(party = party, slots = resolved)
        }

    override suspend fun createParty(
        name: String,
        format: String,
        regulationId: String
    ): Long {
        val now = System.currentTimeMillis()
        return partyDao.insertParty(
            PartyEntity(
                name = name.trim().ifEmpty { "マイパーティ" },
                format = normalizeFormat(format),
                regulationId = regulationId,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    override suspend fun importParty(
        name: String,
        format: String,
        regulationId: String,
        pokemon: List<SavedPokemonEntity>
    ): Long {
        require(pokemon.size in 1..PartySlotEntity.MAX_SLOTS && pokemon.all { it.id == 0L })
        return database.withTransaction {
            val partyId = createParty(name, format, regulationId)
            pokemon.forEachIndexed { index, member ->
                assignSlot(partyId, index, savePokemon(member))
            }
            partyId
        }
    }

    override suspend fun updatePartyMeta(
        partyId: Long,
        name: String,
        format: String?,
        regulationId: String?
    ) {
        val current = partyDao.getPartyById(partyId) ?: return
        partyDao.updateParty(
            current.copy(
                name = name.trim().ifEmpty { current.name },
                format = format?.let(::normalizeFormat) ?: current.format,
                regulationId = regulationId ?: current.regulationId,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteParty(partyId: Long, deleteExclusivePokemon: Boolean) {
        if (!deleteExclusivePokemon) {
            partyDao.deletePartyById(partyId)
            return
        }
        database.withTransaction {
            val exclusiveIds = partyDao.getExclusivePokemonIdsForParty(partyId)
            partyDao.deletePartyById(partyId)
            exclusiveIds.forEach { savedPokemonDao.deleteById(it) }
        }
    }

    override suspend fun assignSlot(partyId: Long, slotIndex: Int, savedPokemonId: Long) {
        require(slotIndex in 0 until PartySlotEntity.MAX_SLOTS) {
            "slotIndex must be in 0..5, got $slotIndex"
        }
        partyDao.upsertSlot(
            PartySlotEntity(
                partyId = partyId,
                slotIndex = slotIndex,
                savedPokemonId = savedPokemonId
            )
        )
        partyDao.touchParty(partyId, System.currentTimeMillis())
    }

    override suspend fun clearSlot(partyId: Long, slotIndex: Int) {
        require(slotIndex in 0 until PartySlotEntity.MAX_SLOTS) {
            "slotIndex must be in 0..5, got $slotIndex"
        }
        partyDao.clearSlot(partyId, slotIndex)
        partyDao.touchParty(partyId, System.currentTimeMillis())
    }

    override suspend fun swapSlots(partyId: Long, indexA: Int, indexB: Int) {
        require(indexA in 0 until PartySlotEntity.MAX_SLOTS && indexB in 0 until PartySlotEntity.MAX_SLOTS) {
            "Slot indices must be in 0..5"
        }
        partyDao.swapSlots(partyId, indexA, indexB, System.currentTimeMillis())
    }

    override suspend fun ensureDefaultPartyExists(defaultName: String): Long =
        defaultPartyMutex.withLock {
            val existingId = partyDao.getFirstPartyId()
            if (existingId != null) return@withLock existingId
            createParty(name = defaultName, format = "SINGLES", regulationId = "M-D")
        }

    private fun normalizeFormat(format: String): String =
        if (format.equals("DOUBLES", ignoreCase = true)) "DOUBLES" else "SINGLES"

    private fun SavedPokemonEntity.sanitizeSp(): SavedPokemonEntity {
        val h = spHp.coerceIn(0, SavedPokemonEntity.MAX_SP_PER_STAT)
        val a = spAtk.coerceIn(0, SavedPokemonEntity.MAX_SP_PER_STAT)
        val b = spDef.coerceIn(0, SavedPokemonEntity.MAX_SP_PER_STAT)
        val c = spSpa.coerceIn(0, SavedPokemonEntity.MAX_SP_PER_STAT)
        val d = spSpd.coerceIn(0, SavedPokemonEntity.MAX_SP_PER_STAT)
        val s = spSpe.coerceIn(0, SavedPokemonEntity.MAX_SP_PER_STAT)
        require(h + a + b + c + d + s <= SavedPokemonEntity.MAX_SP_TOTAL) {
            "Total SP (${h + a + b + c + d + s}) exceeds Champions limit of ${SavedPokemonEntity.MAX_SP_TOTAL}"
        }
        return copy(spHp = h, spAtk = a, spDef = b, spSpa = c, spSpd = d, spSpe = s)
    }
}
