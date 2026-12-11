package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonType

/**
 * Full 18x18 Pokémon type chart plus Champions ability/item/field effectiveness overrides.
 *
 * Single-type matchups are stored in halves (0 = 0x, 1 = 0.5x, 2 = 1x, 4 = 2x).
 * Combined matchups are returned in quarters:
 *   0 = immune, 1 = 0.25x, 2 = 0.5x, 4 = 1x, 8 = 2x, 16 = 4x.
 */
object TypeChart {

    private val TYPE_COUNT = PokemonType.entries.size

    // Half-scale table: [attackingOrdinal][defendingOrdinal] -> 0, 1 (0.5x), 2 (1x), 4 (2x)
    private val chart: Array<IntArray> = Array(TYPE_COUNT) { IntArray(TYPE_COUNT) { 2 } }.apply {
        fun set(atk: PokemonType, value: Int, vararg defs: PokemonType) {
            val row = this[atk.ordinal]
            for (d in defs) {
                row[d.ordinal] = value
            }
        }

        // NORMAL
        set(PokemonType.NORMAL, 1, PokemonType.ROCK, PokemonType.STEEL)
        set(PokemonType.NORMAL, 0, PokemonType.GHOST)

        // FIRE
        set(PokemonType.FIRE, 4, PokemonType.GRASS, PokemonType.ICE, PokemonType.BUG, PokemonType.STEEL)
        set(PokemonType.FIRE, 1, PokemonType.FIRE, PokemonType.WATER, PokemonType.ROCK, PokemonType.DRAGON)

        // WATER
        set(PokemonType.WATER, 4, PokemonType.FIRE, PokemonType.GROUND, PokemonType.ROCK)
        set(PokemonType.WATER, 1, PokemonType.WATER, PokemonType.GRASS, PokemonType.DRAGON)

        // ELECTRIC
        set(PokemonType.ELECTRIC, 4, PokemonType.WATER, PokemonType.FLYING)
        set(PokemonType.ELECTRIC, 1, PokemonType.ELECTRIC, PokemonType.GRASS, PokemonType.DRAGON)
        set(PokemonType.ELECTRIC, 0, PokemonType.GROUND)

        // GRASS
        set(PokemonType.GRASS, 4, PokemonType.WATER, PokemonType.GROUND, PokemonType.ROCK)
        set(
            PokemonType.GRASS, 1,
            PokemonType.FIRE, PokemonType.GRASS, PokemonType.POISON,
            PokemonType.FLYING, PokemonType.BUG, PokemonType.DRAGON, PokemonType.STEEL
        )

        // ICE
        set(PokemonType.ICE, 4, PokemonType.GRASS, PokemonType.GROUND, PokemonType.FLYING, PokemonType.DRAGON)
        set(PokemonType.ICE, 1, PokemonType.FIRE, PokemonType.WATER, PokemonType.ICE, PokemonType.STEEL)

        // FIGHTING
        set(PokemonType.FIGHTING, 4, PokemonType.NORMAL, PokemonType.ICE, PokemonType.ROCK, PokemonType.DARK, PokemonType.STEEL)
        set(PokemonType.FIGHTING, 1, PokemonType.POISON, PokemonType.FLYING, PokemonType.PSYCHIC, PokemonType.BUG, PokemonType.FAIRY)
        set(PokemonType.FIGHTING, 0, PokemonType.GHOST)

        // POISON
        set(PokemonType.POISON, 4, PokemonType.GRASS, PokemonType.FAIRY)
        set(PokemonType.POISON, 1, PokemonType.POISON, PokemonType.GROUND, PokemonType.ROCK, PokemonType.GHOST)
        set(PokemonType.POISON, 0, PokemonType.STEEL)

        // GROUND
        set(PokemonType.GROUND, 4, PokemonType.FIRE, PokemonType.ELECTRIC, PokemonType.POISON, PokemonType.ROCK, PokemonType.STEEL)
        set(PokemonType.GROUND, 1, PokemonType.GRASS, PokemonType.BUG)
        set(PokemonType.GROUND, 0, PokemonType.FLYING)

        // FLYING
        set(PokemonType.FLYING, 4, PokemonType.GRASS, PokemonType.FIGHTING, PokemonType.BUG)
        set(PokemonType.FLYING, 1, PokemonType.ELECTRIC, PokemonType.ROCK, PokemonType.STEEL)

        // PSYCHIC
        set(PokemonType.PSYCHIC, 4, PokemonType.FIGHTING, PokemonType.POISON)
        set(PokemonType.PSYCHIC, 1, PokemonType.PSYCHIC, PokemonType.STEEL)
        set(PokemonType.PSYCHIC, 0, PokemonType.DARK)

        // BUG
        set(PokemonType.BUG, 4, PokemonType.GRASS, PokemonType.PSYCHIC, PokemonType.DARK)
        set(
            PokemonType.BUG, 1,
            PokemonType.FIRE, PokemonType.FIGHTING, PokemonType.POISON,
            PokemonType.FLYING, PokemonType.GHOST, PokemonType.STEEL, PokemonType.FAIRY
        )

        // ROCK
        set(PokemonType.ROCK, 4, PokemonType.FIRE, PokemonType.ICE, PokemonType.FLYING, PokemonType.BUG)
        set(PokemonType.ROCK, 1, PokemonType.FIGHTING, PokemonType.GROUND, PokemonType.STEEL)

        // GHOST
        set(PokemonType.GHOST, 4, PokemonType.PSYCHIC, PokemonType.GHOST)
        set(PokemonType.GHOST, 1, PokemonType.DARK)
        set(PokemonType.GHOST, 0, PokemonType.NORMAL)

        // DRAGON
        set(PokemonType.DRAGON, 4, PokemonType.DRAGON)
        set(PokemonType.DRAGON, 1, PokemonType.STEEL)
        set(PokemonType.DRAGON, 0, PokemonType.FAIRY)

        // DARK
        set(PokemonType.DARK, 4, PokemonType.PSYCHIC, PokemonType.GHOST)
        set(PokemonType.DARK, 1, PokemonType.FIGHTING, PokemonType.DARK, PokemonType.FAIRY)

        // STEEL
        set(PokemonType.STEEL, 4, PokemonType.ICE, PokemonType.ROCK, PokemonType.FAIRY)
        set(PokemonType.STEEL, 1, PokemonType.FIRE, PokemonType.WATER, PokemonType.ELECTRIC, PokemonType.STEEL)

        // FAIRY
        set(PokemonType.FAIRY, 4, PokemonType.FIGHTING, PokemonType.DRAGON, PokemonType.DARK)
        set(PokemonType.FAIRY, 1, PokemonType.FIRE, PokemonType.POISON, PokemonType.STEEL)
    }

    /** Single-type matchup in halves: 0 = 0x, 1 = 0.5x, 2 = 1x, 4 = 2x. */
    fun singleHalf(attacking: PokemonType, defending: PokemonType): Int =
        chart[attacking.ordinal][defending.ordinal]

    /** Pure type-vs-types effectiveness in quarters (0, 1, 2, 4, 8, 16). */
    fun effectivenessQuarter(
        moveType: PokemonType,
        defenderTypes: List<PokemonType>,
        scrappyOrMindsEye: Boolean = false,
        isFreezeDry: Boolean = false,
        isGroundBypassFlying: Boolean = false
    ): Int {
        if (defenderTypes.isEmpty()) return 4
        var first = adjustedSingleHalf(
            moveType, defenderTypes[0], scrappyOrMindsEye, isFreezeDry, isGroundBypassFlying
        )
        if (defenderTypes.size == 1) {
            return first * 2
        }
        val second = adjustedSingleHalf(
            moveType, defenderTypes[1], scrappyOrMindsEye, isFreezeDry, isGroundBypassFlying
        )
        return first * second
    }

    private fun adjustedSingleHalf(
        moveType: PokemonType,
        defType: PokemonType,
        scrappyOrMindsEye: Boolean,
        isFreezeDry: Boolean,
        isGroundBypassFlying: Boolean
    ): Int {
        if (scrappyOrMindsEye && defType == PokemonType.GHOST &&
            (moveType == PokemonType.NORMAL || moveType == PokemonType.FIGHTING)
        ) {
            return 2
        }
        if (isFreezeDry && moveType == PokemonType.ICE && defType == PokemonType.WATER) {
            return 4
        }
        if (isGroundBypassFlying && moveType == PokemonType.GROUND && defType == PokemonType.FLYING) {
            return 2
        }
        return singleHalf(moveType, defType)
    }

    /**
     * Checks whether a Pokémon is grounded (for Terrain, Spikes, and Ground moves).
     */
    fun isGrounded(
        side: BattleSide,
        field: FieldState,
        moldBreaker: Boolean = false
    ): Boolean {
        side.isGroundedOverride?.let { return it }
        if (field.gravity) return true
        if (side.itemActive && side.itemId == BattleIds.IRON_BALL) return true
        if (PokemonType.FLYING in side.effectiveTypes) return false
        if (!moldBreaker && side.abilityActive && BattleIds.isLevitateAbility(side.abilityId)) return false
        if (side.itemActive && side.itemId == BattleIds.AIR_BALLOON) return false
        return true
    }

    /**
     * Computes final effectiveness in quarters including ability/item/field immunities and bypasses.
     */
    fun battleEffectivenessQuarter(
        moveType: PokemonType,
        move: MoveData,
        attacker: BattleSide,
        defender: BattleSide,
        field: FieldState,
        moldBreaker: Boolean
    ): Int {
        val scrappy = attacker.abilityActive &&
            (attacker.abilityId == BattleIds.SCRAPPY || attacker.abilityId == BattleIds.MINDS_EYE)
        val isFreezeDry = move.id == "freeze_dry"
        val defenderGrounded = isGrounded(defender, field, moldBreaker)
        val groundBypassFlying = (moveType == PokemonType.GROUND) &&
            (field.gravity ||
                defender.isGroundedOverride == true ||
                (defender.itemActive && defender.itemId == BattleIds.IRON_BALL) ||
                move.id == "thousand_arrows")

        // Ability/item immunities (checked before or alongside type chart)
        if (!moldBreaker && defender.abilityActive) {
            when (val defAb = defender.abilityId) {
                BattleIds.FLASH_FIRE, BattleIds.WELL_BAKED_BODY -> {
                    if (moveType == PokemonType.FIRE) return 0
                }
                BattleIds.WATER_ABSORB, BattleIds.STORM_DRAIN, BattleIds.DRY_SKIN -> {
                    if (moveType == PokemonType.WATER) return 0
                }
                BattleIds.VOLT_ABSORB, BattleIds.LIGHTNING_ROD, BattleIds.MOTOR_DRIVE -> {
                    if (moveType == PokemonType.ELECTRIC) return 0
                }
                BattleIds.SAP_SIPPER -> {
                    if (moveType == PokemonType.GRASS) return 0
                }
                BattleIds.EARTH_EATER -> {
                    if (moveType == PokemonType.GROUND) return 0
                }
                BattleIds.SOUNDPROOF -> {
                    if (move.flags.isSound) return 0
                }
                else -> {
                    if (BattleIds.isLevitateAbility(defAb) && moveType == PokemonType.GROUND && !defenderGrounded) {
                        return 0
                    }
                }
            }
        }

        // Air Balloon grants Ground immunity (not bypassed by Mold Breaker, bypassed by Gravity / Thousand Arrows)
        if (moveType == PokemonType.GROUND && !defenderGrounded &&
            defender.itemActive && defender.itemId == BattleIds.AIR_BALLOON &&
            move.id != "thousand_arrows"
        ) {
            return 0
        }

        val primaryQuarter = effectivenessQuarter(
            moveType = moveType,
            defenderTypes = defender.effectiveTypes,
            scrappyOrMindsEye = scrappy,
            isFreezeDry = isFreezeDry,
            isGroundBypassFlying = groundBypassFlying
        )
        val quarter = if (move.id == "flying_press") {
            primaryQuarter * effectivenessQuarter(PokemonType.FLYING, defender.effectiveTypes) / 4
        } else primaryQuarter

        // Wonder Guard blocks all non-super-effective attacks
        if (!moldBreaker && defender.abilityActive && defender.abilityId == BattleIds.WONDER_GUARD && quarter < 8) {
            return 0
        }

        return quarter
    }
}
