package com.pokechamp.calc.data.master

import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.FormType
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MasterDataRepositoryTest {

    private lateinit var assetsDir: File
    private lateinit var repository: MasterDataRepository
    private lateinit var snapshot: MasterDataSnapshot

    @BeforeAll
    fun setUp() {
        assetsDir = listOf(
            File("src/main/assets/data"),
            File("app/src/main/assets/data")
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate assets/data directory from working dir: ${File(".").absolutePath}")

        repository = MasterDataRepository(DirectoryOverrideMasterDataSource(assetsDir))
        snapshot = repository.loadBlocking()
    }

    @Test
    fun `loads rich regulation M-D catalogs with expected counts`() {
        assertEquals("M-D", snapshot.regulation.regulationId)
        assertTrue(snapshot.regulation.supportsMegaEvolution)
        assertFalse(snapshot.regulation.supportsTerastallization)

        assertTrue(snapshot.pokemonList.size >= 80, "Expected >=80 pokemon, got ${snapshot.pokemonList.size}")
        assertTrue(snapshot.movesList.size >= 120, "Expected >=120 moves, got ${snapshot.movesList.size}")
        assertTrue(snapshot.abilitiesList.size >= 80, "Expected >=80 abilities, got ${snapshot.abilitiesList.size}")
        assertTrue(snapshot.itemsList.size >= 70, "Expected >=70 items, got ${snapshot.itemsList.size}")
    }

    @Test
    fun `all cross-references across pokemon, overlay, moves, abilities, and items are valid`() {
        for (species in snapshot.pokemonList) {
            assertTrue(species.weightKg > 0.0, "Invalid weight for ${species.id}")
            for (abilityId in species.abilityIds) {
                assertNotNull(
                    snapshot.getAbility(abilityId),
                    "Missing ability '$abilityId' referenced by ${species.id}"
                )
            }
            for (mega in species.megaForms) {
                val megaSpecies = snapshot.getPokemon(mega.megaPokemonId)
                assertNotNull(megaSpecies, "Missing mega form '${mega.megaPokemonId}' on ${species.id}")
                assertTrue(megaSpecies!!.isMega, "${mega.megaPokemonId} should have MEGA or MEGA_Z formType")

                val stone = snapshot.getItem(mega.requiredItemId)
                assertNotNull(stone, "Missing mega stone '${mega.requiredItemId}' on ${species.id}")
                assertEquals(ItemCategory.MEGA_STONE, stone!!.category)
                assertFalse(stone.isRemovable, "Mega stone ${stone.id} must not be removable by Knock Off")
            }
            for (moveId in species.signatureMoveIds) {
                assertNotNull(
                    snapshot.getMove(moveId),
                    "Missing signature move '$moveId' on ${species.id}"
                )
                assertFalse(
                    moveId in species.removedMoveIds,
                    "Removed move '$moveId' leaked into signatureMoveIds on ${species.id}"
                )
            }
            for (preset in species.spPresets) {
                assertTrue(
                    preset.spread.isValid,
                    "Invalid SP preset ${preset.id} on ${species.id}: total=${preset.spread.total}"
                )
                preset.defaultAbilityId?.let {
                    assertNotNull(snapshot.getAbility(it), "Missing preset ability '$it' on ${species.id}")
                }
                preset.defaultItemId?.let {
                    assertNotNull(snapshot.getItem(it), "Missing preset item '$it' on ${species.id}")
                }
            }
        }

        for (item in snapshot.itemsList) {
            item.megaTargetFormId?.let { targetId ->
                assertNotNull(snapshot.getPokemon(targetId), "Missing megaTargetFormId '$targetId' on item ${item.id}")
            }
        }
    }

    @Test
    fun `verifies key Regulation M-D and Mega Z species stats, types, and abilities`() {
        val megaHeatran = snapshot.getPokemon("heatran_mega")!!
        assertEquals(listOf(PokemonType.FIRE, PokemonType.STEEL), megaHeatran.types)
        assertEquals(700, megaHeatran.baseStats.total)
        assertEquals(175, megaHeatran.baseStats.spa)
        assertEquals(listOf("water_compaction"), megaHeatran.abilityIds)
        assertEquals("M-D", megaHeatran.unlockedInReg)

        val megaTatsugiri = snapshot.getPokemon("tatsugiri_mega")!!
        assertEquals(575, megaTatsugiri.baseStats.total)
        assertEquals(135, megaTatsugiri.baseStats.spa)
        assertEquals(listOf("special_order"), megaTatsugiri.abilityIds)

        val megaLucarioZ = snapshot.getPokemon("lucario_mega_z")!!
        assertEquals(FormType.MEGA_Z, megaLucarioZ.formType)
        assertEquals(625, megaLucarioZ.baseStats.total)
        assertEquals(164, megaLucarioZ.baseStats.spa)
        assertEquals(151, megaLucarioZ.baseStats.spe)
        assertEquals(listOf("aura_guard"), megaLucarioZ.abilityIds)
        assertEquals(2048, snapshot.getAbility("aura_guard")!!.mod4096)

        val megaGarchompZ = snapshot.getPokemon("garchomp_mega_z")!!
        assertEquals(listOf(PokemonType.DRAGON), megaGarchompZ.types)
        assertEquals(listOf("levitate"), megaGarchompZ.abilityIds)
        assertEquals(151, megaGarchompZ.baseStats.spe)
        assertEquals(700, megaGarchompZ.baseStats.total)

        val megaAbsolZ = snapshot.getPokemon("absol_mega_z")!!
        assertEquals(listOf(PokemonType.DARK, PokemonType.GHOST), megaAbsolZ.types)
        assertEquals(listOf("sharpness"), megaAbsolZ.abilityIds)
        assertEquals(565, megaAbsolZ.baseStats.total)

        val megaBaxcalibur = snapshot.getPokemon("baxcalibur_mega")!!
        assertEquals(700, megaBaxcalibur.baseStats.total)
        assertEquals(175, megaBaxcalibur.baseStats.atk)

        // Mega form lookup via item
        assertEquals(megaHeatran, snapshot.resolveMegaForm("heatran", "heatranite"))
        assertEquals(megaLucarioZ, snapshot.resolveMegaForm("lucario", "lucarionite_z"))
    }

    @Test
    fun `verifies Champions move overrides, removed moves, and Reg M-D items`() {
        assertEquals(90, snapshot.getMove("spirit_shackle")!!.basePower)
        assertEquals(90, snapshot.getMove("psyshield_bash")!!.basePower)
        assertEquals(95, snapshot.getMove("rock_slide")!!.accuracy)
        assertNotNull(snapshot.getMove("salt_cure")!!.championsNoteJa)

        // Speed-dependent & special moves
        assertTrue(snapshot.getMove("gyro_ball")!!.isSpeedDependent)
        assertTrue(snapshot.getMove("electro_ball")!!.isSpeedDependent)
        assertEquals(MoveSpecialRule.FOUL_PLAY, snapshot.getMove("foul_play")!!.specialRule)
        assertEquals(MoveSpecialRule.BODY_PRESS, snapshot.getMove("body_press")!!.specialRule)
        assertEquals(MoveSpecialRule.PSYSHOCK, snapshot.getMove("psyshock")!!.specialRule)
        assertEquals(MoveSpecialRule.HP_HALVING, snapshot.getMove("ruination")!!.specialRule)

        // Removed moves enforced by overlay
        val archaludon = snapshot.getPokemon("archaludon")!!
        assertTrue("body_press" in archaludon.removedMoveIds)
        assertFalse("body_press" in archaludon.signatureMoveIds)

        // M-D unlocked items
        val mdItems = listOf(
            "choice_band", "choice_specs", "assault_vest", "weakness_policy",
            "flame_orb", "toxic_orb", "adrenaline_orb", "mirror_herb",
            "heatranite", "tatsugirinite", "latiasite", "latiosite"
        )
        for (id in mdItems) {
            assertEquals("M-D", snapshot.getItem(id)!!.unlockedInReg, "Expected M-D for item $id")
        }
    }

    @Test
    fun `supports hiragana, katakana, fullwidth, alias, and English incremental search`() {
        assertEquals("heatran_mega", snapshot.searchPokemon("めがひーど").first().id)
        assertEquals("heatran_mega", snapshot.searchPokemon("メガヒード").first().id)
        assertEquals("heatran_mega", snapshot.searchPokemon("めがどらん").first().id)
        assertEquals("heatran_mega", snapshot.searchPokemon("mega heatran").first().id)

        assertEquals("lucario_mega_z", snapshot.searchPokemon("るかＺ").first().id)
        assertEquals("garchomp", snapshot.searchPokemon("がぶ", BattleFormat.SINGLES).first().id)
        assertEquals("rillaboom", snapshot.searchPokemon("", BattleFormat.DOUBLES).first().id)

        assertEquals("assault_vest", snapshot.searchItems("ちょっき").first().id)
        assertEquals("choice_band", snapshot.searchItems("ハチマキ").first().id)
        assertEquals("rocky_helmet", snapshot.searchItems("ゴツメ").first().id)

        assertEquals("gyro_ball", snapshot.searchMoves("じゃいろ").first().id)
        assertEquals("body_press", snapshot.searchMoves("ぼでぷれ").first().id)

        val heatran = snapshot.getPokemon("heatran_mega")!!
        val prioritizedMoves = snapshot.searchMoves("", priorityMoveIds = heatran.signatureMoveIds)
        assertEquals(heatran.signatureMoveIds.first(), prioritizedMoves.first().id)
    }

    @Test
    fun `hot-swaps regulation overlay JSON for future Terastallization regulation`() = runTest {
        val futureOverlayJson = """
            {
              "schemaVersion": 1,
              "regulationId": "T-A",
              "regulationNameJa": "レギュレーション T-A",
              "validFrom": "2027-06-01",
              "validUntil": "2027-09-01",
              "enabledGimmicks": ["MEGA_EVOLUTION", "TERASTALLIZATION"],
              "allowedRegulations": ["M-A", "M-B", "M-C", "M-D", "T-A"],
              "entries": [
                {
                  "pokemonId": "heatran",
                  "unlockedInReg": "M-D",
                  "legalInCurrentReg": true,
                  "metaRankSingle": 1,
                  "statOverrides": { "hp": 91, "atk": 90, "def": 106, "spa": 135, "spd": 106, "spe": 77 },
                  "signatureMoves": ["magma_storm"]
                }
              ]
            }
        """.trimIndent()

        val baseSource = DirectoryOverrideMasterDataSource(assetsDir)
        val swappedSource = InMemoryMasterDataSource(
            pokemonBaseJson = baseSource.readPokemonBaseJson(),
            championsOverlayJson = futureOverlayJson,
            movesJson = baseSource.readMovesJson(),
            abilitiesJson = baseSource.readAbilitiesJson(),
            itemsJson = baseSource.readItemsJson()
        )

        val isolatedRepo = MasterDataRepository(baseSource)
        val initial = isolatedRepo.load()
        assertFalse(initial.regulation.supportsTerastallization)

        val updated = isolatedRepo.reloadFromSource(swappedSource)
        assertEquals("T-A", updated.regulation.regulationId)
        assertTrue(updated.regulation.supportsTerastallization)
        assertEquals(135, updated.getPokemon("heatran")!!.baseStats.spa)
        assertEquals(updated, isolatedRepo.snapshotFlow.value)
    }
}
