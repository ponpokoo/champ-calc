package com.pokechamp.calc.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Saved "My Pokemon" configuration persisted in Room.
 * Uses primitive IDs so local persistence stays decoupled from domain/master loading.
 * Champions rules: Lv.50 fixed, IV31 fixed, SP 0..32 per stat, max 66 total.
 */
@Entity(
    tableName = "saved_pokemon",
    indices = [Index(value = ["speciesId"]), Index(value = ["updatedAtMillis"])]
)
data class SavedPokemonEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val nickname: String = "",
    val speciesId: String,
    val megaPokemonId: String? = null,
    val isMegaDefault: Boolean = false,
    val natureName: String = "SERIOUS",
    val abilityId: String? = null,
    val itemId: String? = null,
    val spHp: Int = 0,
    val spAtk: Int = 0,
    val spDef: Int = 0,
    val spSpa: Int = 0,
    val spSpd: Int = 0,
    val spSpe: Int = 0,
    val move1Id: String? = null,
    val move2Id: String? = null,
    val move3Id: String? = null,
    val move4Id: String? = null,
    val notes: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val totalSp: Int
        get() = spHp + spAtk + spDef + spSpa + spSpd + spSpe

    val moveIds: List<String>
        get() = listOfNotNull(move1Id, move2Id, move3Id, move4Id).filter { it.isNotBlank() }

    companion object {
        const val MAX_SP_PER_STAT = 32
        const val MAX_SP_TOTAL = 66
    }
}

/**
 * A 6-slot battle team persisted in Room.
 * [format] is "SINGLES" or "DOUBLES".
 */
@Entity(
    tableName = "parties",
    indices = [Index(value = ["updatedAtMillis"])]
)
data class PartyEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val format: String = "SINGLES",
    val regulationId: String = "M-D",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Join entity binding a [SavedPokemonEntity] to a specific slot (0..5) of a [PartyEntity].
 */
@Entity(
    tableName = "party_slots",
    primaryKeys = ["partyId", "slotIndex"],
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SavedPokemonEntity::class,
            parentColumns = ["id"],
            childColumns = ["savedPokemonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["partyId"]),
        Index(value = ["savedPokemonId"])
    ]
)
data class PartySlotEntity(
    val partyId: Long,
    val slotIndex: Int,
    val savedPokemonId: Long
) {
    companion object {
        const val MAX_SLOTS = 6
    }
}

/**
 * Persisted damage calculation (or additive timeline) snapshot for history & sharing.
 */
@Entity(
    tableName = "saved_calc_results",
    indices = [Index(value = ["isPinned", "createdAtMillis"])]
)
data class SavedCalcResultEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val titleJa: String,
    val attackerSpeciesId: String,
    val attackerNameJa: String,
    val attackerIsMega: Boolean = false,
    val defenderSpeciesId: String,
    val defenderNameJa: String,
    val defenderIsMega: Boolean = false,
    val moveId: String,
    val moveNameJa: String,
    val moveTypeName: String,
    val battleFormat: String = "SINGLES",
    val defenderStartHpPercent: Int = 100,
    val minDamage: Int,
    val maxDamage: Int,
    val defenderMaxHp: Int,
    val minPercent: Double,
    val maxPercent: Double,
    val koSummaryJa: String,
    val koVerdictName: String = "GUARANTEED_SURVIVE",
    val hitsToKoMax: Int = 0,
    val spreadSummaryJa: String = "",
    val conditionsSummaryJa: String = "",
    val shareTextJa: String,
    val isTimeline: Boolean = false,
    val timelineStepCount: Int = 0,
    val calcSnapshotJson: String? = null
)
