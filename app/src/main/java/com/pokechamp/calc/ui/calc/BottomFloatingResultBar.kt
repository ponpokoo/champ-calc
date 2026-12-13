package com.pokechamp.calc.ui.calc

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.TimelineResult
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Bottom Floating Result & Queue Bar (placed directly above FloatingThreeTabNavBar):
 * - Strictly fixed heights (38dp large Queue action row + 64dp bold Result card) -> ZERO vertical jitter!
 * - Tapping the main result row opens `CalcDetailDialog` (Normal + Crit + 16 Rolls + Trace).
 */
@Composable
internal fun BottomFloatingResultBar(
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    result: DamageResult?,
    timelineSteps: List<TimelineStep>,
    timelineResult: TimelineResult?,
    canAddAttack: Boolean,
    onOpenDetailDialog: () -> Unit,
    onOpenTimelineSheet: () -> Unit,
    onAddCurrentToQueue: () -> Unit,
    onOpenVoiceInput: () -> Unit,
    resultOnly: Boolean = false
) {
    val semantics = LocalBattleSemanticColors.current
    val typeColors = LocalTypeColorScheme.current
    val atkStats = StatCalculator.calculateAll(attacker)
    val defStats = StatCalculator.calculateAll(defender)
    val atkStatType = move.attackStat
    val defStatType = move.defenseStat

    val effectiveVerdict = result?.koVerdict
    val effectiveHitsMax = result?.hitsToKoMax ?: Int.MAX_VALUE
    val koTone = when {
        result == null -> semantics.safeSurvive
        effectiveVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
        effectiveVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
        effectiveHitsMax <= 2 -> semantics.twoHitKo
        else -> semantics.safeSurvive
    }
    val barColor by animateColorAsState(
        targetValue = koTone.accent,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "floatingResultBarColor"
    )

    val shortVerdict = when {
        result != null -> when (result.koVerdict) {
            KoVerdict.GUARANTEED_KO -> result.koSummaryJa
            KoVerdict.RANDOM_KO -> {
                val probability = String.format(Locale.US, "%.1f", result.singleTurnKoProbability * 100.0)
                if (result.hitsToKoMin == 0) "定数で撃破 $probability%" else "乱数1発 $probability%"
            }
            KoVerdict.GUARANTEED_SURVIVE -> result.koSummaryJa
                .replace("(", "")
                .replace(")", "")
                .trim()
        }
        !move.isDamageCalculable -> "計算対象外"
        else -> "—"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 5.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Compact active weather/terrain & fixed-event strip (only when present)
            val envImpacts = result?.environmentImpacts.orEmpty()
            val appliedFixed = result?.appliedFixedDamage.orEmpty()
            if (envImpacts.isNotEmpty() || appliedFixed.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    appliedFixed.forEach { ev ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${ev.labelJa} ${-ev.damage}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    envImpacts.forEach { impact ->
                        val bg = if (impact.isApplied) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow
                        val fg = if (impact.isApplied) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        val accentColor = typeColors[impact.toVisualKey()].accent
                        val dotColor = if (impact.isApplied) accentColor else accentColor.copy(alpha = 0.55f)
                        val borderColor = if (impact.isApplied) MaterialTheme.colorScheme.outline.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        Surface(
                            shape = CircleShape,
                            color = bg,
                            contentColor = fg,
                            border = BorderStroke(0.8.dp, borderColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = impact.nameJa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (impact.isApplied) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 2. Primary Hero Result Card (Tap -> CalcDetailDialog)
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.2.dp, koTone.accent.copy(alpha = 0.36f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 66.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(enabled = result != null && !resultOnly, onClick = onOpenDetailDialog)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left: Attacker Sprite + Bold Stat
                    if (!resultOnly) Column(
                        modifier = Modifier.widthIn(min = 50.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        PokemonSpriteIcon(
                            species = attacker.species,
                            isMegaEvolved = attacker.gimmick is GimmickState.MegaEvolved || attacker.species.isMega,
                            size = 46.dp
                        )
                        Text(
                            text = "${atkStatType.shortLabel}${atkStats[atkStatType]}",
                            style = ExpressiveTextStyles.microNumeric.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Center: Prominent Damage Range + Semantic Verdict Badge + HP Bar + %
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayMinDamage = result?.minDamage
                            val displayMaxDamage = result?.maxDamage
                            AutoShrinkSingleLineText(
                                text = if (displayMinDamage != null && displayMaxDamage != null) {
                                    "${displayMinDamage}〜${displayMaxDamage}"
                                } else {
                                    "—"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Black,
                                minFontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = koTone.container,
                                contentColor = koTone.onContainer,
                                border = BorderStroke(0.9.dp, koTone.accent.copy(alpha = 0.45f))
                            ) {
                                AutoShrinkSingleLineText(
                                    text = shortVerdict,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = koTone.onContainer,
                                    fontWeight = FontWeight.ExtraBold,
                                    minFontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Dual-tone remaining HP bar
                        val maxHpF = (result?.defenderMaxHp ?: 1).coerceAtLeast(1).toFloat()
                        val startHp = result?.defenderStartHpRange?.maxHp ?: 0
                        val remMaxFrac = result?.let {
                            val remaining = it.remainingHpRange?.last ?: (startHp - it.minDamage)
                            (remaining / maxHpF).coerceIn(0f, 1f)
                        } ?: 1f
                        val remMinFrac = result?.let {
                            val remaining = it.remainingHpRange?.first ?: (startHp - it.maxDamage)
                            (remaining / maxHpF).coerceIn(0f, 1f)
                        } ?: 1f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (remMaxFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMaxFrac)
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(barColor.copy(alpha = 0.42f))
                                )
                            }
                            if (remMinFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(remMinFrac)
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
                        }

                        val displayMinPct = result?.minPercent
                        val displayMaxPct = result?.maxPercent
                        Text(
                            text = if (displayMinPct != null && displayMaxPct != null) {
                                String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", displayMinPct, displayMaxPct)
                            } else {
                                "0.0% 〜 0.0%"
                            },
                            style = ExpressiveTextStyles.statNumeric.copy(
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Right: Defender Sprite + Bold H / BD Stat
                    if (!resultOnly) Column(
                        modifier = Modifier.widthIn(min = 50.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        PokemonSpriteIcon(
                            species = defender.species,
                            isMegaEvolved = defender.gimmick is GimmickState.MegaEvolved || defender.species.isMega,
                            size = 46.dp
                        )
                        Text(
                            text = "H${defStats.hp} ${defStatType.shortLabel}${defStats[defStatType]}",
                            style = ExpressiveTextStyles.microNumeric.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (resultOnly) return@Column

            // 3. Subtle Secondary Controls Row: Compact Queue + Add to Queue + Voice Input
            val enabledAttackCount = timelineSteps.count { it is TimelineStep.AttackSnapshot && it.enabled }
            val queueCount = timelineSteps.manualAttackCount()
            val hasMultiAttack = enabledAttackCount >= 2 && timelineResult != null
            val queueText = if (hasMultiAttack) {
                val summary = when (timelineResult.finalKoVerdict) {
                    KoVerdict.GUARANTEED_KO -> "確定"
                    KoVerdict.RANDOM_KO -> "撃破${(timelineResult.finalKoProbability * 100.0).roundToInt()}%"
                    KoVerdict.GUARANTEED_SURVIVE -> "残${timelineResult.remainingPctMin}%"
                }
                "キュー($queueCount) 合算:$summary"
            } else {
                "キュー($queueCount)"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Compact neutral Queue button (never overpowers the primary calculation result)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasMultiAttack) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    contentColor = if (hasMultiAttack) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenTimelineSheet)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_queue_list),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = queueText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (canAddAttack) {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (canAddAttack) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (canAddAttack) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = canAddAttack, onClick = onAddCurrentToQueue)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (canAddAttack || !move.isDamageCalculable) "+ キュー追加" else "追加上限",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Compact Voice Input Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .width(44.dp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenVoiceInput)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = "音声でまとめて入力",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
