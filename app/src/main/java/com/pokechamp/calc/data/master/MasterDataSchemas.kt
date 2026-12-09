package com.pokechamp.calc.data.master

import kotlinx.serialization.Serializable

@Serializable
data class PokemonBaseCatalogDto(
    val schemaVersion: Int = 1,
    val dataVersion: String,
    val pokemon: List<PokemonBaseEntryDto>
)

@Serializable
data class PokemonBaseEntryDto(
    val id: String,
    val dexNumber: Int,
    val baseSpeciesId: String,
    val formType: String = "BASE",
    val nameJa: String,
    val nameEn: String,
    val searchKeys: List<String> = emptyList(),
    val types: List<String>,
    val baseStats: BaseStatsDto,
    val weightKg: Double,
    val abilities: List<String> = emptyList(),
    val canUseEviolite: Boolean = false,
    val fixedMaxHp: Int? = null,
    val megaForms: List<MegaFormLinkDto> = emptyList(),
    val gimmickHooks: GimmickHooksDto = GimmickHooksDto()
)

@Serializable
data class BaseStatsDto(
    val hp: Int,
    val atk: Int,
    val def: Int,
    val spa: Int,
    val spd: Int,
    val spe: Int
)

@Serializable
data class MegaFormLinkDto(
    val megaPokemonId: String,
    val requiredItemId: String,
    val labelJa: String
)

@Serializable
data class GimmickHooksDto(
    val supportsTerastallization: Boolean = true,
    val restrictedTeraType: String? = null
)

@Serializable
data class ChampionsOverlayCatalogDto(
    val schemaVersion: Int = 1,
    val regulationId: String,
    val regulationNameJa: String,
    val validFrom: String,
    val validUntil: String,
    val enabledGimmicks: List<String> = emptyList(),
    val allowedRegulations: List<String> = emptyList(),
    val entries: List<ChampionsPokemonOverlayDto>
)

@Serializable
data class ChampionsPokemonOverlayDto(
    val pokemonId: String,
    val unlockedInReg: String = "M-A",
    val legalInCurrentReg: Boolean = true,
    val metaRankSingle: Int? = null,
    val metaRankDouble: Int? = null,
    val statOverrides: BaseStatsDto? = null,
    val abilityOverrides: List<String>? = null,
    val typeOverrides: List<String>? = null,
    val signatureMoves: List<String> = emptyList(),
    val learnableMoves: List<String> = emptyList(),
    val moveUsageSingle: Map<String, Double> = emptyMap(),
    val moveUsageDouble: Map<String, Double> = emptyMap(),
    val abilityUsageSingle: Map<String, Double> = emptyMap(),
    val abilityUsageDouble: Map<String, Double> = emptyMap(),
    val removedMoves: List<String> = emptyList(),
    val spPresets: List<SpPresetDto> = emptyList()
)

@Serializable
data class SpPresetDto(
    val id: String,
    val labelJa: String,
    val nature: String,
    val sp: SpSpreadDto,
    val defaultAbilityId: String? = null,
    val defaultItemId: String? = null,
    val formatTag: String = "BOTH"
)

@Serializable
data class SpSpreadDto(
    val hp: Int = 0,
    val atk: Int = 0,
    val def: Int = 0,
    val spa: Int = 0,
    val spd: Int = 0,
    val spe: Int = 0
)

@Serializable
data class MoveCatalogDto(
    val schemaVersion: Int = 1,
    val dataVersion: String,
    val moves: List<MoveEntryDto>
)

@Serializable
data class MoveEntryDto(
    val id: String,
    val nameJa: String,
    val nameEn: String,
    val searchKeys: List<String> = emptyList(),
    val type: String,
    val category: String,
    val basePower: Int = 0,
    val accuracy: Int? = 100,
    val target: String = "SINGLE",
    val priority: Int = 0,
    val hitRule: String = "SINGLE",
    val fixedHitCount: Int? = null,
    val specialRule: String = "NONE",
    val flags: MoveFlagsDto = MoveFlagsDto(),
    val championsOverride: MoveChampionsOverrideDto? = null
)

@Serializable
data class MoveFlagsDto(
    val isContact: Boolean = false,
    val isSlicing: Boolean = false,
    val isPunch: Boolean = false,
    val isBite: Boolean = false,
    val isPulse: Boolean = false,
    val isSound: Boolean = false,
    val isRecoil: Boolean = false,
    val hasSecondaryEffect: Boolean = false,
    val bypassesProtect: Boolean = false
)

@Serializable
data class MoveChampionsOverrideDto(
    val basePower: Int? = null,
    val accuracy: Int? = null,
    val noteJa: String? = null
)

@Serializable
data class AbilityCatalogDto(
    val schemaVersion: Int = 1,
    val dataVersion: String,
    val abilities: List<AbilityEntryDto>
)

@Serializable
data class AbilityEntryDto(
    val id: String,
    val nameJa: String,
    val nameEn: String,
    val searchKeys: List<String> = emptyList(),
    val introducedInChampions: Boolean = false,
    val phase: String = "NONE",
    val mod4096: Int? = null,
    val ignoredByMoldBreaker: Boolean = false,
    val requiresManualToggle: Boolean = false,
    val defaultToggleState: Boolean = false,
    val shortDescJa: String = ""
)

@Serializable
data class ItemCatalogDto(
    val schemaVersion: Int = 1,
    val dataVersion: String,
    val items: List<ItemEntryDto>
)

@Serializable
data class ItemEntryDto(
    val id: String,
    val nameJa: String,
    val nameEn: String,
    val searchKeys: List<String> = emptyList(),
    val category: String,
    val unlockedInReg: String = "M-A",
    val isRemovable: Boolean = true,
    val mod4096: Int? = null,
    val targetType: String? = null,
    val megaTargetFormId: String? = null,
    val timelineEffect: ItemTimelineEffectDto? = null,
    val shortDescJa: String = ""
)

@Serializable
data class ItemTimelineEffectDto(
    val trigger: String,
    val numerator: Int,
    val denominator: Int
)

enum class BattleGimmick {
    MEGA_EVOLUTION,
    TERASTALLIZATION,
    Z_MOVES,
    DYNAMAX
}

data class RegulationMetadata(
    val regulationId: String,
    val regulationNameJa: String,
    val validFrom: String,
    val validUntil: String,
    val enabledGimmicks: Set<BattleGimmick>,
    val allowedRegulations: Set<String>
) {
    val supportsMegaEvolution: Boolean get() = BattleGimmick.MEGA_EVOLUTION in enabledGimmicks
    val supportsTerastallization: Boolean get() = BattleGimmick.TERASTALLIZATION in enabledGimmicks
}
