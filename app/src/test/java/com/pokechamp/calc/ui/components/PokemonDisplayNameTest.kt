package com.pokechamp.calc.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PokemonDisplayNameTest {

    @Test
    fun splitsParenthesizedFormsWithoutLeadingSpace() {
        assertEquals(
            PokemonNameLines("ケンタロス", "(パルデア炎)"),
            splitPokemonNameForWrap("ケンタロス(パルデア炎)", isMega = false)
        )
        assertEquals(
            PokemonNameLines("キュウコン", "(アローラ)"),
            splitPokemonNameForWrap("キュウコン(アローラ)", isMega = false)
        )
    }

    @Test
    fun splitsParenthesizedFormsWithSpaceIncludingMega() {
        assertEquals(
            PokemonNameLines("イキリンコ", "(グリーンフェザー)"),
            splitPokemonNameForWrap("イキリンコ (グリーンフェザー)", isMega = false)
        )
        assertEquals(
            PokemonNameLines("メガシャリタツ", "(そったすがた)"),
            splitPokemonNameForWrap("メガシャリタツ (そったすがた)", isMega = true)
        )
    }

    @Test
    fun splitsMegaVariantSuffixesForXyzForms() {
        assertEquals(
            PokemonNameLines("リザードン", "メガX"),
            splitPokemonNameForWrap("メガリザードンX", isMega = true)
        )
        assertEquals(
            PokemonNameLines("リザードン", "メガY"),
            splitPokemonNameForWrap("メガリザードンY", isMega = true)
        )
        assertEquals(
            PokemonNameLines("ガブリアス", "メガZ"),
            splitPokemonNameForWrap("メガガブリアスZ", isMega = true)
        )
    }

    @Test
    fun splitsSingleMegaNameWhenIsMega() {
        assertEquals(
            PokemonNameLines("グソクムシャ", "メガ"),
            splitPokemonNameForWrap("メガグソクムシャ", isMega = true)
        )
    }

    @Test
    fun doesNotSplitNonMegaNamesStartingWithMega() {
        assertEquals(
            PokemonNameLines("メガニウム", null),
            splitPokemonNameForWrap("メガニウム", isMega = false)
        )
        assertEquals(
            PokemonNameLines("メガヤンマ", null),
            splitPokemonNameForWrap("メガヤンマ", isMega = false)
        )
    }

    @Test
    fun keepsPlainNamesUnsplit() {
        assertEquals(
            PokemonNameLines("ガブリアス", null),
            splitPokemonNameForWrap("ガブリアス", isMega = false)
        )
    }
}
