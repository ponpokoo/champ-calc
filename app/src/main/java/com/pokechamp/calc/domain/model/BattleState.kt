package com.pokechamp.calc.domain.model

enum class StatusCondition(val labelJa: String) {
    NONE("なし"),
    BURN("やけど"),
    PARALYSIS("まひ"),
    POISON("どく"),
    BADLY_POISONED("もうどく"),
    SLEEP("ねむり"),
    FREEZE("こおり")
}

enum class BattleFormat(val labelJa: String) {
    SINGLES("シングル"),
    DOUBLES("ダブル")
}

enum class Weather(val labelJa: String) {
    NONE("なし"),
    SUN("はれ"),
    RAIN("あめ"),
    SANDSTORM("すなあらし"),
    SNOW("ゆき")
}

enum class Terrain(val labelJa: String) {
    NONE("なし"),
    ELECTRIC("エレキフィールド"),
    GRASSY("グラスフィールド"),
    PSYCHIC("サイコフィールド"),
    MISTY("ミストフィールド")
}

data class SideConditions(
    val reflect: Boolean = false,
    val lightScreen: Boolean = false,
    val auroraVeil: Boolean = false,
    val tailwind: Boolean = false,
    val friendGuard: Boolean = false,
    val helpingHand: Boolean = false,
    val battery: Boolean = false,
    val powerSpot: Boolean = false,
    val steelySpirit: Boolean = false,
    val plusMinus: Boolean = false,
    val flowerGift: Boolean = false,
    val stealthRock: Boolean = false,
    val spikesLayers: Int = 0
) {
    init {
        require(spikesLayers in 0..3) { "spikesLayers must be in 0..3, was $spikesLayers" }
    }

    fun activeAllyAbilityCount(): Int =
        listOf(powerSpot, battery, steelySpirit, plusMinus, flowerGift).count { it }
}

data class RuinAbilitiesState(
    val tabletsOfRuin: Boolean = false,
    val swordOfRuin: Boolean = false,
    val vesselOfRuin: Boolean = false,
    val beadsOfRuin: Boolean = false
)

enum class DefenderDamageCondition(val labelJa: String) {
    MINIMIZED("ちいさくなる"),
    UNDERGROUND("あなをほる"),
    SUBMERGED("ダイビング");

    companion object {
        fun forMove(moveId: String?): DefenderDamageCondition? = when (moveId) {
            "body_slam", "dragon_rush", "flying_press", "heat_crash", "heavy_slam", "supercell_slam" -> MINIMIZED
            "earthquake" -> UNDERGROUND
            "surf", "whirlpool" -> SUBMERGED
            else -> null
        }
    }
}

/** Facts supplied for a what-if calculation, not inferred from earlier timeline entries. */
data class BattlePowerConditions(
    val targetHasStatusForMove: Boolean = false,
    val targetIsPoisonedForMove: Boolean = false,
    val attackerCurrentHp: Int? = null,
    val previousMoveFailed: Boolean = false,
    val attackerDamagedByTargetThisTurn: Boolean = false,
    val targetDamagedThisTurn: Boolean = false,
    val targetAlreadyMoved: Boolean = false,
    val attackerStatsLoweredThisTurn: Boolean = false,
    val isChainedRound: Boolean = false,
    val hitsTakenSinceEntry: Int = 0,
    val alliedFaintCount: Int = 0,
    val alliedFaintCountOnEntry: Int = 0,
    val attackerSpeedOverride: Int? = null,
    val defenderSpeedOverride: Int? = null,
    val storedPowerBasePower: Int? = null,
    val stockpileCount: Int = 0,
    val fickleBeamDoubled: Boolean = false,
    val defenderDamageCondition: DefenderDamageCondition? = null
) {
    init {
        require(attackerCurrentHp == null || attackerCurrentHp > 0)
        require(hitsTakenSinceEntry >= 0 && alliedFaintCount >= 0 && alliedFaintCountOnEntry >= 0)
        require(attackerSpeedOverride == null || attackerSpeedOverride in 1..10000)
        require(defenderSpeedOverride == null || defenderSpeedOverride in 1..10000)
        require(storedPowerBasePower == null || storedPowerBasePower in 20..860)
        require(stockpileCount in 0..3)
    }

    fun activeDefenderDamageCondition(moveId: String): DefenderDamageCondition? =
        defenderDamageCondition?.takeIf { it == DefenderDamageCondition.forMove(moveId) }
}

data class FieldState(
    val format: BattleFormat = BattleFormat.SINGLES,
    val weather: Weather = Weather.NONE,
    val terrain: Terrain = Terrain.NONE,
    val attackerSide: SideConditions = SideConditions(),
    val defenderSide: SideConditions = SideConditions(),
    val ruinAbilities: RuinAbilitiesState = RuinAbilitiesState(),
    val fairyAura: Boolean = false,
    val darkAura: Boolean = false,
    val auraBreak: Boolean = false,
    val gravity: Boolean = false,
    val isCriticalHit: Boolean = false,
    val isSingleTargetOverride: Boolean = false,
    val isProtectActive: Boolean = false,
    val isChargeActive: Boolean = false,
    val metronomeCount: Int = 0,
    val manualHitCount: Int? = null,
    val powerConditions: BattlePowerConditions = BattlePowerConditions(),
    val shellSideArmCategory: MoveCategory? = null
) {
    init {
        require(metronomeCount in 0..5) { "metronomeCount must be in 0..5, was $metronomeCount" }
    }
}

enum class HpBoundaryMode(val labelJa: String) {
    CONSERVATIVE_MAX("安全側(最大HP)"),
    OPTIMISTIC_MIN("楽観側(最小HP)"),
    UNIFORM_BUCKET("均等平均")
}

data class DefenderHpInput(
    val percent: Int = 100,
    val boundaryMode: HpBoundaryMode = HpBoundaryMode.CONSERVATIVE_MAX
) {
    init {
        require(percent in 1..100) { "Defender HP percent must be in 1..100, was $percent" }
    }
}

data class HpRange(
    val percent: Int,
    val minHp: Int,
    val maxHp: Int,
    val maxPossibleHp: Int
) {
    val hasMultipleCandidates: Boolean get() = minHp < maxHp
    val candidateCount: Int get() = (maxHp - minHp + 1).coerceAtLeast(1)
}

data class BattleSide(
    val species: PokemonSpecies,
    val nature: Nature = Nature.SERIOUS,
    val spread: StatSpread = StatSpread.ZERO,
    val stages: StatStages = StatStages.ZERO,
    val abilityId: String? = species.abilityIds.firstOrNull(),
    val abilityActive: Boolean = true,
    val itemId: String? = null,
    val itemActive: Boolean = true,
    val status: StatusCondition = StatusCondition.NONE,
    val gimmick: GimmickState = GimmickState.None,
    val currentHpPercent: Int = 100,
    val isGroundedOverride: Boolean? = null,
    val boostHighestStat: StatType? = null,
    val isAbilityBoosted: Boolean = false,
    val customTypes: List<PokemonType>? = null,
    val statusAbilityOverride: Boolean? = null
) {
    init {
        require(currentHpPercent in 1..100) {
            "currentHpPercent must be in 1..100, was $currentHpPercent"
        }
        require(customTypes == null || customTypes.size <= 2) {
            "customTypes must have at most 2 types, got ${customTypes?.size}"
        }
    }

    val effectiveTypes: List<PokemonType>
        get() = customTypes ?: when (val g = gimmick) {
            is GimmickState.Terastallized -> if (g.isStellar) species.types else listOf(g.teraType)
            else -> species.types
        }
}
