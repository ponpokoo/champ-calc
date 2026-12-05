package com.pokechamp.calc.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Champions Cobalt Indigo x Electric Coral fallback palette (Android <12 or Dynamic Color OFF)
val ChampionsLightColorScheme = lightColorScheme(
    primary = Color(0xFF3555C8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE1FF),
    onPrimaryContainer = Color(0xFF001552),
    secondary = Color(0xFF565D74),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDAE2FC),
    onSecondaryContainer = Color(0xFF131B2E),
    tertiary = Color(0xFFB84266),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E1),
    onTertiaryContainer = Color(0xFF3F0018),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF191B23),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF191B23),
    surfaceVariant = Color(0xFFE2E2F0),
    onSurfaceVariant = Color(0xFF454654),
    outline = Color(0xFF757685),
    outlineVariant = Color(0xFFC5C6D4),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F2FC),
    surfaceContainer = Color(0xFFEDECF7),
    surfaceContainerHigh = Color(0xFFE7E6F2),
    surfaceContainerHighest = Color(0xFFE1E0EC)
)

val ChampionsDarkColorScheme = darkColorScheme(
    primary = Color(0xFFB5C4FF),
    onPrimary = Color(0xFF00227B),
    primaryContainer = Color(0xFF163B9E),
    onPrimaryContainer = Color(0xFFDCE1FF),
    secondary = Color(0xFFBFC5E0),
    onSecondary = Color(0xFF282F44),
    secondaryContainer = Color(0xFF3E455B),
    onSecondaryContainer = Color(0xFFDAE2FC),
    tertiary = Color(0xFFFFB1C4),
    onTertiary = Color(0xFF650D2E),
    tertiaryContainer = Color(0xFF8F264B),
    onTertiaryContainer = Color(0xFFFFD9E1),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111319),
    onBackground = Color(0xFFE2E2EC),
    surface = Color(0xFF111319),
    onSurface = Color(0xFFE2E2EC),
    surfaceVariant = Color(0xFF454654),
    onSurfaceVariant = Color(0xFFC5C6D4),
    outline = Color(0xFF8F909E),
    outlineVariant = Color(0xFF444653),
    surfaceContainerLowest = Color(0xFF0C0E14),
    surfaceContainerLow = Color(0xFF191C24),
    surfaceContainer = Color(0xFF1D2029),
    surfaceContainerHigh = Color(0xFF272B35),
    surfaceContainerHighest = Color(0xFF323642)
)

@Immutable
data class TonalAccent(
    val container: Color,
    val onContainer: Color,
    val accent: Color
)

@Immutable
data class BattleSemanticColors(
    val guaranteedKo: TonalAccent,
    val rollKo: TonalAccent,
    val twoHitKo: TonalAccent,
    val safeSurvive: TonalAccent,
    val hpHigh: TonalAccent,
    val hpMidSitrus: TonalAccent,
    val hpLowDanger: TonalAccent,
    val recoveryEvent: TonalAccent,
    val fixedDamageEvent: TonalAccent,
    val boundaryWarning: TonalAccent
)

val LightBattleSemanticColors = BattleSemanticColors(
    guaranteedKo = TonalAccent(
        container = Color(0xFFFFDAD6),
        onContainer = Color(0xFF410002),
        accent = Color(0xFFBA1A1A)
    ),
    rollKo = TonalAccent(
        container = Color(0xFFFFE0B2),
        onContainer = Color(0xFF3E2000),
        accent = Color(0xFFC76B00)
    ),
    twoHitKo = TonalAccent(
        container = Color(0xFFDCE1FF),
        onContainer = Color(0xFF001552),
        accent = Color(0xFF3555C8)
    ),
    safeSurvive = TonalAccent(
        container = Color(0xFFE1E0EC),
        onContainer = Color(0xFF1A1B23),
        accent = Color(0xFF5B5D6B)
    ),
    hpHigh = TonalAccent(
        container = Color(0xFFD3F5DE),
        onContainer = Color(0xFF002110),
        accent = Color(0xFF1B874B)
    ),
    hpMidSitrus = TonalAccent(
        container = Color(0xFFFFF0C2),
        onContainer = Color(0xFF2B1F00),
        accent = Color(0xFFB58100)
    ),
    hpLowDanger = TonalAccent(
        container = Color(0xFFFFDAD6),
        onContainer = Color(0xFF410002),
        accent = Color(0xFFC62828)
    ),
    recoveryEvent = TonalAccent(
        container = Color(0xFFC8F3EA),
        onContainer = Color(0xFF00201C),
        accent = Color(0xFF00796B)
    ),
    fixedDamageEvent = TonalAccent(
        container = Color(0xFFF3DCFF),
        onContainer = Color(0xFF300049),
        accent = Color(0xFF8338B0)
    ),
    boundaryWarning = TonalAccent(
        container = Color(0xFFFFECC7),
        onContainer = Color(0xFF3D2500),
        accent = Color(0xFFB36200)
    )
)

val DarkBattleSemanticColors = BattleSemanticColors(
    guaranteedKo = TonalAccent(
        container = Color(0xFF93000A),
        onContainer = Color(0xFFFFDAD6),
        accent = Color(0xFFFFB4AB)
    ),
    rollKo = TonalAccent(
        container = Color(0xFF633B00),
        onContainer = Color(0xFFFFDCBC),
        accent = Color(0xFFFFB95C)
    ),
    twoHitKo = TonalAccent(
        container = Color(0xFF163B9E),
        onContainer = Color(0xFFDCE1FF),
        accent = Color(0xFFB5C4FF)
    ),
    safeSurvive = TonalAccent(
        container = Color(0xFF2C2F3A),
        onContainer = Color(0xFFE1E0EC),
        accent = Color(0xFFA7AAB8)
    ),
    hpHigh = TonalAccent(
        container = Color(0xFF00522A),
        onContainer = Color(0xFFB6F2C9),
        accent = Color(0xFF6DD595)
    ),
    hpMidSitrus = TonalAccent(
        container = Color(0xFF543E00),
        onContainer = Color(0xFFFFE08A),
        accent = Color(0xFFF2C14E)
    ),
    hpLowDanger = TonalAccent(
        container = Color(0xFF8C1D18),
        onContainer = Color(0xFFFFDAD6),
        accent = Color(0xFFF28B82)
    ),
    recoveryEvent = TonalAccent(
        container = Color(0xFF005046),
        onContainer = Color(0xFFA8EFE2),
        accent = Color(0xFF5FD4C3)
    ),
    fixedDamageEvent = TonalAccent(
        container = Color(0xFF5B1B83),
        onContainer = Color(0xFFF3DCFF),
        accent = Color(0xFFDFB4FF)
    ),
    boundaryWarning = TonalAccent(
        container = Color(0xFF593800),
        onContainer = Color(0xFFFFDFB0),
        accent = Color(0xFFFFB84D)
    )
)

/**
 * 18 Pokémon type visual key decoupled from domain enum name differences,
 * with helpers to resolve by enum name or Japanese name.
 */
enum class TypeVisualKey(val jpLabel: String, val shortLabel: String) {
    NORMAL("ノーマル", "ノ"),
    FIRE("ほのお", "炎"),
    WATER("みず", "水"),
    ELECTRIC("でんき", "電"),
    GRASS("くさ", "草"),
    ICE("こおり", "氷"),
    FIGHTING("かくとう", "格"),
    POISON("どく", "毒"),
    GROUND("じめん", "地"),
    FLYING("ひこう", "飛"),
    PSYCHIC("エスパー", "超"),
    BUG("むし", "虫"),
    ROCK("いわ", "岩"),
    GHOST("ゴースト", "霊"),
    DRAGON("ドラゴン", "竜"),
    DARK("あく", "悪"),
    STEEL("はがね", "鋼"),
    FAIRY("フェアリー", "妖");

    companion object {
        fun fromName(raw: String): TypeVisualKey =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.jpLabel == raw
            } ?: NORMAL
    }
}

@Immutable
data class PokemonTypeColorScheme(
    val palette: Map<TypeVisualKey, TonalAccent>
) {
    operator fun get(key: TypeVisualKey): TonalAccent =
        palette[key] ?: palette.getValue(TypeVisualKey.NORMAL)

    fun forName(name: String): TonalAccent = get(TypeVisualKey.fromName(name))
}

val LightPokemonTypeColors = PokemonTypeColorScheme(
    mapOf(
        TypeVisualKey.NORMAL to TonalAccent(Color(0xFFECECE6), Color(0xFF2B2B26), Color(0xFF7C7C70)),
        TypeVisualKey.FIRE to TonalAccent(Color(0xFFFFDBCE), Color(0xFF3B0B00), Color(0xFFD84315)),
        TypeVisualKey.WATER to TonalAccent(Color(0xFFD3E7FF), Color(0xFF001D36), Color(0xFF1565C0)),
        TypeVisualKey.ELECTRIC to TonalAccent(Color(0xFFFFF0B8), Color(0xFF281E00), Color(0xFFC69200)),
        TypeVisualKey.GRASS to TonalAccent(Color(0xFFD2F4D3), Color(0xFF002205), Color(0xFF2E7D32)),
        TypeVisualKey.ICE to TonalAccent(Color(0xFFCCF5FA), Color(0xFF002024), Color(0xFF00838F)),
        TypeVisualKey.FIGHTING to TonalAccent(Color(0xFFFFDAD5), Color(0xFF3E0403), Color(0xFFB72B24)),
        TypeVisualKey.POISON to TonalAccent(Color(0xFFF4D9FF), Color(0xFF31004B), Color(0xFF8E24AA)),
        TypeVisualKey.GROUND to TonalAccent(Color(0xFFF7E3C6), Color(0xFF2C1900), Color(0xFF9E6324)),
        TypeVisualKey.FLYING to TonalAccent(Color(0xFFDDE4FF), Color(0xFF0A1A4F), Color(0xFF4E6CEF)),
        TypeVisualKey.PSYCHIC to TonalAccent(Color(0xFFFFD8E8), Color(0xFF3D0020), Color(0xFFC2185B)),
        TypeVisualKey.BUG to TonalAccent(Color(0xFFE8F1C2), Color(0xFF1D2400), Color(0xFF6F8700)),
        TypeVisualKey.ROCK to TonalAccent(Color(0xFFEFE4D0), Color(0xFF291D0A), Color(0xFF8A6E43)),
        TypeVisualKey.GHOST to TonalAccent(Color(0xFFE6DDFF), Color(0xFF1F0B4E), Color(0xFF5E35B1)),
        TypeVisualKey.DRAGON to TonalAccent(Color(0xFFD9DEFF), Color(0xFF081154), Color(0xFF3949AB)),
        TypeVisualKey.DARK to TonalAccent(Color(0xFFE2DFE6), Color(0xFF1D1B22), Color(0xFF4E4A59)),
        TypeVisualKey.STEEL to TonalAccent(Color(0xFFDCE7EE), Color(0xFF0F2029), Color(0xFF546E7A)),
        TypeVisualKey.FAIRY to TonalAccent(Color(0xFFFFDCEE), Color(0xFF3A0023), Color(0xFFD14D8B))
    )
)

val DarkPokemonTypeColors = PokemonTypeColorScheme(
    mapOf(
        TypeVisualKey.NORMAL to TonalAccent(Color(0xFF3A3A34), Color(0xFFE5E5DF), Color(0xFFB8B8AC)),
        TypeVisualKey.FIRE to TonalAccent(Color(0xFF7A1D06), Color(0xFFFFDBCE), Color(0xFFFF8A65)),
        TypeVisualKey.WATER to TonalAccent(Color(0xFF004880), Color(0xFFD3E7FF), Color(0xFF79B8FF)),
        TypeVisualKey.ELECTRIC to TonalAccent(Color(0xFF574200), Color(0xFFFFF0B8), Color(0xFFFFD54F)),
        TypeVisualKey.GRASS to TonalAccent(Color(0xFF125118), Color(0xFFD2F4D3), Color(0xFF81C784)),
        TypeVisualKey.ICE to TonalAccent(Color(0xFF004F58), Color(0xFFCCF5FA), Color(0xFF6CE1ED)),
        TypeVisualKey.FIGHTING to TonalAccent(Color(0xFF7D1813), Color(0xFFFFDAD5), Color(0xFFF28B82)),
        TypeVisualKey.POISON to TonalAccent(Color(0xFF5F1378), Color(0xFFF4D9FF), Color(0xFFD896F2)),
        TypeVisualKey.GROUND to TonalAccent(Color(0xFF5A3912), Color(0xFFF7E3C6), Color(0xFFE0B078)),
        TypeVisualKey.FLYING to TonalAccent(Color(0xFF233B8F), Color(0xFFDDE4FF), Color(0xFFA7BAFF)),
        TypeVisualKey.PSYCHIC to TonalAccent(Color(0xFF7A1243), Color(0xFFFFD8E8), Color(0xFFFF8EB8)),
        TypeVisualKey.BUG to TonalAccent(Color(0xFF425200), Color(0xFFE8F1C2), Color(0xFFC2DA66)),
        TypeVisualKey.ROCK to TonalAccent(Color(0xFF4E3F27), Color(0xFFEFE4D0), Color(0xFFC9B28B)),
        TypeVisualKey.GHOST to TonalAccent(Color(0xFF3F2082), Color(0xFFE6DDFF), Color(0xFFBFA8FF)),
        TypeVisualKey.DRAGON to TonalAccent(Color(0xFF212D82), Color(0xFFD9DEFF), Color(0xFF9FA8FF)),
        TypeVisualKey.DARK to TonalAccent(Color(0xFF35323D), Color(0xFFE2DFE6), Color(0xFFB5AFC4)),
        TypeVisualKey.STEEL to TonalAccent(Color(0xFF334752), Color(0xFFDCE7EE), Color(0xFF9FB8C7)),
        TypeVisualKey.FAIRY to TonalAccent(Color(0xFF791C50), Color(0xFFFFDCEE), Color(0xFFFFA6D1))
    )
)

val LocalBattleSemanticColors = staticCompositionLocalOf { LightBattleSemanticColors }
val LocalTypeColorScheme = staticCompositionLocalOf { LightPokemonTypeColors }

@Immutable
data class SectionCardTone(
    val cardContainer: Color,
    val headerContainer: Color,
    val headerOnContainer: Color,
    val accent: Color,
    val border: Color
)

@Immutable
data class SectionToneScheme(
    val attack: SectionCardTone,
    val defense: SectionCardTone,
    val field: SectionCardTone
)

val LightSectionTones = SectionToneScheme(
    attack = SectionCardTone(
        cardContainer = Color(0xFFFFF3F1),
        headerContainer = Color(0xFFFFDAD4),
        headerOnContainer = Color(0xFF4A0A0C),
        accent = Color(0xFFC43B32),
        border = Color(0xFFF2BCB5)
    ),
    defense = SectionCardTone(
        cardContainer = Color(0xFFF0F5FF),
        headerContainer = Color(0xFFD5E5FF),
        headerOnContainer = Color(0xFF001C3B),
        accent = Color(0xFF2359B8),
        border = Color(0xFFB3CBF2)
    ),
    field = SectionCardTone(
        cardContainer = Color(0xFFEFF8F2),
        headerContainer = Color(0xFFCEEFDA),
        headerOnContainer = Color(0xFF00210E),
        accent = Color(0xFF1F7A48),
        border = Color(0xFFA7D9B9)
    )
)

val DarkSectionTones = SectionToneScheme(
    attack = SectionCardTone(
        cardContainer = Color(0xFF271A1B),
        headerContainer = Color(0xFF5D2327),
        headerOnContainer = Color(0xFFFFDAD4),
        accent = Color(0xFFFFB4A9),
        border = Color(0xFF6B3236)
    ),
    defense = SectionCardTone(
        cardContainer = Color(0xFF152030),
        headerContainer = Color(0xFF1D3B6B),
        headerOnContainer = Color(0xFFD5E5FF),
        accent = Color(0xFFA3C6FF),
        border = Color(0xFF2E4D7D)
    ),
    field = SectionCardTone(
        cardContainer = Color(0xFF15241C),
        headerContainer = Color(0xFF1B4A31),
        headerOnContainer = Color(0xFFCEEFDA),
        accent = Color(0xFF87DAA8),
        border = Color(0xFF2C5C42)
    )
)

val LocalSectionToneScheme = staticCompositionLocalOf { LightSectionTones }
