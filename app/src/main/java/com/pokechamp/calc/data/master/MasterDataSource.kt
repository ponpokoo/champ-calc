package com.pokechamp.calc.data.master

import android.content.Context
import java.io.File

/**
 * Abstraction for loading offline master JSON files.
 * Enables bundling in Android assets, hot-swapping external regulation JSON packs from storage,
 * and deterministic JVM unit testing without Android Context.
 */
interface MasterDataSource {
    fun readPokemonBaseJson(): String
    fun readChampionsOverlayJson(): String
    fun readMovesJson(): String
    fun readAbilitiesJson(): String
    fun readItemsJson(): String

    fun readVoiceAliasesJson(): String = "{}"

    companion object {
        const val FILE_VOICE_ALIASES = "voice-aliases.json"
        const val FILE_POKEMON_BASE = "pokemon_base.json"
        const val FILE_CHAMPIONS_OVERLAY = "pokemon_champions_overlay.json"
        const val FILE_MOVES = "moves.json"
        const val FILE_ABILITIES = "abilities.json"
        const val FILE_ITEMS = "items.json"
    }
}

class AssetMasterDataSource(
    private val context: Context,
    private val assetDir: String = "data"
) : MasterDataSource {

    private fun readAsset(fileName: String): String =
        context.assets.open("$assetDir/$fileName").bufferedReader(Charsets.UTF_8).use { it.readText() }

    override fun readVoiceAliasesJson() = readAsset(MasterDataSource.FILE_VOICE_ALIASES)
    override fun readPokemonBaseJson(): String = readAsset(MasterDataSource.FILE_POKEMON_BASE)
    override fun readChampionsOverlayJson(): String = readAsset(MasterDataSource.FILE_CHAMPIONS_OVERLAY)
    override fun readMovesJson(): String = readAsset(MasterDataSource.FILE_MOVES)
    override fun readAbilitiesJson(): String = readAsset(MasterDataSource.FILE_ABILITIES)
    override fun readItemsJson(): String = readAsset(MasterDataSource.FILE_ITEMS)
}

/**
 * Loads master JSON files from an external directory, with optional fallback to a bundled source
 * when only a partial override (e.g. a new `pokemon_champions_overlay.json` for Regulation M-E) is supplied.
 */
class DirectoryOverrideMasterDataSource(
    private val overrideDir: File,
    private val fallback: MasterDataSource? = null
) : MasterDataSource {

    private fun readWithFallback(fileName: String, fallbackReader: (() -> String)?): String {
        val overrideFile = File(overrideDir, fileName)
        if (overrideFile.isFile && overrideFile.canRead()) {
            return overrideFile.readText(Charsets.UTF_8)
        }
        return fallbackReader?.invoke()
            ?: error("Master data file not found: ${overrideFile.absolutePath}")
    }

    override fun readVoiceAliasesJson() =
        readWithFallback(MasterDataSource.FILE_VOICE_ALIASES) { fallback?.readVoiceAliasesJson() ?: "{}" }

    override fun readPokemonBaseJson(): String =
        readWithFallback(MasterDataSource.FILE_POKEMON_BASE, fallback?.let { it::readPokemonBaseJson })

    override fun readChampionsOverlayJson(): String =
        readWithFallback(MasterDataSource.FILE_CHAMPIONS_OVERLAY, fallback?.let { it::readChampionsOverlayJson })

    override fun readMovesJson(): String =
        readWithFallback(MasterDataSource.FILE_MOVES, fallback?.let { it::readMovesJson })

    override fun readAbilitiesJson(): String =
        readWithFallback(MasterDataSource.FILE_ABILITIES, fallback?.let { it::readAbilitiesJson })

    override fun readItemsJson(): String =
        readWithFallback(MasterDataSource.FILE_ITEMS, fallback?.let { it::readItemsJson })
}

class InMemoryMasterDataSource(
    private val pokemonBaseJson: String,
    private val championsOverlayJson: String,
    private val movesJson: String,
    private val abilitiesJson: String,
    private val itemsJson: String
) : MasterDataSource {
    override fun readPokemonBaseJson(): String = pokemonBaseJson
    override fun readChampionsOverlayJson(): String = championsOverlayJson
    override fun readMovesJson(): String = movesJson
    override fun readAbilitiesJson(): String = abilitiesJson
    override fun readItemsJson(): String = itemsJson
}
