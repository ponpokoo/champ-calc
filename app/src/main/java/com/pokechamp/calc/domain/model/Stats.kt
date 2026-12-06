package com.pokechamp.calc.domain.model

enum class StatType(
    val labelJa: String,
    val shortLabel: String
) {
    HP("HP", "H"),
    ATK("こうげき", "A"),
    DEF("ぼうぎょ", "B"),
    SPA("とくこう", "C"),
    SPD("とくぼう", "D"),
    SPE("すばやさ", "S")
}

enum class NatureModifier(val numerator: Int, val symbol: String) {
    UP(11, "+"),
    NEUTRAL(10, ""),
    DOWN(9, "-")
}

enum class Nature(
    val labelJa: String,
    val boosted: StatType?,
    val lowered: StatType?
) {
    HARDY("がんばりや", null, null),
    LONELY("さみしがり", StatType.ATK, StatType.DEF),
    BRAVE("ゆうかん", StatType.ATK, StatType.SPE),
    ADAMANT("いじっぱり", StatType.ATK, StatType.SPA),
    NAUGHTY("やんちゃ", StatType.ATK, StatType.SPD),
    BOLD("ずぶとい", StatType.DEF, StatType.ATK),
    DOCILE("すなお", null, null),
    RELAXED("のんき", StatType.DEF, StatType.SPE),
    IMPISH("わんぱく", StatType.DEF, StatType.SPA),
    LAX("のうてんき", StatType.DEF, StatType.SPD),
    TIMID("おくびょう", StatType.SPE, StatType.ATK),
    HASTY("せっかち", StatType.SPE, StatType.DEF),
    SERIOUS("まじめ", null, null),
    JOLLY("ようき", StatType.SPE, StatType.SPA),
    NAIVE("むじゃき", StatType.SPE, StatType.SPD),
    MODEST("ひかえめ", StatType.SPA, StatType.ATK),
    MILD("おっとり", StatType.SPA, StatType.DEF),
    QUIET("れいせい", StatType.SPA, StatType.SPE),
    BASHFUL("てれや", null, null),
    RASH("うっかりや", StatType.SPA, StatType.SPD),
    CALM("おだやか", StatType.SPD, StatType.ATK),
    GENTLE("おとなしい", StatType.SPD, StatType.DEF),
    SASSY("なまいき", StatType.SPD, StatType.SPE),
    CAREFUL("しんちょう", StatType.SPD, StatType.SPA),
    QUIRKY("きまぐれ", null, null);

    fun modifierFor(stat: StatType): NatureModifier = when {
        stat == StatType.HP -> NatureModifier.NEUTRAL
        boosted == stat -> NatureModifier.UP
        lowered == stat -> NatureModifier.DOWN
        else -> NatureModifier.NEUTRAL
    }

    val isNeutral: Boolean get() = boosted == null && lowered == null

    /** Concise Japanese stat modifier label, e.g. "いじっぱり (A↑ C↓)" or "まじめ (無補正)". */
    val labelWithStatsJa: String
        get() = if (boosted != null && lowered != null) {
            "$labelJa (${boosted.shortLabel}↑ ${lowered.shortLabel}↓)"
        } else {
            "$labelJa (無補正)"
        }

    companion object {
        /** Champions-unified practical nature list (single neutral SERIOUS + 20 stat-modifying natures). */
        val PRACTICAL_LIST: List<Nature> = listOf(
            SERIOUS,
            ADAMANT, BRAVE, LONELY, NAUGHTY,
            BOLD, IMPISH, RELAXED, LAX,
            MODEST, QUIET, MILD, RASH,
            CALM, CAREFUL, SASSY, GENTLE,
            TIMID, JOLLY, HASTY, NAIVE
        )

        fun forBoostedStat(stat: StatType): Nature = when (stat) {
            StatType.ATK -> ADAMANT
            StatType.DEF -> BOLD
            StatType.SPA -> MODEST
            StatType.SPD -> CALM
            StatType.SPE -> TIMID
            StatType.HP -> SERIOUS
        }

        fun fromBoostedAndLowered(boosted: StatType?, lowered: StatType?): Nature {
            if (boosted == null || lowered == null || boosted == lowered || boosted == StatType.HP || lowered == StatType.HP) {
                return SERIOUS
            }
            return PRACTICAL_LIST.firstOrNull { it.boosted == boosted && it.lowered == lowered } ?: SERIOUS
        }

        /**
         * Toggles the boosted (+) stat on a stat row while keeping the existing lowered (-) stat
         * when compatible, mirroring bidirectional nature/modifier editing.
         */
        fun toggleBoosted(current: Nature, stat: StatType): Nature {
            if (stat == StatType.HP) return current
            if (current.boosted == stat) return SERIOUS
            val nextLowered = current.lowered?.takeIf { it != stat }
                ?: if (stat == StatType.SPA) StatType.ATK else StatType.SPA
            return fromBoostedAndLowered(stat, nextLowered)
        }

        /**
         * Toggles the lowered (-) stat on a stat row while keeping the existing boosted (+) stat
         * when compatible, mirroring bidirectional nature/modifier editing.
         */
        fun toggleLowered(current: Nature, stat: StatType): Nature {
            if (stat == StatType.HP) return current
            if (current.lowered == stat) return SERIOUS
            val nextBoosted = current.boosted?.takeIf { it != stat }
                ?: when (stat) {
                    StatType.ATK -> StatType.SPE
                    StatType.SPA -> StatType.ATK
                    StatType.SPE -> StatType.ATK
                    StatType.DEF -> StatType.SPE
                    StatType.SPD -> StatType.ATK
                    StatType.HP -> null
                }
            return fromBoostedAndLowered(nextBoosted, stat)
        }

        fun fromNameOrNeutral(name: String?): Nature {
            if (name.isNullOrBlank()) return SERIOUS
            return entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } ?: SERIOUS
        }
    }
}

data class BaseStats(
    val hp: Int,
    val atk: Int,
    val def: Int,
    val spa: Int,
    val spd: Int,
    val spe: Int
) {
    val total: Int get() = hp + atk + def + spa + spd + spe

    operator fun get(stat: StatType): Int = when (stat) {
        StatType.HP -> hp
        StatType.ATK -> atk
        StatType.DEF -> def
        StatType.SPA -> spa
        StatType.SPD -> spd
        StatType.SPE -> spe
    }
}

/**
 * Pokémon Champions Stat Point (SP) spread.
 * Each stat accepts 0..32 SP, and a legal spread totals at most 66 SP.
 */
data class StatSpread(
    val hp: Int = 0,
    val atk: Int = 0,
    val def: Int = 0,
    val spa: Int = 0,
    val spd: Int = 0,
    val spe: Int = 0
) {
    init {
        require(hp in 0..MAX_PER_STAT) { "HP SP must be in 0..$MAX_PER_STAT, was $hp" }
        require(atk in 0..MAX_PER_STAT) { "ATK SP must be in 0..$MAX_PER_STAT, was $atk" }
        require(def in 0..MAX_PER_STAT) { "DEF SP must be in 0..$MAX_PER_STAT, was $def" }
        require(spa in 0..MAX_PER_STAT) { "SPA SP must be in 0..$MAX_PER_STAT, was $spa" }
        require(spd in 0..MAX_PER_STAT) { "SPD SP must be in 0..$MAX_PER_STAT, was $spd" }
        require(spe in 0..MAX_PER_STAT) { "SPE SP must be in 0..$MAX_PER_STAT, was $spe" }
    }

    val total: Int get() = hp + atk + def + spa + spd + spe
    val remaining: Int get() = MAX_TOTAL - total
    val isValid: Boolean get() = total <= MAX_TOTAL

    /** Maximum SP assignable to [stat] without exceeding [MAX_TOTAL] (66). */
    fun maxAssignableFor(stat: StatType): Int {
        val otherTotal = total - this[stat]
        return (MAX_TOTAL - otherTotal).coerceIn(0, MAX_PER_STAT)
    }

    operator fun get(stat: StatType): Int = when (stat) {
        StatType.HP -> hp
        StatType.ATK -> atk
        StatType.DEF -> def
        StatType.SPA -> spa
        StatType.SPD -> spd
        StatType.SPE -> spe
    }

    fun withStat(stat: StatType, value: Int, enforceTotalCap: Boolean = false): StatSpread {
        val clamped = value.coerceIn(0, MAX_PER_STAT)
        val effective = if (enforceTotalCap) {
            val otherTotal = total - this[stat]
            clamped.coerceAtMost((MAX_TOTAL - otherTotal).coerceAtLeast(0))
        } else {
            clamped
        }
        return when (stat) {
            StatType.HP -> copy(hp = effective)
            StatType.ATK -> copy(atk = effective)
            StatType.DEF -> copy(def = effective)
            StatType.SPA -> copy(spa = effective)
            StatType.SPD -> copy(spd = effective)
            StatType.SPE -> copy(spe = effective)
        }
    }

    companion object {
        const val MAX_PER_STAT = 32
        const val MAX_TOTAL = 66
        val ZERO = StatSpread()
    }
}

data class CalculatedStats(
    val hp: Int,
    val atk: Int,
    val def: Int,
    val spa: Int,
    val spd: Int,
    val spe: Int
) {
    operator fun get(stat: StatType): Int = when (stat) {
        StatType.HP -> hp
        StatType.ATK -> atk
        StatType.DEF -> def
        StatType.SPA -> spa
        StatType.SPD -> spd
        StatType.SPE -> spe
    }
}

data class StatStages(
    val atk: Int = 0,
    val def: Int = 0,
    val spa: Int = 0,
    val spd: Int = 0,
    val spe: Int = 0
) {
    init {
        require(atk in MIN_STAGE..MAX_STAGE) { "ATK stage out of range: $atk" }
        require(def in MIN_STAGE..MAX_STAGE) { "DEF stage out of range: $def" }
        require(spa in MIN_STAGE..MAX_STAGE) { "SPA stage out of range: $spa" }
        require(spd in MIN_STAGE..MAX_STAGE) { "SPD stage out of range: $spd" }
        require(spe in MIN_STAGE..MAX_STAGE) { "SPE stage out of range: $spe" }
    }

    val positiveSum: Int
        get() = listOf(atk, def, spa, spd, spe).filter { it > 0 }.sum()

    operator fun get(stat: StatType): Int = when (stat) {
        StatType.HP -> 0
        StatType.ATK -> atk
        StatType.DEF -> def
        StatType.SPA -> spa
        StatType.SPD -> spd
        StatType.SPE -> spe
    }

    fun withStage(stat: StatType, value: Int): StatStages {
        val clamped = value.coerceIn(MIN_STAGE, MAX_STAGE)
        return when (stat) {
            StatType.HP -> this
            StatType.ATK -> copy(atk = clamped)
            StatType.DEF -> copy(def = clamped)
            StatType.SPA -> copy(spa = clamped)
            StatType.SPD -> copy(spd = clamped)
            StatType.SPE -> copy(spe = clamped)
        }
    }

    companion object {
        const val MIN_STAGE = -6
        const val MAX_STAGE = 6
        val ZERO = StatStages()
    }
}
