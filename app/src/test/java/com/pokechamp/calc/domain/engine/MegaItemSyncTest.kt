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
    fun selectingMatchingMegaStoneAutoSwitchesBaseFormToMegaForm() {
        val baseSide = BattleSide(species = charizard, abilityId = "blaze")
        val (updated, changed) = MegaItemSync.applyItemSelection(baseSide, charizarditeX, allSpecies)

        assertTrue(changed)
        assertEquals("charizard_mega_x", updated.species.id)
        assertEquals("charizardite_x", updated.itemId)
        assertEquals("tough_claws", updated.abilityId)
        assertTrue(updated.gimmick is GimmickState.MegaEvolved)
    }

    @Test
    fun selectingAlternateMegaStoneSwitchesBetweenMegaForms() {
        val megaXSide = BattleSide(
            species = megaCharizardX,
            abilityId = "tough_claws",
            itemId = "charizardite_x",
            gimmick = GimmickState.MegaEvolved("charizard_mega_x", "charizardite_x")
        )
        val (updated, changed) = MegaItemSync.applyItemSelection(megaXSide, charizarditeY, allSpecies)

        assertTrue(changed)
        assertEquals("charizard_mega_y", updated.species.id)
        assertEquals("charizardite_y", updated.itemId)
        assertEquals("drought", updated.abilityId)
        assertTrue(updated.gimmick is GimmickState.MegaEvolved)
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
}
