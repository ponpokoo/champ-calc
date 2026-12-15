package com.pokechamp.calc.ui.calc

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Bottom Floating Result & Queue Bar (placed directly above FloatingThreeTabNavBar):
 * - Slim fixed structure (56dp+ compact Result card + 34dp Queue action row) -> ZERO vertical jitter!
 * - Tapping the main result row opens `CalcDetailDialog` (Normal + Crit + 16 Rolls + Trace).
 */
@Composable
internal fun BottomFloatingResultBar(
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    result: DamageResult?,
    state: CalcUiState,
    onOpenDetailDialog: () -> Unit,
    onOpenQueue: () -> Unit,
    onFinishEdit: (Boolean) -> Unit,
    onAddCurrentToQueue: () -> Unit
) {
    val timelineSteps = state.timelineSteps
    val timelineResult = state.timelineResult
    val canAddAttack = move.isDamageCalculable &&
        (state.hasDifferentQueueTarget || !timelineSteps.hasReachedManualAttackLimit())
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

    val edit = state.queueEdit
    val enabledAttackCount = timelineSteps.count { it is TimelineStep.AttackSnapshot && it.enabled }
    val hasMultiAttack = edit == null && enabledAttackCount >= 2 && timelineResult != null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ChampUiTokens.CalcScreenHorizontalPadding, vertical = 2.dp),
        shape = ChampUiTokens.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 5.dp,
        shadowElevation = 4.dp,
        border = if (edit != null) {
            BorderStroke(ChampUiTokens.EmphasizedBorderWidth, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else {
            ChampUiTokens.subtleBorder()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 1. Compact strip: Combined Queue Verdict (2+ attacks) + active weather/terrain & fixed-event chips
            val envImpacts = result?.environmentImpacts.orEmpty()
            val appliedFixed = result?.appliedFixedDamage.orEmpty()
            if (hasMultiAttack || envImpacts.isNotEmpty() || appliedFixed.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val summaryResult = timelineResult?.takeIf { hasMultiAttack }
                    if (summaryResult != null) {
                        val summaryTone = when (summaryResult.finalKoVerdict) {
                            KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
                            KoVerdict.RANDOM_KO -> semantics.rollKo
                            KoVerdict.GUARANTEED_SURVIVE -> semantics.safeSurvive
                        }
                        val summary = when (summaryResult.finalKoVerdict) {
                            KoVerdict.GUARANTEED_KO -> "確定撃破"
                            KoVerdict.RANDOM_KO -> "撃破 ${(summaryResult.finalKoProbability * 100.0).roundToInt()}%"
                            KoVerdict.GUARANTEED_SURVIVE -> "残 ${summaryResult.remainingPctMin}%"
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = ChampUiTokens.subtleBorder(),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenQueue)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 5.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_queue_list),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "合算",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = summaryTone.container,
                                    contentColor = summaryTone.onContainer
                                ) {
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "キューを開く",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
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

            // 2. Primary Hero Result Card (Tap -> CalcDetailDialog) + Inline "+ キュー" Button (normal mode)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = ChampUiTokens.SubCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(ChampUiTokens.EmphasizedBorderWidth, koTone.accent.copy(alpha = 0.36f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .clip(ChampUiTokens.SubCardShape)
                        .clickable(enabled = result != null, onClick = onOpenDetailDialog)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Left: Attacker Sprite + Bold Stat
                        Column(
                            modifier = Modifier.widthIn(min = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                        ) {
                            PokemonSpriteIcon(
                                species = attacker.species,
                                isMegaEvolved = attacker.gimmick is GimmickState.MegaEvolved || attacker.species.isMega,
                                size = 36.dp
                            )
                            Text(
                                text = "${atkStatType.shortLabel}${atkStats[atkStatType]}",
                                style = ExpressiveTextStyles.microNumeric.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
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
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val stacked = LocalConfiguration.current.screenWidthDp < 380 || LocalDensity.current.fontScale > 1.1f
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                                maxItemsInEachRow = if (stacked) 1 else 2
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
                                        fontSize = 18.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Black,
                                    minFontSize = 13.sp,
                                    modifier = if (stacked) Modifier.fillMaxWidth() else Modifier.weight(1f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = koTone.container,
                                    contentColor = koTone.onContainer,
                                    border = BorderStroke(0.8.dp, koTone.accent.copy(alpha = 0.45f))
                                ) {
                                    AutoShrinkSingleLineText(
                                        text = shortVerdict,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 11.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = koTone.onContainer,
                                        fontWeight = FontWeight.ExtraBold,
                                        minFontSize = 9.5.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                if (remMaxFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(remMaxFrac)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(barColor.copy(alpha = 0.42f))
                                    )
                                }
                                if (remMinFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(remMinFrac)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                }
                            }

                            val displayMinPct = result?.minPercent
                            val displayMaxPct = result?.maxPercent
                            AutoShrinkSingleLineText(
                                text = if (displayMinPct != null && displayMaxPct != null) {
                                    String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", displayMinPct, displayMaxPct)
                                } else {
                                    "0.0% 〜 0.0%"
                                },
                                style = ExpressiveTextStyles.statNumeric.copy(
                                    fontSize = 12.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                minFontSize = 10.sp
                            )
                        }

                        // Right: Defender Sprite + Bold H / BD Stat
                        Column(
                            modifier = Modifier.widthIn(min = 42.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                        ) {
                            PokemonSpriteIcon(
                                species = defender.species,
                                isMegaEvolved = defender.gimmick is GimmickState.MegaEvolved || defender.species.isMega,
                                size = 36.dp
                            )
                            Text(
                                text = "H${defStats.hp} ${defStatType.shortLabel}${defStats[defStatType]}",
                                style = ExpressiveTextStyles.microNumeric.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                val actionEnabled = if (edit != null) {
                    move.isDamageCalculable && !state.hasDifferentQueueTarget
                } else {
                    canAddAttack
                }
                val actionIcon = if (edit != null) R.drawable.ic_check else R.drawable.ic_add
                val actionLabel = when {
                    edit != null -> "上書き"
                    canAddAttack || !move.isDamageCalculable -> "キュー"
                    else -> "上限"
                }
                val actionDesc = when {
                    edit != null -> "キュー #${edit.number} を上書き"
                    canAddAttack -> "現在の技をキューに追加"
                    else -> "キュー追加上限"
                }
                Surface(
                    shape = ChampUiTokens.SubCardShape,
                    color = if (actionEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (actionEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    border = if (actionEnabled) null else ChampUiTokens.subtleBorder(),
                    modifier = Modifier
                        .width(52.dp)
                        .fillMaxHeight()
                        .heightIn(min = 58.dp)
                        .clip(ChampUiTokens.SubCardShape)
                        .semantics(mergeDescendants = true) {
                            contentDescription = actionDesc
                        }
                        .clickable(enabled = actionEnabled) {
                            if (edit != null) onFinishEdit(true) else onAddCurrentToQueue()
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        Icon(
                            painter = painterResource(actionIcon),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
