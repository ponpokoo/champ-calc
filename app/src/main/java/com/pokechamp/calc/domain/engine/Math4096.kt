package com.pokechamp.calc.domain.engine

/**
 * Exact 4096-scale integer arithmetic used in Pokémon Champions (Gen 5-9+ formula).
 */
object Math4096 {
    const val MOD_QUARTER = 1024
    const val MOD_HALF = 2048
    const val MOD_DOUBLES_SCREEN = 2732
    const val MOD_THREE_QUARTERS = 3072
    const val MOD_BASE = 4096
    const val MOD_1_1 = 4505
    const val MOD_1_2 = 4915
    const val MOD_1_25 = 5120
    const val MOD_LIFE_ORB = 5324
    const val MOD_1_3 = 5325
    const val MOD_AURA = 5448
    const val MOD_PARADOX_ENGINE = 5461
    const val MOD_1_5 = 6144
    const val MOD_2_0 = 8192
    const val MOD_2_25 = 9216

    /**
     * Chains two 4096-scale modifiers with standard half-up rounding (remainder >= 2048 rounds up).
     */
    fun chainMod(m1: Int, m2: Int): Int =
        ((m1.toLong() * m2.toLong() + 2048L) ushr 12).toInt()

    /**
     * Applies a 4096-scale modifier to a value using pokeRound (half-down / 五捨五超入:
     * exact 0.5 [remainder == 2048] rounds DOWN; remainder >= 2049 rounds UP).
     */
    fun pokeRound(value: Int, mod: Int): Int =
        ((value.toLong() * mod.toLong() + 2047L) ushr 12).toInt()

    /**
     * Applies a stat stage in -6..+6 using integer floor division.
     */
    fun applyStatStage(stat: Int, stage: Int): Int = when {
        stage > 0 -> (stat * (2 + stage)) / 2
        stage < 0 -> (stat * 2) / (2 - stage)
        else -> stat
    }
}
