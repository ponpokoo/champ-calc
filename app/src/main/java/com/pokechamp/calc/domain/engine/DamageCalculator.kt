package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.AppliedFixedDamage
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.CalculationTraceLine
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.HitRollGroup
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.MultiHitRolls
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.TimelineStep

/** Builds the single-attack preview, including fixed damage and the KO summary. */
object DamageCalculator {
    internal fun fixedDamageSteps(
        steps: List<TimelineStep>,
        defender: BattleSide
    ): List<TimelineStep.FixedEvent> = steps.filterIsInstance<TimelineStep.FixedEvent>().filter { step ->
        val isRecovery = step.isRecoveryOverride ?: when (step.eventType) {
            FixedEventType.BLACK_SLUDGE -> PokemonType.POISON in defender.effectiveTypes
            FixedEventType.POISON -> defender.abilityActive && defender.abilityId == BattleIds.POISON_HEAL
            else -> step.eventType.isRecovery
        }
        step.enabled && !isRecovery
    }

    /**
     * Calculates the primary hit (as configured in [field] and [move]) together with its
     * counterpart for side-by-side detail display:
     * - When the primary hit is a critical hit (forced crit toggle or [MoveSpecialRule.ALWAYS_CRIT]),
     *   the second result is the non-critical hit for reference.
     * - Otherwise, the second result is a forced critical hit (or the same instance if crit was
     *   already requested/guaranteed and prevented by an ability such as Battle Armor).
     */
    fun calculateWithCrit(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState = FieldState(),
        defenderHpInput: DefenderHpInput = DefenderHpInput(),
        fixedSteps: List<TimelineStep> = emptyList()
    ): Pair<DamageResult, DamageResult> {
        val primary = calculate(attacker, defender, move, field, defenderHpInput, fixedSteps = fixedSteps)
        val comparison = when {
            primary.isCritApplied -> {
                val nonCritMove = if (move.specialRule == MoveSpecialRule.ALWAYS_CRIT) {
                    move.copy(specialRule = MoveSpecialRule.NONE)
                } else {
                    move
                }
                calculate(
                    attacker = attacker,
                    defender = defender,
                    move = nonCritMove,
                    field = field.copy(isCriticalHit = false),
                    defenderHpInput = defenderHpInput,
                    fixedSteps = fixedSteps
                ).copy(move = primary.move)
            }
            field.isCriticalHit || move.specialRule == MoveSpecialRule.ALWAYS_CRIT -> primary
            else -> calculate(
                attacker = attacker,
                defender = defender,
                move = move,
                field = field.copy(isCriticalHit = true),
                defenderHpInput = defenderHpInput,
                fixedSteps = fixedSteps
            )
        }
        return primary to comparison
    }

    fun calculate(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState = FieldState(),
        defenderHpInput: DefenderHpInput = DefenderHpInput(),
        collectTrace: Boolean = true,
        fixedSteps: List<TimelineStep> = emptyList()
    ): DamageResult {
        val defenderMaxHp = StatCalculator.calculateAll(defender).hp
        val damageSteps = if (move.isDamageCalculable) fixedDamageSteps(fixedSteps, defender) else emptyList()
        val hasFixedDamage = damageSteps.isNotEmpty()
        val attack = TimelineStep.AttackSnapshot(
            id = "single_preview",
            labelJa = move.nameJa,
            attacker = attacker,
            move = move,
            field = field
        )
        val firstAttackSteps = damageSteps + attack
        val sim1 = TimelineSimulator.simulate(
            defender = defender,
            steps = firstAttackSteps,
            defenderHpInput = defenderHpInput,
            fixedEventField = field,
            scaleMovePowerByCurrentHp = hasFixedDamage
        )
        val hpRange = sim1.startHpRange
        val attackStartHp = sim1.stepOutcomes.getOrNull(damageSteps.lastIndex)?.remainingHpMax ?: hpRange.maxHp
        val startAtFullHpConservative = attackStartHp == defenderMaxHp
        val knockedOutBeforeAttack = hasFixedDamage && attackStartHp == 0
        val appliedFixedDamage = damageSteps.map { step ->
            AppliedFixedDamage(
                labelJa = step.effectiveLabelJa,
                damage = TimelineSimulator.fixedEventAmount(step, defender, defenderMaxHp, field)
            )
        }
        val fixedDamage = appliedFixedDamage.sumOf { it.damage }
        val rollComp = DamageRollCalculator.computeRolls(
            attacker = attacker,
            defender = defender,
            move = move,
            field = field,
            referenceDefenderCurrentHp = attackStartHp,
            collectTrace = collectTrace && !knockedOutBeforeAttack,
            defenderAtFullHpForTrace = startAtFullHpConservative
        )

        val attackRolls = when {
            knockedOutBeforeAttack -> IntArray(16)
            startAtFullHpConservative -> rollComp.rollsAtFullHp
            else -> rollComp.rollsBelowFullHp
        }

        val multiHitRolls = if (knockedOutBeforeAttack) null else buildMultiHitRolls(
            attacker = attacker,
            move = move,
            field = field,
            comp = rollComp,
            firstHitRolls = attackRolls
        )
        val minAttackDamage = multiHitRolls?.let { breakdown ->
            breakdown.groups.sumOf { group ->
                val minHitsInGroup = (minOf(breakdown.hitCounts.first, group.hitNumbers.last) -
                    group.hitNumbers.first + 1).coerceAtLeast(0)
                minHitsInGroup * group.rolls.first()
            }
        } ?: attackRolls.first()
        val maxAttackDamage = multiHitRolls?.groups?.sumOf { group ->
            (group.hitNumbers.last - group.hitNumbers.first + 1) * group.rolls.last()
        } ?: attackRolls.last()
        val minTotalDamage = fixedDamage + minAttackDamage
        val maxTotalDamage = fixedDamage + maxAttackDamage

        val optimisticProb = sim1.optimisticKoProbability
        val selectedProb = sim1.finalKoProbability

        val (hitsMin, hitsMax, summaryJa) = if (!move.isDamageCalculable) {
            KoSummary(0, 0, "計算対象外")
        } else if (knockedOutBeforeAttack) {
            KoSummary(0, 0, "定数で撃破")
        } else computeKoSummary(
            defender = defender,
            firstAttackSteps = firstAttackSteps,
            attack = attack,
            defenderHpInput = defenderHpInput,
            startHp = if (hasFixedDamage) attackStartHp else when (defenderHpInput.boundaryMode) {
                HpBoundaryMode.CONSERVATIVE_MAX -> hpRange.maxHp
                HpBoundaryMode.OPTIMISTIC_MIN -> hpRange.minHp
                HpBoundaryMode.UNIFORM_BUCKET -> hpRange.maxHp
            },
            minDamage = minAttackDamage,
            maxDamage = maxAttackDamage,
            effectivenessQuarter = rollComp.typeEffectivenessQuarter,
            oneTurnKoProb = selectedProb,
            hasFixedDamage = hasFixedDamage
        )

        val divergence = hasKoBoundaryDivergence(sim1, hasFixedDamage, minTotalDamage, maxTotalDamage)

        val minPercent = (minTotalDamage * 100.0) / defenderMaxHp
        val maxPercent = (maxTotalDamage * 100.0) / defenderMaxHp

        val fullTrace = if (collectTrace) buildList {
            if (hasFixedDamage) {
                appliedFixedDamage.forEach { event ->
                    add(CalculationTraceLine("攻撃前", "${event.labelJa} ${event.damage}ダメージ"))
                }
                add(CalculationTraceLine("攻撃直前", "残HP $attackStartHp / $defenderMaxHp"))
            }
            addAll(rollComp.traceLines)
            add(
                CalculationTraceLine(
                    tagJa = "ダメージ結果",
                    detailJa = "$minTotalDamage〜$maxTotalDamage (${formatPct(minPercent)}%〜${formatPct(maxPercent)}%) / $summaryJa",
                    isSectionHeader = true
                )
            )
            if (defenderHpInput.percent < 100) {
                val rangeStr = if (hpRange.hasMultipleCandidates) {
                    "実HP ${hpRange.minHp}〜${hpRange.maxHp} / $defenderMaxHp"
                } else {
                    "実HP ${hpRange.maxHp} / $defenderMaxHp"
                }
                add(
                    CalculationTraceLine(
                        tagJa = "残HP指定",
                        detailJa = "開始 ${defenderHpInput.percent}% ($rangeStr)"
                    )
                )
            }
        } else emptyList()

        return DamageResult(
            attackerNameJa = attacker.species.nameJa,
            defenderNameJa = defender.species.nameJa,
            move = resolveDamageMove(attacker, defender, move, field),
            rolls = IntArray(attackRolls.size) { attackRolls[it] + fixedDamage },
            rollsAtFullHp = rollComp.rollsAtFullHp.copyOf(),
            rollsBelowFullHp = rollComp.rollsBelowFullHp.copyOf(),
            minDamage = minTotalDamage,
            maxDamage = maxTotalDamage,
            minPercent = minPercent,
            maxPercent = maxPercent,
            defenderMaxHp = defenderMaxHp,
            defenderStartHpRange = hpRange,
            typeEffectivenessQuarter = rollComp.typeEffectivenessQuarter,
            effectiveMoveType = rollComp.effectiveMoveType,
            finalMovePower = rollComp.finalMovePower,
            isSpreadApplied = rollComp.isSpreadApplied,
            isCritApplied = rollComp.isCritApplied,
            hitsToKoMin = hitsMin,
            hitsToKoMax = hitsMax,
            singleTurnKoProbability = selectedProb,
            singleTurnKoProbabilityOptimistic = optimisticProb,
            hasHpBoundaryDivergence = divergence,
            koSummaryJa = summaryJa,
            speedDetail = rollComp.speedDetail,
            traceLines = fullTrace,
            multiHitRolls = multiHitRolls,
            appliedFixedDamage = appliedFixedDamage,
            remainingHpRange = if (hasFixedDamage) sim1.remainingHpMin..sim1.remainingHpMax else null,
            environmentImpacts = evaluateEnvironmentImpacts(
                attacker = attacker,
                defender = defender,
                move = move,
                field = field,
                effectiveType = rollComp.effectiveMoveType
            )
        )
    }

    private fun buildMultiHitRolls(
        attacker: BattleSide,
        move: MoveData,
        field: FieldState,
        comp: RollComputation,
        firstHitRolls: IntArray
    ): MultiHitRolls? {
        val tripleAxelRolls = comp.tripleAxelRollsBelowFullHp
        if (tripleAxelRolls != null) {
            val hitCount = (field.manualHitCount ?: 3).coerceIn(1, 3)
            val noBerryRolls = if (comp.resistBerryTriggered) comp.tripleAxelRollsBelowFullHpWithoutResistBerry else null
            val groups = (1..hitCount).map { hit ->
                val rolls = when {
                    hit == 1 -> firstHitRolls
                    noBerryRolls != null -> noBerryRolls[hit - 1]
                    else -> tripleAxelRolls[hit - 1]
                }
                HitRollGroup(hit..hit, rolls.toList(), basePower = 20 * hit)
            }
            return MultiHitRolls(hitCount..hitCount, groups)
        }

        val secondParentalBondRolls = comp.parentalBondSecondHitBelowFullHp
        if (secondParentalBondRolls != null) {
            val secondHitRolls = if (comp.resistBerryTriggered) {
                comp.parentalBondSecondHitBelowFullHpWithoutResistBerry ?: secondParentalBondRolls
            } else {
                secondParentalBondRolls
            }
            return MultiHitRolls(
                hitCounts = 2..2,
                groups = listOf(
                    HitRollGroup(1..1, firstHitRolls.toList(), damageMultiplierPercent = 100),
                    HitRollGroup(2..2, secondHitRolls.toList(), damageMultiplierPercent = 25)
                )
            )
        }

        val hitCounts = when (move.hitRule) {
            MoveHitRule.FIXED_MULTI -> {
                val hits = fixedHitCount(move, attacker, field)
                hits..hits
            }
            MoveHitRule.VARIABLE_2_TO_5 -> {
                val counts = variableHitCounts(attacker)
                field.manualHitCount?.takeIf { it in counts }?.let { it..it } ?: counts
            }
            MoveHitRule.SINGLE, MoveHitRule.TRIPLE_AXEL_SCALING -> return null
        }
        val subsequentRolls = if (comp.resistBerryTriggered) {
            comp.rollsBelowFullHpWithoutResistBerry ?: comp.rollsBelowFullHp
        } else {
            comp.rollsBelowFullHp
        }
        val groups = if (hitCounts.last == 1 || firstHitRolls.contentEquals(subsequentRolls)) {
            listOf(HitRollGroup(1..hitCounts.last, firstHitRolls.toList()))
        } else {
            listOf(
                HitRollGroup(1..1, firstHitRolls.toList()),
                HitRollGroup(2..hitCounts.last, subsequentRolls.toList())
            )
        }
        return MultiHitRolls(hitCounts, groups)
    }
}
