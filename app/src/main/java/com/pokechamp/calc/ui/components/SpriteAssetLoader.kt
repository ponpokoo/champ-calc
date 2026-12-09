package com.pokechamp.calc.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

/**
 * Offline sprite loader backed by `AssetManager`, `BitmapFactory`, and an in-memory `LruCache`.
 * All asset decoding runs on `Dispatchers.IO` so the main UI thread never performs disk I/O.
 */
object SpriteAssetCache {
    private const val CACHE_SIZE_KB = 12 * 1024

    private val bitmapCache = object : LruCache<String, ImageBitmap>(CACHE_SIZE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
        }
    }

    private val missingPaths: MutableSet<String> = Collections.synchronizedSet(HashSet())

    fun getCached(path: String): ImageBitmap? = bitmapCache.get(path)

    fun isKnownMissing(path: String): Boolean = missingPaths.contains(path)

    suspend fun loadAssetBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache.get(assetPath)?.let { return it }
        if (missingPaths.contains(assetPath)) return null

        return withContext(Dispatchers.IO) {
            bitmapCache.get(assetPath)?.let { return@withContext it }
            if (missingPaths.contains(assetPath)) return@withContext null

            val decoded = runCatching {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()

            if (decoded != null) {
                bitmapCache.put(assetPath, decoded)
            } else {
                missingPaths.add(assetPath)
            }
            decoded
        }
    }

    suspend fun loadPokemonBitmap(context: Context, species: PokemonSpecies): ImageBitmap? {
        val primaryPath = "sprites/pokemon/${species.id}.png"
        loadAssetBitmap(context, primaryPath)?.let { return it }
        if (species.baseSpeciesId.isNotBlank() && species.baseSpeciesId != species.id) {
            val basePath = "sprites/pokemon/${species.baseSpeciesId}.png"
            loadAssetBitmap(context, basePath)?.let { return it }
        }
        return null
    }

    suspend fun loadItemBitmap(context: Context, itemId: String): ImageBitmap? {
        if (itemId.isBlank()) return null
        return loadAssetBitmap(context, "sprites/items/$itemId.png")
    }
}

/**
 * Refined Pokémon sprite icon inside a calm soft-squircle frame (`RoundedCornerShape(12.dp)`)
 * with subtle low-saturation type-tinted surface so the Pokémon artwork stands out cleanly.
 * Mega Evolved forms show a restrained 1.5dp accent ring and a compact bottom-end `M` badge.
 */
@Composable
fun PokemonSpriteIcon(
    species: PokemonSpecies,
    isMegaEvolved: Boolean = species.isMega,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primaryPath = "sprites/pokemon/${species.id}.png"
    val basePath = "sprites/pokemon/${species.baseSpeciesId}.png"
    val initialCached = SpriteAssetCache.getCached(primaryPath)
        ?: SpriteAssetCache.getCached(basePath)

    val bitmap by produceState<ImageBitmap?>(
        initialValue = initialCached,
        key1 = species.id,
        key2 = species.baseSpeciesId
    ) {
        value = SpriteAssetCache.loadPokemonBitmap(context, species)
    }

    val loaded = bitmap
    if (loaded == null) {
        PokemonTypeEmblem(
            pokemonName = species.nameJa,
            primaryType = species.primaryType.toVisualKey(),
            secondaryType = species.secondaryType?.toVisualKey(),
            isMegaEvolved = isMegaEvolved,
            size = size,
            modifier = modifier
        )
        return
    }

    val typeColors = LocalTypeColorScheme.current
    val primaryPalette = typeColors[species.primaryType.toVisualKey()]
    val secondaryPalette = species.secondaryType?.let { typeColors[it.toVisualKey()] }

    val frameShape = RoundedCornerShape(12.dp)
    val baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val tintBrush = if (secondaryPalette != null) {
        Brush.linearGradient(
            colors = listOf(
                primaryPalette.container.copy(alpha = 0.32f),
                secondaryPalette.container.copy(alpha = 0.32f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                primaryPalette.container.copy(alpha = 0.30f),
                primaryPalette.container.copy(alpha = 0.30f)
            )
        )
    }

    val borderColor = if (isMegaEvolved) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }
    val borderWidth = if (isMegaEvolved) 1.5.dp else 0.8.dp

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(frameShape)
                .background(baseSurface)
                .background(tintBrush)
                .border(
                    width = borderWidth,
                    color = borderColor,
                    shape = frameShape
                )
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = loaded,
                contentDescription = species.nameJa,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isMegaEvolved) {
            val badgeSize = (size.value * 0.32f).coerceIn(13f, 16f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary)
                    .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "M",
                    color = MaterialTheme.colorScheme.onTertiary,
                    fontWeight = FontWeight.Black,
                    fontSize = (badgeSize.value * 0.56f).sp,
                    lineHeight = (badgeSize.value * 0.56f).sp
                )
            }
        }
    }
}

/**
 * Offline item sprite icon (`sprites/items/${itemId}.png`) with category-based Material Symbol fallback.
 */
@Composable
fun ItemSpriteIcon(
    itemId: String?,
    category: ItemCategory? = null,
    size: Dp = 24.dp,
    tintFallback: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val path = itemId?.takeIf { it.isNotBlank() }?.let { "sprites/items/$it.png" }
    val initialCached = path?.let { SpriteAssetCache.getCached(it) }

    val bitmap by produceState<ImageBitmap?>(
        initialValue = initialCached,
        key1 = itemId
    ) {
        value = if (itemId.isNullOrBlank()) null else SpriteAssetCache.loadItemBitmap(context, itemId)
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = itemId,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.Medium,
            modifier = modifier.size(size)
        )
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(fallbackItemDrawable(category)),
                contentDescription = null,
                tint = tintFallback,
                modifier = Modifier.size((size.value * 0.78f).dp)
            )
        }
    }
}

fun fixedEventItemId(type: FixedEventType): String? = when (type) {
    FixedEventType.SITRUS_BERRY -> "sitrus_berry"
    FixedEventType.LEFTOVERS -> "leftovers"
    FixedEventType.BLACK_SLUDGE -> "black_sludge"
    FixedEventType.ROCKY_HELMET -> "rocky_helmet"
    FixedEventType.LIFE_ORB_RECOIL -> "life_orb"
    else -> null
}

@DrawableRes
private fun fallbackItemDrawable(category: ItemCategory?): Int = when (category) {
    ItemCategory.POWER_BOOST -> R.drawable.ic_local_fire_department
    ItemCategory.STAT_BOOST -> R.drawable.ic_bolt
    ItemCategory.SURVIVAL_BERRY -> R.drawable.ic_healing
    ItemCategory.TYPE_RESIST_BERRY -> R.drawable.ic_shield
    ItemCategory.FIXED_EVENT -> R.drawable.ic_warning
    ItemCategory.MEGA_STONE -> R.drawable.ic_auto_awesome
    ItemCategory.UTILITY, null -> R.drawable.ic_tune
}
