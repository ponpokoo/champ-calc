package com.pokechamp.calc.ui.theme

import com.pokechamp.calc.domain.model.PokemonType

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
