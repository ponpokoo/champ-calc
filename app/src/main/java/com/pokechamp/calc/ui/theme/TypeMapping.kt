package com.pokechamp.calc.ui.theme

import com.pokechamp.calc.domain.model.EnvironmentImpact
import com.pokechamp.calc.domain.model.EnvironmentKind
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather

fun PokemonType.toVisualKey(): TypeVisualKey = when (this) {
    PokemonType.NORMAL -> TypeVisualKey.NORMAL
    PokemonType.FIRE -> TypeVisualKey.FIRE
    PokemonType.WATER -> TypeVisualKey.WATER
    PokemonType.ELECTRIC -> TypeVisualKey.ELECTRIC
    PokemonType.GRASS -> TypeVisualKey.GRASS
    PokemonType.ICE -> TypeVisualKey.ICE
    PokemonType.FIGHTING -> TypeVisualKey.FIGHTING
    PokemonType.POISON -> TypeVisualKey.POISON
    PokemonType.GROUND -> TypeVisualKey.GROUND
    PokemonType.FLYING -> TypeVisualKey.FLYING
    PokemonType.PSYCHIC -> TypeVisualKey.PSYCHIC
    PokemonType.BUG -> TypeVisualKey.BUG
    PokemonType.ROCK -> TypeVisualKey.ROCK
    PokemonType.GHOST -> TypeVisualKey.GHOST
    PokemonType.DRAGON -> TypeVisualKey.DRAGON
    PokemonType.DARK -> TypeVisualKey.DARK
    PokemonType.STEEL -> TypeVisualKey.STEEL
    PokemonType.FAIRY -> TypeVisualKey.FAIRY
}

fun Weather.toVisualKey(): TypeVisualKey? = when (this) {
    Weather.NONE -> null
    Weather.SUN -> TypeVisualKey.FIRE
    Weather.RAIN -> TypeVisualKey.WATER
    Weather.SANDSTORM -> TypeVisualKey.GROUND
    Weather.SNOW -> TypeVisualKey.ICE
}

fun Terrain.toVisualKey(): TypeVisualKey? = when (this) {
    Terrain.NONE -> null
    Terrain.ELECTRIC -> TypeVisualKey.ELECTRIC
    Terrain.GRASSY -> TypeVisualKey.GRASS
    Terrain.PSYCHIC -> TypeVisualKey.PSYCHIC
    Terrain.MISTY -> TypeVisualKey.FAIRY
}

fun EnvironmentImpact.toVisualKey(): TypeVisualKey = when (kind) {
    EnvironmentKind.WEATHER -> Weather.entries.firstOrNull { it.labelJa == nameJa }?.toVisualKey()
        ?: TypeVisualKey.NORMAL
    EnvironmentKind.TERRAIN -> Terrain.entries.firstOrNull { it.labelJa == nameJa }?.toVisualKey()
        ?: TypeVisualKey.NORMAL
}
