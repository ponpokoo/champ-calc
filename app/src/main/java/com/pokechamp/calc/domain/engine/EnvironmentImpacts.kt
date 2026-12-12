package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.EnvironmentImpact
import com.pokechamp.calc.domain.model.EnvironmentKind
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather

internal fun evaluateEnvironmentImpacts(
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    field: FieldState,
    effectiveType: PokemonType
): List<EnvironmentImpact> = buildList {
    val isPhysicalCategory = move.category == MoveCategory.PHYSICAL
    val usesPhysicalDefense = move.category != MoveCategory.STATUS && move.defenseStat == StatType.DEF
    val usesAttack = isPhysicalCategory && move.attackStat == StatType.ATK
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
                    if (usesAttack && attacker.abilityActive && attacker.abilityId == BattleIds.FLOWER_GIFT) {
                        effects.add("フラワーギフト 攻撃1.5×")
                    }
                    if (field.format == BattleFormat.DOUBLES && usesAttack && field.attackerSide.flowerGift) {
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
