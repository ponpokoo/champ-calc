package com.pokechamp.calc.ui.calc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.SingleFixedEventSummary
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.CalculationTraceLine
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.MultiHitRolls
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.ui.components.AdaptivePokemonNameText
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey
import java.util.Locale

/**
 * Rich Detail Result Dialog opened by tapping the Bottom Floating Result Bar:
 * - Attacker & Defender sprites, types, actual stats, abilities, items, move badge
 * - Normal damage result, HP bar, and damage rolls
 * - Simultaneous Critical Hit Result + Crimson bar (`calculateWithCrit`)
 * - Active Conditions summary
 * - Actions: 計算過程 (Trace Dialog), 保存, シェア, 閉じる
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalcDetailDialog(
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    result: DamageResult,
    critResult: DamageResult?,
    singleFixedSummary: SingleFixedEventSummary? = null,
    activeConditionTags: List<String>,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    recentlySaved: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantics = LocalBattleSemanticColors.current
    val sectionTones = LocalSectionToneScheme.current
    var showTraceDialog by remember { mutableStateOf(false) }

    val atkStats = StatCalculator.calculateAll(attacker)
    val defStats = StatCalculator.calculateAll(defender)
    val atkStatType = when {
        move.specialRule == MoveSpecialRule.BODY_PRESS -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPA
        else -> StatType.ATK
    }
    val defStatType = when {
        move.specialRule == MoveSpecialRule.PSYSHOCK -> StatType.DEF
        move.category == MoveCategory.SPECIAL -> StatType.SPD
        else -> StatType.DEF
    }

    val atkAbility = allAbilities.firstOrNull { it.id == attacker.abilityId }?.nameJa ?: "なし"
    val defAbility = allAbilities.firstOrNull { it.id == defender.abilityId }?.nameJa ?: "なし"
    val atkItem = allItems.firstOrNull { it.id == attacker.itemId }
    val defItem = allItems.firstOrNull { it.id == defender.itemId }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: Matchup Overview (Move type pill moved inside Move summary card)
                Text(
                    text = "ダメージ詳細",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Attacker -> Defender Summary Strip (strictly aligned horizontally with equal height)
                    val summaryHeaderMinHeight = rememberSideSummaryHeaderHeight(
                        maxTypeCount = maxOf(attacker.effectiveTypes.size, defender.effectiveTypes.size).coerceAtLeast(1)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        SideMiniSummaryCard(
                            roleLabel = "攻撃",
                            accentColor = sectionTones.attack.accent,
                            bgColor = sectionTones.attack.cardContainer,
                            side = attacker,
                            headerMinHeight = summaryHeaderMinHeight,
                            statLines = listOf(
                                "${statLabelJa(atkStatType)} ${atkStats[atkStatType]} (×${natureText(attacker.nature.modifierFor(atkStatType))})"
                            ),
                            abilityName = atkAbility,
                            item = atkItem,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        SideMiniSummaryCard(
                            roleLabel = "防御",
                            accentColor = sectionTones.defense.accent,
                            bgColor = sectionTones.defense.cardContainer,
                            side = defender,
                            headerMinHeight = summaryHeaderMinHeight,
                            statLines = listOf(
                                "HP ${defStats.hp}",
                                "${statLabelJa(defStatType)} ${defStats[defStatType]} (×${natureText(defender.nature.modifierFor(defStatType))})"
                            ),
                            abilityName = defAbility,
                            item = defItem,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    // Move summary card: [Move Type Pill] Move Name + Category/Power ... Effectiveness Badge
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TypePillBadge(type = result.effectiveMoveType.toVisualKey(), compact = false)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = move.nameJa,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${move.category.labelJa}・威力 ${result.finalMovePower}",
                                    style = ExpressiveTextStyles.microNumeric.copy(fontSize = 13.sp, lineHeight = 16.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            val multLabel = when {
                                result.typeEffectivenessQuarter == 0 -> "無効"
                                result.typeEffectivenessQuarter == 1 -> "0.25倍"
                                result.typeEffectivenessQuarter == 2 -> "0.5倍"
                                result.typeEffectivenessQuarter == 4 -> "等倍"
                                result.typeEffectivenessQuarter == 8 -> "抜群 2倍"
                                else -> "抜群 4倍"
                            }
                            val (multBg, multFg) = when {
                                result.typeEffectivenessQuarter >= 16 ->
                                    semantics.guaranteedKo.container to semantics.guaranteedKo.onContainer
                                result.typeEffectivenessQuarter >= 8 ->
                                    semantics.rollKo.container to semantics.rollKo.onContainer
                                result.typeEffectivenessQuarter in 1..2 ->
                                    sectionTones.defense.headerContainer to sectionTones.defense.accent
                                else ->
                                    MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                shape = CircleShape,
                                color = multBg
                            ) {
                                Text(
                                    text = multLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = multFg,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Active Environment Modifiers & Conditions (placed prominently right above results)
                    val envNames = result.environmentImpacts.map { it.nameJa }.toSet()
                    val nonEnvConditionTags = activeConditionTags.filterNot { it in envNames }
                    if (result.environmentImpacts.isNotEmpty() || nonEnvConditionTags.isNotEmpty()) {
                        val typeColors = LocalTypeColorScheme.current
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "適用中の条件",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                result.environmentImpacts.forEach { impact ->
                                    val palette = typeColors[impact.toVisualKey()]
                                    val bg = if (impact.isApplied) palette.container else palette.container.copy(alpha = 0.55f)
                                    val fg = if (impact.isApplied) palette.onContainer else palette.onContainer.copy(alpha = 0.8f)
                                    val dotColor = if (impact.isApplied) palette.accent else palette.accent.copy(alpha = 0.5f)
                                    Surface(
                                        shape = CircleShape,
                                        color = bg,
                                        contentColor = fg,
                                        border = BorderStroke(
                                            width = if (impact.isApplied) 1.2.dp else 0.9.dp,
                                            color = if (impact.isApplied) palette.accent.copy(alpha = 0.8f) else palette.accent.copy(alpha = 0.35f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Text(
                                                text = if (impact.isApplied && !impact.effectSummaryJa.isNullOrBlank()) {
                                                    "${impact.nameJa}: ${impact.effectSummaryJa}"
                                                } else {
                                                    impact.nameJa
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (impact.isApplied) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                nonEnvConditionTags.forEach { tag ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Single-calc Fixed Event Combined Summary (when main-screen fixed damage/recovery toggles are active)
                    if (singleFixedSummary != null) {
                        val fixedTone = when {
                            singleFixedSummary.koVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
                            singleFixedSummary.koVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
                            singleFixedSummary.hitsToKoMax <= 2 -> semantics.twoHitKo
                            else -> semantics.safeSurvive
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.2.dp, fixedTone.accent.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "定数込み",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = fixedTone.container,
                                            contentColor = fixedTone.onContainer
                                        ) {
                                            Text(
                                                text = singleFixedSummary.shortVerdictJa,
                                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = String.format(
                                            Locale.JAPAN,
                                            "%.1f%% 〜 %.1f%%",
                                            singleFixedSummary.combinedMinPercent,
                                            singleFixedSummary.combinedMaxPercent
                                        ),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                val maxHpF = result.defenderMaxHp.coerceAtLeast(1).toFloat()
                                val remMaxFrac = (singleFixedSummary.remainingHpMax / maxHpF).coerceIn(0f, 1f)
                                val remMinFrac = (singleFixedSummary.remainingHpMin / maxHpF).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                ) {
                                    if (remMaxFrac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(remMaxFrac)
                                                .height(10.dp)
                                                .clip(CircleShape)
                                                .background(fixedTone.accent.copy(alpha = 0.42f))
                                        )
                                    }
                                    if (remMinFrac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(remMinFrac)
                                                .height(10.dp)
                                                .clip(CircleShape)
                                                .background(fixedTone.accent)
                                        )
                                    }
                                }

                                Text(
                                    text = "合計 ${singleFixedSummary.combinedMinDamage} 〜 ${singleFixedSummary.combinedMaxDamage} / 残HP ${singleFixedSummary.remainingHpMin} 〜 ${singleFixedSummary.remainingHpMax}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    singleFixedSummary.appliedEvents.forEach { ev ->
                                        val isHeal = ev.netDamageDelta < 0
                                        val chipTone = if (isHeal) semantics.recoveryEvent else semantics.fixedDamageEvent
                                        val deltaText = when {
                                            ev.netDamageDelta > 0 -> "-${ev.netDamageDelta}"
                                            ev.netDamageDelta < 0 -> "+${-ev.netDamageDelta}"
                                            else -> "0"
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = chipTone.container,
                                            contentColor = chipTone.onContainer,
                                            border = BorderStroke(0.8.dp, chipTone.accent.copy(alpha = 0.6f))
                                        ) {
                                            Text(
                                                text = "${ev.labelJa} $deltaText",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Normal Hit Result Block (calm neutral card; semantic color reserved for verdict pill & bar)
                    val normalTone = when {
                        result.koVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
                        result.koVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
                        result.hitsToKoMax <= 2 -> semantics.twoHitKo
                        else -> semantics.safeSurvive
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (result.isCritApplied) "計算結果(急所)" else "通常",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = normalTone.container,
                                        contentColor = normalTone.onContainer
                                    ) {
                                        Text(
                                            text = result.koSummaryJa,
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = String.format(
                                        Locale.JAPAN,
                                        "%.1f%% 〜 %.1f%%",
                                        result.minPercent,
                                        result.maxPercent
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            DetailDamageBar(
                                minDamage = result.minDamage,
                                maxDamage = result.maxDamage,
                                startHp = result.defenderStartHpRange.maxHp,
                                maxHp = result.defenderMaxHp,
                                barColor = normalTone.accent
                            )

                            Text(
                                text = "ダメージ ${result.minDamage} 〜 ${result.maxDamage} / 開始HP ${result.defenderStartHpRange.maxHp} (最大 ${result.defenderMaxHp})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val multiHitRolls = result.multiHitRolls
                            if (multiHitRolls != null) {
                                MultiHitRollsSection(move.id, multiHitRolls)
                            } else if (result.rolls.isNotEmpty()) {
                                DamageRollGrid(result.rolls.toList(), startHp = result.defenderStartHpRange.maxHp)
                            }
                        }
                    }

                    // Critical Hit Simultaneous Result Block (calm neutral card with subtle accent)
                    if (critResult != null) {
                        val critTone = when {
                            critResult.koVerdict == KoVerdict.GUARANTEED_KO -> semantics.guaranteedKo
                            critResult.koVerdict == KoVerdict.RANDOM_KO -> semantics.rollKo
                            critResult.hitsToKoMax <= 2 -> semantics.twoHitKo
                            else -> semantics.safeSurvive
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "急所",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = critTone.container,
                                            contentColor = critTone.onContainer
                                        ) {
                                            Text(
                                                text = critResult.koSummaryJa,
                                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = String.format(
                                            Locale.JAPAN,
                                            "%.1f%% 〜 %.1f%%",
                                            critResult.minPercent,
                                            critResult.maxPercent
                                        ),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                DetailDamageBar(
                                    minDamage = critResult.minDamage,
                                    maxDamage = critResult.maxDamage,
                                    startHp = critResult.defenderStartHpRange.maxHp,
                                    maxHp = critResult.defenderMaxHp,
                                    barColor = critTone.accent
                                )
                                Text(
                                    text = "ダメージ ${critResult.minDamage} 〜 ${critResult.maxDamage}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bottom Action Buttons: Row 1 = 計算過程 / 保存 / シェア, Row 2 = 閉じる (zero wrap on 360dp!)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showTraceDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "計算過程",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        FilledTonalButton(
                            onClick = onSave,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (recentlySaved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "保存",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        FilledTonalButton(
                            onClick = onShare,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_share),
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "シェア",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "閉じる",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTraceDialog) {
        CalcTraceDialog(
            normalTrace = result.traceLines,
            critTrace = critResult?.traceLines.orEmpty(),
            onDismiss = { showTraceDialog = false }
        )
    }
}

@Composable
private fun rememberSideSummaryHeaderHeight(maxTypeCount: Int): Dp {
    val labelSmall = MaterialTheme.typography.labelSmall
    val roleStyle = labelSmall.copy(fontWeight = FontWeight.Black)
    val typeStyle = labelSmall.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(maxTypeCount, roleStyle, typeStyle, textMeasurer, density) {
        val roleTextHeightPx = textMeasurer.measure("攻撃", style = roleStyle, maxLines = 1, softWrap = false).size.height
        val typeTextHeightPx = textMeasurer.measure("タイプ", style = typeStyle, maxLines = 1, softWrap = false).size.height
        with(density) {
            val rolePillHeightPx = roleTextHeightPx + 2 * 1.dp.roundToPx()
            val typePillHeightPx = maxOf(typeTextHeightPx, 6.dp.roundToPx()) + 2 * 2.dp.roundToPx()
            val count = maxTypeCount.coerceIn(1, 2)
            val rightColHeightPx = rolePillHeightPx + count * (3.dp.roundToPx() + typePillHeightPx)
            maxOf(50.dp, rightColHeightPx.toDp())
        }
    }
}

@Composable
private fun SideMiniSummaryCard(
    roleLabel: String,
    accentColor: androidx.compose.ui.graphics.Color,
    bgColor: androidx.compose.ui.graphics.Color,
    side: BattleSide,
    headerMinHeight: Dp,
    statLines: List<String>,
    abilityName: String,
    item: ItemData?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = bgColor
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact Header: Top-aligned Sprite + Role pill & Types with shared min height across both cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = headerMinHeight),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PokemonSpriteIcon(
                    species = side.species,
                    isMegaEvolved = side.gimmick is GimmickState.MegaEvolved || side.species.isMega,
                    size = 50.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.surface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                        )
                    }
                    if (side.effectiveTypes.isEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = "タイプなし",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        side.effectiveTypes.forEach { type ->
                            TypePillBadge(
                                type = type.toVisualKey(),
                                compact = true
                            )
                        }
                    }
                }
            }

            // Full-width Pokemon Name: single line when it fits, semantic form wrap when it does not
            AdaptivePokemonNameText(
                nameJa = side.species.nameJa,
                isMega = side.species.isMega,
                primaryStyle = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 19.sp
                ),
                secondaryStyle = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Readable Stat Lines (left-aligned, 1 line for attacker, 2 lines for defender)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                statLines.forEach { line ->
                    AutoShrinkSingleLineText(
                        text = line,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        minFontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.weight(1f, fill = true))

            // Ability & Item cleanly aligned at card bottom
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AutoShrinkSingleLineText(
                    text = "特性: $abilityName",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minFontSize = 10.5.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (item != null) {
                        ItemSpriteIcon(itemId = item.id, category = item.category, size = 16.dp)
                        AutoShrinkSingleLineText(
                            text = item.nameJa,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minFontSize = 10.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            text = "道具: なし",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiHitRollsSection(moveId: String, breakdown: MultiHitRolls) {
    var expanded by remember(moveId) { mutableStateOf(false) }
    Surface(
        onClick = { expanded = !expanded },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { stateDescription = if (expanded) "展開中" else "折りたたみ中" },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ヒット別の乱数", style = MaterialTheme.typography.labelLarge)
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(20.dp).rotate(if (expanded) -90f else 90f)
            )
        }
    }

    if (expanded) {
        val counts = breakdown.hitCounts
        if (counts.first != counts.last) {
            Text(
                text = "ヒット回数：${counts.first}〜${counts.last}回",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        breakdown.groups.forEach { group ->
            val hits = group.hitNumbers
            val hitLabel = if (hits.first == hits.last) "${hits.first}発目" else "${hits.first}〜${hits.last}発目"
            val label = when {
                group.basePower != null -> "$hitLabel ・ 威力 ${group.basePower}"
                group.damageMultiplierPercent != null -> "$hitLabel ・ ダメージ ${group.damageMultiplierPercent}%"
                else -> hitLabel
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                DamageRollGrid(group.rolls)
            }
        }
    }
}

@Composable
private fun DamageRollGrid(rolls: List<Int>, startHp: Int? = null) {
    val highlightFrom = startHp?.takeIf { hp -> rolls.any { it >= hp } && rolls.any { it < hp } }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rolls.chunked(8).forEach { rowRolls ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rowRolls.forEach { roll ->
                    val highlightBoundary = highlightFrom != null && roll >= highlightFrom
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = if (highlightBoundary) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null
                    ) {
                        Text(
                            text = "$roll",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                letterSpacing = 0.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = if (highlightBoundary) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailDamageBar(
    minDamage: Int,
    maxDamage: Int,
    startHp: Int,
    maxHp: Int,
    barColor: androidx.compose.ui.graphics.Color
) {
    val safeMax = maxHp.coerceAtLeast(1).toFloat()
    val remMaxFrac = ((startHp - minDamage).coerceAtLeast(0) / safeMax).coerceIn(0f, 1f)
    val remMinFrac = ((startHp - maxDamage).coerceAtLeast(0) / safeMax).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        if (remMaxFrac > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(remMaxFrac)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(barColor.copy(alpha = 0.42f))
            )
        }
        if (remMinFrac > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(remMinFrac)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun CalcTraceDialog(
    normalTrace: List<CalculationTraceLine>,
    critTrace: List<CalculationTraceLine>,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "計算過程",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "■ 通常計算",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TraceLineList(normalTrace)

                    if (critTrace.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "■ 急所計算",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.error
                        )
                        TraceLineList(critTrace)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss) {
                        Text("閉じる")
                    }
                }
            }
        }
    }
}

@Composable
private fun TraceLineList(lines: List<CalculationTraceLine>) {
    if (lines.isEmpty()) {
        Text(
            text = "計算ログがありません",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { line ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (line.isSectionHeader) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = line.tagJa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = line.detailJa,
                        style = ExpressiveTextStyles.microNumeric,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun statLabelJa(stat: StatType): String = when (stat) {
    StatType.HP -> "HP"
    StatType.ATK -> "攻撃"
    StatType.DEF -> "防御"
    StatType.SPA -> "特攻"
    StatType.SPD -> "特防"
    StatType.SPE -> "素早さ"
}

private fun natureText(mod: NatureModifier): String = when (mod) {
    NatureModifier.UP -> "1.1"
    NatureModifier.NEUTRAL -> "1.0"
    NatureModifier.DOWN -> "0.9"
}
