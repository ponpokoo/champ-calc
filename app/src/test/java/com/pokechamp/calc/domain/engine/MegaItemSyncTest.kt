package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FormType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MegaFormLink
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MegaItemSyncTest {

    private val charizard = PokemonSpecies(
        id = "charizard",
        dexNumber = 6,
        baseSpeciesId = "charizard",
        formType = FormType.BASE,
        nameJa = "リザードン",
        nameEn = "Charizard",
        types = listOf(PokemonType.FIRE, PokemonType.FLYING),
        baseStats = BaseStats(78, 84, 78, 109, 85, 100),
        weightKg = 90.5,
        abilityIds = listOf("blaze"),
        megaForms = listOf(
            MegaFormLink("charizard_mega_x", "charizardite_x", "メガリザードンX"),
            MegaFormLink("charizard_mega_y", "charizardite_y", "メガリザードンY")
        )
    )

    private val megaCharizardX = PokemonSpecies(
        id = "charizard_mega_x",
        dexNumber = 6,
        baseSpeciesId = "charizard",
        formType = FormType.MEGA,
        nameJa = "メガリザードンX",
        nameEn = "Mega Charizard X",
        types = listOf(PokemonType.FIRE, PokemonType.DRAGON),
        baseStats = BaseStats(78, 130, 111, 130, 85, 100),
        weightKg = 110.5,
        abilityIds = listOf("tough_claws")
    )

    private val megaCharizardY = PokemonSpecies(
        id = "charizard_mega_y",
        dexNumber = 6,
        baseSpeciesId = "charizard",
        formType = FormType.MEGA,
        nameJa = "メガリザードンY",
        nameEn = "Mega Charizard Y",
        types = listOf(PokemonType.FIRE, PokemonType.FLYING),
        baseStats = BaseStats(78, 104, 78, 159, 115, 100),
        weightKg = 100.5,
        abilityIds = listOf("drought")
    )

    private val allSpecies = listOf(charizard, megaCharizardX, megaCharizardY)

    private val charizarditeX = ItemData(
        id = "charizardite_x",
        nameJa = "リザードナイトX",
        nameEn = "Charizardite X",
        category = ItemCategory.MEGA_STONE,
        megaTargetFormId = "charizard_mega_x"
    )

    private val charizarditeY = ItemData(
        id = "charizardite_y",
        nameJa = "リザードナイトY",
        nameEn = "Charizardite Y",
        category = ItemCategory.MEGA_STONE,
        megaTargetFormId = "charizard_mega_y"
    )

    private val garchompite = ItemData(
        id = "garchompite",
        nameJa = "ガブリアスナイト",
        nameEn = "Garchompite",
        category = ItemCategory.MEGA_STONE,
        megaTargetFormId = "garchomp_mega"
    )

    private val lifeOrb = ItemData(
        id = "life_orb",
        nameJa = "いのちのたま",
        nameEn = "Life Orb",
        category = ItemCategory.POWER_BOOST
    )

    @Test
    fun selectingMatchingMegaStoneKeepsBaseFormAndAbility() {
        val baseSide = BattleSide(species = charizard, abilityId = "blaze")
        val (updated, changed) = MegaItemSync.applyItemSelection(baseSide, charizarditeX, allSpecies)

        assertFalse(changed)
        assertEquals("charizard", updated.species.id)
        assertEquals("charizardite_x", updated.itemId)
        assertTrue(updated.itemActive)
        assertEquals("blaze", updated.abilityId)
        assertEquals(GimmickState.None, updated.gimmick)
    }

    @Test
    fun selectingAlternateMegaStoneRevertsToBaseFormAndSetsManualTarget() {
        val megaXSide = BattleSide(
            species = megaCharizardX,
            abilityId = "tough_claws",
            itemId = "charizardite_x",
            gimmick = GimmickState.MegaEvolved("charizard_mega_x", "charizardite_x")
        )
        val (updated, changed) = MegaItemSync.applyItemSelection(megaXSide, charizarditeY, allSpecies)

        assertTrue(changed)
        assertEquals("charizard", updated.species.id)
        assertEquals("charizardite_y", updated.itemId)
        assertEquals("blaze", updated.abilityId)
        assertEquals(GimmickState.None, updated.gimmick)
        val forms = MegaItemSync.megaFormsFor(updated.species, allSpecies)
        assertEquals("charizard_mega_y", MegaItemSync.preferredMegaForm(forms, updated.itemId)?.megaPokemonId)
    }

    @Test
    fun selectingNormalItemWhileMegaRevertsToBaseForm() {
        val megaXSide = BattleSide(
            species = megaCharizardX,
            abilityId = "tough_claws",
            itemId = "charizardite_x",
            gimmick = GimmickState.MegaEvolved("charizard_mega_x", "charizardite_x")
        )
        val (updated, changed) = MegaItemSync.applyItemSelection(megaXSide, lifeOrb, allSpecies)

        assertTrue(changed)
        assertEquals("charizard", updated.species.id)
        assertEquals("life_orb", updated.itemId)
        assertEquals("blaze", updated.abilityId)
        assertEquals(GimmickState.None, updated.gimmick)
    }

    @Test
    fun clearingItemWhileMegaRevertsToBaseForm() {
        val megaXSide = BattleSide(
            species = megaCharizardX,
            abilityId = "tough_claws",
            itemId = "charizardite_x",
            gimmick = GimmickState.MegaEvolved("charizard_mega_x", "charizardite_x")
        )
        val (updated, changed) = MegaItemSync.applyItemSelection(megaXSide, null, allSpecies)

        assertTrue(changed)
        assertEquals("charizard", updated.species.id)
        assertNull(updated.itemId)
        assertFalse(updated.itemActive)
        assertEquals("blaze", updated.abilityId)
        assertEquals(GimmickState.None, updated.gimmick)
    }

    @Test
    fun selectingUnrelatedMegaStoneWhileMegaRevertsToBaseForm() {
        val megaXSide = BattleSide(
            species = megaCharizardX,
            abilityId = "tough_claws",
            itemId = "charizardite_x",
            gimmick = GimmickState.MegaEvolved("charizard_mega_x", "charizardite_x")
        )
        val (updated, changed) = MegaItemSync.applyItemSelection(megaXSide, garchompite, allSpecies)

        assertTrue(changed)
        assertEquals("charizard", updated.species.id)
        assertEquals("garchompite", updated.itemId)
        assertEquals(GimmickState.None, updated.gimmick)
    }

    @Test
    fun resolveDefaultItemForMegaSpeciesReturnsRequiredMegaStone() {
        val itemId = MegaItemSync.resolveDefaultItemForSpecies(
            species = megaCharizardX,
            presetItemId = null,
            allSpecies = allSpecies
        )
        assertEquals("charizardite_x", itemId)
    }

    @Test
    fun selectingGenericCompatibleMegaStoneResolvesStoneWithoutChangingForm() {
        val genericCompatible = ItemData(
            id = BattleIds.MEGA_STONE_COMPATIBLE,
            nameJa = "メガストーン（対応）",
            nameEn = "Mega Stone (Compatible)",
            category = ItemCategory.MEGA_STONE
        )
        val baseSide = BattleSide(species = charizard, abilityId = "blaze")
        val (baseWithStone, changed) = MegaItemSync.applyItemSelection(baseSide, genericCompatible, allSpecies)
        assertFalse(changed)
        assertEquals("charizard", baseWithStone.species.id)
        assertEquals("charizardite_x", baseWithStone.itemId)
        assertEquals(GimmickState.None, baseWithStone.gimmick)

        // Re-selecting compatible Mega Stone while already Mega Y keeps Mega Y (does not revert to base!)
        val megaYSide = BattleSide(
            species = megaCharizardY,
            abilityId = "drought",
            itemId = "charizardite_y",
            gimmick = GimmickState.MegaEvolved("charizard_mega_y", "charizardite_y")
        )
        val (kept, keptChanged) = MegaItemSync.applyItemSelection(megaYSide, genericCompatible, allSpecies)
        assertFalse(keptChanged)
        assertEquals("charizard_mega_y", kept.species.id)
        assertEquals("charizardite_y", kept.itemId)
        assertTrue(kept.gimmick is GimmickState.MegaEvolved)
    }

    @Test
    fun selectingGenericIncompatibleMegaStoneRevertsMegaToBase() {
        val genericIncompatible = ItemData(
            id = BattleIds.MEGA_STONE_INCOMPATIBLE,
            nameJa = "メガストーン（非対応）",
            nameEn = "Mega Stone (Incompatible)",
            category = ItemCategory.MEGA_STONE
        )
        val megaXSide = BattleSide(
            species = megaCharizardX,
            abilityId = "tough_claws",
            itemId = "charizardite_x",
            gimmick = GimmickState.MegaEvolved("charizard_mega_x", "charizardite_x")
        )
        val (reverted, changed) = MegaItemSync.applyItemSelection(megaXSide, genericIncompatible, allSpecies)
        assertTrue(changed)
        assertEquals("charizard", reverted.species.id)
        assertEquals(BattleIds.MEGA_STONE_INCOMPATIBLE, reverted.itemId)
        assertEquals(GimmickState.None, reverted.gimmick)
    }

    @Test
    fun resolveItemForSpeciesChangeKeepsStoneOnBaseFormAndClearsItForAnUnrelatedSpecies() {
        val garchomp = PokemonSpecies(
            id = "garchomp",
            dexNumber = 445,
            baseSpeciesId = "garchomp",
            formType = FormType.BASE,
            nameJa = "ガブリアス",
            nameEn = "Garchomp",
            types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
            baseStats = BaseStats(108, 130, 95, 80, 85, 102),
            weightKg = 95.0,
            abilityIds = listOf("rough_skin")
        )
        assertEquals(
            "charizardite_x",
            MegaItemSync.resolveItemForSpeciesChange(
                previousSpecies = megaCharizardX,
                nextSpecies = charizard,
                currentItemId = "charizardite_x",
                allSpecies = allSpecies
            )
        )
        assertNull(
            MegaItemSync.resolveItemForSpeciesChange(
                previousSpecies = megaCharizardX,
                nextSpecies = garchomp,
                currentItemId = "charizardite_x",
                allSpecies = allSpecies + garchomp
            )
        )
        // Switching normal Charizard (life_orb) -> Garchomp preserves normal item
        assertEquals(
            "life_orb",
            MegaItemSync.resolveItemForSpeciesChange(
                previousSpecies = charizard,
                nextSpecies = garchomp,
                currentItemId = "life_orb",
                allSpecies = allSpecies + garchomp
            )
        )
        // Switching Garchomp (life_orb) -> Mega Charizard Y equips charizardite_y
        assertEquals(
            "charizardite_y",
            MegaItemSync.resolveItemForSpeciesChange(
                previousSpecies = garchomp,
                nextSpecies = megaCharizardY,
                currentItemId = "life_orb",
                allSpecies = allSpecies + garchomp
            )
        )
    }
}
