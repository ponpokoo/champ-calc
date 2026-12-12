package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.CalculatedStats
import com.pokechamp.calc.domain.model.CalculationTraceLine
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import java.util.Locale

internal data class DamageStats(val attack: Int, val defense: Int)

internal object StatModifierCalculator {
    fun calculate(
        attacker: BattleSide,
        defender: BattleSide,
        attackerStats: CalculatedStats,
        defenderStats: CalculatedStats,
        move: MoveData,
        effectiveType: PokemonType,
        field: FieldState,
        moldBreaker: Boolean,
        isCrit: Boolean,
        trace: MutableList<CalculationTraceLine>?
    ): DamageStats {
        val isPhysicalCategory = move.category == MoveCategory.PHYSICAL
        val attackStat = move.attackStat
        val usesAttack = isPhysicalCategory && attackStat == StatType.ATK
        val defenseStat = move.defenseStat
        val usesPhysicalDefense = defenseStat == StatType.DEF

        val sourceStats = if (move.usesDefenderAttack) defenderStats else attackerStats
        val sourceStages = if (move.usesDefenderAttack) defender.stages else attacker.stages
        var atkStat = sourceStats[attackStat]
        var atkStage = sourceStages[attackStat]
        var defStat = defenderStats[defenseStat]
        var defStage = defender.stages[defenseStat]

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
        if (usesAttack && tabletsActive &&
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
        if (usesAttack &&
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
            usesAttack = usesAttack,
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
        }
        return DamageStats(atkStat, defStat)
    }

    private fun applyAttackStatModifiers(
        atkStat: Int,
        isPhysicalCategory: Boolean,
        usesAttack: Boolean,
        effectiveType: PokemonType,
        attacker: BattleSide,
        defender: BattleSide,
        field: FieldState,
        attackerStats: CalculatedStats,
        moldBreaker: Boolean
    ): Int {
        var atkMod = Math4096.MOD_BASE
        val attackerUmbrella = attacker.itemActive && attacker.itemId == BattleIds.UTILITY_UMBRELLA

        if (attacker.abilityActive) {
            when (attacker.abilityId) {
                BattleIds.HUGE_POWER, BattleIds.PURE_POWER -> {
                    if (usesAttack) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_2_0)
                    }
                }
                BattleIds.GUTS -> {
                    if (usesAttack && attacker.hasStatusAbilityBoost()) {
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
                    if (usesAttack && field.weather == Weather.SUN && !attackerUmbrella) {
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
                    if (usesAttack) {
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
                    if (usesAttack && field.weather == Weather.SUN && !attackerUmbrella) {
                        atkMod = Math4096.chainMod(atkMod, Math4096.MOD_PARADOX_ENGINE)
                    }
                }
                BattleIds.PROTOSYNTHESIS -> {
                    val triggered = (field.weather == Weather.SUN && !attackerUmbrella) ||
                        (attacker.itemId == BattleIds.BOOSTER_ENERGY && attacker.itemActive) ||
                        attacker.isAbilityBoosted
                    val boosted = attacker.boostHighestStat ?: StatCalculator.highestNonHpStat(attackerStats)
                    if (triggered &&
                        ((usesAttack && boosted == StatType.ATK) ||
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
                        ((usesAttack && boosted == StatType.ATK) ||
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
                BattleIds.CHOICE_BAND -> if (usesAttack) {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                }
                BattleIds.CHOICE_SPECS -> if (!isPhysicalCategory) {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_1_5)
                }
                BattleIds.LIGHT_BALL -> if (attacker.species.baseSpeciesId == "pikachu") {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_2_0)
                }
                BattleIds.THICK_CLUB -> if (usesAttack &&
                    (attacker.species.baseSpeciesId == "cubone" || attacker.species.baseSpeciesId == "marowak")
                ) {
                    atkMod = Math4096.chainMod(atkMod, Math4096.MOD_2_0)
                }
            }
        }

        // Ally Doubles stat-boosting abilities
        if (field.format == BattleFormat.DOUBLES) {
            if (field.attackerSide.flowerGift && usesAttack &&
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
        defenderStats: CalculatedStats,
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

    private fun formatStageLabel(stage: Int): String = when {
        stage > 0 -> "+$stage"
        stage < 0 -> "$stage"
        else -> "±0"
    }

    private fun formatStageMultiplier(stage: Int): String {
        val ratio = if (stage >= 0) (2.0 + stage) / 2.0 else 2.0 / (2.0 - stage)
        return String.format(Locale.US, "%.2f", ratio).trimEnd('0').trimEnd('.')
    }
}
