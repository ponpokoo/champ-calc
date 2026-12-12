package com.pokechamp.calc.ui.testing

import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.PartySlotWithPokemon
import com.pokechamp.calc.data.local.PartyWithSlots
import com.pokechamp.calc.data.local.entity.PartyEntity
import com.pokechamp.calc.data.local.entity.PartySlotEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class InMemoryPartyRepository : LocalPartyRepository {
    private var nextPokemonId = 1L
    private var nextPartyId = 1L

    private val pokemonFlow = MutableStateFlow<List<SavedPokemonEntity>>(emptyList())
    private val partiesFlow = MutableStateFlow<List<PartyEntity>>(emptyList())
    private val slotsFlow = MutableStateFlow<List<PartySlotEntity>>(emptyList())

    override fun observeSavedPokemon(): Flow<List<SavedPokemonEntity>> = pokemonFlow

    override fun observeSavedPokemonById(id: Long): Flow<SavedPokemonEntity?> =
        pokemonFlow.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun getSavedPokemonById(id: Long): SavedPokemonEntity? =
        pokemonFlow.value.firstOrNull { it.id == id }

    override suspend fun savePokemon(pokemon: SavedPokemonEntity): Long {
        return if (pokemon.id == 0L) {
            val id = nextPokemonId++
            val inserted = pokemon.copy(id = id)
            pokemonFlow.update { listOf(inserted) + it }
            id
        } else {
            pokemonFlow.update { list -> list.map { if (it.id == pokemon.id) pokemon else it } }
            pokemon.id
        }
    }

    override suspend fun duplicatePokemon(id: Long): Long? {
        val existing = getSavedPokemonById(id) ?: return null
        val copyName = if (existing.nickname.isBlank()) "" else "${existing.nickname} (コピー)"
        return savePokemon(existing.copy(id = 0L, nickname = copyName))
    }

    override suspend fun deletePokemon(id: Long) {
        pokemonFlow.update { list -> list.filterNot { it.id == id } }
        slotsFlow.update { list -> list.filterNot { it.savedPokemonId == id } }
    }

    override fun observePartiesWithSlots(): Flow<List<PartyWithSlots>> =
        combine(partiesFlow, slotsFlow, pokemonFlow) { parties, slots, mons ->
            val monById = mons.associateBy { it.id }
            parties.map { party ->
                val resolved = slots.filter { it.partyId == party.id }
                    .mapNotNull { slot ->
                        monById[slot.savedPokemonId]?.let { PartySlotWithPokemon(slot.slotIndex, it) }
                    }
                    .sortedBy { it.slotIndex }
                PartyWithSlots(party, resolved)
            }
        }

    override fun observePartyWithSlots(partyId: Long): Flow<PartyWithSlots?> =
        observePartiesWithSlots().map { list -> list.firstOrNull { it.party.id == partyId } }

    override suspend fun createParty(name: String, format: String, regulationId: String): Long {
        val id = nextPartyId++
        val entity = PartyEntity(
            id = id,
            name = name.trim().ifEmpty { "マイパーティ" },
            format = if (format.equals("DOUBLES", ignoreCase = true)) "DOUBLES" else "SINGLES",
            regulationId = regulationId
        )
        partiesFlow.update { it + entity }
        return id
    }

    override suspend fun importParty(
        name: String,
        format: String,
        regulationId: String,
        pokemon: List<SavedPokemonEntity>
    ): Long {
        val partyId = createParty(name, format, regulationId)
        pokemon.forEachIndexed { index, member -> assignSlot(partyId, index, savePokemon(member)) }
        return partyId
    }

    override suspend fun updatePartyMeta(partyId: Long, name: String, format: String?, regulationId: String?) {
        partiesFlow.update { list ->
            list.map { cur ->
                if (cur.id != partyId) cur
                else cur.copy(
                    name = name.trim().ifEmpty { cur.name },
                    format = format?.let { if (it.equals("DOUBLES", ignoreCase = true)) "DOUBLES" else "SINGLES" } ?: cur.format,
                    regulationId = regulationId ?: cur.regulationId
                )
            }
        }
    }

    override suspend fun deleteParty(partyId: Long, deleteExclusivePokemon: Boolean) {
        val exclusiveIds = if (deleteExclusivePokemon) {
            val currentSlots = slotsFlow.value
            val otherPartyIds = currentSlots
                .filter { it.partyId != partyId }
                .map { it.savedPokemonId }
                .toSet()
            currentSlots
                .filter { it.partyId == partyId }
                .map { it.savedPokemonId }
                .filterNot { it in otherPartyIds }
                .toSet()
        } else {
            emptySet()
        }
        partiesFlow.update { list -> list.filterNot { it.id == partyId } }
        slotsFlow.update { list -> list.filterNot { it.partyId == partyId } }
        if (exclusiveIds.isNotEmpty()) {
            pokemonFlow.update { list -> list.filterNot { it.id in exclusiveIds } }
        }
    }

    override suspend fun assignSlot(partyId: Long, slotIndex: Int, savedPokemonId: Long) {
        slotsFlow.update { list ->
            list.filterNot { it.partyId == partyId && it.slotIndex == slotIndex } +
                PartySlotEntity(partyId, slotIndex, savedPokemonId)
        }
    }

    override suspend fun clearSlot(partyId: Long, slotIndex: Int) {
        slotsFlow.update { list -> list.filterNot { it.partyId == partyId && it.slotIndex == slotIndex } }
    }

    override suspend fun swapSlots(partyId: Long, indexA: Int, indexB: Int) {
        if (indexA == indexB) return
        slotsFlow.update { list ->
            val slotA = list.firstOrNull { it.partyId == partyId && it.slotIndex == indexA }
            val slotB = list.firstOrNull { it.partyId == partyId && it.slotIndex == indexB }
            val remaining = list.filterNot { it.partyId == partyId && (it.slotIndex == indexA || it.slotIndex == indexB) }.toMutableList()
            if (slotA != null) remaining.add(PartySlotEntity(partyId, indexB, slotA.savedPokemonId))
            if (slotB != null) remaining.add(PartySlotEntity(partyId, indexA, slotB.savedPokemonId))
            remaining
        }
    }

    override suspend fun ensureDefaultPartyExists(defaultName: String): Long {
        return partiesFlow.value.firstOrNull()?.id ?: createParty(defaultName)
    }
}
