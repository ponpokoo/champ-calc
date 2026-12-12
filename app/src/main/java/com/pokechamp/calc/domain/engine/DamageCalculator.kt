package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.AppliedFixedDamage
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.CalculationTraceLine
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.EnvironmentImpact
import com.pokechamp.calc.domain.model.EnvironmentKind
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.HitRollGroup
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.MultiHitRolls
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.SpeedCalculationDetail
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Exact Step 0-14 4096-scale Pokémon Champions damage calculation engine.
 */
object DamageCalculator {
    private val supremeOverlordModifiers = intArrayOf(4096, 4506, 4915, 5325, 5734, 6144)


    private val ZERO_ROLLS = IntArray(16)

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

    internal data class RollComputation(
        val rollsAtFullHp: IntArray,
        val rollsBelowFullHp: IntArray,
        val parentalBondSecondHitFullHp: IntArray? = null,
        val parentalBondSecondHitBelowFullHp: IntArray? = null,
        val tripleAxelRollsFullHp: List<IntArray>? = null,
        val tripleAxelRollsBelowFullHp: List<IntArray>? = null,
        val resistBerryTriggered: Boolean = false,
        val rollsAtFullHpWithoutResistBerry: IntArray? = null,
        val rollsBelowFullHpWithoutResistBerry: IntArray? = null,
        val parentalBondSecondHitFullHpWithoutResistBerry: IntArray? = null,
        val parentalBondSecondHitBelowFullHpWithoutResistBerry: IntArray? = null,
        val tripleAxelRollsFullHpWithoutResistBerry: List<IntArray>? = null,
        val tripleAxelRollsBelowFullHpWithoutResistBerry: List<IntArray>? = null,
        val typeEffectivenessQuarter: Int,
        val effectiveMoveType: PokemonType,
        val finalMovePower: Int,
        val isSpreadApplied: Boolean,
        val isCritApplied: Boolean,
        val speedDetail: SpeedCalculationDetail? = null,
        val traceLines: List<CalculationTraceLine> = emptyList()
    )

    /**
     * Calculates both the normal hit (as configured in [field]) and a forced critical hit
     * (`field.copy(isCriticalHit = true)`) in one call for side-by-side detail display.
     */
    fun calculateWithCrit(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState = FieldState(),
        defenderHpInput: DefenderHpInput = DefenderHpInput(),
        fixedSteps: List<TimelineStep> = emptyList()
    ): Pair<DamageResult, DamageResult> {
        val normal = calculate(attacker, defender, move, field, defenderHpInput, fixedSteps = fixedSteps)
        val crit = if (field.isCriticalHit) normal
        else calculate(attacker, defender, move, field.copy(isCriticalHit = true), defenderHpInput, fixedSteps = fixedSteps)
        return normal to crit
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
        val rollComp = computeRolls(
            attacker = attacker,
            defender = defender,
            move = move,
            field = field,
            referenceDefenderCurrentHp = attackStartHp,
            collectTrace = collectTrace && !knockedOutBeforeAttack,
            defenderAtFullHpForTrace = startAtFullHpConservative
        )

        val attackRolls = when {
            knockedOutBeforeAttack -> ZERO_ROLLS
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

        val conservativeProb = sim1.conservativeKoProbability
        val optimisticProb = sim1.optimisticKoProbability
        val selectedProb = sim1.finalKoProbability

        val (hitsMin, hitsMax, summaryJa) = if (!move.isDamageCalculable) {
            Triple(0, 0, "計算対象外")
        } else if (knockedOutBeforeAttack) {
            Triple(0, 0, "定数で撃破")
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

        val divergence = if (!hpRange.hasMultipleCandidates) {
            false
        } else {
            val oneTurnDiverges = sim1.hasHpBoundaryDivergence
            if (oneTurnDiverges || hasFixedDamage) {
                oneTurnDiverges
            } else if (maxTotalDamage > 0 && conservativeProb <= 1e-12 && optimisticProb <= 1e-12) {
                // Also check if 2HKO probability or guaranteed hit count diverges between hMin and hMax
                val hitsMaxAtHMax = ceilDiv(hpRange.maxHp, maxOf(1, minTotalDamage))
                val hitsMaxAtHMin = ceilDiv(hpRange.minHp, maxOf(1, minTotalDamage))
                val hitsMinAtHMax = ceilDiv(hpRange.maxHp, maxTotalDamage)
                val hitsMinAtHMin = ceilDiv(hpRange.minHp, maxTotalDamage)
                hitsMinAtHMax != hitsMinAtHMin || hitsMaxAtHMax != hitsMaxAtHMin
            } else {
                false
            }
        }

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
            move = resolveDamageMove(attacker, defender, move),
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

    internal fun evaluateEnvironmentImpacts(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        effectiveType: PokemonType
    ): List<EnvironmentImpact> = buildList {
        val isPhysicalCategory = move.category == MoveCategory.PHYSICAL
        val usesPhysicalDefense = isPhysicalCategory || move.specialRule == MoveSpecialRule.PSYSHOCK
        val isBodyPress = move.specialRule == MoveSpecialRule.BODY_PRESS
        val moldBreaker = (attacker.abilityActive && BattleIds.isMoldBreakerAbility(attacker.abilityId)) ||
            move.id == "sunsteel_strike" || move.id == "moongeist_beam" || move.id == "photon_geyser"
        val attackerUmbrella = attacker.itemActive && attacker.itemId == BattleIds.UTILITY_UMBRELLA
        val defenderUmbrella = defender.itemActive && defender.itemId == BattleIds.UTILITY_UMBRELLA
        val attackerGrounded = TypeChart.isGrounded(attacker, field, moldBreaker = false)
        val defenderGrounded = TypeChart.isGrounded(defender, field, moldBreaker = moldBreaker)

        if (field.weather != Weather.NONE) {
            val effects = mutableListOf<String>()
            when (field.weather) {
                Weather.SUN -> {
                    if (!defenderUmbrella) {
                        when {
                            effectiveType == PokemonType.FIRE -> effects.add("ほのお技 1.5×")
                            effectiveType == PokemonType.WATER && move.id == "hydro_steam" -> effects.add("ハイドロスチーム 1.5×")
                            effectiveType == PokemonType.WATER -> effects.add("みず技 0.5×")
                        }
                    }
                    if (!attackerUmbrella) {
                        if (move.specialRule == MoveSpecialRule.WEATHER_BALL) effects.add("ウェザーボール ほのお・威力100")
                        if (!isPhysicalCategory && attacker.abilityActive && attacker.abilityId == BattleIds.SOLAR_POWER) {
                            effects.add("サンパワー 特攻1.5×")
                        }
                        if (isPhysicalCategory && !isBodyPress && attacker.abilityActive && attacker.abilityId == BattleIds.FLOWER_GIFT) {
                            effects.add("フラワーギフト 攻撃1.5×")
                        }
                        if (field.format == BattleFormat.DOUBLES && isPhysicalCategory && !isBodyPress && field.attackerSide.flowerGift) {
                            effects.add("味方のフラワーギフト 攻撃1.5×")
                        }
                        if (attacker.abilityActive && attacker.abilityId == BattleIds.PROTOSYNTHESIS) {
                            effects.add("こだいかっせい 発動")
                        }
                    }
                    if (!defenderUmbrella && defender.abilityActive && defender.abilityId == BattleIds.PROTOSYNTHESIS) {
                        effects.add("防御側 こだいかっせい")
                    }
                }
                Weather.RAIN -> {
                    if (!defenderUmbrella) {
                        when (effectiveType) {
                            PokemonType.WATER -> effects.add("みず技 1.5×")
                            PokemonType.FIRE -> effects.add("ほのお技 0.5×")
                            else -> Unit
                        }
                    }
                    if (!attackerUmbrella && move.specialRule == MoveSpecialRule.WEATHER_BALL) {
                        effects.add("ウェザーボール みず・威力100")
                    }
                }
                Weather.SANDSTORM -> {
                    if (!usesPhysicalDefense && PokemonType.ROCK in defender.effectiveTypes) {
                        effects.add("いわ特防 1.5×")
                    }
                    if (attacker.abilityActive && attacker.abilityId == BattleIds.SAND_FORCE &&
                        effectiveType in setOf(PokemonType.ROCK, PokemonType.GROUND, PokemonType.STEEL)
                    ) {
                        effects.add("すなのちから 1.3×")
                    }
                    if (move.specialRule == MoveSpecialRule.WEATHER_BALL) {
                        effects.add("ウェザーボール いわ・威力100")
                    }
                }
                Weather.SNOW -> {
                    if (usesPhysicalDefense && PokemonType.ICE in defender.effectiveTypes) {
                        effects.add("こおり防御 1.5×")
                    }
                    if (move.specialRule == MoveSpecialRule.WEATHER_BALL) {
                        effects.add("ウェザーボール こおり・威力100")
                    }
                }
                Weather.NONE -> Unit
            }
            add(
                EnvironmentImpact(
                    kind = EnvironmentKind.WEATHER,
                    nameJa = field.weather.labelJa,
                    isApplied = effects.isNotEmpty(),
                    effectSummaryJa = effects.takeIf { it.isNotEmpty() }?.joinToString(" / ")
                )
            )
        }

        if (field.terrain != Terrain.NONE) {
            val effects = mutableListOf<String>()
            when (field.terrain) {
                Terrain.ELECTRIC -> {
                    if (attackerGrounded && effectiveType == PokemonType.ELECTRIC) {
                        effects.add("でんき技 1.3×")
                    }
                    if (move.specialRule == MoveSpecialRule.RISING_VOLTAGE && defenderGrounded) {
                        effects.add("ライジングボルト 2.0×")
                    }
                    if (move.specialRule == MoveSpecialRule.TERRAIN_PULSE && attackerGrounded) {
                        effects.add("だいちのはどう でんき・威力100")
                    }
                    if (!isPhysicalCategory && attacker.abilityActive && attacker.abilityId == BattleIds.HADRON_ENGINE) {
                        effects.add("ハドロンエンジン 特攻1.33×")
                    }
                    if (attacker.abilityActive && attacker.abilityId == BattleIds.QUARK_DRIVE) {
                        effects.add("クォークチャージ 発動")
                    }
                    if (defender.abilityActive && defender.abilityId == BattleIds.QUARK_DRIVE) {
                        effects.add("防御側 クォークチャージ")
                    }
                }
                Terrain.GRASSY -> {
                    if (attackerGrounded && effectiveType == PokemonType.GRASS) {
                        effects.add("くさ技 1.3×")
                    }
                    if (defenderGrounded && move.specialRule == MoveSpecialRule.GROUND_HALF_IN_GF) {
                        effects.add("${move.nameJa} 0.5×")
                    }
                    if (move.specialRule == MoveSpecialRule.TERRAIN_PULSE && attackerGrounded) {
                        effects.add("だいちのはどう くさ・威力100")
                    }
                    if (usesPhysicalDefense && !moldBreaker && defender.abilityActive && defender.abilityId == BattleIds.GRASS_PELT) {
                        effects.add("くさのけがわ 防御1.5×")
                    }
                }
                Terrain.PSYCHIC -> {
                    if (attackerGrounded && effectiveType == PokemonType.PSYCHIC) {
                        effects.add("エスパー技 1.3×")
                    }
                    if (move.specialRule == MoveSpecialRule.TERRAIN_PULSE && attackerGrounded) {
                        effects.add("だいちのはどう エスパー・威力100")
                    }
                }
                Terrain.MISTY -> {
                    if (defenderGrounded && effectiveType == PokemonType.DRAGON) {
                        effects.add("ドラゴン技 0.5×")
                    }
                    if (move.specialRule == MoveSpecialRule.TERRAIN_PULSE && attackerGrounded) {
                        effects.add("だいちのはどう フェアリー・威力100")
                    }
                }
                Terrain.NONE -> Unit
            }
            add(
                EnvironmentImpact(
                    kind = EnvironmentKind.TERRAIN,
                    nameJa = field.terrain.labelJa,
                    isApplied = effects.isNotEmpty(),
                    effectSummaryJa = effects.takeIf { it.isNotEmpty() }?.joinToString(" / ")
                )
            )
        }
    }

    private fun resolveDamageMove(attacker: BattleSide, defender: BattleSide, move: MoveData): MoveData {
        if (move.id != "shell_side_arm" || move.category == MoveCategory.PHYSICAL) return move
        val attack = StatCalculator.calculateAll(attacker)
        val defense = StatCalculator.calculateAll(defender)
        val physical = 22 * move.basePower * Math4096.applyStatStage(attack.atk, attacker.stages.atk) /
            Math4096.applyStatStage(defense.def, defender.stages.def).coerceAtLeast(1) / 50
        val special = 22 * move.basePower * Math4096.applyStatStage(attack.spa, attacker.stages.spa) /
            Math4096.applyStatStage(defense.spd, defender.stages.spd).coerceAtLeast(1) / 50
        return if (physical > special) {
            move.copy(category = MoveCategory.PHYSICAL, flags = move.flags.copy(isContact = true))
        } else move
    }

    internal fun computeRolls(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        referenceDefenderCurrentHp: Int,
        overrideBasePower: Int? = null,
        collectTrace: Boolean = false,
        defenderAtFullHpForTrace: Boolean = true,
        referenceDefenderMaxHp: Int? = null
    ): RollComputation {
        val effectiveMove = resolveDamageMove(attacker, defender, move)
        if (effectiveMove !== move) {
            return computeRolls(
                attacker, defender, effectiveMove, field, referenceDefenderCurrentHp,
                overrideBasePower, collectTrace, defenderAtFullHpForTrace, referenceDefenderMaxHp
            )
        }
        val trace = if (collectTrace) mutableListOf<CalculationTraceLine>() else null
        val moldBreaker = (attacker.abilityActive && BattleIds.isMoldBreakerAbility(attacker.abilityId)) ||
            move.id == "sunsteel_strike" || move.id == "moongeist_beam" || move.id == "photon_geyser"

        val attackerGrounded = TypeChart.isGrounded(attacker, field, moldBreaker = false)
        val defenderGrounded = TypeChart.isGrounded(defender, field, moldBreaker = moldBreaker)

        // Effective move type (Weather Ball / Terrain Pulse / -ate / Liquid Voice)
        val (effectiveType, ateBoosted) = resolveEffectiveMoveType(attacker, move, field, attackerGrounded)

        if (!move.isDamageCalculable) {
            trace?.add(CalculationTraceLine("技", "${move.nameJa}: 計算対象外"))
            return RollComputation(
                rollsAtFullHp = ZERO_ROLLS,
                rollsBelowFullHp = ZERO_ROLLS,
                typeEffectivenessQuarter = 4,
                effectiveMoveType = effectiveType,
                finalMovePower = 0,
                isSpreadApplied = false,
                isCritApplied = false,
                traceLines = trace.orEmpty()
            )
        }

        // Protect check (Piercing Drill allows 1/4 contact damage; Unseen Fist / bypassesProtect bypasses)
        val piercingDrillActive = field.isProtectActive &&
            attacker.abilityActive &&
            attacker.abilityId == BattleIds.PIERCING_DRILL &&
            move.flags.isContact
        val bypassesProtect = move.flags.bypassesProtect ||
            (attacker.abilityActive && attacker.abilityId == "unseen_fist" && move.flags.isContact)
        if (field.isProtectActive && !bypassesProtect && !piercingDrillActive) {
            trace?.add(CalculationTraceLine("まもる", "相手のまもるにより攻撃無効 (ダメージ0)"))
            return RollComputation(
                rollsAtFullHp = ZERO_ROLLS,
                rollsBelowFullHp = ZERO_ROLLS,
                typeEffectivenessQuarter = TypeChart.battleEffectivenessQuarter(
                    effectiveType, move, attacker, defender, field, moldBreaker
                ),
                effectiveMoveType = effectiveType,
                finalMovePower = move.basePower,
                isSpreadApplied = false,
                isCritApplied = false,
                traceLines = trace.orEmpty()
            )
        }

        val effectivenessQuarter = TypeChart.battleEffectivenessQuarter(
            moveType = effectiveType,
            move = move,
            attacker = attacker,
            defender = defender,
            field = field,
            moldBreaker = moldBreaker
        )

        if (effectivenessQuarter == 0) {
            val defTypesLabel = if (defender.effectiveTypes.isEmpty()) {
                "タイプなし"
            } else {
                defender.effectiveTypes.joinToString("/") { it.labelJa }
            }
            trace?.add(
                CalculationTraceLine(
                    "タイプ相性",
                    "${effectiveType.labelJa} → $defTypesLabel: 無効 (0倍)"
                )
            )
            return RollComputation(
                rollsAtFullHp = ZERO_ROLLS,
                rollsBelowFullHp = ZERO_ROLLS,
                typeEffectivenessQuarter = 0,
                effectiveMoveType = effectiveType,
                finalMovePower = move.basePower,
                isSpreadApplied = false,
                isCritApplied = false,
                traceLines = trace.orEmpty()
            )
        }

        // Step 0: Fixed-level moves
        if (move.specialRule == MoveSpecialRule.FIXED_LEVEL) {
            val fixed = IntArray(16) { 50 }
            trace?.add(CalculationTraceLine("特殊技", "${move.nameJa}: Lv.50 固定ダメージ (50)"))
            return RollComputation(
                rollsAtFullHp = fixed,
                rollsBelowFullHp = fixed,
                typeEffectivenessQuarter = effectivenessQuarter,
                effectiveMoveType = effectiveType,
                finalMovePower = 0,
                isSpreadApplied = false,
                isCritApplied = false,
                traceLines = trace.orEmpty()
            )
        }

        // Triple Axel delegates per-hit rolls for 20, 40, 60
        if (move.hitRule == MoveHitRule.TRIPLE_AXEL_SCALING && overrideBasePower == null) {
            val h1 = computeRolls(attacker, defender, move, field, referenceDefenderCurrentHp, overrideBasePower = 20, collectTrace = collectTrace, defenderAtFullHpForTrace = defenderAtFullHpForTrace)
            val h2 = computeRolls(attacker, defender, move, field, referenceDefenderCurrentHp, overrideBasePower = 40)
            val h3 = computeRolls(attacker, defender, move, field, referenceDefenderCurrentHp, overrideBasePower = 60)
            val h2Display = if (h1.resistBerryTriggered) (h2.rollsBelowFullHpWithoutResistBerry ?: h2.rollsBelowFullHp) else h2.rollsBelowFullHp
            val h3Display = if (h1.resistBerryTriggered) (h3.rollsBelowFullHpWithoutResistBerry ?: h3.rollsBelowFullHp) else h3.rollsBelowFullHp
            val combinedTrace = if (collectTrace) {
                buildList {
                    add(CalculationTraceLine("連続技", "トリプルアクセル (威力 20 → 40 → 60)", isSectionHeader = true))
                    addAll(h1.traceLines)
                    add(CalculationTraceLine("2撃目", "威力40: ${h2Display[0]}〜${h2Display[15]}"))
                    add(CalculationTraceLine("3撃目", "威力60: ${h3Display[0]}〜${h3Display[15]}"))
                }
            } else emptyList()
            return h1.copy(
                tripleAxelRollsFullHp = listOf(h1.rollsAtFullHp, h2.rollsAtFullHp, h3.rollsAtFullHp),
                tripleAxelRollsBelowFullHp = listOf(h1.rollsBelowFullHp, h2.rollsBelowFullHp, h3.rollsBelowFullHp),
                tripleAxelRollsFullHpWithoutResistBerry = if (h1.resistBerryTriggered) {
                    listOf(
                        h1.rollsAtFullHpWithoutResistBerry ?: h1.rollsAtFullHp,
                        h2.rollsAtFullHpWithoutResistBerry ?: h2.rollsAtFullHp,
                        h3.rollsAtFullHpWithoutResistBerry ?: h3.rollsAtFullHp
                    )
                } else null,
                tripleAxelRollsBelowFullHpWithoutResistBerry = if (h1.resistBerryTriggered) {
                    listOf(
                        h1.rollsBelowFullHpWithoutResistBerry ?: h1.rollsBelowFullHp,
                        h2.rollsBelowFullHpWithoutResistBerry ?: h2.rollsBelowFullHp,
                        h3.rollsBelowFullHpWithoutResistBerry ?: h3.rollsBelowFullHp
                    )
                } else null,
                traceLines = combinedTrace
            )
        }

        val attackerStats = StatCalculator.calculateAll(attacker)
        val defenderStats = StatCalculator.calculateAll(defender)

        // Step 1: Raw base power
        val (rawPower, speedDetail) = resolveRawPower(
            attacker = attacker,
            defender = defender,
            move = move,
            field = field,
            attackerMaxHp = attackerStats.hp,
            defenderMaxHp = referenceDefenderMaxHp ?: defenderStats.hp,
            referenceDefenderCurrentHp = referenceDefenderCurrentHp,
            attackerGrounded = attackerGrounded,
            defenderGrounded = defenderGrounded,
            moldBreaker = moldBreaker,
            overrideBasePower = overrideBasePower
        )
        val failureReason = when {
            move.specialRule == MoveSpecialRule.FLING && rawPower == 0 -> "投げられる道具がない"
            move.specialRule == MoveSpecialRule.SPIT_UP && rawPower == 0 -> "たくわえるが0回"
            else -> null
        }
        if (failureReason != null) {
            trace?.add(CalculationTraceLine("技", "${move.nameJa}: $failureReason"))
            return RollComputation(
                rollsAtFullHp = ZERO_ROLLS,
                rollsBelowFullHp = ZERO_ROLLS,
                typeEffectivenessQuarter = effectivenessQuarter,
                effectiveMoveType = effectiveType,
                finalMovePower = 0,
                isSpreadApplied = false,
                isCritApplied = false,
                traceLines = trace.orEmpty()
            )
        }

        // Step 2: Power modifier chain
        val finalPower = computeFinalPower(
            rawPower = rawPower,
            effectiveType = effectiveType,
            ateBoosted = ateBoosted,
            attacker = attacker,
            defender = defender,
            move = move,
            field = field,
            attackerGrounded = attackerGrounded,
            defenderGrounded = defenderGrounded,
            moldBreaker = moldBreaker
        )

        // Step 3: Attack & Defense stats
        val isPhysicalCategory = move.category == MoveCategory.PHYSICAL
        val usesPhysicalDefense = when (move.specialRule) {
            MoveSpecialRule.PSYSHOCK, MoveSpecialRule.FOUL_PLAY, MoveSpecialRule.BODY_PRESS -> true
            else -> isPhysicalCategory
        }

        val immuneToCrit = !moldBreaker && defender.abilityActive &&
            (defender.abilityId == BattleIds.BATTLE_ARMOR || defender.abilityId == BattleIds.SHELL_ARMOR)
        val isCrit = !immuneToCrit && (field.isCriticalHit || move.specialRule == MoveSpecialRule.ALWAYS_CRIT)

        var atkStat = when (move.specialRule) {
            MoveSpecialRule.FOUL_PLAY -> defenderStats.atk
            MoveSpecialRule.BODY_PRESS -> attackerStats.def
            else -> if (isPhysicalCategory) attackerStats.atk else attackerStats.spa
        }
        var atkStage = when (move.specialRule) {
            MoveSpecialRule.FOUL_PLAY -> defender.stages.atk
            MoveSpecialRule.BODY_PRESS -> attacker.stages.def
            else -> if (isPhysicalCategory) attacker.stages.atk else attacker.stages.spa
        }
        var defStat = if (usesPhysicalDefense) defenderStats.def else defenderStats.spd
        var defStage = if (usesPhysicalDefense) defender.stages.def else defender.stages.spd

        var atkStageIgnoreReason: String? = null
        var defStageIgnoreReason: String? = null
        if (!moldBreaker && defender.abilityActive && defender.abilityId == BattleIds.UNAWARE) {
            if (atkStage != 0) atkStageIgnoreReason = "てんねんで無視"
            atkStage = 0
        }
        if ((attacker.abilityActive && attacker.abilityId == BattleIds.UNAWARE) ||
            move.specialRule == MoveSpecialRule.IGNORE_DEF_STAGES
        ) {
            if (defStage != 0) defStageIgnoreReason = if (move.specialRule == MoveSpecialRule.IGNORE_DEF_STAGES) "技効果で無視" else "てんねんで無視"
            defStage = 0
        }
        if (isCrit) {
            if (atkStage < 0) {
                atkStageIgnoreReason = "急所で不利ランク無視"
                atkStage = 0
            }
            if (defStage > 0) {
                defStageIgnoreReason = "急所で有利ランク無視"
                defStage = 0
            }
        }

        atkStat = Math4096.applyStatStage(atkStat, atkStage)
        defStat = Math4096.applyStatStage(defStat, defStage)
        val afterStageAtk = atkStat
        val afterStageDef = defStat

        // Weather defense stat boost (after stages, before defMod chain)
        var weatherDefNote: String? = null
        if (field.weather == Weather.SANDSTORM && !usesPhysicalDefense &&
            PokemonType.ROCK in defender.effectiveTypes
        ) {
            defStat = Math4096.pokeRound(defStat, Math4096.MOD_1_5)
            weatherDefNote = "すなあらし(岩・特防1.5倍) → $defStat"
        }
        if (field.weather == Weather.SNOW && usesPhysicalDefense &&
            PokemonType.ICE in defender.effectiveTypes
        ) {
            defStat = Math4096.pokeRound(defStat, Math4096.MOD_1_5)
            weatherDefNote = "ゆき(氷・防御1.5倍) → $defStat"
        }

        // Ruin abilities (0.75x = 3072)
        val tabletsActive = field.ruinAbilities.tabletsOfRuin ||
            (defender.abilityActive && defender.abilityId == BattleIds.TABLETS_OF_RUIN)
        val vesselActive = field.ruinAbilities.vesselOfRuin ||
            (defender.abilityActive && defender.abilityId == BattleIds.VESSEL_OF_RUIN)
        val swordActive = field.ruinAbilities.swordOfRuin ||
            (attacker.abilityActive && attacker.abilityId == BattleIds.SWORD_OF_RUIN)
        val beadsActive = field.ruinAbilities.beadsOfRuin ||
            (attacker.abilityActive && attacker.abilityId == BattleIds.BEADS_OF_RUIN)

        var atkRuinNote: String? = null
        var defRuinNote: String? = null
        if (isPhysicalCategory && move.specialRule != MoveSpecialRule.BODY_PRESS && tabletsActive &&
            !(attacker.abilityActive && attacker.abilityId == BattleIds.TABLETS_OF_RUIN)
        ) {
            atkStat = Math4096.pokeRound(atkStat, Math4096.MOD_THREE_QUARTERS)
            atkRuinNote = "わざわいのおふだ (0.75倍) → $atkStat"
        }
        if (!isPhysicalCategory && vesselActive &&
            !(attacker.abilityActive && attacker.abilityId == BattleIds.VESSEL_OF_RUIN)
        ) {
            atkStat = Math4096.pokeRound(atkStat, Math4096.MOD_THREE_QUARTERS)
            atkRuinNote = "わざわいのうつわ (0.75倍) → $atkStat"
        }
        if (usesPhysicalDefense && swordActive &&
            !(defender.abilityActive && defender.abilityId == BattleIds.SWORD_OF_RUIN)
        ) {
            defStat = Math4096.pokeRound(defStat, Math4096.MOD_THREE_QUARTERS)
            defRuinNote = "わざわいのつるぎ (0.75倍) → $defStat"
        }
        if (!usesPhysicalDefense && beadsActive &&
            !(defender.abilityActive && defender.abilityId == BattleIds.BEADS_OF_RUIN)
        ) {
            defStat = Math4096.pokeRound(defStat, Math4096.MOD_THREE_QUARTERS)
            defRuinNote = "わざわいのたま (0.75倍) → $defStat"
        }

        // Hustle applies (stat * 3) / 2 before atkMod chain
        var hustleApplied = false
        if (isPhysicalCategory && move.specialRule != MoveSpecialRule.BODY_PRESS &&
            attacker.abilityActive && attacker.abilityId == BattleIds.HUSTLE
        ) {
            atkStat = (atkStat * 3) / 2
            hustleApplied = true
        }
        val beforeAtkMod = atkStat
        val beforeDefMod = defStat

        atkStat = applyAttackStatModifiers(
            atkStat = atkStat,
            isPhysicalCategory = isPhysicalCategory,
            move = move,
            effectiveType = effectiveType,
            attacker = attacker,
            defender = defender,
            field = field,
            attackerStats = attackerStats,
            moldBreaker = moldBreaker
        )

        defStat = applyDefenseStatModifiers(
            defStat = defStat,
            usesPhysicalDefense = usesPhysicalDefense,
            defender = defender,
            field = field,
            defenderStats = defenderStats,
            moldBreaker = moldBreaker
        )

        // Step 4: Base damage (Lv.50 fixed: 2 * 50 / 5 + 2 = 22)
        val rawBaseDamage = (((22 * finalPower * atkStat) / defStat) / 50) + 2
        var baseDamage = rawBaseDamage

        // Step 5: Doubles spread modifier (0.75x = 3072)
        val isTerrainSpread = move.specialRule == MoveSpecialRule.EXPANDING_FORCE &&
            field.terrain == Terrain.PSYCHIC && attackerGrounded
        val isSpreadApplied = field.format == BattleFormat.DOUBLES &&
            (move.isSpread || isTerrainSpread) && !field.isSingleTargetOverride
        if (isSpreadApplied) {
            baseDamage = Math4096.pokeRound(baseDamage, Math4096.MOD_THREE_QUARTERS)
        }

        val isParentalBond = attacker.abilityActive &&
            attacker.abilityId == BattleIds.PARENTAL_BOND &&
            move.hitRule == MoveHitRule.SINGLE &&
            !isSpreadApplied

        val stabMod = computeStabModifier(attacker, effectiveType)
        val applyBurn = isPhysicalCategory &&
            attacker.status == StatusCondition.BURN &&
            !(attacker.abilityId == BattleIds.GUTS && attacker.hasStatusAbilityBoost()) &&
            move.specialRule != MoveSpecialRule.FACADE

        val finalModFullHp = computeFinalDamageModifier(
            attacker = attacker,
            defender = defender,
            move = move,
            effectiveType = effectiveType,
            usesPhysicalDefense = usesPhysicalDefense,
            effectivenessQuarter = effectivenessQuarter,
            isCrit = isCrit,
            field = field,
            moldBreaker = moldBreaker,
            defenderAtFullHp = true,
            piercingDrillActive = piercingDrillActive
        )
        val finalModBelowFullHp = computeFinalDamageModifier(
            attacker = attacker,
            defender = defender,
            move = move,
            effectiveType = effectiveType,
            usesPhysicalDefense = usesPhysicalDefense,
            effectivenessQuarter = effectivenessQuarter,
            isCrit = isCrit,
            field = field,
            moldBreaker = moldBreaker,
            defenderAtFullHp = false,
            piercingDrillActive = piercingDrillActive
        )

        val attackerMegaSol = attacker.abilityActive && attacker.abilityId == BattleIds.MEGA_SOL
        val effectiveMoveWeather = if (attackerMegaSol) Weather.SUN else field.weather

        val rollsFull = generateRolls(
            baseDamage = baseDamage,
            isParentalBondSecondHit = false,
            effectiveType = effectiveType,
            move = move,
            defender = defender,
            effectiveWeather = effectiveMoveWeather,
            isCrit = isCrit,
            stabMod = stabMod,
            effectivenessQuarter = effectivenessQuarter,
            applyBurn = applyBurn,
            finalDamageMod = finalModFullHp
        )
        val rollsBelow = if (finalModBelowFullHp == finalModFullHp) {
            rollsFull
        } else {
            generateRolls(
                baseDamage = baseDamage,
                isParentalBondSecondHit = false,
                effectiveType = effectiveType,
                move = move,
                defender = defender,
                effectiveWeather = effectiveMoveWeather,
                isCrit = isCrit,
                stabMod = stabMod,
                effectivenessQuarter = effectivenessQuarter,
                applyBurn = applyBurn,
                finalDamageMod = finalModBelowFullHp
            )
        }

        val pbSecondFull = if (isParentalBond) {
            generateRolls(
                baseDamage = baseDamage,
                isParentalBondSecondHit = true,
                effectiveType = effectiveType,
                move = move,
                defender = defender,
                effectiveWeather = effectiveMoveWeather,
                isCrit = isCrit,
                stabMod = stabMod,
                effectivenessQuarter = effectivenessQuarter,
                applyBurn = applyBurn,
                finalDamageMod = finalModFullHp
            )
        } else null

        val pbSecondBelow = if (isParentalBond) {
            if (finalModBelowFullHp == finalModFullHp) {
                pbSecondFull
            } else {
                generateRolls(
                    baseDamage = baseDamage,
                    isParentalBondSecondHit = true,
                    effectiveType = effectiveType,
                    move = move,
                    defender = defender,
                    effectiveWeather = effectiveMoveWeather,
                    isCrit = isCrit,
                    stabMod = stabMod,
                    effectivenessQuarter = effectivenessQuarter,
                    applyBurn = applyBurn,
                    finalDamageMod = finalModBelowFullHp
                )
            }
        } else null

        val resistBerryTriggered = isResistBerryTriggered(defender, effectiveType, effectivenessQuarter)
        val finalModFullHpNoBerry = if (resistBerryTriggered) {
            computeFinalDamageModifier(
                attacker = attacker,
                defender = defender,
                move = move,
                effectiveType = effectiveType,
                usesPhysicalDefense = usesPhysicalDefense,
                effectivenessQuarter = effectivenessQuarter,
                isCrit = isCrit,
                field = field,
                moldBreaker = moldBreaker,
                defenderAtFullHp = true,
                piercingDrillActive = piercingDrillActive,
                ignoreResistBerry = true
            )
        } else finalModFullHp
        val finalModBelowFullHpNoBerry = if (resistBerryTriggered) {
            computeFinalDamageModifier(
                attacker = attacker,
                defender = defender,
                move = move,
                effectiveType = effectiveType,
                usesPhysicalDefense = usesPhysicalDefense,
                effectivenessQuarter = effectivenessQuarter,
                isCrit = isCrit,
                field = field,
                moldBreaker = moldBreaker,
                defenderAtFullHp = false,
                piercingDrillActive = piercingDrillActive,
                ignoreResistBerry = true
            )
        } else finalModBelowFullHp

        val rollsFullNoBerry = if (resistBerryTriggered) {
            generateRolls(
                baseDamage = baseDamage,
                isParentalBondSecondHit = false,
                effectiveType = effectiveType,
                move = move,
                defender = defender,
                effectiveWeather = effectiveMoveWeather,
                isCrit = isCrit,
                stabMod = stabMod,
                effectivenessQuarter = effectivenessQuarter,
                applyBurn = applyBurn,
                finalDamageMod = finalModFullHpNoBerry
            )
        } else null
        val rollsBelowNoBerry = if (resistBerryTriggered) {
            if (finalModBelowFullHpNoBerry == finalModFullHpNoBerry) {
                rollsFullNoBerry
            } else {
                generateRolls(
                    baseDamage = baseDamage,
                    isParentalBondSecondHit = false,
                    effectiveType = effectiveType,
                    move = move,
                    defender = defender,
                    effectiveWeather = effectiveMoveWeather,
                    isCrit = isCrit,
                    stabMod = stabMod,
                    effectivenessQuarter = effectivenessQuarter,
                    applyBurn = applyBurn,
                    finalDamageMod = finalModBelowFullHpNoBerry
                )
            }
        } else null

        val pbSecondFullNoBerry = if (isParentalBond && resistBerryTriggered) {
            generateRolls(
                baseDamage = baseDamage,
                isParentalBondSecondHit = true,
                effectiveType = effectiveType,
                move = move,
                defender = defender,
                effectiveWeather = effectiveMoveWeather,
                isCrit = isCrit,
                stabMod = stabMod,
                effectivenessQuarter = effectivenessQuarter,
                applyBurn = applyBurn,
                finalDamageMod = finalModFullHpNoBerry
            )
        } else null
        val pbSecondBelowNoBerry = if (isParentalBond && resistBerryTriggered) {
            if (finalModBelowFullHpNoBerry == finalModFullHpNoBerry) {
                pbSecondFullNoBerry
            } else {
                generateRolls(
                    baseDamage = baseDamage,
                    isParentalBondSecondHit = true,
                    effectiveType = effectiveType,
                    move = move,
                    defender = defender,
                    effectiveWeather = effectiveMoveWeather,
                    isCrit = isCrit,
                    stabMod = stabMod,
                    effectivenessQuarter = effectivenessQuarter,
                    applyBurn = applyBurn,
                    finalDamageMod = finalModBelowFullHpNoBerry
                )
            }
        } else null

        if (trace != null) {
            val atkStatLabel = when (move.specialRule) {
                MoveSpecialRule.FOUL_PLAY -> "防御側こうげき(イカサマ)"
                MoveSpecialRule.BODY_PRESS -> "攻撃側ぼうぎょ(ボディプレス)"
                else -> if (isPhysicalCategory) "こうげき" else "とくこう"
            }
            val defStatLabel = if (usesPhysicalDefense) {
                if (move.specialRule == MoveSpecialRule.PSYSHOCK) "ぼうぎょ(サイコショック)" else "ぼうぎょ"
            } else "とくぼう"

            // [攻撃]
            trace.add(CalculationTraceLine("攻撃", "$atkStatLabel (${attacker.species.nameJa})", isSectionHeader = true))
            val atkStageNote = atkStageIgnoreReason?.let { " [$it]" } ?: ""
            trace.add(
                CalculationTraceLine(
                    "攻撃",
                    "ランク補正 ${formatStageLabel(atkStage)} (${formatStageMultiplier(atkStage)}倍)$atkStageNote 実数値 $afterStageAtk"
                )
            )
            atkRuinNote?.let { trace.add(CalculationTraceLine("攻撃", it)) }
            if (hustleApplied) {
                trace.add(CalculationTraceLine("攻撃", "はりきり (1.5倍) → $beforeAtkMod"))
            }
            if (atkStat != beforeAtkMod) {
                trace.add(CalculationTraceLine("攻撃", "特性/持ち物補正 → 最終実数値 $atkStat"))
            }

            // [防御]
            trace.add(CalculationTraceLine("防御", "$defStatLabel (${defender.species.nameJa})", isSectionHeader = true))
            val defStageNote = defStageIgnoreReason?.let { " [$it]" } ?: ""
            trace.add(
                CalculationTraceLine(
                    "防御",
                    "ランク補正 ${formatStageLabel(defStage)} (${formatStageMultiplier(defStage)}倍)$defStageNote 実数値 $afterStageDef"
                )
            )
            weatherDefNote?.let { trace.add(CalculationTraceLine("防御", it)) }
            defRuinNote?.let { trace.add(CalculationTraceLine("防御", it)) }
            if (defStat != beforeDefMod) {
                trace.add(CalculationTraceLine("防御", "特性/持ち物補正 → 最終実数値 $defStat"))
            }

            // [技の威力]
            trace.add(CalculationTraceLine("技の威力", "${move.nameJa} (${effectiveType.labelJa})", isSectionHeader = true))
            if (speedDetail != null) {
                trace.add(
                    CalculationTraceLine(
                        "技の威力",
                        "素早さ参照 (攻S=${speedDetail.attackerEffectiveSpeed} / 防S=${speedDetail.defenderEffectiveSpeed}) → 基本威力 $rawPower"
                    )
                )
            } else if (finalPower != rawPower) {
                trace.add(CalculationTraceLine("技の威力", "基本威力 $rawPower → 補正後 $finalPower"))
            } else {
                trace.add(CalculationTraceLine("技の威力", "最終威力 $finalPower"))
            }

            // [ダメージ]
            trace.add(CalculationTraceLine("ダメージ", "ダメージ計算ステップ", isSectionHeader = true))
            trace.add(CalculationTraceLine("ダメージ", "基本ダメージ $rawBaseDamage"))
            var traceStepDmg = rawBaseDamage
            if (isSpreadApplied) {
                traceStepDmg = Math4096.pokeRound(traceStepDmg, Math4096.MOD_THREE_QUARTERS)
                trace.add(CalculationTraceLine("ダメージ", "ダブル範囲補正 0.75倍 (3072/4096) → $traceStepDmg"))
            }
            val defenderUmbrella = defender.itemActive && defender.itemId == BattleIds.UTILITY_UMBRELLA
            if (!defenderUmbrella) {
                val sunSource = if (attackerMegaSol && field.weather != Weather.SUN) "メガソーラー" else "晴れ"
                val weatherStep = when (effectiveMoveWeather) {
                    Weather.SUN -> when {
                        effectiveType == PokemonType.FIRE -> "${sunSource}強化 1.5倍" to Math4096.MOD_1_5
                        effectiveType == PokemonType.WATER && move.id == "hydro_steam" -> "${sunSource}強化 1.5倍" to Math4096.MOD_1_5
                        effectiveType == PokemonType.WATER -> "${sunSource}半減 0.5倍" to Math4096.MOD_HALF
                        else -> null
                    }
                    Weather.RAIN -> when (effectiveType) {
                        PokemonType.WATER -> "雨強化 1.5倍" to Math4096.MOD_1_5
                        PokemonType.FIRE -> "雨半減 0.5倍" to Math4096.MOD_HALF
                        else -> null
                    }
                    else -> null
                }
                if (weatherStep != null) {
                    traceStepDmg = Math4096.pokeRound(traceStepDmg, weatherStep.second)
                    trace.add(CalculationTraceLine("ダメージ", "天候補正 ${weatherStep.first} → $traceStepDmg"))
                }
            }
            if (isCrit) {
                traceStepDmg = Math4096.pokeRound(traceStepDmg, Math4096.MOD_1_5)
                trace.add(CalculationTraceLine("ダメージ", "急所補正 1.5倍 (6144/4096) → $traceStepDmg"))
            }
            if (stabMod != Math4096.MOD_BASE) {
                trace.add(CalculationTraceLine("ダメージ", "タイプ一致補正 ${format4096Multiplier(stabMod)}倍 ($stabMod/4096)"))
            }
            trace.add(CalculationTraceLine("ダメージ", "タイプ相性 ${formatEffectivenessLabel(effectivenessQuarter)}"))
            if (applyBurn) {
                trace.add(CalculationTraceLine("ダメージ", "やけど補正 0.5倍 (2048/4096)"))
            }
            field.powerConditions.activeDefenderDamageCondition(move.id)?.let {
                trace.add(CalculationTraceLine("ダメージ", "防御側の${it.labelJa}による補正 2倍"))
            }
            val activeFinalMod = if (defenderAtFullHpForTrace) finalModFullHp else finalModBelowFullHp
            if (activeFinalMod != Math4096.MOD_BASE) {
                trace.add(CalculationTraceLine("ダメージ", "最終ダメージ補正 ${format4096Multiplier(activeFinalMod)}倍 ($activeFinalMod/4096)"))
            }
            val traceRolls = if (defenderAtFullHpForTrace) rollsFull else rollsBelow
            trace.add(CalculationTraceLine("ダメージ", "16乱数: [${traceRolls.joinToString(", ")}]"))
        }

        return RollComputation(
            rollsAtFullHp = rollsFull,
            rollsBelowFullHp = rollsBelow,
            parentalBondSecondHitFullHp = pbSecondFull,
            parentalBondSecondHitBelowFullHp = pbSecondBelow,
            resistBerryTriggered = resistBerryTriggered,
            rollsAtFullHpWithoutResistBerry = rollsFullNoBerry,
            rollsBelowFullHpWithoutResistBerry = rollsBelowNoBerry,
            parentalBondSecondHitFullHpWithoutResistBerry = pbSecondFullNoBerry,
            parentalBondSecondHitBelowFullHpWithoutResistBerry = pbSecondBelowNoBerry,
            typeEffectivenessQuarter = effectivenessQuarter,
            effectiveMoveType = effectiveType,
            finalMovePower = finalPower,
            isSpreadApplied = isSpreadApplied,
            isCritApplied = isCrit,
            speedDetail = speedDetail,
            traceLines = trace.orEmpty()
        )
    }

    private fun generateRolls(
        baseDamage: Int,
        isParentalBondSecondHit: Boolean,
        effectiveType: PokemonType,
        move: MoveData,
        defender: BattleSide,
        effectiveWeather: Weather,
        isCrit: Boolean,
        stabMod: Int,
        effectivenessQuarter: Int,
        applyBurn: Boolean,
        finalDamageMod: Int
    ): IntArray {
        var dmg = baseDamage

        // Step 6: Parental Bond 2nd hit (0.25x = 1024)
        if (isParentalBondSecondHit) {
            dmg = Math4096.pokeRound(dmg, Math4096.MOD_QUARTER)
        }

        // Step 7: Weather damage modifier (ignored if defender holds Utility Umbrella)
        val defenderUmbrella = defender.itemActive && defender.itemId == BattleIds.UTILITY_UMBRELLA
        if (!defenderUmbrella) {
            when (effectiveWeather) {
                Weather.SUN -> when {
                    effectiveType == PokemonType.FIRE -> dmg = Math4096.pokeRound(dmg, Math4096.MOD_1_5)
                    effectiveType == PokemonType.WATER && move.id == "hydro_steam" ->
                        dmg = Math4096.pokeRound(dmg, Math4096.MOD_1_5)
                    effectiveType == PokemonType.WATER -> dmg = Math4096.pokeRound(dmg, Math4096.MOD_HALF)
                }
                Weather.RAIN -> when (effectiveType) {
                    PokemonType.WATER -> dmg = Math4096.pokeRound(dmg, Math4096.MOD_1_5)
                    PokemonType.FIRE -> dmg = Math4096.pokeRound(dmg, Math4096.MOD_HALF)
                    else -> Unit
                }
                else -> Unit
            }
        }

        // Step 8: Critical hit (1.5x = 6144)
        if (isCrit) {
            dmg = Math4096.pokeRound(dmg, Math4096.MOD_1_5)
        }

        // Steps 9-14: 16 random rolls (85..100)
        return IntArray(16) { i ->
            val r = 85 + i
            // Step 9: Random roll (integer floor)
            var d = (dmg * r) / 100

            // Step 10: STAB
            if (stabMod != Math4096.MOD_BASE) {
                d = Math4096.pokeRound(d, stabMod)
            }

            // Step 11: Type effectiveness (integer floor)
            d = (d * effectivenessQuarter) / 4

            // Step 12: Burn penalty
            if (applyBurn) {
                d = Math4096.pokeRound(d, Math4096.MOD_HALF)
            }

            // Step 13: Final damage modifier chain
            if (finalDamageMod != Math4096.MOD_BASE) {
                d = Math4096.pokeRound(d, finalDamageMod)
            }

            // Step 14: Minimum 1 damage
            maxOf(1, d)
        }
    }

    private fun resolveEffectiveMoveType(
        attacker: BattleSide,
        move: MoveData,
        field: FieldState,
        attackerGrounded: Boolean
    ): Pair<PokemonType, Boolean> {
        if (move.specialRule == MoveSpecialRule.WEATHER_BALL) {
            val umbrella = attacker.itemActive && attacker.itemId == BattleIds.UTILITY_UMBRELLA
            val activeWeather = if (attacker.abilityActive && attacker.abilityId == BattleIds.MEGA_SOL) {
                Weather.SUN
            } else {
                field.weather
            }
            val weatherType = when (activeWeather) {
                Weather.SUN -> if (umbrella) null else PokemonType.FIRE
                Weather.RAIN -> if (umbrella) null else PokemonType.WATER
                Weather.SANDSTORM -> PokemonType.ROCK
                Weather.SNOW -> PokemonType.ICE
                Weather.NONE -> null
            }
            if (weatherType != null) return weatherType to false
        }

        if (move.specialRule == MoveSpecialRule.TERRAIN_PULSE && attackerGrounded) {
            val terrainType = when (field.terrain) {
                Terrain.ELECTRIC -> PokemonType.ELECTRIC
                Terrain.GRASSY -> PokemonType.GRASS
                Terrain.PSYCHIC -> PokemonType.PSYCHIC
                Terrain.MISTY -> PokemonType.FAIRY
                Terrain.NONE -> null
            }
            if (terrainType != null) return terrainType to false
        }

        // These moves derive their type from the current species form, not its editable types.
        val formType = when (move.id) {
            "aura_wheel" -> when (attacker.species.id) {
                "morpeko" -> PokemonType.ELECTRIC
                "morpeko_hangry" -> PokemonType.DARK
                else -> null
            }
            "raging_bull" -> when (attacker.species.id) {
                "tauros" -> PokemonType.NORMAL
                "tauros_paldea_combat" -> PokemonType.FIGHTING
                "tauros_paldea_blaze" -> PokemonType.FIRE
                "tauros_paldea_aqua" -> PokemonType.WATER
                else -> null
            }
            else -> null
        }
        if (formType != null) return formType to false

        if (attacker.abilityActive) {
            if (move.type == PokemonType.NORMAL) {
                when (attacker.abilityId) {
                    BattleIds.AERILATE -> return PokemonType.FLYING to true
                    BattleIds.PIXILATE -> return PokemonType.FAIRY to true
                    BattleIds.REFRIGERATE -> return PokemonType.ICE to true
                    BattleIds.GALVANIZE -> return PokemonType.ELECTRIC to true
                    BattleIds.DRAGONIZE -> return PokemonType.DRAGON to true
                }
            }
            if (attacker.abilityId == BattleIds.NORMALIZE) {
                return PokemonType.NORMAL to true
            }
            if (attacker.abilityId == BattleIds.LIQUID_VOICE && move.flags.isSound) {
                return PokemonType.WATER to false
            }
        }

        return move.type to false
    }

    private fun resolveRawPower(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        attackerMaxHp: Int,
        defenderMaxHp: Int,
        referenceDefenderCurrentHp: Int,
        attackerGrounded: Boolean,
        defenderGrounded: Boolean,
        moldBreaker: Boolean,
        overrideBasePower: Int?
    ): Pair<Int, SpeedCalculationDetail?> {
        if (overrideBasePower != null) return overrideBasePower to null

        val conditions = field.powerConditions
        fun doubledIf(condition: Boolean) = (if (condition) move.basePower * 2 else move.basePower) to null
        fun attackerHp() = conditions.attackerCurrentHp?.coerceAtMost(attackerMaxHp)
            ?: HpPercentRangeCalculator.hpRangeForPercent(attacker.currentHpPercent, attackerMaxHp).maxHp

        return when (move.specialRule) {
            MoveSpecialRule.WEIGHT_TARGET -> {
                val wDef = effectiveWeightKg(defender, ignoreAbility = moldBreaker)
                weightTargetPower(wDef) to null
            }
            MoveSpecialRule.WEIGHT_RATIO -> {
                val wAtk = effectiveWeightKg(attacker, ignoreAbility = false)
                val wDef = effectiveWeightKg(defender, ignoreAbility = moldBreaker)
                weightRatioPower(wAtk, wDef) to null
            }
            MoveSpecialRule.GYRO_BALL -> {
                val sAtk = conditions.attackerSpeedOverride
                    ?: SpeedCalculator.calculateEffectiveSpeed(attacker, field, field.attackerSide)
                val sDef = conditions.defenderSpeedOverride
                    ?: SpeedCalculator.calculateEffectiveSpeed(defender, field, field.defenderSide)
                val bp = SpeedCalculator.calculateGyroBallPower(sAtk, sDef)
                bp to SpeedCalculationDetail(sAtk, sDef, bp)
            }
            MoveSpecialRule.ELECTRO_BALL -> {
                val sAtk = conditions.attackerSpeedOverride
                    ?: SpeedCalculator.calculateEffectiveSpeed(attacker, field, field.attackerSide)
                val sDef = conditions.defenderSpeedOverride
                    ?: SpeedCalculator.calculateEffectiveSpeed(defender, field, field.defenderSide)
                val bp = SpeedCalculator.calculateElectroBallPower(sAtk, sDef)
                bp to SpeedCalculationDetail(sAtk, sDef, bp)
            }
            MoveSpecialRule.FACADE -> {
                val boosted = attacker.status == StatusCondition.BURN ||
                    attacker.status == StatusCondition.POISON ||
                    attacker.status == StatusCondition.BADLY_POISONED ||
                    attacker.status == StatusCondition.PARALYSIS
                (if (boosted) move.basePower * 2 else move.basePower) to null
            }
            MoveSpecialRule.HP_SCALING_USER -> {
                maxOf(1, (move.basePower * attackerHp()) / attackerMaxHp) to null
            }
            MoveSpecialRule.LOW_HP_SCALING_USER -> {
                val ratio = 48 * attackerHp() / attackerMaxHp
                when {
                    ratio < 2 -> 200
                    ratio < 5 -> 150
                    ratio < 10 -> 100
                    ratio < 17 -> 80
                    ratio < 33 -> 40
                    else -> 20
                } to null
            }
            MoveSpecialRule.TARGET_STATUS_DOUBLE -> doubledIf(
                defender.status != StatusCondition.NONE ||
                    (defender.abilityActive && defender.abilityId == BattleIds.COMATOSE) ||
                    conditions.targetHasStatusForMove
            )
            MoveSpecialRule.PREVIOUS_MOVE_FAILED_DOUBLE -> doubledIf(conditions.previousMoveFailed)
            MoveSpecialRule.DAMAGED_BY_TARGET_DOUBLE -> doubledIf(conditions.attackerDamagedByTargetThisTurn)
            MoveSpecialRule.TARGET_DAMAGED_DOUBLE -> doubledIf(conditions.targetDamagedThisTurn)
            MoveSpecialRule.TARGET_ALREADY_MOVED_DOUBLE -> doubledIf(conditions.targetAlreadyMoved)
            MoveSpecialRule.CHAINED_ROUND -> doubledIf(conditions.isChainedRound)
            MoveSpecialRule.RAGE_FIST -> (50 + 50 * conditions.hitsTakenSinceEntry.coerceAtMost(6)) to null
            MoveSpecialRule.LAST_RESPECTS -> (50 + 50 * conditions.alliedFaintCount.coerceAtMost(100)) to null
            MoveSpecialRule.FLING -> FlingPower.forAttacker(attacker) to null
            MoveSpecialRule.SPIT_UP -> (100 * conditions.stockpileCount) to null
            MoveSpecialRule.FICKLE_BEAM -> (move.basePower * if (conditions.fickleBeamDoubled) 2 else 1) to null
            MoveSpecialRule.HP_SCALING_TARGET -> {
                val base = if (move.basePower > 0) move.basePower else 100
                val maxHp = maxOf(1, defenderMaxHp)
                val scaledPower = base * referenceDefenderCurrentHp
                val power = if (move.id == "crush_grip") {
                    // Round up only when the remainder is strictly greater than half the divisor.
                    ((scaledPower + (maxHp - 1) / 2) / maxHp).coerceIn(1, base)
                } else {
                    maxOf(1, scaledPower / maxHp)
                }
                power to null
            }
            MoveSpecialRule.STORED_POWER -> {
                (conditions.storedPowerBasePower ?: move.basePower.coerceAtLeast(20)) to null
            }
            MoveSpecialRule.WEATHER_BALL -> {
                val umbrella = attacker.itemActive && attacker.itemId == BattleIds.UTILITY_UMBRELLA
                val activeWeatherEnum = if (attacker.abilityActive && attacker.abilityId == BattleIds.MEGA_SOL) {
                    Weather.SUN
                } else {
                    field.weather
                }
                val activeWeather = when (activeWeatherEnum) {
                    Weather.SUN, Weather.RAIN -> !umbrella
                    Weather.SANDSTORM, Weather.SNOW -> true
                    Weather.NONE -> false
                }
                (if (activeWeather) 100 else move.basePower) to null
            }
            MoveSpecialRule.TERRAIN_PULSE -> {
                (if (field.terrain != Terrain.NONE && attackerGrounded) 100 else move.basePower) to null
            }
            MoveSpecialRule.RISING_VOLTAGE -> {
                (if (field.terrain == Terrain.ELECTRIC && defenderGrounded) move.basePower * 2 else move.basePower) to null
            }
            MoveSpecialRule.ACROBATICS -> {
                val itemless = attacker.itemId.isNullOrBlank() || !attacker.itemActive
                (if (itemless) move.basePower * 2 else move.basePower) to null
            }
            else -> move.basePower to null
        }
    }

    private fun computeFinalPower(
        rawPower: Int,
        effectiveType: PokemonType,
        ateBoosted: Boolean,
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        attackerGrounded: Boolean,
        defenderGrounded: Boolean,
        moldBreaker: Boolean
    ): Int {
        var powerMod = Math4096.MOD_BASE
        if ((move.id == "solar_beam" || move.id == "solar_blade") &&
            !(attacker.abilityActive && attacker.abilityId == BattleIds.MEGA_SOL) &&
            !(attacker.itemActive && attacker.itemId == BattleIds.UTILITY_UMBRELLA && field.weather == Weather.RAIN) &&
            (field.weather == Weather.RAIN || field.weather == Weather.SANDSTORM || field.weather == Weather.SNOW)
        ) {
            powerMod = Math4096.MOD_HALF
        }

        // Attacker abilities
        if (attacker.abilityActive) {
            when (attacker.abilityId) {
                BattleIds.TECHNICIAN -> if (rawPower <= 60) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
                }
                BattleIds.SHARPNESS -> if (move.flags.isSlicing) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
                }
                BattleIds.TOUGH_CLAWS -> if (move.flags.isContact) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
                }
                BattleIds.SHEER_FORCE -> if (move.flags.hasSecondaryEffect) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
                }
                BattleIds.IRON_FIST -> if (move.flags.isPunch) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_2)
                }
                BattleIds.RECKLESS -> if (move.flags.isRecoil) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_2)
                }
                BattleIds.STRONG_JAW -> if (move.flags.isBite) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
                }
                BattleIds.MEGA_LAUNCHER -> if (move.flags.isPulse) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
                }
                BattleIds.SAND_FORCE -> if (field.weather == Weather.SANDSTORM &&
                    (effectiveType == PokemonType.ROCK || effectiveType == PokemonType.GROUND || effectiveType == PokemonType.STEEL)
                ) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
                }
                BattleIds.PUNK_ROCK -> if (move.flags.isSound) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
                }
                BattleIds.ANALYTIC -> if (attacker.isAbilityBoosted) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
                }
                BattleIds.SUPREME_OVERLORD -> {
                    val fainted = field.powerConditions.alliedFaintCountOnEntry.coerceAtMost(5)
                    powerMod = Math4096.chainMod(powerMod, supremeOverlordModifiers[fainted])
                }
                BattleIds.FLARE_BOOST -> if (move.category == MoveCategory.SPECIAL && attacker.status == StatusCondition.BURN) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
                }
                BattleIds.TOXIC_BOOST -> if (move.category == MoveCategory.PHYSICAL && attacker.hasStatusAbilityBoost()) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_2_0)
                }
            }
            if (ateBoosted) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_2)
            }
        }

        // Ally Doubles abilities
        if (field.format == BattleFormat.DOUBLES) {
            if (field.attackerSide.battery && move.category == MoveCategory.SPECIAL) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
            }
            if (field.attackerSide.powerSpot) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
            }
            if (field.attackerSide.steelySpirit && effectiveType == PokemonType.STEEL) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
            }
        }

        // Defender abilities (ignorable by Mold Breaker)
        if (!moldBreaker && defender.abilityActive) {
            when (defender.abilityId) {
                BattleIds.HEATPROOF -> if (effectiveType == PokemonType.FIRE) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_HALF)
                }
                BattleIds.DRY_SKIN -> if (effectiveType == PokemonType.FIRE) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_25)
                }
            }
        }

        // Helping Hand & Charge
        if (field.attackerSide.helpingHand) {
            powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
        }
        if (field.isChargeActive && effectiveType == PokemonType.ELECTRIC) {
            powerMod = Math4096.chainMod(powerMod, Math4096.MOD_2_0)
        }

        // Attacker items
        if (attacker.itemActive) {
            val boostedType = BattleIds.boostedTypeForItem(attacker.itemId)
            if (attacker.itemId == BattleIds.GENERIC_TYPE_BOOST_ITEM || (boostedType != null && boostedType == effectiveType)) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_2)
            }
            when (attacker.itemId) {
                BattleIds.MUSCLE_BAND -> if (move.category == MoveCategory.PHYSICAL) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_1)
                }
                BattleIds.WISE_GLASSES -> if (move.category == MoveCategory.SPECIAL) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_1)
                }
                BattleIds.PUNCHING_GLOVE -> if (move.flags.isPunch) {
                    powerMod = Math4096.chainMod(powerMod, 4506)
                }
                BattleIds.NORMAL_GEM -> if (effectiveType == PokemonType.NORMAL) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
                }
            }
        }

        // These effects modify power in the modifier chain, not the raw power.
        when (move.specialRule) {
            MoveSpecialRule.TARGET_POISON_DOUBLE -> if (
                defender.status == StatusCondition.POISON || defender.status == StatusCondition.BADLY_POISONED ||
                field.powerConditions.targetIsPoisonedForMove
            ) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_2_0)
            }
            MoveSpecialRule.USER_STATS_LOWERED_DOUBLE -> if (field.powerConditions.attackerStatsLoweredThisTurn) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_2_0)
            }
            MoveSpecialRule.EXPANDING_FORCE -> if (field.terrain == Terrain.PSYCHIC && attackerGrounded) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
            }
            MoveSpecialRule.MISTY_EXPLOSION -> if (field.terrain == Terrain.MISTY && attackerGrounded) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
            }
            else -> Unit
        }

        // Grav Apple 1.5x power boost under Gravity
        if (field.gravity && move.id == "grav_apple") {
            powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
        }

        // Knock Off 1.5x bonus when defender holds a removable item (Mega Stones are NOT removable!)
        if (move.specialRule == MoveSpecialRule.KNOCK_OFF &&
            defender.itemActive &&
            !defender.itemId.isNullOrBlank() &&
            !BattleIds.isMegaStone(defender.itemId)
        ) {
            powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_5)
        }

        // Terrain power modifiers
        when (field.terrain) {
            Terrain.ELECTRIC -> if (attackerGrounded && effectiveType == PokemonType.ELECTRIC) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
            }
            Terrain.GRASSY -> {
                if (attackerGrounded && effectiveType == PokemonType.GRASS) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
                }
                if (defenderGrounded && move.specialRule == MoveSpecialRule.GROUND_HALF_IN_GF) {
                    powerMod = Math4096.chainMod(powerMod, Math4096.MOD_HALF)
                }
            }
            Terrain.PSYCHIC -> if (attackerGrounded && effectiveType == PokemonType.PSYCHIC) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_1_3)
            }
            Terrain.MISTY -> if (defenderGrounded && effectiveType == PokemonType.DRAGON) {
                powerMod = Math4096.chainMod(powerMod, Math4096.MOD_HALF)
            }
            Terrain.NONE -> Unit
        }

        // Field Auras
        if (field.fairyAura && effectiveType == PokemonType.FAIRY) {
            powerMod = Math4096.chainMod(
                powerMod,
                if (field.auraBreak) Math4096.MOD_THREE_QUARTERS else Math4096.MOD_AURA
            )
        }
        if (field.darkAura && effectiveType == PokemonType.DARK) {
            powerMod = Math4096.chainMod(
                powerMod,
                if (field.auraBreak) Math4096.MOD_THREE_QUARTERS else Math4096.MOD_AURA
            )
        }

        var finalPower = maxOf(1, Math4096.pokeRound(rawPower, powerMod))

        // Future Terastallization 60 BP floor hook
        val tera = attacker.gimmick as? GimmickState.Terastallized
        if (tera != null && !tera.isStellar && effectiveType == tera.teraType &&
            move.priority <= 0 && move.hitRule == MoveHitRule.SINGLE && finalPower < 60
        ) {
            finalPower = 60
        }

        return finalPower
    }

    private fun applyAttackStatModifiers(
        atkStat: Int,
        isPhysicalCategory: Boolean,
        move: MoveData,
        effectiveType: PokemonType,
        attacker: BattleSide,
        defender: BattleSide,
        field: FieldState,
        attackerStats: com.pokechamp.calc.domain.model.CalculatedStats,
        moldBreaker: Boolean
    ): Int {
        var atkMod = Math4096.MOD_BASE
        val isBodyPress = move.specialRule == MoveSpecialRule.BODY_PRESS
        val attackerUmbrella = attacker.itemActive && attacker.itemId == BattleIds.UTILITY_UMBRELLA

        if (attacker.abilityActive) {
            when (attacker.abilityId) {
                BattleIds.HUGE_POWER, BattleIds.PURE_POWER -> {
                    if (isPhysicalCategory && !isBodyPress) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.GUTS -> {
                    if (isPhysicalCategory && !isBodyPress && attacker.hasStatusAbilityBoost()) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.OVERGROW -> {
                    if (effectiveType == PokemonType.GRASS &&
                        (attacker.currentHpPercent <= 33 || attacker.isAbilityBoosted)
                    ) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.BLAZE -> {
                    if (effectiveType == PokemonType.FIRE &&
                        (attacker.currentHpPercent <= 33 || attacker.isAbilityBoosted)
                    ) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.TORRENT -> {
                    if (effectiveType == PokemonType.WATER &&
                        (attacker.currentHpPercent <= 33 || attacker.isAbilityBoosted)
                    ) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.SWARM -> {
                    if (effectiveType == PokemonType.BUG &&
                        (attacker.currentHpPercent <= 33 || attacker.isAbilityBoosted)
                    ) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.FLASH_FIRE -> {
                    if (effectiveType == PokemonType.FIRE && attacker.isAbilityBoosted) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.SOLAR_POWER -> {
                    if (!isPhysicalCategory && field.weather == Weather.SUN && !attackerUmbrella) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.TRANSISTOR -> {
                    if (effectiveType == PokemonType.ELECTRIC) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_3)
                    }
                }
                BattleIds.DRAGONS_MAW -> {
                    if (effectiveType == PokemonType.DRAGON) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.STEELWORKER, BattleIds.STEELY_SPIRIT -> {
                    if (effectiveType == PokemonType.STEEL) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.FLOWER_GIFT -> {
                    if (isPhysicalCategory && !isBodyPress && field.weather == Weather.SUN && !attackerUmbrella) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.FIRE_MANE -> {
                    if (effectiveType == PokemonType.FIRE) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                    }
                }
                BattleIds.WATER_BUBBLE -> {
                    if (effectiveType == PokemonType.WATER) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.SLOW_START -> {
                    if (isPhysicalCategory && !isBodyPress) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_HALF)
                    }
                }
                BattleIds.DEFEATIST -> {
                    if (attacker.currentHpPercent <= 50) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_HALF)
                    }
                }
                BattleIds.HADRON_ENGINE -> {
                    if (!isPhysicalCategory && field.terrain == Terrain.ELECTRIC) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_PARADOX_ENGINE)
                    }
                }
                BattleIds.ORICHALCUM_PULSE -> {
                    if (isPhysicalCategory && !isBodyPress && field.weather == Weather.SUN && !attackerUmbrella) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_PARADOX_ENGINE)
                    }
                }
                BattleIds.PROTOSYNTHESIS -> {
                    val triggered = (field.weather == Weather.SUN && !attackerUmbrella) ||
                        (attacker.itemId == BattleIds.BOOSTER_ENERGY && attacker.itemActive) ||
                        attacker.isAbilityBoosted
                    val boosted = attacker.boostHighestStat ?: StatCalculator.highestNonHpStat(attackerStats)
                    if (triggered &&
                        ((isPhysicalCategory && !isBodyPress && boosted == StatType.ATK) ||
                            (!isPhysicalCategory && boosted == StatType.SPA))
                    ) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_3)
                    }
                }
                BattleIds.QUARK_DRIVE -> {
                    val triggered = field.terrain == Terrain.ELECTRIC ||
                        (attacker.itemId == BattleIds.BOOSTER_ENERGY && attacker.itemActive) ||
                        attacker.isAbilityBoosted
                    val boosted = attacker.boostHighestStat ?: StatCalculator.highestNonHpStat(attackerStats)
                    if (triggered &&
                        ((isPhysicalCategory && !isBodyPress && boosted == StatType.ATK) ||
                            (!isPhysicalCategory && boosted == StatType.SPA))
                    ) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_3)
                    }
                }
            }
        }

        // Defender ignorable abilities affecting attacking stat
        if (!moldBreaker && defender.abilityActive) {
            when (defender.abilityId) {
                BattleIds.THICK_FAT -> {
                    if (effectiveType == PokemonType.FIRE || effectiveType == PokemonType.ICE) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_HALF)
                    }
                }
                BattleIds.PURIFYING_SALT -> {
                    if (effectiveType == PokemonType.GHOST) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_HALF)
                    }
                }
                BattleIds.WATER_BUBBLE -> {
                    if (effectiveType == PokemonType.FIRE) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_HALF)
                    }
                }
            }
        }

        // Attacker items
        if (attacker.itemActive) {
            when (attacker.itemId) {
                BattleIds.CHOICE_BAND -> if (isPhysicalCategory && !isBodyPress) {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                }
                BattleIds.CHOICE_SPECS -> if (!isPhysicalCategory) {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                }
                BattleIds.LIGHT_BALL -> if (attacker.species.baseSpeciesId == "pikachu") {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_2_0)
                }
                BattleIds.THICK_CLUB -> if (isPhysicalCategory && !isBodyPress &&
                    (attacker.species.baseSpeciesId == "cubone" || attacker.species.baseSpeciesId == "marowak")
                ) {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_2_0)
                }
            }
        }

        // Ally Doubles stat-boosting abilities
        if (field.format == BattleFormat.DOUBLES) {
            if (field.attackerSide.flowerGift && isPhysicalCategory && !isBodyPress &&
                field.weather == Weather.SUN && !attackerUmbrella
            ) {
                atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
            }
            if (field.attackerSide.plusMinus && !isPhysicalCategory && attacker.abilityActive &&
                (attacker.abilityId == BattleIds.PLUS || attacker.abilityId == BattleIds.MINUS)
            ) {
                atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
            }
        }

        return maxOf(1, Math4096.pokeRound(atkStat, atkMod))
    }

    private fun applyDefenseStatModifiers(
        defStat: Int,
        usesPhysicalDefense: Boolean,
        defender: BattleSide,
        field: FieldState,
        defenderStats: com.pokechamp.calc.domain.model.CalculatedStats,
        moldBreaker: Boolean
    ): Int {
        var defMod = Math4096.MOD_BASE
        val defenderUmbrella = defender.itemActive && defender.itemId == BattleIds.UTILITY_UMBRELLA

        if (!moldBreaker && defender.abilityActive) {
            when (defender.abilityId) {
                BattleIds.FUR_COAT -> if (usesPhysicalDefense) {
                    defMod = Math4096.chainMod(defMod, Math4096.MOD_2_0)
                }
                BattleIds.MARVEL_SCALE -> if (usesPhysicalDefense && defender.status != StatusCondition.NONE) {
                    defMod = Math4096.chainMod(defMod, Math4096.MOD_1_5)
                }
                BattleIds.GRASS_PELT -> if (usesPhysicalDefense && field.terrain == Terrain.GRASSY) {
                    defMod = Math4096.chainMod(defMod, Math4096.MOD_1_5)
                }
                BattleIds.PROTOSYNTHESIS -> {
                    val triggered = (field.weather == Weather.SUN && !defenderUmbrella) ||
                        (defender.itemId == BattleIds.BOOSTER_ENERGY && defender.itemActive) ||
                        defender.isAbilityBoosted
                    val boosted = defender.boostHighestStat ?: StatCalculator.highestNonHpStat(defenderStats)
                    if (triggered &&
                        ((usesPhysicalDefense && boosted == StatType.DEF) ||
                            (!usesPhysicalDefense && boosted == StatType.SPD))
                    ) {
                        defMod = Math4096.chainMod(defMod, Math4096.MOD_1_3)
                    }
                }
                BattleIds.QUARK_DRIVE -> {
                    val triggered = field.terrain == Terrain.ELECTRIC ||
                        (defender.itemId == BattleIds.BOOSTER_ENERGY && defender.itemActive) ||
                        defender.isAbilityBoosted
                    val boosted = defender.boostHighestStat ?: StatCalculator.highestNonHpStat(defenderStats)
                    if (triggered &&
                        ((usesPhysicalDefense && boosted == StatType.DEF) ||
                            (!usesPhysicalDefense && boosted == StatType.SPD))
                    ) {
                        defMod = Math4096.chainMod(defMod, Math4096.MOD_1_3)
                    }
                }
            }
        }

        if (defender.itemActive) {
            when (defender.itemId) {
                BattleIds.ASSAULT_VEST -> if (!usesPhysicalDefense) {
                    defMod = Math4096.chainMod(defMod, Math4096.MOD_1_5)
                }
                BattleIds.EVIOLITE -> if (defender.species.canUseEviolite) {
                    defMod = Math4096.chainMod(defMod, Math4096.MOD_1_5)
                }
            }
        }

        return maxOf(1, Math4096.pokeRound(defStat, defMod))
    }

    private fun computeStabModifier(attacker: BattleSide, effectiveType: PokemonType): Int {
        val hasAdaptability = attacker.abilityActive && attacker.abilityId == BattleIds.ADAPTABILITY
        val hasTypeChangeStab = attacker.abilityActive &&
            (attacker.abilityId == BattleIds.PROTEAN || attacker.abilityId == BattleIds.LIBERO)
        val baseTypes = attacker.customTypes ?: attacker.species.types
        val matchesOriginal = hasTypeChangeStab || effectiveType in baseTypes

        return when (val g = attacker.gimmick) {
            is GimmickState.Terastallized -> {
                if (g.isStellar) {
                    if (matchesOriginal) Math4096.MOD_2_0 else Math4096.MOD_1_2
                } else {
                    val matchesTera = effectiveType == g.teraType
                    when {
                        matchesOriginal && matchesTera -> if (hasAdaptability) Math4096.MOD_2_25 else Math4096.MOD_2_0
                        matchesTera -> if (hasAdaptability) Math4096.MOD_2_0 else Math4096.MOD_1_5
                        matchesOriginal -> Math4096.MOD_1_5
                        else -> Math4096.MOD_BASE
                    }
                }
            }
            else -> {
                if (matchesOriginal) {
                    if (hasAdaptability) Math4096.MOD_2_0 else Math4096.MOD_1_5
                } else {
                    Math4096.MOD_BASE
                }
            }
        }
    }

    private fun isResistBerryTriggered(
        defender: BattleSide,
        effectiveType: PokemonType,
        effectivenessQuarter: Int
    ): Boolean {
        if (!defender.itemActive) return false
        if (defender.itemId == BattleIds.GENERIC_TYPE_RESIST_BERRY) {
            return (effectivenessQuarter >= 8) || (effectiveType == PokemonType.NORMAL && effectivenessQuarter == 4)
        }
        val resistedType = BattleIds.resistedTypeForBerry(defender.itemId) ?: return false
        if (resistedType != effectiveType) return false
        return (resistedType == PokemonType.NORMAL) || (effectivenessQuarter >= 8)
    }

    private fun computeFinalDamageModifier(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        effectiveType: PokemonType,
        usesPhysicalDefense: Boolean,
        effectivenessQuarter: Int,
        isCrit: Boolean,
        field: FieldState,
        moldBreaker: Boolean,
        defenderAtFullHp: Boolean,
        piercingDrillActive: Boolean,
        ignoreResistBerry: Boolean = false
    ): Int {
        var mod = Math4096.MOD_BASE

        // 1. Screens (Reflect / Light Screen / Aurora Veil)
        val infiltrator = attacker.abilityActive && attacker.abilityId == BattleIds.INFILTRATOR
        val screenActive = if (usesPhysicalDefense) {
            field.defenderSide.reflect || field.defenderSide.auroraVeil
        } else {
            field.defenderSide.lightScreen || field.defenderSide.auroraVeil
        }
        if (screenActive && !isCrit && !infiltrator) {
            val screenMod = if (field.format == BattleFormat.DOUBLES) {
                Math4096.MOD_DOUBLES_SCREEN
            } else {
                Math4096.MOD_HALF
            }
            mod = Math4096.chainMod(mod, screenMod)
        }

        // 2. Attacker final-damage abilities
        if (attacker.abilityActive) {
            when (attacker.abilityId) {
                BattleIds.NEUROFORCE -> if (effectivenessQuarter >= 8) {
                    mod = Math4096.chainMod(mod, Math4096.MOD_1_25)
                }
                BattleIds.SNIPER -> if (isCrit) {
                    mod = Math4096.chainMod(mod, Math4096.MOD_1_5)
                }
                BattleIds.TINTED_LENS -> if (effectivenessQuarter < 4) {
                    mod = Math4096.chainMod(mod, Math4096.MOD_2_0)
                }
            }
        }

        // 3. Defender final-damage abilities
        if (defender.abilityActive) {
            val ab = defender.abilityId
            // Non-ignorable abilities (Shadow Shield / Prism Armor)
            when (ab) {
                BattleIds.SHADOW_SHIELD -> if (defenderAtFullHp) {
                    mod = Math4096.chainMod(mod, Math4096.MOD_HALF)
                }
                BattleIds.PRISM_ARMOR -> if (effectivenessQuarter >= 8) {
                    mod = Math4096.chainMod(mod, Math4096.MOD_THREE_QUARTERS)
                }
            }
            // Ignorable by Mold Breaker
            if (!moldBreaker) {
                when (ab) {
                    BattleIds.FLUFFY -> {
                        if (move.flags.isContact) {
                            mod = Math4096.chainMod(mod, Math4096.MOD_HALF)
                        }
                        if (effectiveType == PokemonType.FIRE) {
                            mod = Math4096.chainMod(mod, Math4096.MOD_2_0)
                        }
                    }
                    BattleIds.AURA_GUARD -> if (move.flags.isContact) {
                        mod = Math4096.chainMod(mod, Math4096.MOD_HALF)
                    }
                    BattleIds.MULTISCALE -> if (defenderAtFullHp) {
                        mod = Math4096.chainMod(mod, Math4096.MOD_HALF)
                    }
                    BattleIds.ICE_SCALES -> if (move.category == MoveCategory.SPECIAL) {
                        mod = Math4096.chainMod(mod, Math4096.MOD_HALF)
                    }
                    BattleIds.PUNK_ROCK -> if (move.flags.isSound) {
                        mod = Math4096.chainMod(mod, Math4096.MOD_HALF)
                    }
                    BattleIds.FILTER, BattleIds.SOLID_ROCK -> if (effectivenessQuarter >= 8) {
                        mod = Math4096.chainMod(mod, Math4096.MOD_THREE_QUARTERS)
                    }
                }
            }
        }

        if (field.powerConditions.activeDefenderDamageCondition(move.id) != null) {
            mod = Math4096.chainMod(mod, Math4096.MOD_2_0)
        }

        // 4. Ally Doubles ability: Friend Guard (0.75x = 3072)
        if (field.defenderSide.friendGuard) {
            mod = Math4096.chainMod(mod, Math4096.MOD_THREE_QUARTERS)
        }

        // 5. Items
        if (attacker.itemActive) {
            when (attacker.itemId) {
                BattleIds.METRONOME -> if (field.metronomeCount > 0) {
                    val metroMod = when (field.metronomeCount) {
                        1 -> 4915
                        2 -> 5734
                        3 -> 6553
                        4 -> 7372
                        else -> 8192
                    }
                    mod = Math4096.chainMod(mod, metroMod)
                }
                BattleIds.EXPERT_BELT -> if (effectivenessQuarter >= 8) {
                    mod = Math4096.chainMod(mod, Math4096.MOD_1_2)
                }
                BattleIds.LIFE_ORB -> {
                    mod = Math4096.chainMod(mod, Math4096.MOD_LIFE_ORB)
                }
            }
        }

        if (!ignoreResistBerry && isResistBerryTriggered(defender, effectiveType, effectivenessQuarter)) {
            mod = Math4096.chainMod(mod, Math4096.MOD_HALF)
        }

        // 6. Champions Piercing Drill through Protect (0.25x = 1024)
        if (piercingDrillActive) {
            mod = Math4096.chainMod(mod, Math4096.MOD_QUARTER)
        }

        return mod
    }

    private fun effectiveWeightKg(side: BattleSide, ignoreAbility: Boolean): Double {
        var w = side.species.weightKg
        if (!ignoreAbility && side.abilityActive) {
            when (side.abilityId) {
                BattleIds.HEAVY_METAL -> w *= 2.0
                BattleIds.LIGHT_METAL -> w *= 0.5
            }
        }
        if (side.itemActive && side.itemId == BattleIds.FLOAT_STONE) {
            w *= 0.5
        }
        return maxOf(0.1, floor(w * 10.0 + 1e-9) / 10.0)
    }

    internal fun weightTargetPower(defenderWeightKg: Double): Int = when {
        defenderWeightKg < 10.0 -> 20
        defenderWeightKg < 25.0 -> 40
        defenderWeightKg < 50.0 -> 60
        defenderWeightKg < 100.0 -> 80
        defenderWeightKg < 200.0 -> 100
        else -> 120
    }

    internal fun weightRatioPower(attackerWeightKg: Double, defenderWeightKg: Double): Int {
        val wA10 = (attackerWeightKg * 10.0).roundToInt()
        val wD10 = maxOf(1, (defenderWeightKg * 10.0).roundToInt())
        return when {
            wA10 >= wD10 * 5 -> 120
            wA10 >= wD10 * 4 -> 100
            wA10 >= wD10 * 3 -> 80
            wA10 >= wD10 * 2 -> 60
            else -> 40
        }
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

    private fun computeKoSummary(
        defender: BattleSide,
        firstAttackSteps: List<TimelineStep>,
        attack: TimelineStep.AttackSnapshot,
        defenderHpInput: DefenderHpInput,
        startHp: Int,
        minDamage: Int,
        maxDamage: Int,
        effectivenessQuarter: Int,
        oneTurnKoProb: Double,
        hasFixedDamage: Boolean
    ): Triple<Int, Int, String> {
        if (effectivenessQuarter == 0 || maxDamage <= 0) {
            if (hasFixedDamage && oneTurnKoProb > 1e-12) {
                return Triple(0, Int.MAX_VALUE, "定数で乱数撃破 (${formatPct(oneTurnKoProb * 100.0)}%)")
            }
            val label = if (effectivenessQuarter == 0) "無効" else "0ダメージ"
            return Triple(0, 0, label)
        }
        if (oneTurnKoProb >= 1.0 - 1e-12) {
            return Triple(1, 1, "確定1発")
        }
        if (oneTurnKoProb > 1e-12) {
            val maxHits = maxOf(2, ceilDiv(startHp, maxOf(1, minDamage)))
            return Triple(1, maxHits, "乱数1発 (${formatPct(oneTurnKoProb * 100.0)}%)")
        }

        // Exact 2-turn DP check when 1-turn cannot KO (captures Multiscale / Sitrus accurately)
        val approxMinHits = maxOf(2, ceilDiv(startHp, maxDamage))
        if (approxMinHits <= 2) {
            val twoAttacks = firstAttackSteps + attack.copy(id = "single_preview_2")
            val sim2 = TimelineSimulator.simulate(
                defender, twoAttacks, defenderHpInput,
                fixedEventField = attack.field,
                scaleMovePowerByCurrentHp = hasFixedDamage
            )
            val prob2 = sim2.finalKoProbability
            if (prob2 >= 1.0 - 1e-12) {
                return Triple(2, 2, "確定2発")
            }
            if (prob2 > 1e-12) {
                val maxHits = maxOf(3, ceilDiv(startHp, maxOf(1, minDamage)))
                return Triple(2, maxHits, "乱数2発 (${formatPct(prob2 * 100.0)}%)")
            }
        }

        val hitsMin = maxOf(3, ceilDiv(startHp, maxDamage))
        val hitsMax = maxOf(hitsMin, ceilDiv(startHp, maxOf(1, minDamage)))
        val label = if (hitsMin == hitsMax) "確定${hitsMin}発" else "乱数${hitsMin}発"
        return Triple(hitsMin, hitsMax, label)
    }

    internal fun verdictFromProbability(prob: Double): KoVerdict = when {
        prob >= 1.0 - 1e-12 -> KoVerdict.GUARANTEED_KO
        prob <= 1e-12 -> KoVerdict.GUARANTEED_SURVIVE
        else -> KoVerdict.RANDOM_KO
    }

    private fun ceilDiv(a: Int, b: Int): Int = (a + b - 1) / b

    private fun formatPct(value: Double): String =
        String.format(Locale.US, "%.1f", value)

    private fun formatStageLabel(stage: Int): String = when {
        stage > 0 -> "+$stage"
        stage < 0 -> "$stage"
        else -> "±0"
    }

    private fun formatStageMultiplier(stage: Int): String {
        val ratio = if (stage >= 0) (2.0 + stage) / 2.0 else 2.0 / (2.0 - stage)
        return String.format(Locale.US, "%.2f", ratio).trimEnd('0').trimEnd('.')
    }

    private fun format4096Multiplier(mod: Int): String {
        val ratio = mod / 4096.0
        return String.format(Locale.US, "%.2f", ratio).trimEnd('0').trimEnd('.')
    }

    private fun formatEffectivenessLabel(quarter: Int): String = when (quarter) {
        0 -> "無効 (0倍)"
        1 -> "0.25倍"
        2 -> "0.5倍"
        4 -> "1.0倍"
        8 -> "2.0倍"
        16 -> "4.0倍"
        else -> "${quarter / 4.0}倍"
    }
}
