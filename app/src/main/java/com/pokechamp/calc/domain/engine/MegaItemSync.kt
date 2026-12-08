package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.PokemonSpecies

data class MegaItemSyncResult(
    val species: PokemonSpecies,
    val itemId: String?,
    val abilityId: String?,
    val isMega: Boolean,
    val speciesChanged: Boolean
)

/**
 * Pure domain rules keeping Mega Evolution forms and held Mega Stones strictly synchronized:
 * - Selecting a Mega Stone compatible with the current Pokemon auto-switches to that Mega form.
 * - Selecting any non-matching item (or null) while Mega Evolved reverts to the base form.
 * - Directly selecting a Mega form resolves its required Mega Stone when available.
 */
object MegaItemSync {

    fun requiredMegaStoneIdFor(
        species: PokemonSpecies,
        allSpecies: List<PokemonSpecies>
    ): String? {
        if (!species.isMega) return null
        val baseSpecies = allSpecies.firstOrNull { it.id == species.baseSpeciesId } ?: return null
        return baseSpecies.megaForms
            .firstOrNull { it.megaPokemonId == species.id }
            ?.requiredItemId
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Resolves the generic "mega_stone_compatible" placeholder to the species' concrete
     * Mega Stone item ID (e.g. "venusaurite" -> フシギバナイト) when available.
     */
    fun resolveConcreteMegaStoneId(
        species: PokemonSpecies?,
        itemId: String?,
        allSpecies: List<PokemonSpecies>
    ): String? {
        if (species == null || itemId != BattleIds.MEGA_STONE_COMPATIBLE) return itemId
        val specific = if (species.isMega) {
            requiredMegaStoneIdFor(species, allSpecies)
        } else {
            species.megaForms.firstOrNull()?.requiredItemId?.takeIf { it.isNotBlank() }
        }
        return specific ?: itemId
    }

    fun resolveDefaultItemForSpecies(
        species: PokemonSpecies,
        presetItemId: String?,
        allSpecies: List<PokemonSpecies>
    ): String? {
        if (!species.isMega) return presetItemId
        return requiredMegaStoneIdFor(species, allSpecies) ?: presetItemId
    }

    /**
     * Resolves the held item when switching from [previousSpecies] to [nextSpecies].
     * - Switching to a Mega form always equips its required Mega Stone when available.
     * - Switching to a non-Mega form clears any previously equipped Mega Stone so a Mega Stone
     *   never leaks onto an unrelated or base-form Pokemon.
     */
    fun resolveItemForSpeciesChange(
        previousSpecies: PokemonSpecies,
        nextSpecies: PokemonSpecies,
        currentItemId: String?,
        allSpecies: List<PokemonSpecies>
    ): String? {
        if (nextSpecies.isMega) {
            return requiredMegaStoneIdFor(nextSpecies, allSpecies)
                ?: currentItemId?.takeIf { BattleIds.isMegaStone(it) }
                ?: BattleIds.MEGA_STONE_COMPATIBLE
        }
        val wasMegaStone = BattleIds.isMegaStone(currentItemId) ||
            (previousSpecies.isMega && currentItemId == requiredMegaStoneIdFor(previousSpecies, allSpecies))
        if (wasMegaStone) return null
        return currentItemId
    }

    fun resolveItemSelection(
        currentSpecies: PokemonSpecies,
        currentAbilityId: String?,
        selectedItem: ItemData?,
        allSpecies: List<PokemonSpecies>
    ): MegaItemSyncResult {
        val baseSpecies = if (currentSpecies.isMega) {
            allSpecies.firstOrNull { it.id == currentSpecies.baseSpeciesId } ?: currentSpecies
        } else {
            currentSpecies
        }

        // Consolidated picker item "メガストーン（対応）":
        // Keep current Mega form if already Mega; otherwise evolve into the first Mega form if available.
        if (selectedItem?.id == BattleIds.MEGA_STONE_COMPATIBLE) {
            if (currentSpecies.isMega) {
                val stoneId = requiredMegaStoneIdFor(currentSpecies, allSpecies) ?: selectedItem.id
                return MegaItemSyncResult(
                    species = currentSpecies,
                    itemId = stoneId,
                    abilityId = currentAbilityId,
                    isMega = true,
                    speciesChanged = false
                )
            }
            val preferredLink = baseSpecies.megaForms.firstOrNull {
                it.labelJa.endsWith("Z", ignoreCase = true) || it.megaPokemonId.endsWith("_z", ignoreCase = true)
            } ?: baseSpecies.megaForms.firstOrNull()
            val megaSpecies = preferredLink?.let { link ->
                allSpecies.firstOrNull { it.id == link.megaPokemonId }
            }
            if (preferredLink != null && megaSpecies != null) {
                return MegaItemSyncResult(
                    species = megaSpecies,
                    itemId = preferredLink.requiredItemId.ifBlank { selectedItem.id },
                    abilityId = megaSpecies.abilityIds.firstOrNull(),
                    isMega = true,
                    speciesChanged = megaSpecies.id != currentSpecies.id
                )
            }
            return MegaItemSyncResult(
                species = currentSpecies,
                itemId = selectedItem.id,
                abilityId = currentAbilityId,
                isMega = false,
                speciesChanged = false
            )
        }

        val matchingMegaLink = if (selectedItem != null && selectedItem.category == ItemCategory.MEGA_STONE) {
            baseSpecies.megaForms.firstOrNull { link ->
                link.requiredItemId == selectedItem.id ||
                    (selectedItem.megaTargetFormId != null && link.megaPokemonId == selectedItem.megaTargetFormId)
            }
        } else {
            null
        }

        if (matchingMegaLink != null) {
            val megaSpecies = allSpecies.firstOrNull { it.id == matchingMegaLink.megaPokemonId }
            if (megaSpecies != null) {
                val changed = megaSpecies.id != currentSpecies.id
                val nextAbility = if (changed) megaSpecies.abilityIds.firstOrNull() else currentAbilityId
                return MegaItemSyncResult(
                    species = megaSpecies,
                    itemId = selectedItem?.id,
                    abilityId = nextAbility,
                    isMega = true,
                    speciesChanged = changed
                )
            }
        }

        if (currentSpecies.isMega && baseSpecies.id != currentSpecies.id) {
            return MegaItemSyncResult(
                species = baseSpecies,
                itemId = selectedItem?.id,
                abilityId = baseSpecies.abilityIds.firstOrNull(),
                isMega = false,
                speciesChanged = true
            )
        }

        return MegaItemSyncResult(
            species = currentSpecies,
            itemId = selectedItem?.id,
            abilityId = currentAbilityId,
            isMega = currentSpecies.isMega,
            speciesChanged = false
        )
    }

    fun applyItemSelection(
        side: BattleSide,
        selectedItem: ItemData?,
        allSpecies: List<PokemonSpecies>
    ): Pair<BattleSide, Boolean> {
        val resolved = resolveItemSelection(
            currentSpecies = side.species,
            currentAbilityId = side.abilityId,
            selectedItem = selectedItem,
            allSpecies = allSpecies
        )
        val nextSide = side.copy(
            species = resolved.species,
            abilityId = resolved.abilityId,
            abilityActive = if (resolved.speciesChanged) resolved.abilityId != null else side.abilityActive,
            isAbilityBoosted = if (resolved.speciesChanged) false else side.isAbilityBoosted,
            itemId = resolved.itemId,
            itemActive = resolved.itemId != null,
            gimmick = if (resolved.isMega) {
                GimmickState.MegaEvolved(
                    megaPokemonId = resolved.species.id,
                    megaStoneItemId = resolved.itemId.orEmpty()
                )
            } else {
                GimmickState.None
            },
            customTypes = if (resolved.speciesChanged) null else side.customTypes
        )
        return nextSide to resolved.speciesChanged
    }
}
