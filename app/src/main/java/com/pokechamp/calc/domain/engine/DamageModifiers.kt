package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonType

internal fun computeStabModifier(attacker: BattleSide, effectiveType: PokemonType): Int {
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

internal fun isResistBerryTriggered(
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

internal fun computeFinalDamageModifier(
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
