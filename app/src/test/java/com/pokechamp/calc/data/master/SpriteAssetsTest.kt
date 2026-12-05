package com.pokechamp.calc.data.master

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpriteAssetsTest {

    private lateinit var assetsRoot: File
    private lateinit var pokemonSpritesDir: File
    private lateinit var itemSpritesDir: File
    private lateinit var snapshot: MasterDataSnapshot

    private val pngSignature = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    @BeforeAll
    fun setUp() {
        assetsRoot = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate assets directory from working dir: ${File(".").absolutePath}")

        pokemonSpritesDir = File(assetsRoot, "sprites/pokemon")
        itemSpritesDir = File(assetsRoot, "sprites/items")

        val dataDir = File(assetsRoot, "data")
        snapshot = MasterDataRepository(DirectoryOverrideMasterDataSource(dataDir)).loadBlocking()
    }

    private fun isValidPngFile(file: File): Boolean {
        if (!file.isFile || file.length() <= 64L) return false
        val header = ByteArray(8)
        file.inputStream().use { input ->
            if (input.read(header) != 8) return false
        }
        return header.contentEquals(pngSignature)
    }

    @Test
    fun `all 90 Pokemon resolve 100 percent via dedicated sprite or baseSpeciesId fallback`() {
        assertTrue(pokemonSpritesDir.isDirectory, "Missing sprites/pokemon directory")

        var dedicatedCount = 0
        var fallbackCount = 0
        val unresolved = mutableListOf<String>()

        for (species in snapshot.pokemonList) {
            val dedicatedFile = File(pokemonSpritesDir, "${species.id}.png")
            val fallbackFile = File(pokemonSpritesDir, "${species.baseSpeciesId}.png")

            when {
                isValidPngFile(dedicatedFile) -> dedicatedCount++
                isValidPngFile(fallbackFile) -> fallbackCount++
                else -> unresolved.add("${species.id} (base=${species.baseSpeciesId})")
            }
        }

        assertEquals(emptyList<String>(), unresolved, "Unresolved Pokemon sprites: $unresolved")
        assertEquals(snapshot.pokemonList.size, dedicatedCount + fallbackCount)
        assertTrue(dedicatedCount >= 80, "Expected at least 80 dedicated Pokemon PNGs, got $dedicatedCount")
    }

    @Test
    fun `all items have valid non-empty PNG sprites`() {
        assertTrue(itemSpritesDir.isDirectory, "Missing sprites/items directory")

        val missingOrInvalid = mutableListOf<String>()
        for (item in snapshot.itemsList) {
            val file = File(itemSpritesDir, "${item.id}.png")
            if (!isValidPngFile(file)) {
                missingOrInvalid.add(item.id)
            }
        }

        assertEquals(emptyList<String>(), missingOrInvalid, "Missing or invalid item sprites: $missingOrInvalid")
    }

    @Test
    fun `all bundled sprite PNGs are valid and stay within lightweight size budget`() {
        val pokemonFiles = pokemonSpritesDir.listFiles { f -> f.extension == "png" }?.toList().orEmpty()
        val itemFiles = itemSpritesDir.listFiles { f -> f.extension == "png" }?.toList().orEmpty()

        assertTrue(pokemonFiles.isNotEmpty(), "No Pokemon PNGs found")
        assertTrue(itemFiles.isNotEmpty(), "No Item PNGs found")

        val allFiles = pokemonFiles + itemFiles
        for (file in allFiles) {
            assertTrue(isValidPngFile(file), "Corrupted or invalid PNG file: ${file.name}")
        }

        val totalBytes = allFiles.sumOf { it.length() }
        val maxBudgetBytes = 2_500_000L // ~2.5 MB ceiling
        assertTrue(
            totalBytes <= maxBudgetBytes,
            "Sprite bundle too large: ${totalBytes / 1024} KB (budget ${maxBudgetBytes / 1024} KB)"
        )
    }
}
