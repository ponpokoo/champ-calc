package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.HpRange
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.TimelineStepOutcome

/**
 * Exact DP convolution timeline simulator over (hp in 0..maxHp, survival flags) using
 * DoubleArray ping-pong buffers with zero Monte Carlo approximation.
 *
 * State bitmask:
 *   bit 0 (1): Recovery berry consumed (Sitrus / Oran)
 *   bit 1 (2): Focus Sash / Sturdy consumed
 *   bit 2 (4): Disguise broken
 *   bit 3 (8): Auto Sitrus Berry triggered during this simulation
 *   bit 4 (16): Auto Oran Berry triggered during this simulation
 */
object TimelineSimulator {

    private const val FLAG_BERRY_CONSUMED = 1 shl 0
    private const val FLAG_SASH_CONSUMED = 1 shl 1
    private const val FLAG_DISGUISE_BROKEN = 1 shl 2
    private const val FLAG_AUTO_SITRUS_TRIGGERED = 1 shl 3
    private const val FLAG_AUTO_ORAN_TRIGGERED = 1 shl 4
    private const val FLAG_BITS = 5
    private const val FLAG_COUNT = 1 shl FLAG_BITS

    private val VAR_2_TO_5_WEIGHTS = doubleArrayOf(0.0, 0.0, 0.35, 0.35, 0.15, 0.15)
    private val LOADED_DICE_WEIGHTS = doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.50, 0.50)

    private enum class AutoRecoveryBerry(val itemId: String?, val triggerFlag: Int) {
        NONE(null, 0),
        SITRUS(BattleIds.SITRUS_BERRY, FLAG_AUTO_SITRUS_TRIGGERED),
        ORAN(BattleIds.ORAN_BERRY, FLAG_AUTO_ORAN_TRIGGERED)
    }

    private data class DefenderSurvivalConfig(
        val autoBerry: AutoRecoveryBerry,
        val hasFocusSash: Boolean,
        val hasSturdy: Boolean,
        val hasDisguise: Boolean
    ) {
        // Mold Breaker bypasses Sturdy and Disguise, but Focus Sash still works.
        fun canUseSashOrSturdy(moldBreaker: Boolean): Boolean =
            hasFocusSash || (hasSturdy && !moldBreaker)

        fun canUseDisguise(moldBreaker: Boolean): Boolean = hasDisguise && !moldBreaker
    }

    private data class RunSummary(
        val stepOutcomes: List<TimelineStepOutcome>,
        val finalKoProbability: Double,
        val finalKoVerdict: KoVerdict,
        val remainingHpMin: Int,
        val remainingHpMax: Int,
        val remainingPctMin: Int,
        val remainingPctMax: Int,
        val sitrusTriggerProbability: Double,
        val sashTriggerProbability: Double
    )

    fun simulateQueue(start: TimelineStart, steps: List<TimelineStep>): TimelineResult =
        simulate(
            defender = start.defender,
            steps = steps,
            defenderHpInput = start.hpInput,
            sitrusAlreadyConsumed = false,
            fixedEventField = start.field,
            queueStart = start
        )

    /** [fixedEventField] is shared by fixed events; attacks retain their snapshot fields. */
    fun simulate(
        defender: BattleSide,
        steps: List<TimelineStep>,
        defenderHpInput: DefenderHpInput = DefenderHpInput(),
        defenderHasSitrusBerry: Boolean? = null,
        defenderHasFocusSash: Boolean? = null,
        defenderHasDisguise: Boolean? = null,
        sitrusAlreadyConsumed: Boolean? = null,
        fixedEventField: FieldState = FieldState(),
        queueStart: TimelineStart? = null
    ): TimelineResult {
        val maxHp = queueStart?.maxHp ?: StatCalculator.calculateAll(defender).hp
        val hpRange = queueStart?.exactHp?.coerceIn(0, maxHp)?.let { hp ->
            HpRange(HpPercentRangeCalculator.displayPercent(hp, maxHp), hp, hp, maxHp)
        } ?: HpPercentRangeCalculator.hpRangeForPercent(defenderHpInput.percent, maxHp)
        val hasEnabledManualSitrus = queueStart == null && steps.any {
            it is TimelineStep.FixedEvent && it.enabled && it.eventType == FixedEventType.SITRUS_BERRY
        }

        fun resolveAutoBerry(stepDefender: BattleSide): AutoRecoveryBerry {
            defenderHasSitrusBerry?.let { forced ->
                return if (forced) AutoRecoveryBerry.SITRUS else AutoRecoveryBerry.NONE
            }
            if (!stepDefender.itemActive) return AutoRecoveryBerry.NONE
            return when (stepDefender.itemId) {
                BattleIds.SITRUS_BERRY -> if (hasEnabledManualSitrus) AutoRecoveryBerry.NONE else AutoRecoveryBerry.SITRUS
                BattleIds.ORAN_BERRY -> AutoRecoveryBerry.ORAN
                else -> AutoRecoveryBerry.NONE
            }
        }

        fun resolveSurvival(stepDefender: BattleSide): DefenderSurvivalConfig = DefenderSurvivalConfig(
            autoBerry = resolveAutoBerry(if (queueStart != null) defender else stepDefender),
            hasFocusSash = defenderHasFocusSash
                ?: (stepDefender.itemActive && stepDefender.itemId == BattleIds.FOCUS_SASH),
            hasSturdy = stepDefender.abilityActive && stepDefender.abilityId == BattleIds.STURDY,
            hasDisguise = defenderHasDisguise
                ?: (stepDefender.abilityActive && stepDefender.abilityId == BattleIds.DISGUISE)
        )

        val hpScalingRolls = mutableMapOf<Int, (Int) -> DamageCalculator.RollComputation>()
        val attackRolls = steps.map { step ->
            if (step is TimelineStep.AttackSnapshot && step.enabled) {
                val stepDefender = step.defenderFor(defender)
                DamageCalculator.computeRolls(
                    attacker = step.attacker, defender = stepDefender, move = step.move,
                    field = step.field, referenceDefenderCurrentHp = maxHp,
                    referenceDefenderMaxHp = queueStart?.maxHp
                )
            } else {
                null
            }
        }
        if (queueStart != null) {
            steps.forEachIndexed { index, step ->
                if (step is TimelineStep.AttackSnapshot && step.enabled &&
                    step.move.specialRule == MoveSpecialRule.HP_SCALING_TARGET
                ) {
                    val stepDefender = step.defenderFor(defender)
                    val byHp = mutableMapOf<Int, DamageCalculator.RollComputation>()
                    hpScalingRolls[index] = { hp ->
                        byHp.getOrPut(hp) {
                            DamageCalculator.computeRolls(
                                attacker = step.attacker, defender = stepDefender, move = step.move,
                                field = step.field, referenceDefenderCurrentHp = hp,
                                referenceDefenderMaxHp = maxHp
                            )
                        }
                    }
                }
            }
        }

        val defaultSurvival = resolveSurvival(defender)
        val stepSurvivals = steps.map { step ->
            if (step is TimelineStep.AttackSnapshot) resolveSurvival(step.defenderFor(defender))
            else defaultSurvival
        }
        val hasAnyAutoBerry = defaultSurvival.autoBerry != AutoRecoveryBerry.NONE ||
            stepSurvivals.any { it.autoBerry != AutoRecoveryBerry.NONE }

        val conservativeRun = runExactDp(
            defender = defender,
            maxHp = maxHp,
            steps = steps,
            attackRolls = attackRolls,
            hpScalingRolls = hpScalingRolls,
            manualSitrusConsumesBerry = queueStart == null,
            stepSurvivals = stepSurvivals,
            defaultSurvival = defaultSurvival,
            hasAnyAutoBerry = hasAnyAutoBerry,
            startHpMin = hpRange.maxHp,
            startHpMax = hpRange.maxHp,
            sitrusAlreadyConsumed = sitrusAlreadyConsumed,
            fixedEventField = fixedEventField
        )

        val optimisticRun = if (hpRange.hasMultipleCandidates) {
            runExactDp(
                defender = defender,
                maxHp = maxHp,
                steps = steps,
                attackRolls = attackRolls,
                hpScalingRolls = hpScalingRolls,
                manualSitrusConsumesBerry = queueStart == null,
                stepSurvivals = stepSurvivals,
                defaultSurvival = defaultSurvival,
                hasAnyAutoBerry = hasAnyAutoBerry,
                startHpMin = hpRange.minHp,
                startHpMax = hpRange.minHp,
                sitrusAlreadyConsumed = sitrusAlreadyConsumed,
                fixedEventField = fixedEventField
            )
        } else {
            conservativeRun
        }

        val selectedRun = when (defenderHpInput.boundaryMode) {
            HpBoundaryMode.CONSERVATIVE_MAX -> conservativeRun
            HpBoundaryMode.OPTIMISTIC_MIN -> optimisticRun
            HpBoundaryMode.UNIFORM_BUCKET -> if (hpRange.hasMultipleCandidates) {
                runExactDp(
                    defender = defender,
                    maxHp = maxHp,
                    steps = steps,
                    attackRolls = attackRolls,
                    hpScalingRolls = hpScalingRolls,
                    manualSitrusConsumesBerry = queueStart == null,
                    stepSurvivals = stepSurvivals,
                    defaultSurvival = defaultSurvival,
                    hasAnyAutoBerry = hasAnyAutoBerry,
                    startHpMin = hpRange.minHp,
                    startHpMax = hpRange.maxHp,
                    sitrusAlreadyConsumed = sitrusAlreadyConsumed,
                    fixedEventField = fixedEventField
                )
            } else {
                conservativeRun
            }
        }

        val divergence = hpRange.hasMultipleCandidates &&
            HpPercentRangeCalculator.hasBoundaryDivergence(
                koProbAtMinHp = optimisticRun.finalKoProbability,
                koProbAtMaxHp = conservativeRun.finalKoProbability,
                verdictAtMinHp = optimisticRun.finalKoVerdict,
                verdictAtMaxHp = conservativeRun.finalKoVerdict
            )

        return TimelineResult(
            defenderMaxHp = maxHp,
            startHpRange = hpRange,
            boundaryMode = defenderHpInput.boundaryMode,
            stepOutcomes = selectedRun.stepOutcomes,
            finalKoProbability = selectedRun.finalKoProbability,
            finalKoVerdict = selectedRun.finalKoVerdict,
            conservativeKoProbability = conservativeRun.finalKoProbability,
            optimisticKoProbability = optimisticRun.finalKoProbability,
            conservativeVerdict = conservativeRun.finalKoVerdict,
            optimisticVerdict = optimisticRun.finalKoVerdict,
            hasHpBoundaryDivergence = divergence,
            remainingHpMin = selectedRun.remainingHpMin,
            remainingHpMax = selectedRun.remainingHpMax,
            remainingPctMin = selectedRun.remainingPctMin,
            remainingPctMax = selectedRun.remainingPctMax,
            sitrusTriggerProbability = selectedRun.sitrusTriggerProbability,
            sashTriggerProbability = selectedRun.sashTriggerProbability,
            totalStepCount = steps.size,
            enabledStepCount = steps.count { it.enabled }
        )
    }

    /**
     * Computes Champions fixed event HP amount (damage or recovery).
     */
    fun fixedEventAmount(
        event: TimelineStep.FixedEvent,
        defender: BattleSide,
        maxHp: Int,
        field: FieldState = FieldState()
    ): Int {
        val hasMagicGuard = defender.abilityActive && defender.abilityId == BattleIds.MAGIC_GUARD
        val hasBoots = defender.itemActive && defender.itemId == BattleIds.HEAVY_DUTY_BOOTS
        val grounded = TypeChart.isGrounded(defender, field, moldBreaker = false)

        return when (event.eventType) {
            FixedEventType.SITRUS_BERRY -> maxOf(1, maxHp / 4)
            FixedEventType.LEFTOVERS -> maxOf(1, maxHp / 16)
            FixedEventType.BLACK_SLUDGE -> {
                if (PokemonType.POISON in defender.effectiveTypes) {
                    maxOf(1, maxHp / 16)
                } else {
                    if (hasMagicGuard) 0 else maxOf(1, maxHp / 8)
                }
            }
            FixedEventType.GRASSY_TERRAIN -> if (grounded) maxOf(1, maxHp / 16) else 0
            FixedEventType.RECOVER_HALF -> maxOf(1, (maxHp + 1) / 2)
            FixedEventType.ROCKY_HELMET -> if (hasMagicGuard) 0 else maxOf(1, maxHp / 6)
            FixedEventType.STEALTH_ROCK -> {
                if (hasMagicGuard || hasBoots) {
                    0
                } else {
                    val eQuarter = TypeChart.effectivenessQuarter(PokemonType.ROCK, defender.effectiveTypes)
                    maxOf(1, (maxHp * eQuarter) / 32)
                }
            }
            FixedEventType.SPIKES_1 -> if (hasMagicGuard || hasBoots || !grounded) 0 else maxOf(1, maxHp / 8)
            FixedEventType.SPIKES_2 -> if (hasMagicGuard || hasBoots || !grounded) 0 else maxOf(1, maxHp / 6)
            FixedEventType.SPIKES_3 -> if (hasMagicGuard || hasBoots || !grounded) 0 else maxOf(1, maxHp / 4)
            FixedEventType.SANDSTORM -> {
                val immune = hasMagicGuard ||
                    PokemonType.ROCK in defender.effectiveTypes ||
                    PokemonType.GROUND in defender.effectiveTypes ||
                    PokemonType.STEEL in defender.effectiveTypes ||
                    (defender.abilityActive && defender.abilityId in setOf(
                        BattleIds.OVERCOAT, BattleIds.SAND_FORCE, BattleIds.SAND_RUSH, "sand_veil"
                    ))
                if (immune) 0 else maxOf(1, maxHp / 16)
            }
            FixedEventType.BURN -> {
                if (hasMagicGuard) 0
                else if (defender.abilityActive && defender.abilityId == BattleIds.HEATPROOF) maxOf(1, maxHp / 32)
                else maxOf(1, maxHp / 16)
            }
            FixedEventType.POISON -> {
                if (defender.abilityActive && defender.abilityId == BattleIds.POISON_HEAL) maxOf(1, maxHp / 8)
                else if (hasMagicGuard) 0
                else maxOf(1, maxHp / 8)
            }
            FixedEventType.SALT_CURE -> {
                // Champions balance change: 1/16 normally, 1/8 against Water or Steel!
                if (hasMagicGuard) {
                    0
                } else {
                    val isWaterOrSteel = PokemonType.WATER in defender.effectiveTypes ||
                        PokemonType.STEEL in defender.effectiveTypes
                    if (isWaterOrSteel) maxOf(1, maxHp / 8) else maxOf(1, maxHp / 16)
                }
            }
            FixedEventType.LIFE_ORB_RECOIL -> {
                if (hasMagicGuard || (defender.abilityActive && defender.abilityId == BattleIds.SHEER_FORCE)) 0
                else maxOf(1, maxHp / 10)
            }
            FixedEventType.FRACTION_1_16 -> maxOf(1, maxHp / 16)
            FixedEventType.FRACTION_1_8 -> maxOf(1, maxHp / 8)
            FixedEventType.FRACTION_1_6 -> maxOf(1, maxHp / 6)
            FixedEventType.FRACTION_1_4 -> maxOf(1, maxHp / 4)
            FixedEventType.CUSTOM_PERCENT -> {
                val pct = event.customValue.coerceIn(0, 100)
                if (pct == 0) 0 else maxOf(1, (maxHp * pct) / 100)
            }
            FixedEventType.CUSTOM_FLAT -> kotlin.math.abs(event.customValue)
        }
    }

    private fun runExactDp(
        defender: BattleSide,
        maxHp: Int,
        steps: List<TimelineStep>,
        attackRolls: List<DamageCalculator.RollComputation?>,
        hpScalingRolls: Map<Int, (Int) -> DamageCalculator.RollComputation>,
        manualSitrusConsumesBerry: Boolean,
        stepSurvivals: List<DefenderSurvivalConfig>,
        defaultSurvival: DefenderSurvivalConfig,
        hasAnyAutoBerry: Boolean,
        startHpMin: Int,
        startHpMax: Int,
        sitrusAlreadyConsumed: Boolean?,
        fixedEventField: FieldState
    ): RunSummary {
        val stateCount = (maxHp + 1) * FLAG_COUNT
        var curr = DoubleArray(stateCount)
        var next = DoubleArray(stateCount)

        // Initialize starting distribution
        val bucketCount = (startHpMax - startHpMin + 1).coerceAtLeast(1)
        val initProb = 1.0 / bucketCount.toDouble()
        for (hp in startHpMin..startHpMax) {
            val berryAlreadyGone = sitrusAlreadyConsumed ?: (hp <= maxHp / 2)
            val initFlags = if (berryAlreadyGone && hasAnyAutoBerry) FLAG_BERRY_CONSUMED else 0
            curr[stateIndex(hp, initFlags)] += initProb
        }

        val outcomes = ArrayList<TimelineStepOutcome>(steps.size)

        for ((index, step) in steps.withIndex()) {
            val survival = stepSurvivals.getOrElse(index) { defaultSurvival }
            if (step.enabled) {
                when (step) {
                    is TimelineStep.AttackSnapshot -> {
                        val rollsByHp = hpScalingRolls[index]
                        val swapped = if (rollsByHp != null) {
                            applyHpScaledAttack(curr, next, maxHp, step, survival, rollsByHp)
                        } else {
                            applyAttackStep(curr, next, maxHp, step, survival, checkNotNull(attackRolls[index]))
                        }
                        curr = swapped.first
                        next = swapped.second
                    }
                    is TimelineStep.FixedEvent -> {
                        val amount = fixedEventAmount(step, defender, maxHp, fixedEventField)
                        val isRecovery = when (step.eventType) {
                            FixedEventType.BLACK_SLUDGE -> PokemonType.POISON in defender.effectiveTypes
                            FixedEventType.POISON -> defender.abilityActive && defender.abilityId == BattleIds.POISON_HEAL
                            else -> step.effectiveIsRecovery
                        }
                        if (isRecovery) {
                            applyRecovery(
                                curr = curr,
                                next = next,
                                maxHp = maxHp,
                                amount = amount,
                                markBerryConsumed = manualSitrusConsumesBerry &&
                                    step.eventType == FixedEventType.SITRUS_BERRY
                            )
                        } else {
                            applyFixedDamage(
                                curr = curr,
                                next = next,
                                maxHp = maxHp,
                                amount = amount,
                                autoBerry = survival.autoBerry
                            )
                        }
                        val tmp = curr
                        curr = next
                        next = tmp
                    }
                }
            }

            val previous = outcomes.lastOrNull()
            val outcome = summarizeDistribution(
                dist = curr,
                maxHp = maxHp,
                stepId = step.id,
                labelJa = when (step) {
                    is TimelineStep.FixedEvent -> step.effectiveLabelJa
                    else -> step.labelJa
                },
                enabled = step.enabled
            )
            val triggerProbability = when (survival.autoBerry) {
                AutoRecoveryBerry.SITRUS -> outcome.sitrusTriggerProbability - (previous?.sitrusTriggerProbability ?: 0.0)
                AutoRecoveryBerry.ORAN -> outcome.oranTriggerProbability - (previous?.oranTriggerProbability ?: 0.0)
                AutoRecoveryBerry.NONE -> 0.0
            }.coerceIn(0.0, 1.0)
            outcomes.add(outcome.copy(
                recoveryBerryItemId = survival.autoBerry.itemId,
                recoveryBerryTriggerProbability = triggerProbability
            ))
        }

        val finalSnap = outcomes.lastOrNull() ?: summarizeDistribution(curr, maxHp, "final", "最終", true)
        return RunSummary(
            stepOutcomes = outcomes,
            finalKoProbability = finalSnap.koProbability,
            finalKoVerdict = finalSnap.koVerdict,
            remainingHpMin = finalSnap.remainingHpMin,
            remainingHpMax = finalSnap.remainingHpMax,
            remainingPctMin = finalSnap.remainingPctMin,
            remainingPctMax = finalSnap.remainingPctMax,
            sitrusTriggerProbability = finalSnap.sitrusTriggerProbability,
            sashTriggerProbability = finalSnap.sashTriggerProbability
        )
    }

    private fun applyHpScaledAttack(
        curr: DoubleArray,
        next: DoubleArray,
        maxHp: Int,
        step: TimelineStep.AttackSnapshot,
        survival: DefenderSurvivalConfig,
        rollsByHp: (Int) -> DamageCalculator.RollComputation
    ): Pair<DoubleArray, DoubleArray> {
        next.fill(0.0)
        curr.copyInto(next, endIndex = FLAG_COUNT)
        val input by lazy { DoubleArray(curr.size) }
        val scratch by lazy { DoubleArray(curr.size) }
        for (hp in 1..maxHp) {
            val first = stateIndex(hp, 0)
            val end = first + FLAG_COUNT
            val statesAtHp = first until end
            if (statesAtHp.none { curr[it] > 0.0 }) continue

            val comp = rollsByHp(hp)
            if (comp.dealsNoDamage()) {
                for (idx in statesAtHp) next[idx] += curr[idx]
                continue
            }
            if (step.move.hitRule == MoveHitRule.SINGLE && comp.parentalBondSecondHitFullHp == null) {
                // With one hit, all branches can go directly to the shared output.
                applySingleHit(
                    curr = curr,
                    nextDisguiseOrZero = next,
                    nextDamaged = next,
                    maxHp = maxHp,
                    autoBerry = survival.autoBerry,
                    canUseSashOrSturdy = survival.canUseSashOrSturdy(comp.moldBreaker),
                    canUseDisguise = survival.canUseDisguise(comp.moldBreaker),
                    rollsFullHp = comp.rollsAtFullHp,
                    rollsBelowFullHp = comp.rollsBelowFullHp,
                    isHpHalving = comp.isHpHalving,
                    stateIndices = statesAtHp
                )
                continue
            }

            // Additional hits need a separate distribution for each starting HP's rolls.
            input.fill(0.0)
            curr.copyInto(input, destinationOffset = first, startIndex = first, endIndex = end)
            val outcome = applyAttackStep(input, scratch, maxHp, step, survival, comp).first
            for (i in outcome.indices) next[i] += outcome[i]
        }
        return next to curr
    }

    private fun DamageCalculator.RollComputation.dealsNoDamage(): Boolean =
        typeEffectivenessQuarter == 0 ||
            (!isHpHalving && rollsAtFullHp[15] == 0 && rollsBelowFullHp[15] == 0)

    private fun applyAttackStep(
        curr: DoubleArray,
        next: DoubleArray,
        maxHp: Int,
        step: TimelineStep.AttackSnapshot,
        survival: DefenderSurvivalConfig,
        comp: DamageCalculator.RollComputation
    ): Pair<DoubleArray, DoubleArray> {
        if (comp.dealsNoDamage()) return curr to next

        val canUseSashOrSturdy = survival.canUseSashOrSturdy(comp.moldBreaker)
        val canUseDisguise = survival.canUseDisguise(comp.moldBreaker)

        if (!comp.resistBerryTriggered) {
            var curBuf = curr
            var nxtBuf = next

            fun doSingleHit(rollsFull: IntArray, rollsBelow: IntArray, isHpHalving: Boolean) {
                nxtBuf.fill(0.0)
                applySingleHit(
                    curr = curBuf,
                    nextDisguiseOrZero = nxtBuf,
                    nextDamaged = nxtBuf,
                    maxHp = maxHp,
                    autoBerry = survival.autoBerry,
                    canUseSashOrSturdy = canUseSashOrSturdy,
                    canUseDisguise = canUseDisguise,
                    rollsFullHp = rollsFull,
                    rollsBelowFullHp = rollsBelow,
                    isHpHalving = isHpHalving
                )
                val tmp = curBuf
                curBuf = nxtBuf
                nxtBuf = tmp
            }

            if (comp.tripleAxelRollsFullHp != null && comp.tripleAxelRollsBelowFullHp != null) {
                val hits = (step.hitCountOverride ?: step.field.manualHitCount ?: 3).coerceIn(1, 3)
                for (i in 0 until hits) {
                    doSingleHit(comp.tripleAxelRollsFullHp[i], comp.tripleAxelRollsBelowFullHp[i], false)
                }
                return curBuf to nxtBuf
            }

            if (comp.parentalBondSecondHitFullHp != null && comp.parentalBondSecondHitBelowFullHp != null) {
                doSingleHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, false)
                doSingleHit(comp.parentalBondSecondHitFullHp, comp.parentalBondSecondHitBelowFullHp, false)
                return curBuf to nxtBuf
            }

            when (step.move.hitRule) {
                MoveHitRule.SINGLE -> {
                    doSingleHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, comp.isHpHalving)
                }
                MoveHitRule.FIXED_MULTI -> {
                    val hits = (step.hitCountOverride ?: step.field.manualHitCount ?: step.move.fixedHitCount ?: 2)
                        .coerceAtLeast(1)
                    repeat(hits) {
                        doSingleHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, false)
                    }
                }
                MoveHitRule.VARIABLE_2_TO_5 -> {
                    val counts = variableHitCounts(step.attacker)
                    val specifiedHits = (step.hitCountOverride ?: step.field.manualHitCount)?.takeIf { it in counts }
                    val fixedHits = specifiedHits ?: counts.singleOrNull()
                    if (fixedHits != null) {
                        repeat(fixedHits) {
                            doSingleHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, false)
                        }
                    } else {
                        val weights = if (counts.first == 4) LOADED_DICE_WEIGHTS else VAR_2_TO_5_WEIGHTS
                        val combined = DoubleArray(curBuf.size)
                        for (hit in 1..5) {
                            doSingleHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, false)
                            val w = weights[hit]
                            if (w > 0.0) {
                                for (i in curBuf.indices) {
                                    val p = curBuf[i]
                                    if (p != 0.0) combined[i] += p * w
                                }
                            }
                        }
                        curBuf = combined
                    }
                }
                MoveHitRule.TRIPLE_AXEL_SCALING -> {
                    doSingleHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, false)
                }
            }

            return curBuf to nxtBuf
        }

        // Resist berry triggers on the first hit that actually deals damage within this move
        var unconsumed = curr.copyOf()
        var consumed = DoubleArray(curr.size)
        var tmpUnconsumed = DoubleArray(curr.size)
        var tmpConsumed = next

        fun doResistBerrySplitHit(
            rollsFull: IntArray,
            rollsBelow: IntArray,
            rollsFullNoBerry: IntArray,
            rollsBelowNoBerry: IntArray,
            isHpHalving: Boolean
        ) {
            tmpUnconsumed.fill(0.0)
            tmpConsumed.fill(0.0)
            applySingleHit(
                curr = unconsumed,
                nextDisguiseOrZero = tmpUnconsumed,
                nextDamaged = tmpConsumed,
                maxHp = maxHp,
                autoBerry = survival.autoBerry,
                canUseSashOrSturdy = canUseSashOrSturdy,
                canUseDisguise = canUseDisguise,
                rollsFullHp = rollsFull,
                rollsBelowFullHp = rollsBelow,
                isHpHalving = isHpHalving
            )
            applySingleHit(
                curr = consumed,
                nextDisguiseOrZero = tmpConsumed,
                nextDamaged = tmpConsumed,
                maxHp = maxHp,
                autoBerry = survival.autoBerry,
                canUseSashOrSturdy = canUseSashOrSturdy,
                canUseDisguise = canUseDisguise,
                rollsFullHp = rollsFullNoBerry,
                rollsBelowFullHp = rollsBelowNoBerry,
                isHpHalving = isHpHalving
            )
            val uSwap = unconsumed
            unconsumed = tmpUnconsumed
            tmpUnconsumed = uSwap
            val cSwap = consumed
            consumed = tmpConsumed
            tmpConsumed = cSwap
        }

        val rollsFullNoBerry = comp.rollsAtFullHpWithoutResistBerry ?: comp.rollsAtFullHp
        val rollsBelowNoBerry = comp.rollsBelowFullHpWithoutResistBerry ?: comp.rollsBelowFullHp

        if (comp.tripleAxelRollsFullHp != null && comp.tripleAxelRollsBelowFullHp != null) {
            val hits = (step.hitCountOverride ?: step.field.manualHitCount ?: 3).coerceIn(1, 3)
            for (i in 0 until hits) {
                doResistBerrySplitHit(
                    rollsFull = comp.tripleAxelRollsFullHp[i],
                    rollsBelow = comp.tripleAxelRollsBelowFullHp[i],
                    rollsFullNoBerry = comp.tripleAxelRollsFullHpWithoutResistBerry?.get(i) ?: comp.tripleAxelRollsFullHp[i],
                    rollsBelowNoBerry = comp.tripleAxelRollsBelowFullHpWithoutResistBerry?.get(i) ?: comp.tripleAxelRollsBelowFullHp[i],
                    isHpHalving = false
                )
            }
        } else if (comp.parentalBondSecondHitFullHp != null && comp.parentalBondSecondHitBelowFullHp != null) {
            doResistBerrySplitHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, rollsFullNoBerry, rollsBelowNoBerry, false)
            doResistBerrySplitHit(
                rollsFull = comp.parentalBondSecondHitFullHp,
                rollsBelow = comp.parentalBondSecondHitBelowFullHp,
                rollsFullNoBerry = comp.parentalBondSecondHitFullHpWithoutResistBerry ?: comp.parentalBondSecondHitFullHp,
                rollsBelowNoBerry = comp.parentalBondSecondHitBelowFullHpWithoutResistBerry ?: comp.parentalBondSecondHitBelowFullHp,
                isHpHalving = false
            )
        } else {
            when (step.move.hitRule) {
                MoveHitRule.SINGLE -> {
                    doResistBerrySplitHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, rollsFullNoBerry, rollsBelowNoBerry, comp.isHpHalving)
                }
                MoveHitRule.FIXED_MULTI -> {
                    val hits = (step.hitCountOverride ?: step.field.manualHitCount ?: step.move.fixedHitCount ?: 2)
                        .coerceAtLeast(1)
                    repeat(hits) {
                        doResistBerrySplitHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, rollsFullNoBerry, rollsBelowNoBerry, false)
                    }
                }
                MoveHitRule.VARIABLE_2_TO_5 -> {
                    val counts = variableHitCounts(step.attacker)
                    val specifiedHits = (step.hitCountOverride ?: step.field.manualHitCount)?.takeIf { it in counts }
                    val fixedHits = specifiedHits ?: counts.singleOrNull()
                    if (fixedHits != null) {
                        repeat(fixedHits) {
                            doResistBerrySplitHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, rollsFullNoBerry, rollsBelowNoBerry, false)
                        }
                    } else {
                        val weights = if (counts.first == 4) LOADED_DICE_WEIGHTS else VAR_2_TO_5_WEIGHTS
                        val combined = DoubleArray(curr.size)
                        for (hit in 1..5) {
                            doResistBerrySplitHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, rollsFullNoBerry, rollsBelowNoBerry, false)
                            val w = weights[hit]
                            if (w > 0.0) {
                                for (i in combined.indices) {
                                    val p = unconsumed[i] + consumed[i]
                                    if (p != 0.0) combined[i] += p * w
                                }
                            }
                        }
                        return combined to tmpConsumed
                    }
                }
                MoveHitRule.TRIPLE_AXEL_SCALING -> {
                    doResistBerrySplitHit(comp.rollsAtFullHp, comp.rollsBelowFullHp, rollsFullNoBerry, rollsBelowNoBerry, false)
                }
            }
        }

        for (i in tmpConsumed.indices) {
            tmpConsumed[i] = unconsumed[i] + consumed[i]
        }
        return tmpConsumed to curr
    }

    private fun applySingleHit(
        curr: DoubleArray,
        nextDisguiseOrZero: DoubleArray,
        nextDamaged: DoubleArray,
        maxHp: Int,
        autoBerry: AutoRecoveryBerry,
        canUseSashOrSturdy: Boolean,
        canUseDisguise: Boolean,
        rollsFullHp: IntArray,
        rollsBelowFullHp: IntArray,
        isHpHalving: Boolean,
        stateIndices: IntRange = curr.indices
    ) {
        for (idx in stateIndices) {
            val prob = curr[idx]
            if (prob == 0.0) continue

            val hp = stateHp(idx)
            val flags = stateFlags(idx)

            if (hp == 0) {
                nextDisguiseOrZero[idx] += prob
                continue
            }

            // Disguise (Mimikyu): absorbs hit and deals 1/8 maxHp damage
            if (canUseDisguise && (flags and FLAG_DISGUISE_BROKEN) == 0) {
                val disguiseDmg = maxOf(1, maxHp / 8)
                var nextHp = maxOf(0, hp - disguiseDmg)
                var nextFlags = flags or FLAG_DISGUISE_BROKEN
                if (nextHp > 0 && autoBerry != AutoRecoveryBerry.NONE &&
                    (nextFlags and FLAG_BERRY_CONSUMED) == 0 && nextHp <= maxHp / 2
                ) {
                    val heal = when (autoBerry) {
                        AutoRecoveryBerry.SITRUS -> maxOf(1, maxHp / 4)
                        AutoRecoveryBerry.ORAN -> 10
                        AutoRecoveryBerry.NONE -> 0
                    }
                    nextHp = minOf(maxHp, nextHp + heal)
                    nextFlags = nextFlags or FLAG_BERRY_CONSUMED or autoBerry.triggerFlag
                }
                nextDisguiseOrZero[stateIndex(nextHp, nextFlags)] += prob
                continue
            }

            val isFullHp = hp == maxHp
            val canSurviveWithSash = isFullHp && canUseSashOrSturdy && (flags and FLAG_SASH_CONSUMED) == 0

            if (isHpHalving) {
                val dmg = maxOf(1, hp / 2)
                applyDamageAndTriggers(
                    next = nextDamaged,
                    branchProb = prob,
                    hp = hp,
                    flags = flags,
                    dmg = dmg,
                    maxHp = maxHp,
                    canSurviveWithSash = canSurviveWithSash,
                    autoBerry = autoBerry
                )
            } else {
                val rolls = if (isFullHp) rollsFullHp else rollsBelowFullHp
                val branchProb = prob / 16.0
                for (r in 0 until 16) {
                    applyDamageAndTriggers(
                        next = nextDamaged,
                        branchProb = branchProb,
                        hp = hp,
                        flags = flags,
                        dmg = rolls[r],
                        maxHp = maxHp,
                        canSurviveWithSash = canSurviveWithSash,
                        autoBerry = autoBerry
                    )
                }
            }
        }
    }

    private fun applyDamageAndTriggers(
        next: DoubleArray,
        branchProb: Double,
        hp: Int,
        flags: Int,
        dmg: Int,
        maxHp: Int,
        canSurviveWithSash: Boolean,
        autoBerry: AutoRecoveryBerry
    ) {
        var nextHp = hp - dmg
        var nextFlags = flags

        if (nextHp <= 0 && canSurviveWithSash) {
            nextHp = 1
            nextFlags = nextFlags or FLAG_SASH_CONSUMED
        } else if (nextHp < 0) {
            nextHp = 0
        }

        if (nextHp > 0 && autoBerry != AutoRecoveryBerry.NONE &&
            (nextFlags and FLAG_BERRY_CONSUMED) == 0 && nextHp <= maxHp / 2
        ) {
            val heal = when (autoBerry) {
                AutoRecoveryBerry.SITRUS -> maxOf(1, maxHp / 4)
                AutoRecoveryBerry.ORAN -> 10
                AutoRecoveryBerry.NONE -> 0
            }
            nextHp = minOf(maxHp, nextHp + heal)
            nextFlags = nextFlags or FLAG_BERRY_CONSUMED or autoBerry.triggerFlag
        }

        next[stateIndex(nextHp, nextFlags)] += branchProb
    }

    private fun applyFixedDamage(
        curr: DoubleArray,
        next: DoubleArray,
        maxHp: Int,
        amount: Int,
        autoBerry: AutoRecoveryBerry
    ) {
        next.fill(0.0)
        val berryThreshold = maxHp / 2

        for (idx in curr.indices) {
            val prob = curr[idx]
            if (prob == 0.0) continue

            val hp = stateHp(idx)
            val flags = stateFlags(idx)

            if (hp == 0 || amount <= 0) {
                next[idx] += prob
                continue
            }

            var nextHp = maxOf(0, hp - amount)
            var nextFlags = flags

            if (nextHp > 0 && autoBerry != AutoRecoveryBerry.NONE &&
                (nextFlags and FLAG_BERRY_CONSUMED) == 0 && nextHp <= berryThreshold
            ) {
                val heal = when (autoBerry) {
                    AutoRecoveryBerry.SITRUS -> maxOf(1, maxHp / 4)
                    AutoRecoveryBerry.ORAN -> 10
                    AutoRecoveryBerry.NONE -> 0
                }
                nextHp = minOf(maxHp, nextHp + heal)
                nextFlags = nextFlags or FLAG_BERRY_CONSUMED or autoBerry.triggerFlag
            }

            next[stateIndex(nextHp, nextFlags)] += prob
        }
    }

    private fun applyRecovery(
        curr: DoubleArray,
        next: DoubleArray,
        maxHp: Int,
        amount: Int,
        markBerryConsumed: Boolean
    ) {
        next.fill(0.0)
        for (idx in curr.indices) {
            val prob = curr[idx]
            if (prob == 0.0) continue

            val hp = stateHp(idx)
            val flags = stateFlags(idx)

            if (hp == 0) {
                next[idx] += prob
                continue
            }

            val nextHp = minOf(maxHp, hp + amount)
            val nextFlags = if (markBerryConsumed) flags or FLAG_BERRY_CONSUMED else flags
            next[stateIndex(nextHp, nextFlags)] += prob
        }
    }

    private fun summarizeDistribution(
        dist: DoubleArray,
        maxHp: Int,
        stepId: String,
        labelJa: String,
        enabled: Boolean
    ): TimelineStepOutcome {
        var koProb = 0.0
        var sitrusProb = 0.0
        var oranProb = 0.0
        var sashProb = 0.0
        var disguiseProb = 0.0
        var minHp = maxHp
        var maxHpFound = 0

        for (idx in dist.indices) {
            val p = dist[idx]
            if (p <= 1e-15) continue
            val hp = stateHp(idx)
            val flags = stateFlags(idx)
            if (hp == 0) koProb += p
            if ((flags and FLAG_AUTO_SITRUS_TRIGGERED) != 0) sitrusProb += p
            if ((flags and FLAG_AUTO_ORAN_TRIGGERED) != 0) oranProb += p
            if ((flags and FLAG_SASH_CONSUMED) != 0) sashProb += p
            if ((flags and FLAG_DISGUISE_BROKEN) != 0) disguiseProb += p
            if (hp < minHp) minHp = hp
            if (hp > maxHpFound) maxHpFound = hp
        }

        koProb = koProb.coerceIn(0.0, 1.0)
        val verdict = DamageCalculator.verdictFromProbability(koProb)

        return TimelineStepOutcome(
            stepId = stepId,
            labelJa = labelJa,
            enabled = enabled,
            koProbability = koProb,
            koVerdict = verdict,
            remainingHpMin = minHp,
            remainingHpMax = maxHpFound,
            remainingPctMin = HpPercentRangeCalculator.displayPercent(minHp, maxHp),
            remainingPctMax = HpPercentRangeCalculator.displayPercent(maxHpFound, maxHp),
            sitrusTriggerProbability = sitrusProb.coerceIn(0.0, 1.0),
            sashTriggerProbability = sashProb.coerceIn(0.0, 1.0),
            disguiseBrokenProbability = disguiseProb.coerceIn(0.0, 1.0),
            oranTriggerProbability = oranProb.coerceIn(0.0, 1.0)
        )
    }

    private fun stateIndex(hp: Int, flags: Int): Int = (hp shl FLAG_BITS) or flags
    private fun stateHp(idx: Int): Int = idx ushr FLAG_BITS
    private fun stateFlags(idx: Int): Int = idx and (FLAG_COUNT - 1)
}
