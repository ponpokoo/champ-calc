package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.CalculationTraceLine
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.SpeedCalculationDetail
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import java.util.Locale
import kotlin.math.floor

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

/** Computes the 16 damage rolls shared by the single preview and timeline attacks. */
internal object DamageRollCalculator {
    private val ZERO_ROLLS = IntArray(16)

    fun computeRolls(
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
        val effectiveMove = resolveDamageMove(attacker, defender, move, field)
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
        val usesPhysicalDefense = move.defenseStat == StatType.DEF

        val immuneToCrit = !moldBreaker && defender.abilityActive &&
            (defender.abilityId == BattleIds.BATTLE_ARMOR || defender.abilityId == BattleIds.SHELL_ARMOR)
        val isCrit = !immuneToCrit && (field.isCriticalHit || move.specialRule == MoveSpecialRule.ALWAYS_CRIT)
        val (atkStat, defStat) = StatModifierCalculator.calculate(
            attacker = attacker,
            defender = defender,
            attackerStats = attackerStats,
            defenderStats = defenderStats,
            move = move,
            effectiveType = effectiveType,
            field = field,
            moldBreaker = moldBreaker,
            isCrit = isCrit,
            trace = trace
        )

        // Step 4: Base damage (Lv.50 fixed: 2 * 50 / 5 + 2 = 22)
        val rawBaseDamage = (((22 * finalPower * atkStat) / defStat) / 50) + 2

        // Step 5: Doubles spread modifier (0.75x = 3072)
        val isTerrainSpread = move.specialRule == MoveSpecialRule.EXPANDING_FORCE &&
            field.terrain == Terrain.PSYCHIC && attackerGrounded
        val isSpreadApplied = field.format == BattleFormat.DOUBLES &&
            (move.isSpread || isTerrainSpread) && !field.isSingleTargetOverride
        val baseDamage = if (isSpreadApplied) {
            Math4096.pokeRound(rawBaseDamage, Math4096.MOD_THREE_QUARTERS)
        } else rawBaseDamage

        val isParentalBond = attacker.abilityActive &&
            attacker.abilityId == BattleIds.PARENTAL_BOND &&
            move.hitRule == MoveHitRule.SINGLE &&
            !isSpreadApplied

        val stabMod = computeStabModifier(attacker, effectiveType)
        val applyBurn = isPhysicalCategory &&
            attacker.status == StatusCondition.BURN &&
            !(attacker.abilityId == BattleIds.GUTS && attacker.hasStatusAbilityBoost()) &&
            move.specialRule != MoveSpecialRule.FACADE

        fun finalModifier(atFullHp: Boolean, ignoreBerry: Boolean = false) = computeFinalDamageModifier(
            attacker = attacker,
            defender = defender,
            move = move,
            effectiveType = effectiveType,
            usesPhysicalDefense = usesPhysicalDefense,
            effectivenessQuarter = effectivenessQuarter,
            isCrit = isCrit,
            field = field,
            moldBreaker = moldBreaker,
            defenderAtFullHp = atFullHp,
            piercingDrillActive = piercingDrillActive,
            ignoreResistBerry = ignoreBerry
        )

        val attackerMegaSol = attacker.abilityActive && attacker.abilityId == BattleIds.MEGA_SOL
        val effectiveMoveWeather = if (attackerMegaSol) Weather.SUN else field.weather

        fun rolls(modifier: Int, secondHit: Boolean = false) = generateRolls(
            baseDamage = baseDamage,
            isParentalBondSecondHit = secondHit,
            effectiveType = effectiveType,
            move = move,
            defender = defender,
            effectiveWeather = effectiveMoveWeather,
            isCrit = isCrit,
            stabMod = stabMod,
            effectivenessQuarter = effectivenessQuarter,
            applyBurn = applyBurn,
            finalDamageMod = modifier
        )

        val finalModFullHp = finalModifier(atFullHp = true)
        val finalModBelowFullHp = finalModifier(atFullHp = false)
        val rollsFull = rolls(finalModFullHp)
        val rollsBelow = if (finalModBelowFullHp == finalModFullHp) rollsFull else rolls(finalModBelowFullHp)
        val pbSecondFull = if (isParentalBond) rolls(finalModFullHp, secondHit = true) else null
        val pbSecondBelow = when {
            !isParentalBond -> null
            finalModBelowFullHp == finalModFullHp -> pbSecondFull
            else -> rolls(finalModBelowFullHp, secondHit = true)
        }

        val resistBerryTriggered = isResistBerryTriggered(defender, effectiveType, effectivenessQuarter)
        val finalModFullHpNoBerry = if (resistBerryTriggered) {
            finalModifier(atFullHp = true, ignoreBerry = true)
        } else null
        val finalModBelowFullHpNoBerry = if (resistBerryTriggered) {
            finalModifier(atFullHp = false, ignoreBerry = true)
        } else null
        val rollsFullNoBerry = finalModFullHpNoBerry?.let { rolls(it) }
        val rollsBelowNoBerry = when (finalModBelowFullHpNoBerry) {
            null -> null
            finalModFullHpNoBerry -> rollsFullNoBerry
            else -> rolls(finalModBelowFullHpNoBerry)
        }
        val pbSecondFullNoBerry = if (isParentalBond && finalModFullHpNoBerry != null) {
            rolls(finalModFullHpNoBerry, secondHit = true)
        } else null
        val pbSecondBelowNoBerry = when {
            !isParentalBond || finalModBelowFullHpNoBerry == null -> null
            finalModBelowFullHpNoBerry == finalModFullHpNoBerry -> pbSecondFullNoBerry
            else -> rolls(finalModBelowFullHpNoBerry, secondHit = true)
        }

        if (trace != null) {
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
