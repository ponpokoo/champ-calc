package com.pokechamp.calc.domain.model

enum class FormType {
    BASE,
    REGIONAL,
    MEGA,
    MEGA_Z,
    BATTLE_FORM
}

data class MegaFormLink(
    val megaPokemonId: String,
    val requiredItemId: String,
    val labelJa: String
)

data class SpPreset(
    val id: String,
    val labelJa: String,
    val nature: Nature,
    val spread: StatSpread,
    val defaultAbilityId: String? = null,
    val defaultItemId: String? = null,
    val format: BattleFormat? = null
)

sealed interface GimmickState {
    data object None : GimmickState

    data class MegaEvolved(
        val megaPokemonId: String,
        val megaStoneItemId: String
    ) : GimmickState

    /** Future extension hook for Terastallization regulations. */
    data class Terastallized(
        val teraType: PokemonType,
        val isStellar: Boolean = false
    ) : GimmickState
}

data class PokemonSpecies(
    val id: String,
    val dexNumber: Int,
    val baseSpeciesId: String,
    val formType: FormType = FormType.BASE,
    val nameJa: String,
    val nameEn: String,
    val types: List<PokemonType>,
    val baseStats: BaseStats,
    val weightKg: Double,
    val abilityIds: List<String>,
    val canUseEviolite: Boolean = false,
    val fixedMaxHp: Int? = null,
    val megaForms: List<MegaFormLink> = emptyList(),
    val unlockedInReg: String = "M-A",
    val legalInCurrentReg: Boolean = true,
    val metaRankSingle: Int? = null,
    val metaRankDouble: Int? = null,
    val signatureMoveIds: List<String> = emptyList(),
    val learnableMoveIds: List<String> = emptyList(),
    val moveUsageSingle: Map<String, Double> = emptyMap(),
    val moveUsageDouble: Map<String, Double> = emptyMap(),
    val abilityUsageSingle: Map<String, Double> = emptyMap(),
    val abilityUsageDouble: Map<String, Double> = emptyMap(),
    val removedMoveIds: List<String> = emptyList(),
    val spPresets: List<SpPreset> = emptyList(),
    val searchKeys: List<String> = emptyList()
) {
    init {
        require(types.isNotEmpty() && types.size <= 2) {
            "PokemonSpecies $id must have 1 or 2 types, got ${types.size}"
        }
    }

    val primaryType: PokemonType get() = types[0]
    val secondaryType: PokemonType? get() = types.getOrNull(1)
    val isMega: Boolean get() = formType == FormType.MEGA || formType == FormType.MEGA_Z
    val supportsMegaEvolution: Boolean get() = isMega || megaForms.isNotEmpty()

    val learnableMoveIdSet: Set<String> = learnableMoveIds.toSet()

    fun canLearnMove(moveId: String): Boolean =
        learnableMoveIdSet.isEmpty() || moveId in learnableMoveIdSet

    fun moveUsageFor(format: BattleFormat): Map<String, Double> = when (format) {
        BattleFormat.SINGLES -> moveUsageSingle.ifEmpty { moveUsageDouble }
        BattleFormat.DOUBLES -> moveUsageDouble.ifEmpty { moveUsageSingle }
    }

    fun abilityUsageFor(format: BattleFormat): Map<String, Double> = when (format) {
        BattleFormat.SINGLES -> abilityUsageSingle.ifEmpty { abilityUsageDouble }
        BattleFormat.DOUBLES -> abilityUsageDouble.ifEmpty { abilityUsageSingle }
    }

    fun orderedAbilityIds(format: BattleFormat = BattleFormat.SINGLES): List<String> {
        val usage = abilityUsageFor(format)
        if (usage.isEmpty() || abilityIds.size <= 1) return abilityIds
        val originalOrder = abilityIds.withIndex().associate { (idx, id) -> id to idx }
        return abilityIds.sortedWith(
            compareByDescending<String> { usage[it] ?: -1.0 }
                .thenBy { originalOrder[it] ?: Int.MAX_VALUE }
        )
    }

    fun defaultAbilityId(format: BattleFormat = BattleFormat.SINGLES): String? =
        orderedAbilityIds(format).firstOrNull()
}

enum class MoveCategory(val labelJa: String) {
    PHYSICAL("物理"),
    SPECIAL("特殊"),
    STATUS("変化")
}

enum class MoveTarget {
    SINGLE,
    ALL_ADJACENT_FOES,
    ALL_ADJACENT,
    SELF
}

enum class MoveHitRule {
    SINGLE,
    VARIABLE_2_TO_5,
    FIXED_MULTI,
    TRIPLE_AXEL_SCALING
}

enum class MoveSpecialRule {
    NONE,
    FOUL_PLAY,
    BODY_PRESS,
    PSYSHOCK,
    WEIGHT_TARGET,
    WEIGHT_RATIO,
    GYRO_BALL,
    ELECTRO_BALL,
    HP_HALVING,
    FIXED_LEVEL,
    FACADE,
    KNOCK_OFF,
    ALWAYS_CRIT,
    IGNORE_DEF_STAGES,
    HP_SCALING_USER,
    HP_SCALING_TARGET,
    STORED_POWER,
    GROUND_HALF_IN_GF,
    WEATHER_BALL,
    TERRAIN_PULSE,
    RISING_VOLTAGE,
    ACROBATICS,
    TARGET_STATUS_DOUBLE,
    TARGET_POISON_DOUBLE,
    EXPANDING_FORCE,
    MISTY_EXPLOSION,
    PREVIOUS_MOVE_FAILED_DOUBLE,
    DAMAGED_BY_TARGET_DOUBLE,
    TARGET_DAMAGED_DOUBLE,
    TARGET_ALREADY_MOVED_DOUBLE,
    USER_STATS_LOWERED_DOUBLE,
    CHAINED_ROUND,
    LOW_HP_SCALING_USER,
    RAGE_FIST,
    LAST_RESPECTS,
    FLING,
    SPIT_UP,
    FICKLE_BEAM
}

data class MoveFlags(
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

data class MoveData(
    val id: String,
    val nameJa: String,
    val nameEn: String,
    val type: PokemonType,
    val category: MoveCategory,
    val basePower: Int,
    val accuracy: Int? = 100,
    val target: MoveTarget = MoveTarget.SINGLE,
    val priority: Int = 0,
    val hitRule: MoveHitRule = MoveHitRule.SINGLE,
    val fixedHitCount: Int? = null,
    val specialRule: MoveSpecialRule = MoveSpecialRule.NONE,
    val flags: MoveFlags = MoveFlags(),
    val championsNoteJa: String? = null,
    val searchKeys: List<String> = emptyList()
) {
    val isDamageCalculable: Boolean
        get() = category != MoveCategory.STATUS && specialRule != MoveSpecialRule.HP_HALVING &&
            id !in NON_CALCULABLE_ATTACK_IDS

    private companion object {
        val NON_CALCULABLE_ATTACK_IDS = setOf(
            "counter", "mirror_coat", "metal_burst", "comeuppance",
            "fissure", "horn_drill", "guillotine", "sheer_cold",
            "super_fang", "ruination", "endeavor", "final_gambit", "beat_up"
        )
    }

    val isSpread: Boolean
        get() = target == MoveTarget.ALL_ADJACENT_FOES || target == MoveTarget.ALL_ADJACENT

    val isSpeedDependent: Boolean
        get() = specialRule == MoveSpecialRule.GYRO_BALL || specialRule == MoveSpecialRule.ELECTRO_BALL

    /** The stat types are independent of the move category used for burn and other modifiers. */
    val isShellSideArm: Boolean
        get() = id == "shell_side_arm"

    val attackStat: StatType
        get() = when (specialRule) {
            MoveSpecialRule.BODY_PRESS -> StatType.DEF
            MoveSpecialRule.FOUL_PLAY -> StatType.ATK
            else -> if (category == MoveCategory.SPECIAL) StatType.SPA else StatType.ATK
        }

    val defenseStat: StatType
        get() = when (specialRule) {
            MoveSpecialRule.PSYSHOCK, MoveSpecialRule.FOUL_PLAY, MoveSpecialRule.BODY_PRESS -> StatType.DEF
            else -> if (category == MoveCategory.SPECIAL) StatType.SPD else StatType.DEF
        }

    /** Only the damage calculation borrows the defender's stat and stage. Input panels keep their own sides. */
    val usesDefenderAttack: Boolean
        get() = specialRule == MoveSpecialRule.FOUL_PLAY
}

enum class AbilityEffectPhase {
    NONE,
    BASE_POWER,
    ATK_STAT,
    DEF_STAT,
    FINAL_DAMAGE,
    STAB,
    SPEED,
    RUIN_AURA,
    TYPE_IMMUNITY,
    MULTI_HIT,
    TIMELINE_SURVIVAL
}

data class AbilityData(
    val id: String,
    val nameJa: String,
    val nameEn: String,
    val introducedInChampions: Boolean = false,
    val phase: AbilityEffectPhase = AbilityEffectPhase.NONE,
    val mod4096: Int? = null,
    val ignoredByMoldBreaker: Boolean = false,
    val requiresManualToggle: Boolean = false,
    val defaultToggleState: Boolean = false,
    val shortDescJa: String = "",
    val searchKeys: List<String> = emptyList()
)

enum class ItemCategory {
    POWER_BOOST,
    STAT_BOOST,
    SURVIVAL_BERRY,
    TYPE_RESIST_BERRY,
    FIXED_EVENT,
    UTILITY,
    MEGA_STONE
}

enum class TimelineTriggerType {
    ON_HIT_BELOW_HALF,
    ON_FULL_HP_LETHAL,
    TURN_END_HEAL,
    ON_CONTACT_RECOIL,
    ON_ATTACK_RECOIL
}

data class ItemTimelineEffect(
    val trigger: TimelineTriggerType,
    val numerator: Int,
    val denominator: Int
)

data class ItemData(
    val id: String,
    val nameJa: String,
    val nameEn: String,
    val category: ItemCategory,
    val unlockedInReg: String = "M-A",
    val isRemovable: Boolean = true,
    val mod4096: Int? = null,
    val targetType: PokemonType? = null,
    val megaTargetFormId: String? = null,
    val timelineEffect: ItemTimelineEffect? = null,
    val shortDescJa: String = "",
    val searchKeys: List<String> = emptyList()
)
