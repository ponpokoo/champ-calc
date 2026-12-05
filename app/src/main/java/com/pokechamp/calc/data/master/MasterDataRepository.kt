package com.pokechamp.calc.data.master

import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.AbilityEffectPhase
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.FormType
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.ItemTimelineEffect
import com.pokechamp.calc.domain.model.MegaFormLink
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveFlags
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.MoveTarget
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.SpPreset
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.TimelineTriggerType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class MasterDataSnapshot(
    val regulation: RegulationMetadata,
    val pokemonList: List<PokemonSpecies>,
    val pokemonById: Map<String, PokemonSpecies>,
    val movesList: List<MoveData>,
    val moveById: Map<String, MoveData>,
    val abilitiesList: List<AbilityData>,
    val abilityById: Map<String, AbilityData>,
    val itemsList: List<ItemData>,
    val itemById: Map<String, ItemData>
) {
    private val normalizedPokemonIndex: List<IndexedEntry<PokemonSpecies>> = pokemonList.map { species ->
        IndexedEntry(
            item = species,
            primaryName = KanaSearchNormalizer.normalize(species.nameJa),
            keys = buildList {
                add(KanaSearchNormalizer.normalize(species.nameEn))
                species.searchKeys.forEach { add(KanaSearchNormalizer.normalize(it)) }
            }.distinct()
        )
    }

    private val normalizedMoveIndex: List<IndexedEntry<MoveData>> = movesList.map { move ->
        IndexedEntry(
            item = move,
            primaryName = KanaSearchNormalizer.normalize(move.nameJa),
            keys = buildList {
                add(KanaSearchNormalizer.normalize(move.nameEn))
                move.searchKeys.forEach { add(KanaSearchNormalizer.normalize(it)) }
            }.distinct()
        )
    }

    private val normalizedAbilityIndex: List<IndexedEntry<AbilityData>> = abilitiesList.map { ability ->
        IndexedEntry(
            item = ability,
            primaryName = KanaSearchNormalizer.normalize(ability.nameJa),
            keys = buildList {
                add(KanaSearchNormalizer.normalize(ability.nameEn))
                ability.searchKeys.forEach { add(KanaSearchNormalizer.normalize(it)) }
            }.distinct()
        )
    }

    private val normalizedItemIndex: List<IndexedEntry<ItemData>> = itemsList.map { item ->
        IndexedEntry(
            item = item,
            primaryName = KanaSearchNormalizer.normalize(item.nameJa),
            keys = buildList {
                add(KanaSearchNormalizer.normalize(item.nameEn))
                item.searchKeys.forEach { add(KanaSearchNormalizer.normalize(it)) }
            }.distinct()
        )
    }

    fun getPokemon(id: String): PokemonSpecies? = pokemonById[id]
    fun getMove(id: String): MoveData? = moveById[id]
    fun getAbility(id: String): AbilityData? = abilityById[id]
    fun getItem(id: String): ItemData? = itemById[id]

    fun getMegaFormsFor(speciesId: String): List<PokemonSpecies> {
        val base = pokemonById[speciesId] ?: return emptyList()
        return base.megaForms.mapNotNull { pokemonById[it.megaPokemonId] }
    }

    fun resolveMegaForm(speciesId: String, itemId: String?): PokemonSpecies? {
        if (itemId == null) return null
        val base = pokemonById[speciesId] ?: return null
        val link = base.megaForms.firstOrNull { it.requiredItemId == itemId } ?: return null
        return pokemonById[link.megaPokemonId]
    }

    fun searchPokemon(
        query: String,
        format: BattleFormat = BattleFormat.SINGLES,
        legalOnly: Boolean = true,
        includeMegas: Boolean = true
    ): List<PokemonSpecies> {
        val tokens = KanaSearchNormalizer.tokenize(query)
        val matched = ArrayList<Pair<Int, PokemonSpecies>>()
        for (entry in normalizedPokemonIndex) {
            val species = entry.item
            if (legalOnly && !species.legalInCurrentReg) continue
            if (!includeMegas && species.isMega) continue
            val score = KanaSearchNormalizer.matchScore(tokens, entry.primaryName, entry.keys) ?: continue
            matched.add(score to species)
        }
        matched.sortWith(
            compareBy<Pair<Int, PokemonSpecies>> { it.first }
                .thenBy { metaRankFor(it.second, format) ?: Int.MAX_VALUE }
                .thenBy { it.second.dexNumber }
                .thenBy { it.second.isMega }
        )
        return matched.map { it.second }
    }

    fun searchMoves(
        query: String,
        priorityMoveIds: List<String> = emptyList(),
        typeFilter: PokemonType? = null
    ): List<MoveData> {
        val tokens = KanaSearchNormalizer.tokenize(query)
        val priorityOrder = priorityMoveIds.withIndex().associate { (i, id) -> id to i }
        val matched = ArrayList<Pair<Int, MoveData>>()
        for (entry in normalizedMoveIndex) {
            val move = entry.item
            if (typeFilter != null && move.type != typeFilter) continue
            val score = KanaSearchNormalizer.matchScore(tokens, entry.primaryName, entry.keys) ?: continue
            matched.add(score to move)
        }
        matched.sortWith(
            compareBy<Pair<Int, MoveData>> { if (tokens.isEmpty()) (priorityOrder[it.second.id] ?: Int.MAX_VALUE) else it.first }
                .thenBy { priorityOrder[it.second.id] ?: Int.MAX_VALUE }
                .thenByDescending { it.second.basePower }
                .thenBy { it.second.nameJa }
        )
        return matched.map { it.second }
    }

    fun searchAbilities(
        query: String,
        priorityAbilityIds: List<String> = emptyList()
    ): List<AbilityData> {
        val tokens = KanaSearchNormalizer.tokenize(query)
        val priorityOrder = priorityAbilityIds.withIndex().associate { (i, id) -> id to i }
        val matched = ArrayList<Pair<Int, AbilityData>>()
        for (entry in normalizedAbilityIndex) {
            val score = KanaSearchNormalizer.matchScore(tokens, entry.primaryName, entry.keys) ?: continue
            matched.add(score to entry.item)
        }
        matched.sortWith(
            compareBy<Pair<Int, AbilityData>> { if (tokens.isEmpty()) (priorityOrder[it.second.id] ?: Int.MAX_VALUE) else it.first }
                .thenBy { priorityOrder[it.second.id] ?: Int.MAX_VALUE }
                .thenByDescending { it.second.introducedInChampions }
                .thenBy { it.second.nameJa }
        )
        return matched.map { it.second }
    }

    fun searchItems(
        query: String,
        categoryFilter: ItemCategory? = null,
        allowedRegulations: Set<String>? = null
    ): List<ItemData> {
        val tokens = KanaSearchNormalizer.tokenize(query)
        val matched = ArrayList<Pair<Int, ItemData>>()
        for (entry in normalizedItemIndex) {
            val item = entry.item
            if (categoryFilter != null && item.category != categoryFilter) continue
            if (allowedRegulations != null && item.unlockedInReg !in allowedRegulations) continue
            val score = KanaSearchNormalizer.matchScore(tokens, entry.primaryName, entry.keys) ?: continue
            matched.add(score to item)
        }
        matched.sortWith(
            compareBy<Pair<Int, ItemData>> { it.first }
                .thenBy { it.second.category.ordinal }
                .thenBy { it.second.nameJa }
        )
        return matched.map { it.second }
    }

    private fun metaRankFor(species: PokemonSpecies, format: BattleFormat): Int? = when (format) {
        BattleFormat.SINGLES -> species.metaRankSingle
        BattleFormat.DOUBLES -> species.metaRankDouble
    }

    private data class IndexedEntry<T>(
        val item: T,
        val primaryName: String,
        val keys: List<String>
    )
}

class MasterDataRepository(
    private var dataSource: MasterDataSource,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val json: Json = defaultJson
) {
    private val mutex = Mutex()
    private val _snapshotFlow = MutableStateFlow<MasterDataSnapshot?>(null)
    val snapshotFlow: StateFlow<MasterDataSnapshot?> = _snapshotFlow.asStateFlow()

    suspend fun load(forceReload: Boolean = false): MasterDataSnapshot {
        val cached = _snapshotFlow.value
        if (cached != null && !forceReload) return cached

        return mutex.withLock {
            val doubleChecked = _snapshotFlow.value
            if (doubleChecked != null && !forceReload) return@withLock doubleChecked

            val loaded = withContext(ioDispatcher) { parseAndMerge(dataSource) }
            _snapshotFlow.value = loaded
            loaded
        }
    }

    /**
     * Hot-swaps the active master data source (e.g. a newly downloaded Regulation M-E JSON pack)
     * and atomically publishes the new merged snapshot.
     */
    suspend fun reloadFromSource(newSource: MasterDataSource): MasterDataSnapshot = mutex.withLock {
        val loaded = withContext(ioDispatcher) { parseAndMerge(newSource) }
        dataSource = newSource
        _snapshotFlow.value = loaded
        loaded
    }

    fun currentSnapshot(): MasterDataSnapshot =
        _snapshotFlow.value ?: error("MasterDataRepository has not been loaded yet. Call load() first.")

    /** Synchronous load helper for tests or blocking initialization. */
    fun loadBlocking(): MasterDataSnapshot {
        val loaded = parseAndMerge(dataSource)
        _snapshotFlow.value = loaded
        return loaded
    }

    private fun parseAndMerge(source: MasterDataSource): MasterDataSnapshot {
        val baseCatalog = json.decodeFromString<PokemonBaseCatalogDto>(source.readPokemonBaseJson())
        val overlayCatalog = json.decodeFromString<ChampionsOverlayCatalogDto>(source.readChampionsOverlayJson())
        val moveCatalog = json.decodeFromString<MoveCatalogDto>(source.readMovesJson())
        val abilityCatalog = json.decodeFromString<AbilityCatalogDto>(source.readAbilitiesJson())
        val itemCatalog = json.decodeFromString<ItemCatalogDto>(source.readItemsJson())

        val regulation = RegulationMetadata(
            regulationId = overlayCatalog.regulationId,
            regulationNameJa = overlayCatalog.regulationNameJa,
            validFrom = overlayCatalog.validFrom,
            validUntil = overlayCatalog.validUntil,
            enabledGimmicks = overlayCatalog.enabledGimmicks.mapNotNull { parseEnumOrNull<BattleGimmick>(it) }.toSet(),
            allowedRegulations = overlayCatalog.allowedRegulations.toSet()
        )

        val overlayByPokemonId = overlayCatalog.entries.associateBy { it.pokemonId }

        val pokemonList = baseCatalog.pokemon.map { base ->
            val overlay = overlayByPokemonId[base.id]
            mapPokemon(base, overlay)
        }
        val movesList = moveCatalog.moves.map(::mapMove)
        val abilitiesList = abilityCatalog.abilities.map(::mapAbility)
        val itemsList = itemCatalog.items.map(::mapItem)

        return MasterDataSnapshot(
            regulation = regulation,
            pokemonList = pokemonList,
            pokemonById = pokemonList.associateBy { it.id },
            movesList = movesList,
            moveById = movesList.associateBy { it.id },
            abilitiesList = abilitiesList,
            abilityById = abilitiesList.associateBy { it.id },
            itemsList = itemsList,
            itemById = itemsList.associateBy { it.id }
        )
    }

    private fun mapPokemon(
        base: PokemonBaseEntryDto,
        overlay: ChampionsPokemonOverlayDto?
    ): PokemonSpecies {
        val effectiveStatsDto = overlay?.statOverrides ?: base.baseStats
        val effectiveTypeNames = overlay?.typeOverrides ?: base.types
        val effectiveAbilities = overlay?.abilityOverrides ?: base.abilities
        val removedMoves = overlay?.removedMoves?.toSet().orEmpty()
        val effectiveSignatureMoves = overlay?.signatureMoves?.filterNot { it in removedMoves }.orEmpty()

        return PokemonSpecies(
            id = base.id,
            dexNumber = base.dexNumber,
            baseSpeciesId = base.baseSpeciesId,
            formType = parseEnumOrDefault(base.formType, FormType.BASE),
            nameJa = base.nameJa,
            nameEn = base.nameEn,
            types = effectiveTypeNames.map { PokemonType.valueOf(it) },
            baseStats = BaseStats(
                hp = effectiveStatsDto.hp,
                atk = effectiveStatsDto.atk,
                def = effectiveStatsDto.def,
                spa = effectiveStatsDto.spa,
                spd = effectiveStatsDto.spd,
                spe = effectiveStatsDto.spe
            ),
            weightKg = base.weightKg,
            abilityIds = effectiveAbilities,
            canUseEviolite = base.canUseEviolite,
            fixedMaxHp = base.fixedMaxHp,
            megaForms = base.megaForms.map {
                MegaFormLink(
                    megaPokemonId = it.megaPokemonId,
                    requiredItemId = it.requiredItemId,
                    labelJa = it.labelJa
                )
            },
            unlockedInReg = overlay?.unlockedInReg ?: "M-A",
            legalInCurrentReg = overlay?.legalInCurrentReg ?: false,
            metaRankSingle = overlay?.metaRankSingle,
            metaRankDouble = overlay?.metaRankDouble,
            signatureMoveIds = effectiveSignatureMoves,
            removedMoveIds = overlay?.removedMoves.orEmpty(),
            spPresets = overlay?.spPresets?.map(::mapSpPreset).orEmpty(),
            searchKeys = base.searchKeys
        )
    }

    private fun mapSpPreset(dto: SpPresetDto): SpPreset = SpPreset(
        id = dto.id,
        labelJa = dto.labelJa,
        nature = Nature.fromNameOrNeutral(dto.nature),
        spread = StatSpread(
            hp = dto.sp.hp,
            atk = dto.sp.atk,
            def = dto.sp.def,
            spa = dto.sp.spa,
            spd = dto.sp.spd,
            spe = dto.sp.spe
        ),
        defaultAbilityId = dto.defaultAbilityId,
        defaultItemId = dto.defaultItemId,
        format = when (dto.formatTag.uppercase()) {
            "SINGLE", "SINGLES" -> BattleFormat.SINGLES
            "DOUBLE", "DOUBLES" -> BattleFormat.DOUBLES
            else -> null
        }
    )

    private fun mapMove(dto: MoveEntryDto): MoveData = MoveData(
        id = dto.id,
        nameJa = dto.nameJa,
        nameEn = dto.nameEn,
        type = PokemonType.valueOf(dto.type),
        category = parseEnumOrDefault(dto.category, MoveCategory.PHYSICAL),
        basePower = dto.championsOverride?.basePower ?: dto.basePower,
        accuracy = dto.championsOverride?.accuracy ?: dto.accuracy,
        target = parseEnumOrDefault(dto.target, MoveTarget.SINGLE),
        priority = dto.priority,
        hitRule = parseEnumOrDefault(dto.hitRule, MoveHitRule.SINGLE),
        fixedHitCount = dto.fixedHitCount,
        specialRule = parseEnumOrDefault(dto.specialRule, MoveSpecialRule.NONE),
        flags = MoveFlags(
            isContact = dto.flags.isContact,
            isSlicing = dto.flags.isSlicing,
            isPunch = dto.flags.isPunch,
            isBite = dto.flags.isBite,
            isPulse = dto.flags.isPulse,
            isSound = dto.flags.isSound,
            isRecoil = dto.flags.isRecoil,
            hasSecondaryEffect = dto.flags.hasSecondaryEffect,
            bypassesProtect = dto.flags.bypassesProtect
        ),
        championsNoteJa = dto.championsOverride?.noteJa,
        searchKeys = dto.searchKeys
    )

    private fun mapAbility(dto: AbilityEntryDto): AbilityData = AbilityData(
        id = dto.id,
        nameJa = dto.nameJa,
        nameEn = dto.nameEn,
        introducedInChampions = dto.introducedInChampions,
        phase = parseEnumOrDefault(dto.phase, AbilityEffectPhase.NONE),
        mod4096 = dto.mod4096,
        ignoredByMoldBreaker = dto.ignoredByMoldBreaker,
        requiresManualToggle = dto.requiresManualToggle,
        defaultToggleState = dto.defaultToggleState,
        shortDescJa = dto.shortDescJa,
        searchKeys = dto.searchKeys
    )

    private fun mapItem(dto: ItemEntryDto): ItemData = ItemData(
        id = dto.id,
        nameJa = dto.nameJa,
        nameEn = dto.nameEn,
        category = parseEnumOrDefault(dto.category, ItemCategory.UTILITY),
        unlockedInReg = dto.unlockedInReg,
        isRemovable = dto.isRemovable,
        mod4096 = dto.mod4096,
        targetType = dto.targetType?.let { PokemonType.valueOf(it) },
        megaTargetFormId = dto.megaTargetFormId,
        timelineEffect = dto.timelineEffect?.let {
            ItemTimelineEffect(
                trigger = TimelineTriggerType.valueOf(it.trigger),
                numerator = it.numerator,
                denominator = it.denominator
            )
        },
        shortDescJa = dto.shortDescJa,
        searchKeys = dto.searchKeys
    )

    private inline fun <reified T : Enum<T>> parseEnumOrNull(name: String): T? =
        enumValues<T>().firstOrNull { it.name.equals(name, ignoreCase = true) }

    private inline fun <reified T : Enum<T>> parseEnumOrDefault(name: String, default: T): T =
        parseEnumOrNull<T>(name) ?: default

    companion object {
        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    }
}
