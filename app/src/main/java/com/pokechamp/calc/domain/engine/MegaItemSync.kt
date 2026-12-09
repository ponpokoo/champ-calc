package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MegaFormLink
import com.pokechamp.calc.domain.model.PokemonSpecies

data class MegaItemSyncResult(
    val species: PokemonSpecies,
    val itemId: String?,
    val abilityId: String?,
    val isMega: Boolean,
    val speciesChanged: Boolean
)

object MegaItemSync {

    fun megaFormsFor(species: PokemonSpecies, allSpecies: List<PokemonSpecies>): List<MegaFormLink> =
        if (species.isMega) {
            allSpecies.firstOrNull { it.id == species.baseSpeciesId }?.megaForms.orEmpty()
        } else {
            species.megaForms
        }

    fun preferredMegaForm(forms: List<MegaFormLink>, heldItemId: String?): MegaFormLink? =
        forms.firstOrNull { it.requiredItemId == heldItemId }
            ?: forms.firstOrNull {
                it.labelJa.endsWith("Z", ignoreCase = true) ||
                    it.megaPokemonId.endsWith("_z", ignoreCase = true)
            }
            ?: forms.firstOrNull()

    fun requiredMegaStoneIdFor(
        species: PokemonSpecies,
        allSpecies: List<PokemonSpecies>
    ): String? {
        if (!species.isMega) return null
        return megaFormsFor(species, allSpecies)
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
            preferredMegaForm(species.megaForms, null)?.requiredItemId?.takeIf { it.isNotBlank() }
        }
        return specific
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
     * - Returning to the base form keeps the held item. Choosing another species clears its predecessor's Mega Stone.
     */
    fun resolveItemForSpeciesChange(
        previousSpecies: PokemonSpecies,
        nextSpecies: PokemonSpecies,
        currentItemId: String?,
        allSpecies: List<PokemonSpecies>
    ): String? {
        val resolvedItemId = resolveConcreteMegaStoneId(previousSpecies, currentItemId, allSpecies)
        if (nextSpecies.isMega) {
            return requiredMegaStoneIdFor(nextSpecies, allSpecies)
                ?: resolvedItemId?.takeIf { BattleIds.isMegaStone(it) }
        }
        if (previousSpecies.baseSpeciesId == nextSpecies.baseSpeciesId) return resolvedItemId
        val wasMegaStone = BattleIds.isMegaStone(resolvedItemId) ||
            (previousSpecies.isMega && resolvedItemId == requiredMegaStoneIdFor(previousSpecies, allSpecies))
        if (wasMegaStone) return null
        return resolvedItemId
    }

    fun resolveItemSelection(
        currentSpecies: PokemonSpecies,
        currentAbilityId: String?,
        selectedItem: ItemData?,
        allSpecies: List<PokemonSpecies>
    ): MegaItemSyncResult {
        val itemId = resolveConcreteMegaStoneId(currentSpecies, selectedItem?.id, allSpecies)
        val requiredStone = requiredMegaStoneIdFor(currentSpecies, allSpecies)
        val species = if (currentSpecies.isMega && (itemId == null || itemId != requiredStone)) {
            allSpecies.firstOrNull { it.id == currentSpecies.baseSpeciesId } ?: currentSpecies
        } else {
            currentSpecies
        }
        val speciesChanged = species.id != currentSpecies.id
        return MegaItemSyncResult(
            species = species,
            itemId = itemId,
            abilityId = if (speciesChanged) species.abilityIds.firstOrNull() else currentAbilityId,
            isMega = species.isMega,
            speciesChanged = speciesChanged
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
