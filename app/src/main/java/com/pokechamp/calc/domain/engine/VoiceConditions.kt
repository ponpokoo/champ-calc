package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule

data class VoiceAbility(
    val label: String,
    val id: String?,
    val boosted: Boolean = false,
    val fainted: Int? = null
)

internal val voiceAbilities = buildMap {
    fun register(name: String, id: String?, boosted: Boolean = false, fainted: Int? = null) {
        put(name, VoiceAbility(name, id, boosted, fainted))
    }
    for (n in 0..5) {
        register("そうだいしょう$n", BattleIds.SUPREME_OVERLORD, fainted = n)
        put("総大将$n", getValue("そうだいしょう$n"))
    }
    register("もうか", BattleIds.BLAZE, true)
    register("げきりゅう", BattleIds.TORRENT, true)
    register("しんりょく", BattleIds.OVERGROW, true)
    register("むしのしらせ", BattleIds.SWARM, true)
    register("こんじょう", BattleIds.GUTS, true)
    register("もらいび", BattleIds.FLASH_FIRE)
    register("もらいび発動", BattleIds.FLASH_FIRE, true)
    register("アナライズ", BattleIds.ANALYTIC, true)
    register("てきおうりょく", BattleIds.ADAPTABILITY)
    register("ちからもち", BattleIds.HUGE_POWER)
    register("テクニシャン", BattleIds.TECHNICIAN)
    register("きれあじ", BattleIds.SHARPNESS)
    register("ちからずく", BattleIds.SHEER_FORCE)
    register("かたやぶり", BattleIds.MOLD_BREAKER)
    register("サンパワー", BattleIds.SOLAR_POWER)
    register("てんねん", BattleIds.UNAWARE)
    register("マルチスケイル", BattleIds.MULTISCALE)
    register("特性なし", null)
    put("マルスケ", getValue("マルチスケイル"))
    put("マルスケなし", getValue("特性なし"))
    put("マルチスケイルなし", getValue("特性なし"))
}

enum class VoiceMoveUnit { VALUE, HP, PERCENT, HITS, DOUBLE }

data class VoiceMoveArgument(val unit: VoiceMoveUnit, val value: Int, val label: String) {
    companion object {
        private val suffix = Regex("""^(残り|のこり)?([0-9]{1,3})(?![0-9])(%|ぱーせんと|回|倍)?""")

        internal fun read(move: MoveData, tail: String): VoiceMoveArgument? {
            val match = suffix.find(tail) ?: return null
            val (prefix, number, ending) = match.destructured
            val unit = when (ending) {
                "%", "ぱーせんと" -> {
                    if (move.specialRule !in listOf(MoveSpecialRule.HP_SCALING_USER, MoveSpecialRule.LOW_HP_SCALING_USER)) return null
                    VoiceMoveUnit.PERCENT
                }
                "回" -> VoiceMoveUnit.HITS
                "倍" -> VoiceMoveUnit.DOUBLE
                else -> if (prefix.isNotEmpty()) VoiceMoveUnit.HP else VoiceMoveUnit.VALUE
            }
            return VoiceMoveArgument(unit, number.toInt(), match.value)
        }
    }
}
