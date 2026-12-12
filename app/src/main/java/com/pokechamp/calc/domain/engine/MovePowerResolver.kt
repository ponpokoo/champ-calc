package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.SpeedCalculationDetail
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import kotlin.math.floor
import kotlin.math.roundToInt

private val supremeOverlordModifiers = intArrayOf(4096, 4506, 4915, 5325, 5734, 6144)

internal fun resolveDamageMove(
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    field: FieldState
): MoveData {
    if (!move.isShellSideArm) return move
    val categoryOverride = field.shellSideArmCategory
    if (categoryOverride == MoveCategory.PHYSICAL || categoryOverride == MoveCategory.SPECIAL) {
        return move.withShellSideArmCategory(categoryOverride)
    }
    if (move.category == MoveCategory.PHYSICAL) return move
    val attack = StatCalculator.calculateAll(attacker)
    val defense = StatCalculator.calculateAll(defender)
    val physical = 22 * move.basePower * Math4096.applyStatStage(attack.atk, attacker.stages.atk) /
        Math4096.applyStatStage(defense.def, defender.stages.def).coerceAtLeast(1) / 50
    val special = 22 * move.basePower * Math4096.applyStatStage(attack.spa, attacker.stages.spa) /
        Math4096.applyStatStage(defense.spd, defender.stages.spd).coerceAtLeast(1) / 50
    val category = if (physical > special) MoveCategory.PHYSICAL else MoveCategory.SPECIAL
    return move.withShellSideArmCategory(category)
}

private fun MoveData.withShellSideArmCategory(category: MoveCategory): MoveData {
    val isContact = category == MoveCategory.PHYSICAL
    if (this.category == category && flags.isContact == isContact) return this
    return copy(category = category, flags = flags.copy(isContact = isContact))
}

internal fun resolveEffectiveMoveType(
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

internal fun resolveRawPower(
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

internal fun computeFinalPower(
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

private fun weightTargetPower(defenderWeightKg: Double): Int = when {
    defenderWeightKg < 10.0 -> 20
    defenderWeightKg < 25.0 -> 40
    defenderWeightKg < 50.0 -> 60
    defenderWeightKg < 100.0 -> 80
    defenderWeightKg < 200.0 -> 100
    else -> 120
}

private fun weightRatioPower(attackerWeightKg: Double, defenderWeightKg: Double): Int {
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
