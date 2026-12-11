package com.pokechamp.calc.domain.model

enum class KoVerdict(val labelJa: String) {
    GUARANTEED_KO("確定"),
    RANDOM_KO("乱数撃破"),
    GUARANTEED_SURVIVE("確定耐え")
}

data class SpeedCalculationDetail(
    val attackerEffectiveSpeed: Int,
    val defenderEffectiveSpeed: Int,
    val computedBasePower: Int
)

enum class EnvironmentKind {
    WEATHER,
    TERRAIN
}

data class EnvironmentImpact(
    val kind: EnvironmentKind,
    val nameJa: String,
    val isApplied: Boolean,
    val effectSummaryJa: String? = null
)

data class CalculationTraceLine(
    val tagJa: String,
    val detailJa: String,
    val isSectionHeader: Boolean = false
)

data class HitRollGroup(
    val hitNumbers: IntRange,
    val rolls: List<Int>,
    val basePower: Int? = null,
    val damageMultiplierPercent: Int? = null
)

data class MultiHitRolls(
    val hitCounts: IntRange,
    val groups: List<HitRollGroup>
)

data class AppliedFixedDamage(val labelJa: String, val damage: Int)

data class DamageResult(
    val attackerNameJa: String,
    val defenderNameJa: String,
    val move: MoveData,
    val rolls: IntArray,
    val rollsAtFullHp: IntArray,
    val rollsBelowFullHp: IntArray,
    val minDamage: Int,
    val maxDamage: Int,
    val minPercent: Double,
    val maxPercent: Double,
    val defenderMaxHp: Int,
    val defenderStartHpRange: HpRange,
    val typeEffectivenessQuarter: Int,
    val effectiveMoveType: PokemonType,
    val finalMovePower: Int,
    val isSpreadApplied: Boolean,
    val isCritApplied: Boolean,
    val hitsToKoMin: Int,
    val hitsToKoMax: Int,
    val singleTurnKoProbability: Double,
    val singleTurnKoProbabilityOptimistic: Double,
    val hasHpBoundaryDivergence: Boolean,
    val koSummaryJa: String,
    val speedDetail: SpeedCalculationDetail? = null,
    val traceLines: List<CalculationTraceLine> = emptyList(),
    val environmentImpacts: List<EnvironmentImpact> = emptyList(),
    val multiHitRolls: MultiHitRolls? = null,
    val appliedFixedDamage: List<AppliedFixedDamage> = emptyList(),
    val remainingHpRange: IntRange? = null
) {
    val typeEffectivenessMultiplier: Double get() = typeEffectivenessQuarter / 4.0

    val koVerdict: KoVerdict
        get() = when {
            singleTurnKoProbability >= 1.0 - 1e-12 -> KoVerdict.GUARANTEED_KO
            singleTurnKoProbability <= 1e-12 -> KoVerdict.GUARANTEED_SURVIVE
            else -> KoVerdict.RANDOM_KO
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DamageResult) return false
        return attackerNameJa == other.attackerNameJa &&
            defenderNameJa == other.defenderNameJa &&
            move == other.move &&
            rolls.contentEquals(other.rolls) &&
            rollsAtFullHp.contentEquals(other.rollsAtFullHp) &&
            rollsBelowFullHp.contentEquals(other.rollsBelowFullHp) &&
            minDamage == other.minDamage &&
            maxDamage == other.maxDamage &&
            minPercent == other.minPercent &&
            maxPercent == other.maxPercent &&
            defenderMaxHp == other.defenderMaxHp &&
            defenderStartHpRange == other.defenderStartHpRange &&
            typeEffectivenessQuarter == other.typeEffectivenessQuarter &&
            effectiveMoveType == other.effectiveMoveType &&
            finalMovePower == other.finalMovePower &&
            isSpreadApplied == other.isSpreadApplied &&
            isCritApplied == other.isCritApplied &&
            hitsToKoMin == other.hitsToKoMin &&
            hitsToKoMax == other.hitsToKoMax &&
            singleTurnKoProbability == other.singleTurnKoProbability &&
            singleTurnKoProbabilityOptimistic == other.singleTurnKoProbabilityOptimistic &&
            hasHpBoundaryDivergence == other.hasHpBoundaryDivergence &&
            koSummaryJa == other.koSummaryJa &&
            speedDetail == other.speedDetail &&
            traceLines == other.traceLines &&
            environmentImpacts == other.environmentImpacts &&
            multiHitRolls == other.multiHitRolls &&
            appliedFixedDamage == other.appliedFixedDamage &&
            remainingHpRange == other.remainingHpRange
    }

    override fun hashCode(): Int {
        var result = attackerNameJa.hashCode()
        result = 31 * result + defenderNameJa.hashCode()
        result = 31 * result + move.hashCode()
        result = 31 * result + rolls.contentHashCode()
        result = 31 * result + minDamage
        result = 31 * result + maxDamage
        result = 31 * result + defenderMaxHp
        result = 31 * result + typeEffectivenessQuarter
        result = 31 * result + koSummaryJa.hashCode()
        result = 31 * result + (multiHitRolls?.hashCode() ?: 0)
        return result
    }
}

enum class FixedEventType(
    val labelJa: String,
    val isRecovery: Boolean
) {
    SITRUS_BERRY("オボンのみ", true),
    LEFTOVERS("たべのこし", true),
    BLACK_SLUDGE("くろいヘドロ", true),
    GRASSY_TERRAIN("グラスフィールド", true),
    RECOVER_HALF("再生回復(1/2)", true),
    ROCKY_HELMET("ゴツゴツメット", false),
    STEALTH_ROCK("ステルスロック", false),
    SPIKES_1("まきびし(1層)", false),
    SPIKES_2("まきびし(2層)", false),
    SPIKES_3("まきびし(3層)", false),
    SANDSTORM("すなあらし", false),
    BURN("やけど", false),
    POISON("どく", false),
    SALT_CURE("しおづけ", false),
    LIFE_ORB_RECOIL("いのちのたま反動", false),
    FRACTION_1_16("定数 1/16", false),
    FRACTION_1_8("定数 1/8", false),
    FRACTION_1_6("定数 1/6", false),
    FRACTION_1_4("定数 1/4", false),
    CUSTOM_PERCENT("カスタム%", false),
    CUSTOM_FLAT("カスタム固定値", false);

    val isEntryHazard: Boolean
        get() = when (this) {
            STEALTH_ROCK, SPIKES_1, SPIKES_2, SPIKES_3 -> true
            else -> false
        }
}

sealed interface TimelineStep {
    val id: String
    val enabled: Boolean
    val labelJa: String
    val isCalculationEnabled: Boolean
        get() = enabled && (this !is AttackSnapshot || move.isDamageCalculable)

    data class AttackSnapshot(
        override val id: String,
        override val enabled: Boolean = true,
        override val labelJa: String,
        val attacker: BattleSide,
        val move: MoveData,
        val field: FieldState,
        val hitCountOverride: Int? = null,
        val defenderItemId: String? = null,
        val defenderItemActive: Boolean = false,
        val useDefenderItemSnapshot: Boolean = false,
        val defender: BattleSide? = null
    ) : TimelineStep {
        fun defenderFor(fallback: BattleSide): BattleSide =
            defender ?: if (useDefenderItemSnapshot) {
                fallback.copy(itemId = defenderItemId, itemActive = defenderItemActive)
            } else fallback
    }

    data class FixedEvent(
        override val id: String,
        override val enabled: Boolean = true,
        override val labelJa: String = "",
        val eventType: FixedEventType,
        val customValue: Int = 0,
        val isRecoveryOverride: Boolean? = null
    ) : TimelineStep {
        val effectiveLabelJa: String
            get() = labelJa.ifBlank { eventType.labelJa }

        val effectiveIsRecovery: Boolean
            get() = isRecoveryOverride ?: eventType.isRecovery
    }
}

data class TimelineStart(
    val defender: BattleSide,
    val field: FieldState,
    val maxHp: Int,
    val hpInput: DefenderHpInput,
    val exactHp: Int? = null
)

data class TimelineStepOutcome(
    val stepId: String,
    val labelJa: String,
    val enabled: Boolean,
    val koProbability: Double,
    val koVerdict: KoVerdict,
    val remainingHpMin: Int,
    val remainingHpMax: Int,
    val remainingPctMin: Int,
    val remainingPctMax: Int,
    val sitrusTriggerProbability: Double,
    val recoveryBerryItemId: String? = null,
    val recoveryBerryTriggerProbability: Double = 0.0,
    val oranTriggerProbability: Double = 0.0
)

data class TimelineResult(
    val defenderMaxHp: Int,
    val startHpRange: HpRange,
    val boundaryMode: HpBoundaryMode,
    val stepOutcomes: List<TimelineStepOutcome>,
    val finalKoProbability: Double,
    val finalKoVerdict: KoVerdict,
    val conservativeKoProbability: Double,
    val optimisticKoProbability: Double,
    val conservativeVerdict: KoVerdict,
    val optimisticVerdict: KoVerdict,
    val hasHpBoundaryDivergence: Boolean,
    val remainingHpMin: Int,
    val remainingHpMax: Int,
    val remainingPctMin: Int,
    val remainingPctMax: Int,
    val sitrusTriggerProbability: Double,
    val totalStepCount: Int,
    val enabledStepCount: Int
)

enum class DurabilityLinePreset(
    val labelJa: String,
    val shortLabelJa: String
) {
    UNINVESTED("無振り (H0/BD0)", "無振り"),
    HP_MAX("H32振り", "H32"),
    DEFENSE_MAX("特化 (H32+BD32+)", "特化")
}

data class DurabilityBenchmarkLine(
    val preset: DurabilityLinePreset,
    val defenderSpread: StatSpread,
    val defenderNature: Nature,
    val defenderMaxHp: Int,
    val defenderDefenseStat: Int,
    val minDamage: Int,
    val maxDamage: Int,
    val minPercent: Double,
    val maxPercent: Double,
    val koProbability: Double,
    val koVerdict: KoVerdict,
    val koSummaryJa: String
)

data class DurabilityScanResult(
    val defenseStatType: StatType,
    val lines: List<DurabilityBenchmarkLine>
)
