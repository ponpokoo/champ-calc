package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatusCondition

internal fun BattleSide.hasStatusAbilityBoost(): Boolean = abilityActive && when (abilityId) {
    BattleIds.GUTS -> statusAbilityOverride ?: (status != StatusCondition.NONE)
    BattleIds.TOXIC_BOOST -> statusAbilityOverride ?:
        (status == StatusCondition.POISON || status == StatusCondition.BADLY_POISONED)
    else -> false
}

/**
 * Canonical ability and item identifiers recognized by the Champions calculation engine.
 * Includes aliases for new Champions Regulation M-A..M-D abilities to stay resilient across data updates.
 */
object BattleIds {
    // Champions new abilities (Reg M-A / M-B / M-C / M-D)
    const val AURA_GUARD = "aura_guard"             // はどうのぼうご (Mega Lucario Z)
    const val SPECIAL_ORDER = "special_order"       // とくじょう (Mega Tatsugiri)
    const val PIERCING_DRILL = "piercing_drill"     // かんつうドリル (Mega Excadrill)
    const val DRAGONIZE = "dragonize"               // ドラゴンスキン (Mega Feraligatr)
    const val MEGA_SOL = "mega_sol"                 // メガソーラー (Mega Meganium)
    const val FIRE_MANE = "fire_mane"               // ほのおのたてがみ (Mega Pyroar)
    const val SPICY_SPRAY = "spicy_spray"           // とびだすハバネロ (Mega Scovillain)
    const val EEL_CLIMB = "eel_climb"               // うなぎのぼり (Mega Eelektross)
    const val EEL_ASCENSION = "eel_ascension"       // alias
    private val LEVITATE_ALIASES = setOf(
        "levitate",
        "eel_climb",
        "eel_ascension",
        "eelevate",
        "unagi_nobori",
        "rising_eel",
        "soaring_eel",
        "skyward_eel"
    )

    // Type immunity & bypass abilities
    const val LEVITATE = "levitate"
    const val FLASH_FIRE = "flash_fire"
    const val WELL_BAKED_BODY = "well_baked_body"
    const val WATER_ABSORB = "water_absorb"
    const val STORM_DRAIN = "storm_drain"
    const val DRY_SKIN = "dry_skin"
    const val VOLT_ABSORB = "volt_absorb"
    const val LIGHTNING_ROD = "lightning_rod"
    const val MOTOR_DRIVE = "motor_drive"
    const val SAP_SIPPER = "sap_sipper"
    const val EARTH_EATER = "earth_eater"
    const val SOUNDPROOF = "soundproof"
    const val WONDER_GUARD = "wonder_guard"
    const val SCRAPPY = "scrappy"
    const val MINDS_EYE = "minds_eye"

    // Mold Breaker group
    const val MOLD_BREAKER = "mold_breaker"
    const val TERAVOLT = "teravolt"
    const val TURBOBLAZE = "turboblaze"

    // Power / Stat / Final Damage abilities
    const val TECHNICIAN = "technician"
    const val SHARPNESS = "sharpness"
    const val TOUGH_CLAWS = "tough_claws"
    const val SHEER_FORCE = "sheer_force"
    const val IRON_FIST = "iron_fist"
    const val RECKLESS = "reckless"
    const val STRONG_JAW = "strong_jaw"
    const val MEGA_LAUNCHER = "mega_launcher"
    const val SAND_FORCE = "sand_force"
    const val PUNK_ROCK = "punk_rock"
    const val ANALYTIC = "analytic"
    const val AERILATE = "aerilate"
    const val PIXILATE = "pixilate"
    const val REFRIGERATE = "refrigerate"
    const val GALVANIZE = "galvanize"
    const val NORMALIZE = "normalize"
    const val LIQUID_VOICE = "liquid_voice"
    const val HEATPROOF = "heatproof"
    const val ADAPTABILITY = "adaptability"
    const val PROTEAN = "protean"
    const val LIBERO = "libero"
    const val HUGE_POWER = "huge_power"
    const val PURE_POWER = "pure_power"
    const val HUSTLE = "hustle"
    const val GUTS = "guts"
    const val FLARE_BOOST = "flare_boost"
    const val TOXIC_BOOST = "toxic_boost"
    const val SUPREME_OVERLORD = "supreme_overlord"
    const val COMATOSE = "comatose"
    const val OVERGROW = "overgrow"
    const val BLAZE = "blaze"
    const val TORRENT = "torrent"
    const val SWARM = "swarm"
    const val SOLAR_POWER = "solar_power"
    const val TRANSISTOR = "transistor"
    const val DRAGONS_MAW = "dragons_maw"
    const val STEELWORKER = "steelworker"
    const val STEELY_SPIRIT = "steely_spirit"
    const val FLOWER_GIFT = "flower_gift"
    const val PLUS = "plus"
    const val MINUS = "minus"
    const val WATER_BUBBLE = "water_bubble"
    const val SLOW_START = "slow_start"
    const val DEFEATIST = "defeatist"
    const val THICK_FAT = "thick_fat"
    const val PURIFYING_SALT = "purifying_salt"
    const val FUR_COAT = "fur_coat"
    const val MARVEL_SCALE = "marvel_scale"
    const val GRASS_PELT = "grass_pelt"
    const val UNAWARE = "unaware"
    const val INFILTRATOR = "infiltrator"
    const val BATTLE_ARMOR = "battle_armor"
    const val SHELL_ARMOR = "shell_armor"
    const val NEUROFORCE = "neuroforce"
    const val SNIPER = "sniper"
    const val TINTED_LENS = "tinted_lens"
    const val FLUFFY = "fluffy"
    const val MULTISCALE = "multiscale"
    const val SHADOW_SHIELD = "shadow_shield"
    const val ICE_SCALES = "ice_scales"
    const val FILTER = "filter"
    const val SOLID_ROCK = "solid_rock"
    const val PRISM_ARMOR = "prism_armor"
    const val SKILL_LINK = "skill_link"
    const val PARENTAL_BOND = "parental_bond"
    const val STURDY = "sturdy"
    const val DISGUISE = "disguise"
    const val MAGIC_GUARD = "magic_guard"
    const val OVERCOAT = "overcoat"
    const val POISON_HEAL = "poison_heal"
    const val HEAVY_METAL = "heavy_metal"
    const val LIGHT_METAL = "light_metal"
    const val PROTOSYNTHESIS = "protosynthesis"
    const val QUARK_DRIVE = "quark_drive"
    const val HADRON_ENGINE = "hadron_engine"
    const val ORICHALCUM_PULSE = "orichalcum_pulse"

    // Ruin abilities
    const val TABLETS_OF_RUIN = "tablets_of_ruin"
    const val SWORD_OF_RUIN = "sword_of_ruin"
    const val VESSEL_OF_RUIN = "vessel_of_ruin"
    const val BEADS_OF_RUIN = "beads_of_ruin"

    // Speed abilities
    const val CHLOROPHYLL = "chlorophyll"
    const val SWIFT_SWIM = "swift_swim"
    const val SAND_RUSH = "sand_rush"
    const val SLUSH_RUSH = "slush_rush"
    const val SURGE_SURFER = "surge_surfer"
    const val UNBURDEN = "unburden"
    const val QUICK_FEET = "quick_feet"

    // Items
    const val CHOICE_BAND = "choice_band"
    const val CHOICE_SPECS = "choice_specs"
    const val CHOICE_SCARF = "choice_scarf"
    const val LIFE_ORB = "life_orb"
    const val EXPERT_BELT = "expert_belt"
    const val ASSAULT_VEST = "assault_vest"
    const val EVIOLITE = "eviolite"
    const val MUSCLE_BAND = "muscle_band"
    const val WISE_GLASSES = "wise_glasses"
    const val PUNCHING_GLOVE = "punching_glove"
    const val NORMAL_GEM = "normal_gem"
    const val METRONOME = "metronome"
    const val FOCUS_SASH = "focus_sash"
    const val SITRUS_BERRY = "sitrus_berry"
    const val ORAN_BERRY = "oran_berry"
    const val LEFTOVERS = "leftovers"
    const val BLACK_SLUDGE = "black_sludge"
    const val ROCKY_HELMET = "rocky_helmet"
    const val LOADED_DICE = "loaded_dice"
    const val IRON_BALL = "iron_ball"
    const val AIR_BALLOON = "air_balloon"
    const val FLOAT_STONE = "float_stone"
    const val HEAVY_DUTY_BOOTS = "heavy_duty_boots"
    const val UTILITY_UMBRELLA = "utility_umbrella"
    const val BOOSTER_ENERGY = "booster_energy"
    const val LIGHT_BALL = "light_ball"
    const val THICK_CLUB = "thick_club"

    // Consolidated generic picker item IDs
    const val UNSPECIFIED_REMOVABLE_ITEM = "unspecified_removable_item"
    const val GENERIC_TYPE_BOOST_ITEM = "type_boost_item"
    const val GENERIC_TYPE_RESIST_BERRY = "type_resist_berry"
    const val MEGA_STONE_COMPATIBLE = "mega_stone_compatible"
    const val MEGA_STONE_INCOMPATIBLE = "mega_stone_incompatible"

    // Type-boosting items (1.2x = 4915)
    private val TYPE_BOOST_ITEMS: Map<String, PokemonType> = mapOf(
        "silk_scarf" to PokemonType.NORMAL,
        "charcoal" to PokemonType.FIRE,
        "flame_plate" to PokemonType.FIRE,
        "mystic_water" to PokemonType.WATER,
        "splash_plate" to PokemonType.WATER,
        "magnet" to PokemonType.ELECTRIC,
        "zap_plate" to PokemonType.ELECTRIC,
        "miracle_seed" to PokemonType.GRASS,
        "meadow_plate" to PokemonType.GRASS,
        "never_melt_ice" to PokemonType.ICE,
        "icicle_plate" to PokemonType.ICE,
        "black_belt" to PokemonType.FIGHTING,
        "fist_plate" to PokemonType.FIGHTING,
        "poison_barb" to PokemonType.POISON,
        "toxic_plate" to PokemonType.POISON,
        "soft_sand" to PokemonType.GROUND,
        "earth_plate" to PokemonType.GROUND,
        "sharp_beak" to PokemonType.FLYING,
        "sky_plate" to PokemonType.FLYING,
        "twisted_spoon" to PokemonType.PSYCHIC,
        "mind_plate" to PokemonType.PSYCHIC,
        "silver_powder" to PokemonType.BUG,
        "insect_plate" to PokemonType.BUG,
        "hard_stone" to PokemonType.ROCK,
        "stone_plate" to PokemonType.ROCK,
        "spell_tag" to PokemonType.GHOST,
        "spooky_plate" to PokemonType.GHOST,
        "dragon_fang" to PokemonType.DRAGON,
        "draco_plate" to PokemonType.DRAGON,
        "black_glasses" to PokemonType.DARK,
        "dread_plate" to PokemonType.DARK,
        "metal_coat" to PokemonType.STEEL,
        "iron_plate" to PokemonType.STEEL,
        "fairy_feather" to PokemonType.FAIRY,
        "pixie_plate" to PokemonType.FAIRY
    )

    // Type-resist berries (0.5x = 2048)
    private val RESIST_BERRIES: Map<String, PokemonType> = mapOf(
        "chilan_berry" to PokemonType.NORMAL,
        "occa_berry" to PokemonType.FIRE,
        "passho_berry" to PokemonType.WATER,
        "wacan_berry" to PokemonType.ELECTRIC,
        "rindo_berry" to PokemonType.GRASS,
        "yache_berry" to PokemonType.ICE,
        "chople_berry" to PokemonType.FIGHTING,
        "kebia_berry" to PokemonType.POISON,
        "shuca_berry" to PokemonType.GROUND,
        "coba_berry" to PokemonType.FLYING,
        "payapa_berry" to PokemonType.PSYCHIC,
        "tanga_berry" to PokemonType.BUG,
        "charti_berry" to PokemonType.ROCK,
        "kasib_berry" to PokemonType.GHOST,
        "haban_berry" to PokemonType.DRAGON,
        "colbur_berry" to PokemonType.DARK,
        "babiri_berry" to PokemonType.STEEL,
        "roseli_berry" to PokemonType.FAIRY
    )

    fun isLevitateAbility(abilityId: String?): Boolean =
        abilityId != null && abilityId in LEVITATE_ALIASES

    fun isMoldBreakerAbility(abilityId: String?): Boolean =
        abilityId == MOLD_BREAKER || abilityId == TERAVOLT || abilityId == TURBOBLAZE

    fun boostedTypeForItem(itemId: String?): PokemonType? =
        if (itemId == null) null else TYPE_BOOST_ITEMS[itemId]

    fun resistedTypeForBerry(itemId: String?): PokemonType? =
        if (itemId == null) null else RESIST_BERRIES[itemId]

    /**
     * Checks whether an item ID represents a compatible Mega Stone (non-removable by Knock Off).
     */
    fun isMegaStone(itemId: String?): Boolean {
        if (itemId.isNullOrBlank()) return false
        if (itemId == EVIOLITE || itemId == MEGA_STONE_INCOMPATIBLE) return false
        if (itemId == MEGA_STONE_COMPATIBLE) return true
        return itemId.endsWith("ite") ||
            itemId.endsWith("ite_x") ||
            itemId.endsWith("ite_y") ||
            itemId.endsWith("ite_z") ||
            itemId.contains("mega_stone")
    }
}
