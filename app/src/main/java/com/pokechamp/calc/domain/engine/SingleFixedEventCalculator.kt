package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.TimelineStep
import kotlin.math.ceil
import kotlin.math.roundToInt

data class AppliedSingleFixedEvent(
    val type: FixedEventType,
    val labelJa: String,
    /** Positive for damage dealt to defender, negative for recovery. */
    val netDamageDelta: Int
)

data class SingleFixedEventSummary(
    val appliedEvents: List<AppliedSingleFixedEvent>,
    val netFixedDamage: Int,
    val combinedMinDamage: Int,
    val combinedMaxDamage: Int,
    val combinedMinPercent: Double,
    val combinedMaxPercent: Double,
    val koVerdict: KoVerdict,
    val koProbability: Double,
    val hitsToKoMin: Int,
    val hitsToKoMax: Int,
    val shortVerdictJa: String,
    val remainingHpMin: Int,
    val remainingHpMax: Int,
    val remainingPctMin: Int,
    val remainingPctMax: Int
)

/**
 * Applies single-instance fixed damage / recovery toggles from the main calculation screen
 * directly onto the primary single-attack result using TimelineSimulator's exact DP engine.
 */
object SingleFixedEventCalculator {

    private val PRE_ATTACK_EVENTS = setOf(
        FixedEventType.STEALTH_ROCK,
        FixedEventType.SPIKES_1,
        FixedEventType.SPIKES_2,
        FixedEventType.SPIKES_3
    )

    fun calculate(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        defenderHpInput: DefenderHpInput,
        baseResult: DamageResult,
        fixedEvents: Set<FixedEventType>
    ): SingleFixedEventSummary? {
        if (fixedEvents.isEmpty()) return null

        val maxHp = baseResult.defenderMaxHp.coerceAtLeast(1)
        val orderedEvents = FixedEventType.entries.filter { it in fixedEvents }
        val preEvents = orderedEvents.filter { it in PRE_ATTACK_EVENTS }
        val postEvents = orderedEvents.filterNot { it in PRE_ATTACK_EVENTS }

        val attackStep = TimelineStep.AttackSnapshot(
            id = "__single_fixed_attack__",
            enabled = true,
            labelJa = "${attacker.species.nameJa} の ${move.nameJa}",
            attacker = attacker,
            move = move,
            field = field,
            hitCountOverride = field.manualHitCount
        )

        fun toStep(type: FixedEventType): TimelineStep.FixedEvent = TimelineStep.FixedEvent(
            id = "__single_fixed_${type.name}__",
            enabled = true,
            labelJa = type.labelJa,
            eventType = type
        )

        val steps = preEvents.map(::toStep) + attackStep + postEvents.map(::toStep)
        val sim = TimelineSimulator.simulate(
            defender = defender,
            steps = steps,
            defenderHpInput = defenderHpInput
        )

        val appliedEvents = orderedEvents.map { type ->
            val step = toStep(type)
            val amount = TimelineSimulator.fixedEventAmount(step, defender, maxHp, field)
            val isRecovery = isRecoveryForDefender(type, defender)
            val delta = if (isRecovery) -amount else amount
            AppliedSingleFixedEvent(
                type = type,
                labelJa = type.labelJa,
                netDamageDelta = delta
            )
        }

        val netFixedDamage = appliedEvents.sumOf { it.netDamageDelta }
        val combinedMinDamage = (baseResult.minDamage + netFixedDamage).coerceAtLeast(0)
        val combinedMaxDamage = (baseResult.maxDamage + netFixedDamage).coerceAtLeast(0)
        val combinedMinPercent = combinedMinDamage * 100.0 / maxHp.toDouble()
        val combinedMaxPercent = combinedMaxDamage * 100.0 / maxHp.toDouble()

        val (hitsMin, hitsMax, shortVerdict) = resolveVerdictAndHits(
            baseResult = baseResult,
            koVerdict = sim.finalKoVerdict,
            koProbability = sim.finalKoProbability,
            remainingHpMin = sim.remainingHpMin,
            remainingHpMax = sim.remainingHpMax,
            remainingPctMin = sim.remainingPctMin
        )

        return SingleFixedEventSummary(
            appliedEvents = appliedEvents,
            netFixedDamage = netFixedDamage,
            combinedMinDamage = combinedMinDamage,
            combinedMaxDamage = combinedMaxDamage,
            combinedMinPercent = combinedMinPercent,
            combinedMaxPercent = combinedMaxPercent,
            koVerdict = sim.finalKoVerdict,
            koProbability = sim.finalKoProbability,
            hitsToKoMin = hitsMin,
            hitsToKoMax = hitsMax,
            shortVerdictJa = shortVerdict,
            remainingHpMin = sim.remainingHpMin,
            remainingHpMax = sim.remainingHpMax,
            remainingPctMin = sim.remainingPctMin,
            remainingPctMax = sim.remainingPctMax
        )
    }

    private fun isRecoveryForDefender(type: FixedEventType, defender: BattleSide): Boolean = when (type) {
        FixedEventType.BLACK_SLUDGE -> PokemonType.POISON in defender.effectiveTypes
        FixedEventType.POISON -> defender.abilityActive && defender.abilityId == BattleIds.POISON_HEAL
        else -> type.isRecovery
    }

    private fun resolveVerdictAndHits(
        baseResult: DamageResult,
        koVerdict: KoVerdict,
        koProbability: Double,
        remainingHpMin: Int,
        remainingHpMax: Int,
        remainingPctMin: Int
    ): Triple<Int, Int, String> {
        return when (koVerdict) {
            KoVerdict.GUARANTEED_KO -> Triple(1, 1, "確定1発")
            KoVerdict.RANDOM_KO -> {
                val pct = (koProbability * 100.0).roundToInt().coerceIn(1, 99)
                val hitsMax = if (baseResult.minDamage > 0 && remainingHpMax > 0) {
                    1 + ceil(remainingHpMax.toDouble() / baseResult.minDamage.toDouble()).toInt()
                } else {
                    2
                }
                Triple(1, hitsMax.coerceAtLeast(2), "乱数1発 $pct%")
            }
            KoVerdict.GUARANTEED_SURVIVE -> {
                if (baseResult.maxDamage <= 0) {
                    Triple(Int.MAX_VALUE, Int.MAX_VALUE, "残${remainingPctMin}%")
                } else {
                    val hitsMin = 1 + ceil(remainingHpMin.toDouble() / baseResult.maxDamage.toDouble()).toInt().coerceAtLeast(1)
                    val hitsMax = if (baseResult.minDamage > 0) {
                        1 + ceil(remainingHpMax.toDouble() / baseResult.minDamage.toDouble()).toInt().coerceAtLeast(1)
                    } else {
                        Int.MAX_VALUE
                    }
                    val label = if (hitsMin == hitsMax) {
                        "確定${hitsMin}発"
                    } else {
                        "乱数${hitsMin}発"
                    }
                    Triple(hitsMin, hitsMax, label)
                }
            }
        }
    }
}
