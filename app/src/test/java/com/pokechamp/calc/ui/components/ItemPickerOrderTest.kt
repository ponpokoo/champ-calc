package com.pokechamp.calc.ui.components

import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.KanaSearchNormalizer
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.engine.BattleIds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemPickerOrderTest {

    private lateinit var snapshot: MasterDataSnapshot

    @BeforeAll
    fun setUp() {
        val assetsDir = listOf(
            File("src/main/assets/data"),
            File("app/src/main/assets/data")
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate assets/data directory from working dir: ${File(".").absolutePath}")

        snapshot = MasterDataRepository(DirectoryOverrideMasterDataSource(assetsDir)).loadBlocking()
    }

    @Test
    fun `default item order puts damage items, incompatible mega stone, survival items, then unimplemented items alphabetically`() {
        val sorted = filterAndSortPickerItems(snapshot.itemsList)
        val expectedTopItems = listOf(
            BattleIds.CHOICE_BAND,
            BattleIds.CHOICE_SPECS,
            BattleIds.LIFE_ORB,
            BattleIds.ASSAULT_VEST,
            BattleIds.GENERIC_TYPE_BOOST_ITEM,
            BattleIds.EXPERT_BELT,
            BattleIds.GENERIC_TYPE_RESIST_BERRY,
            BattleIds.MUSCLE_BAND,
            BattleIds.WISE_GLASSES,
            BattleIds.NORMAL_GEM,
            BattleIds.LIGHT_BALL,
            BattleIds.UTILITY_UMBRELLA,
            BattleIds.MEGA_STONE_INCOMPATIBLE,
            BattleIds.FOCUS_SASH,
            BattleIds.SITRUS_BERRY,
            BattleIds.ORAN_BERRY,
            BattleIds.CHOICE_SCARF,
            BattleIds.AIR_BALLOON,
            BattleIds.IRON_BALL
        )

        assertEquals(expectedTopItems, sorted.take(expectedTopItems.size).map { it.id })

        val tail = sorted.drop(expectedTopItems.size)
        val tailIds = tail.map { it.id }.toSet()
        assertTrue(BattleIds.EVIOLITE in tailIds, "eviolite should be in the unimplemented/unreleased section")
        assertTrue(BattleIds.LOADED_DICE in tailIds, "loaded_dice should be in the unimplemented/unreleased section")
        assertTrue(BattleIds.METRONOME in tailIds, "metronome should be in the unimplemented section until UI is added")
        assertTrue(BattleIds.LEFTOVERS in tailIds, "leftovers should be in the unimplemented section")

        val normalizedTailNames = tail.map { KanaSearchNormalizer.normalize(it.nameJa) }
        assertEquals(normalizedTailNames.sorted(), normalizedTailNames, "tail items should be sorted in kana order")
    }

    @Test
    fun `mega evolution species promotes its concrete stones and keeps incompatible in mega slot`() {
        val compatibleIds = setOf("charizardite_x", "charizardite_y")
        val sorted = filterAndSortPickerItems(snapshot.itemsList, compatibleMegaStoneIds = compatibleIds)
        assertEquals(
            listOf(
                "charizardite_x",
                "charizardite_y",
                BattleIds.CHOICE_BAND,
                BattleIds.CHOICE_SPECS
            ),
            sorted.take(4).map { it.id }
        )
        assertEquals(
            listOf(
                BattleIds.UTILITY_UMBRELLA,
                BattleIds.MEGA_STONE_INCOMPATIBLE,
                BattleIds.FOCUS_SASH
            ),
            sorted.subList(13, 16).map { it.id }
        )
        assertFalse(sorted.any { it.id == BattleIds.MEGA_STONE_COMPATIBLE || it.id == "venusaurite" })
        assertEquals(
            listOf("charizardite_y"),
            filterAndSortPickerItems(snapshot.itemsList, "リザードナイトY", compatibleIds).map { it.id }
        )

        val venusaur = snapshot.pokemonById["venusaur"]!!
        val megaVenusaur = snapshot.pokemonById["venusaur_mega"]!!
        val pikachu = snapshot.pokemonById["pikachu"]!!

        assertTrue(venusaur.supportsMegaEvolution)
        assertTrue(megaVenusaur.supportsMegaEvolution)
        assertFalse(pikachu.supportsMegaEvolution)
    }

    @Test
    fun `oran berry has updated description and matches short query`() {
        val matches = filterAndSortPickerItems(snapshot.itemsList, query = "おれん")
        assertEquals(listOf(BattleIds.ORAN_BERRY), matches.map { it.id })
        assertTrue(matches.first().shortDescJa.contains("10"))
    }
}
