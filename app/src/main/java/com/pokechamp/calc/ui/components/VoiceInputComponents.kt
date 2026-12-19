package com.pokechamp.calc.ui.components

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.calc.CalcScreenCallbacks
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.VoiceTarget
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.SectionToneScheme
import com.pokechamp.calc.ui.theme.TypeVisualKey
import com.pokechamp.calc.ui.theme.toVisualKey
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
internal fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

@Immutable
internal data class VoiceStageOneSlots(
    val attacker: PokemonSpecies?,
    val attackerSide: BattleSide?,
    val attackerLabels: List<String>,
    val move: MoveData?,
    val defender: PokemonSpecies?,
    val defenderSide: BattleSide?,
    val defenderLabels: List<String>,
    val fieldChips: List<VoiceFieldChipData>
)

@Immutable
internal data class VoiceStageOneActions(
    val onPickAttacker: () -> Unit,
    val onPickMove: () -> Unit,
    val onPickDefender: () -> Unit
)

@Immutable
internal data class VoiceFieldChipData(
    val label: String,
    val typeDot: TypeVisualKey? = null
)

/**
 * Editorial Hero Result Card shown in Stage 2 (Result + Follow-up view).
 * Features subtle verdict tint, oversized tabular damage numbers, spring-animated HP gauge,
 * and gentle preview indicator before final confirmation.
 */
@Composable
internal fun VoiceHeroResultCard(
    result: DamageResult?,
    isPreview: Boolean,
    canOpenDetail: Boolean,
    reduceMotion: Boolean,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalBattleSemanticColors.current
    val koTone = when {
        result == null -> semantics.safeSurvive
        result.koVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
        result.koVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
        result.hitsToKoMax <= 2 -> semantics.twoHitKo
        else -> semantics.safeSurvive
    }
    val effectSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec<Color>() else ExpressiveMotion.fastEffects()
    val barColor by animateColorAsState(
        targetValue = koTone.accent,
        animationSpec = effectSpec,
        label = "voiceHeroBarColor"
    )
    val badgeBg by animateColorAsState(
        targetValue = koTone.container,
        animationSpec = effectSpec,
        label = "voiceHeroBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = koTone.onContainer,
        animationSpec = effectSpec,
        label = "voiceHeroBadgeFg"
    )
    val borderColor by animateColorAsState(
        targetValue = koTone.accent.copy(alpha = if (isPreview) 0.28f else 0.42f),
        animationSpec = effectSpec,
        label = "voiceHeroBorder"
    )

    val maxHpF = (result?.defenderMaxHp ?: 1).coerceAtLeast(1).toFloat()
    val startHp = result?.defenderStartHpRange?.maxHp ?: 0
    val targetMaxFrac = result?.let {
        val remaining = it.remainingHpRange?.last ?: (startHp - it.minDamage)
        (remaining / maxHpF).coerceIn(0f, 1f)
    } ?: 1f
    val targetMinFrac = result?.let {
        val remaining = it.remainingHpRange?.first ?: (startHp - it.maxDamage)
        (remaining / maxHpF).coerceIn(0f, 1f)
    } ?: 1f

    val hpAnimSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec<Float>() else ExpressiveMotion.defaultSpatial()
    val remMaxFrac by animateFloatAsState(
        targetValue = targetMaxFrac,
        animationSpec = hpAnimSpec,
        label = "voiceHeroHpMax"
    )
    val remMinFrac by animateFloatAsState(
        targetValue = targetMinFrac,
        animationSpec = hpAnimSpec,
        label = "voiceHeroHpMin"
    )

    val shortVerdict = result?.koSummaryJa ?: "—"
    val shape = RoundedCornerShape(22.dp)
    val surfaceBase = MaterialTheme.colorScheme.surfaceContainerLowest

    Surface(
        shape = shape,
        color = surfaceBase,
        tonalElevation = 1.dp,
        shadowElevation = if (isPreview) 0.dp else 2.dp,
        border = BorderStroke(1.1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = canOpenDetail, onClick = onOpenDetail)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            barColor.copy(alpha = 0.07f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutoShrinkSingleLineText(
                    text = if (result != null) "${result.minDamage}〜${result.maxDamage}" else "—",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 30.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Black,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                    minFontSize = 20.sp,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = badgeBg,
                    contentColor = badgeFg,
                    border = BorderStroke(0.9.dp, barColor.copy(alpha = 0.35f))
                ) {
                    AutoShrinkSingleLineText(
                        text = shortVerdict,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = badgeFg,
                        fontWeight = FontWeight.ExtraBold,
                        minFontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            // Dual-tone remaining HP bar with spring animation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (remMaxFrac > 0.002f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(remMaxFrac.coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(barColor.copy(alpha = 0.36f))
                    )
                }
                if (remMinFrac > 0.002f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(remMinFrac.coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (result != null) {
                        String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", result.minPercent, result.maxPercent)
                    } else {
                        "0.0% 〜 0.0%"
                    },
                    style = ExpressiveTextStyles.statNumeric.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPreview) {
                        VoicePreviewBadge(reduceMotion = reduceMotion)
                    } else if (canOpenDetail) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "詳細",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoicePreviewBadge(reduceMotion: Boolean) {
    val dotAlpha = if (!reduceMotion) {
        val transition = rememberInfiniteTransition(label = "voicePreviewDot")
        val value by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "voicePreviewDotAlpha"
        )
        value
    } else {
        1f
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSecondaryContainer)
            )
            Text(
                text = "仮計算",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/**
 * Stage 1 focused vertical 3-step cards (Attacker -> Move -> Defender) matching spoken order.
 * Eliminates duplicate slot summaries and keeps breathing room while listening.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceStageOneFocusStack(
    slots: VoiceStageOneSlots,
    actions: VoiceStageOneActions,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val sectionTones = LocalSectionToneScheme.current
    val filledCount = listOfNotNull(slots.attacker, slots.move, slots.defender).size
    val activeStep = when {
        slots.attacker == null -> 0
        slots.move == null -> 1
        slots.defender == null -> 2
        else -> -1
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoShrinkSingleLineText(
                text = "攻撃・技・防御をまとめて話す",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = "$filledCount / 3",
                    maxLines = 1,
                    style = ExpressiveTextStyles.microNumeric.copy(fontSize = 12.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        VoiceStageOnePokemonCard(
            roleLabel = "攻撃",
            placeholder = "例: ガブリアス A182",
            tone = sectionTones.attack,
            iconRes = R.drawable.ic_swords,
            species = slots.attacker,
            side = slots.attackerSide,
            labels = slots.attackerLabels,
            isFocused = activeStep == 0,
            reduceMotion = reduceMotion,
            onClick = actions.onPickAttacker
        )

        VoiceStageOneMoveCard(
            move = slots.move,
            isFocused = activeStep == 1,
            reduceMotion = reduceMotion,
            onClick = actions.onPickMove
        )

        VoiceStageOnePokemonCard(
            roleLabel = "防御",
            placeholder = "例: アシレーヌ H32",
            tone = sectionTones.defense,
            iconRes = R.drawable.ic_shield,
            species = slots.defender,
            side = slots.defenderSide,
            labels = slots.defenderLabels,
            isFocused = activeStep == 2,
            reduceMotion = reduceMotion,
            onClick = actions.onPickDefender
        )

        AnimatedVisibility(
            visible = slots.fieldChips.isNotEmpty(),
            enter = if (reduceMotion) fadeIn(ExpressiveMotion.reducedMotionSpec())
            else fadeIn(ExpressiveMotion.fastEffects()) + expandVertically(ExpressiveMotion.expandVerticalSpec()),
            exit = fadeOut(ExpressiveMotion.reducedMotionSpec()) + shrinkVertically()
        ) {
            VoiceStageOneFieldStrip(chips = slots.fieldChips)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceStageOnePokemonCard(
    roleLabel: String,
    placeholder: String,
    tone: SectionCardTone,
    iconRes: Int,
    species: PokemonSpecies?,
    side: BattleSide?,
    labels: List<String>,
    isFocused: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val filled = species != null
    val colorSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec<Color>() else ExpressiveMotion.fastEffects()
    val containerColor by animateColorAsState(
        targetValue = when {
            filled -> tone.cardContainer
            isFocused -> MaterialTheme.colorScheme.surfaceContainerLowest
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = colorSpec,
        label = "stageOneCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            filled -> tone.border
            isFocused -> tone.accent.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        },
        animationSpec = colorSpec,
        label = "stageOneCardBorder"
    )
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = containerColor,
        tonalElevation = if (filled || isFocused) 1.dp else 0.dp,
        border = BorderStroke(if (isFocused && !filled) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (filled) MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
                            else if (isFocused) tone.headerContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (species != null) {
                        PokemonSpriteIcon(
                            species = species,
                            isMegaEvolved = side?.gimmick is GimmickState.MegaEvolved || species.isMega,
                            size = 40.dp
                        )
                    } else {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (isFocused) tone.headerOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (filled || isFocused) tone.headerOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (species != null) {
                        AdaptivePokemonNameText(
                            nameJa = species.nameJa,
                            isMega = species.isMega,
                            primaryStyle = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            secondaryStyle = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                lineHeight = 15.sp
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isFocused) 0.85f else 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (filled) {
                    Surface(
                        shape = CircleShape,
                        color = tone.accent
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = "${roleLabel}入力済み",
                            tint = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(14.dp)
                        )
                    }
                } else {
                    Text(
                        text = "必須",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isFocused) tone.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            AnimatedVisibility(
                visible = labels.isNotEmpty(),
                enter = if (reduceMotion) fadeIn(ExpressiveMotion.reducedMotionSpec())
                else fadeIn(ExpressiveMotion.fastEffects()) + expandVertically(ExpressiveMotion.expandVerticalSpec()),
                exit = fadeOut(ExpressiveMotion.reducedMotionSpec()) + shrinkVertically()
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    labels.forEach { label ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(0.7.dp, tone.border.copy(alpha = 0.75f))
                        ) {
                            Text(
                                text = label,
                                style = ExpressiveTextStyles.microNumeric.copy(fontSize = 12.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceStageOneMoveCard(
    move: MoveData?,
    isFocused: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val sectionTones = LocalSectionToneScheme.current
    val filled = move != null
    val colorSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec<Color>() else ExpressiveMotion.fastEffects()
    val containerColor by animateColorAsState(
        targetValue = when {
            filled -> MaterialTheme.colorScheme.surfaceContainerLowest
            isFocused -> MaterialTheme.colorScheme.surfaceContainerLowest
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = colorSpec,
        label = "stageOneMoveBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            filled -> sectionTones.attack.border
            isFocused -> sectionTones.attack.accent.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        },
        animationSpec = colorSpec,
        label = "stageOneMoveBorder"
    )
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = containerColor,
        tonalElevation = if (filled || isFocused) 1.dp else 0.dp,
        border = BorderStroke(if (isFocused && !filled) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (filled || isFocused) sectionTones.attack.headerContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bolt),
                    contentDescription = null,
                    tint = if (filled || isFocused) sectionTones.attack.headerOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }

            if (move != null) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TypePillBadge(type = move.type.toVisualKey(), compact = false)
                        Text(
                            text = "${move.category.labelJa}・威力 ${move.basePower}",
                            style = ExpressiveTextStyles.microNumeric.copy(fontSize = 11.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    AutoShrinkSingleLineText(
                        text = move.nameJa,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        minFontSize = 13.sp
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = sectionTones.attack.accent
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = "技入力済み",
                        tint = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "技",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isFocused) sectionTones.attack.headerOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "例: じしん",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isFocused) 0.85f else 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "必須",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isFocused) sectionTones.attack.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceStageOneFieldStrip(chips: List<VoiceFieldChipData>) {
    val typeColors = LocalTypeColorScheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_landscape),
                contentDescription = "場の条件",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                chips.forEach { chip ->
                    VoiceNeutralFieldChip(chip = chip, typeDotColor = chip.typeDot?.let { typeColors[it].accent })
                }
            }
        }
    }
}

/**
 * Single-line compact matchup summary shown at the top while keyboard / candidate editing is active.
 */
@Composable
internal fun VoiceCompactEditSummaryBar(
    attacker: PokemonSpecies?,
    move: MoveData?,
    defender: PokemonSpecies?,
    result: DamageResult?,
    inputTarget: VoiceTarget?,
    modifier: Modifier = Modifier
) {
    val sectionTones = LocalSectionToneScheme.current
    val semantics = LocalBattleSemanticColors.current
    val koTone = when {
        result == null -> semantics.safeSurvive
        result.koVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
        result.koVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
        result.hitsToKoMax <= 2 -> semantics.twoHitKo
        else -> semantics.safeSurvive
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (attacker != null) {
                PokemonSpriteIcon(species = attacker, isMegaEvolved = attacker.isMega, size = 24.dp)
            }
            val matchupText = buildString {
                append(attacker?.nameJa ?: "攻撃")
                append("・")
                append(move?.nameJa ?: "技")
                append(" → ")
                append(defender?.nameJa ?: "防御")
            }
            AutoShrinkSingleLineText(
                text = matchupText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                minFontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            if (defender != null) {
                PokemonSpriteIcon(species = defender, isMegaEvolved = defender.isMega, size = 24.dp)
            }
            if (result != null) {
                Surface(
                    shape = CircleShape,
                    color = koTone.container
                ) {
                    Text(
                        text = "${result.minDamage}〜${result.maxDamage}",
                        style = ExpressiveTextStyles.microNumeric.copy(fontSize = 11.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = koTone.onContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            } else if (inputTarget != null) {
                val targetBg = when (inputTarget) {
                    VoiceTarget.ATTACK -> sectionTones.attack.headerContainer
                    VoiceTarget.DEFENSE -> sectionTones.defense.headerContainer
                    VoiceTarget.FIELD -> MaterialTheme.colorScheme.surfaceContainerHighest
                }
                val targetFg = when (inputTarget) {
                    VoiceTarget.ATTACK -> sectionTones.attack.headerOnContainer
                    VoiceTarget.DEFENSE -> sectionTones.defense.headerOnContainer
                    VoiceTarget.FIELD -> MaterialTheme.colorScheme.onSurface
                }
                Surface(shape = CircleShape, color = targetBg) {
                    Text(
                        text = inputTarget.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = targetFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * 2-column side summary card shown in Stage 2 (Result + Follow-up view).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceSideMiniCard(
    roleLabel: String,
    tone: SectionCardTone,
    species: PokemonSpecies?,
    side: BattleSide?,
    labels: List<String>,
    highlighted: Boolean,
    reduceMotion: Boolean,
    onPickSpecies: () -> Unit,
    onEditConditions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) tone.accent else tone.border,
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastEffects(),
        label = "voiceSideCardBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (highlighted) 1.8.dp else 1.dp,
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastSpatial(),
        label = "voiceSideCardBorderWidth"
    )
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = tone.cardContainer,
        border = BorderStroke(width = borderWidth, color = borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPickSpecies),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (species != null) {
                    PokemonSpriteIcon(
                        species = species,
                        isMegaEvolved = side?.gimmick is GimmickState.MegaEvolved || species.isMega,
                        size = 42.dp
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = tone.accent
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.surface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                    if (species != null) {
                        AdaptivePokemonNameText(
                            nameJa = species.nameJa,
                            isMega = species.isMega,
                            primaryStyle = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.5.sp,
                                lineHeight = 18.sp
                            ),
                            secondaryStyle = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "ポケモンを選択",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tone.headerOnContainer.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (labels.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onEditConditions)
                        .padding(vertical = 2.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        labels.forEach { label ->
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(0.7.dp, tone.border.copy(alpha = 0.7f))
                            ) {
                                Text(
                                    text = label,
                                    style = ExpressiveTextStyles.microNumeric.copy(
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun VoiceMoveBar(
    move: MoveData?,
    finalPower: Int?,
    effectiveType: TypeVisualKey?,
    highlighted: Boolean,
    reduceMotion: Boolean,
    onPickMove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sectionTones = LocalSectionToneScheme.current
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) sectionTones.attack.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastEffects(),
        label = "voiceMoveBarBorder"
    )
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(width = if (highlighted) 1.6.dp else 1.dp, color = borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(onClick = onPickMove)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (move != null) {
                TypePillBadge(
                    type = effectiveType ?: move.type.toVisualKey(),
                    compact = false
                )
                AutoShrinkSingleLineText(
                    text = move.nameJa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    minFontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${move.category.labelJa}・威力 ${finalPower ?: move.basePower}",
                    style = ExpressiveTextStyles.microNumeric.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                Text(
                    text = "技",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "技を選択",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "必須",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = sectionTones.attack.headerOnContainer
                )
            }
        }
    }
}

@Composable
private fun VoiceNeutralFieldChip(
    chip: VoiceFieldChipData,
    typeDotColor: Color?
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (typeDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(typeDotColor)
                )
            }
            Text(
                text = chip.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Collapsible quick condition bar for Stage 2.
 * Shows active field chips + "条件を調整" trigger on a slim single row by default,
 * expanding into quick battle condition toggles with spring motion on tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceCollapsibleConditionBar(
    state: CalcUiState,
    calcCallbacks: CalcScreenCallbacks?,
    chips: List<VoiceFieldChipData>,
    highlighted: Boolean,
    reduceMotion: Boolean,
    onEditField: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val typeColors = LocalTypeColorScheme.current
    val borderColor by animateColorAsState(
        targetValue = if (highlighted || expanded) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastEffects(),
        label = "voiceConditionBarBorder"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastSpatial(),
        label = "voiceConditionChevron"
    )
    val shape = RoundedCornerShape(16.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(width = if (highlighted) 1.5.dp else 0.9.dp, color = borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .clickable {
                        if (calcCallbacks != null) expanded = !expanded else onEditField()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_landscape),
                    contentDescription = "場の条件",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                if (chips.isEmpty()) {
                    Text(
                        text = "場の条件なし",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        chips.forEach { chip ->
                            VoiceNeutralFieldChip(
                                chip = chip,
                                typeDotColor = chip.typeDot?.let { typeColors[it].accent }
                            )
                        }
                    }
                }
                if (calcCallbacks != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (expanded) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tune),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (expanded) "閉じる" else "条件を調整",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(15.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }
            }

            if (calcCallbacks != null) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (reduceMotion) fadeIn(ExpressiveMotion.reducedMotionSpec())
                    else expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
                    exit = if (reduceMotion) fadeOut(ExpressiveMotion.reducedMotionSpec())
                    else shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects())
                ) {
                    VoiceQuickConditionToggles(
                        state = state,
                        calcCallbacks = calcCallbacks,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                    )
                }
            }
        }
    }
}

private enum class QuickToggleTone { ATTACK, DEFENSE, FIELD }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceQuickConditionToggles(
    state: CalcUiState,
    calcCallbacks: CalcScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val sectionTones = LocalSectionToneScheme.current
    val typeColors = LocalTypeColorScheme.current
    val field = state.field
    val isBurned = state.attacker?.status == StatusCondition.BURN
    val hasStealthRock = state.singleFixedSteps.any {
        it is TimelineStep.FixedEvent && it.enabled && it.eventType == FixedEventType.STEALTH_ROCK
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            VoiceQuickToggleChip(
                label = "急所",
                selected = field.isCriticalHit,
                tone = QuickToggleTone.ATTACK,
                sectionTones = sectionTones,
                onClick = calcCallbacks::onToggleCriticalHit
            )
            VoiceQuickToggleChip(
                label = "やけど",
                selected = isBurned,
                tone = QuickToggleTone.ATTACK,
                sectionTones = sectionTones,
                onClick = calcCallbacks::onToggleAttackerBurn
            )
            VoiceQuickToggleChip(
                label = "てだすけ",
                selected = field.attackerSide.helpingHand,
                tone = QuickToggleTone.ATTACK,
                sectionTones = sectionTones,
                onClick = calcCallbacks::onToggleHelpingHand
            )
            VoiceQuickToggleChip(
                label = "リフレクター",
                selected = field.defenderSide.reflect,
                tone = QuickToggleTone.DEFENSE,
                sectionTones = sectionTones,
                onClick = calcCallbacks::onToggleReflect
            )
            VoiceQuickToggleChip(
                label = "ひかりのかべ",
                selected = field.defenderSide.lightScreen,
                tone = QuickToggleTone.DEFENSE,
                sectionTones = sectionTones,
                onClick = calcCallbacks::onToggleLightScreen
            )
            VoiceQuickToggleChip(
                label = "オーロラベール",
                selected = field.defenderSide.auroraVeil,
                tone = QuickToggleTone.DEFENSE,
                sectionTones = sectionTones,
                onClick = calcCallbacks::onToggleAuroraVeil
            )
            VoiceQuickToggleChip(
                label = "ステロ",
                selected = hasStealthRock,
                tone = QuickToggleTone.FIELD,
                sectionTones = sectionTones,
                onClick = { calcCallbacks.onToggleSingleFixedEvent(FixedEventType.STEALTH_ROCK) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "天候",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(32.dp)
            )
            val weathers = listOf(
                Weather.RAIN to "あめ",
                Weather.SUN to "はれ",
                Weather.SANDSTORM to "すな",
                Weather.SNOW to "ゆき"
            )
            weathers.forEach { (weather, label) ->
                val selected = field.weather == weather
                val dotColor = weather.toVisualKey()?.let { typeColors[it].accent }
                VoiceEnvToggleChip(
                    label = label,
                    selected = selected,
                    dotColor = dotColor,
                    onClick = { calcCallbacks.onSelectWeather(weather) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "場",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(32.dp)
            )
            val terrains = listOf(
                Terrain.ELECTRIC to "エレキ",
                Terrain.GRASSY to "グラス",
                Terrain.PSYCHIC to "サイコ",
                Terrain.MISTY to "ミスト"
            )
            terrains.forEach { (terrain, label) ->
                val selected = field.terrain == terrain
                val dotColor = terrain.toVisualKey()?.let { typeColors[it].accent }
                VoiceEnvToggleChip(
                    label = label,
                    selected = selected,
                    dotColor = dotColor,
                    onClick = { calcCallbacks.onSelectTerrain(terrain) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun VoiceQuickToggleChip(
    label: String,
    selected: Boolean,
    tone: QuickToggleTone,
    sectionTones: SectionToneScheme,
    onClick: () -> Unit
) {
    val bg = when {
        !selected -> MaterialTheme.colorScheme.surfaceContainerLowest
        tone == QuickToggleTone.ATTACK -> sectionTones.attack.headerContainer
        tone == QuickToggleTone.DEFENSE -> sectionTones.defense.headerContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val fg = when {
        !selected -> MaterialTheme.colorScheme.onSurfaceVariant
        tone == QuickToggleTone.ATTACK -> sectionTones.attack.headerOnContainer
        tone == QuickToggleTone.DEFENSE -> sectionTones.defense.headerOnContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        !selected -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        tone == QuickToggleTone.ATTACK -> sectionTones.attack.accent.copy(alpha = 0.65f)
        tone == QuickToggleTone.DEFENSE -> sectionTones.defense.accent.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
    }
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = shape,
            color = bg,
            contentColor = fg,
            border = BorderStroke(if (selected) 1.2.dp else 0.8.dp, borderColor)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun VoiceEnvToggleChip(
    label: String,
    selected: Boolean,
    dotColor: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = shape,
            color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            border = BorderStroke(
                width = if (selected) 1.3.dp else 0.8.dp,
                color = if (selected) MaterialTheme.colorScheme.outline.copy(alpha = 0.85f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
            ) {
                if (dotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (selected) dotColor else dotColor.copy(alpha = 0.65f))
                    )
                }
                AutoShrinkSingleLineText(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                    minFontSize = 10.sp
                )
            }
        }
    }
}

/**
 * Sliding pill target selector (まとめて / 攻撃 / 防御 / 場) with spring indicator.
 */
@Composable
internal fun VoiceSlidingTargetSelector(
    selectedTarget: VoiceTarget?,
    reduceMotion: Boolean,
    onSelect: (VoiceTarget?) -> Unit,
    modifier: Modifier = Modifier
) {
    val sectionTones = LocalSectionToneScheme.current
    val options: List<Pair<VoiceTarget?, String>> = listOf(
        null to "まとめて",
        VoiceTarget.ATTACK to "攻撃",
        VoiceTarget.DEFENSE to "防御",
        VoiceTarget.FIELD to "場"
    )
    val selectedIndex = options.indexOfFirst { it.first == selectedTarget }.coerceAtLeast(0)
    val colorSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec<Color>() else ExpressiveMotion.fastEffects()
    val pillBg by animateColorAsState(
        targetValue = when (selectedTarget) {
            VoiceTarget.ATTACK -> sectionTones.attack.headerContainer
            VoiceTarget.DEFENSE -> sectionTones.defense.headerContainer
            VoiceTarget.FIELD -> MaterialTheme.colorScheme.surfaceContainerLowest
            null -> MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = colorSpec,
        label = "voiceTargetPillBg"
    )
    val pillBorder by animateColorAsState(
        targetValue = when (selectedTarget) {
            VoiceTarget.ATTACK -> sectionTones.attack.accent.copy(alpha = 0.55f)
            VoiceTarget.DEFENSE -> sectionTones.defense.accent.copy(alpha = 0.55f)
            VoiceTarget.FIELD -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        },
        animationSpec = colorSpec,
        label = "voiceTargetPillBorder"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val slotWidth = maxWidth / options.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastSpatial(),
                label = "voiceTargetPillOffset"
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEach { (target, label) ->
                    val selected = selectedTarget == target
                    val fg by animateColorAsState(
                        targetValue = when {
                            !selected -> MaterialTheme.colorScheme.onSurfaceVariant
                            target == VoiceTarget.ATTACK -> sectionTones.attack.headerOnContainer
                            target == VoiceTarget.DEFENSE -> sectionTones.defense.headerOnContainer
                            target == VoiceTarget.FIELD -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        animationSpec = colorSpec,
                        label = "voiceTargetLabelFg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(target) },
                        contentAlignment = Alignment.Center
                    ) {
                        AutoShrinkSingleLineText(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = fg,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            minFontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ultra-slim 3dp edge progress line placed along the top of the listening dock.
 * Displays remaining acceptance window without numeric clutter, or a subtle indeterminate sweep while starting/processing.
 */
@Composable
internal fun VoiceEdgeProgressLine(
    deadline: Long?,
    silenceRemaining: Float?,
    durationMs: Long,
    indeterminate: Boolean,
    accentColor: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    var fraction by remember(deadline, durationMs) { mutableFloatStateOf(1f) }
    LaunchedEffect(deadline, durationMs, indeterminate) {
        if (indeterminate || deadline == null || durationMs <= 0L) {
            fraction = 1f
            return@LaunchedEffect
        }
        do {
            val remaining = (deadline - SystemClock.elapsedRealtime()).coerceIn(0L, durationMs)
            fraction = remaining.toFloat() / durationMs.toFloat()
            delay(33L)
        } while (remaining > 0L)
    }

    val sweepProgress = if (indeterminate && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "voiceEdgeSweep")
        val value by transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voiceEdgeSweepProgress"
        )
        value
    } else {
        0f
    }

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
    ) {
        drawRoundRect(
            color = trackColor,
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
        if (indeterminate) {
            if (reduceMotion) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.55f),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
            } else {
                val segWidth = size.width * 0.34f
                val left = (sweepProgress * size.width).coerceIn(0f, size.width)
                val right = (sweepProgress * size.width + segWidth).coerceIn(0f, size.width)
                val w = (right - left).coerceAtLeast(0f)
                if (w > 0f) {
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.85f),
                        topLeft = Offset(left, 0f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
        } else if (deadline != null || silenceRemaining != null) {
            val w = size.width * (silenceRemaining ?: fraction).coerceIn(0f, 1f)
            if (w > 0f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(0f, 0f),
                    size = Size(w, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
            }
        }
    }
}

/**
 * Minimal voice-reactive 5-bar waveform driven by SpeechRecognizer onRmsChanged amplitude.
 */
@Composable
internal fun VoiceWaveformBars(
    audioLevel: Float,
    accentColor: Color,
    active: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val smoothedLevel by animateFloatAsState(
        targetValue = if (active) audioLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "voiceWaveLevel"
    )
    val phase = if (active && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "voiceWavePhase")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voiceWavePhaseValue"
        )
        value
    } else {
        0f
    }

    val barWeights = remember { listOf(0.58f, 0.88f, 1.0f, 0.84f, 0.56f) }
    val barPhases = remember { listOf(0.0f, 0.9f, 1.8f, 2.7f, 3.6f) }

    Canvas(
        modifier = modifier
            .width(34.dp)
            .height(22.dp)
            .semantics { contentDescription = if (active) "音声入力中" else "待機中" }
    ) {
        val count = barWeights.size
        val barWidth = 3.dp.toPx()
        val totalBarWidth = barWidth * count
        val gap = ((size.width - totalBarWidth) / (count - 1).coerceAtLeast(1)).coerceAtLeast(2.dp.toPx())
        val minH = 4.dp.toPx()
        val maxH = size.height

        for (i in 0 until count) {
            val h = if (!active || reduceMotion) {
                minH + (maxH - minH) * 0.28f * barWeights[i]
            } else {
                val wave = ((sin((phase + barPhases[i]).toDouble()) + 1.0) * 0.5).toFloat()
                val dynamicAmp = (0.18f + smoothedLevel * 0.82f) * barWeights[i]
                val barFrac = (0.15f + dynamicAmp * (0.45f + 0.55f * wave)).coerceIn(0.15f, 1f)
                minH + (maxH - minH) * barFrac
            }
            val left = i * (barWidth + gap)
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = accentColor.copy(alpha = if (active) 0.92f else 0.45f),
                topLeft = Offset(left, top),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Subtle voice-reactive ambient edge glow painted behind the listening dock.
 */
internal fun Modifier.voiceAmbientGlow(
    accentColor: Color,
    audioLevel: Float,
    active: Boolean,
    reduceMotion: Boolean
): Modifier = drawBehind {
    if (!active) return@drawBehind
    val intensity = if (reduceMotion) 0.10f else (0.07f + audioLevel.coerceIn(0f, 1f) * 0.14f)
    val radius = (size.width * 0.72f).coerceAtLeast(1f)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = intensity),
                accentColor.copy(alpha = intensity * 0.35f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.5f, size.height * 1.05f),
            radius = radius
        )
    )
}

/**
 * Editorial live transcript display distinguishing committed text (high contrast) from partial text (muted).
 */
@Composable
internal fun VoiceLiveTranscriptText(
    committedText: String,
    partialText: String,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)

    val hasContent = committedText.isNotBlank() || partialText.isNotBlank()
    if (!hasContent) {
        Text(
            text = placeholder,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Medium
            ),
            color = placeholderColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
    } else {
        val annotated = buildAnnotatedString {
            if (committedText.isNotBlank()) {
                withStyle(SpanStyle(color = onSurface, fontWeight = FontWeight.Bold)) {
                    append(committedText)
                }
                if (partialText.isNotBlank()) append(" ")
            }
            if (partialText.isNotBlank()) {
                withStyle(SpanStyle(color = muted, fontWeight = FontWeight.Medium)) {
                    append(partialText)
                }
            }
        }
        Text(
            text = annotated,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                lineHeight = 24.sp
            ),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
    }
}

@Composable
internal fun VoicePrimaryMicButton(
    label: String,
    accentColor: Color,
    onAccentColor: Color,
    enabled: Boolean,
    reduceMotion: Boolean,
    showMicIcon: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec<Color>() else ExpressiveMotion.fastEffects()
    val container by animateColorAsState(
        targetValue = accentColor,
        animationSpec = colorSpec,
        label = "voicePrimaryMicBg"
    )
    val content by animateColorAsState(
        targetValue = onAccentColor,
        animationSpec = colorSpec,
        label = "voicePrimaryMicFg"
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        if (showMicIcon) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(7.dp))
        }
        AutoShrinkSingleLineText(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = content,
            fontWeight = FontWeight.ExtraBold,
            minFontSize = 12.sp
        )
    }
}
