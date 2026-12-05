package com.pokechamp.calc.domain.model

enum class PokemonType(
    val labelJa: String,
    val shortLabelJa: String,
    val labelEn: String
) {
    NORMAL("ノーマル", "ノ", "Normal"),
    FIRE("ほのお", "炎", "Fire"),
    WATER("みず", "水", "Water"),
    ELECTRIC("でんき", "電", "Electric"),
    GRASS("くさ", "草", "Grass"),
    ICE("こおり", "氷", "Ice"),
    FIGHTING("かくとう", "闘", "Fighting"),
    POISON("どく", "毒", "Poison"),
    GROUND("じめん", "地", "Ground"),
    FLYING("ひこう", "飛", "Flying"),
    PSYCHIC("エスパー", "超", "Psychic"),
    BUG("むし", "虫", "Bug"),
    ROCK("いわ", "岩", "Rock"),
    GHOST("ゴースト", "霊", "Ghost"),
    DRAGON("ドラゴン", "竜", "Dragon"),
    DARK("あく", "悪", "Dark"),
    STEEL("はがね", "鋼", "Steel"),
    FAIRY("フェアリー", "妖", "Fairy")
}
