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
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.CalculationTraceLine
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.EnvironmentImpact
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MultiHitRolls
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.ui.components.AdaptivePokemonNameText
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.rememberCompactTypePillBadgeWidth
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalBattleSemanticColors
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.TonalAccent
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
    val atkStatType = move.attackStat
    val defStatType = move.defenseStat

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
                            val isSuperEffective = result.typeEffectivenessQuarter >= 8
                            val multLabel = when {
                                result.typeEffectivenessQuarter == 0 -> "無効"
                                result.typeEffectivenessQuarter == 1 -> "0.25倍"
                                result.typeEffectivenessQuarter == 2 -> "0.5倍"
                                result.typeEffectivenessQuarter == 4 -> "等倍"
                                result.typeEffectivenessQuarter == 8 -> "抜群 2倍"
                                else -> "抜群 4倍"
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (isSuperEffective) {
                                    semantics.superEffective.container
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                border = if (isSuperEffective) {
                                    BorderStroke(0.9.dp, semantics.superEffective.accent.copy(alpha = 0.45f))
                                } else {
                                    null
                                }
                            ) {
                                Text(
                                    text = multLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSuperEffective) {
                                        semantics.superEffective.onContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Active Environment Modifiers & Conditions (placed prominently right above results)
                    val envNames = result.environmentImpacts.map { it.nameJa }.toSet()
                    val appliedEnvImpacts = result.environmentImpacts.filter { it.isApplied }
                    val inactiveEnvImpacts = result.environmentImpacts.filterNot { it.isApplied }
                    val nonEnvConditionTags = activeConditionTags.filterNot { it in envNames } +
                        result.appliedFixedDamage.map { "${it.labelJa} ${-it.damage}" }
                    if (result.environmentImpacts.isNotEmpty() || nonEnvConditionTags.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                appliedEnvImpacts.forEach { impact ->
                                    DetailEnvironmentImpactTag(impact = impact)
                                }
                                nonEnvConditionTags.forEach { tag ->
                                    DetailConditionTag(tag = tag)
                                }
                                inactiveEnvImpacts.forEach { impact ->
                                    DetailEnvironmentImpactTag(impact = impact)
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
                            DetailResultHeaderRow(
                                roleLabel = if (result.isCritApplied) "急所" else "通常",
                                koSummaryJa = result.koSummaryJa,
                                tone = normalTone,
                                minPercent = result.minPercent,
                                maxPercent = result.maxPercent
                            )

                            DetailDamageBar(
                                result = result,
                                barColor = normalTone.accent
                            )

                            val hpText = result.remainingHpRange?.let { "残HP ${it.first} 〜 ${it.last}" }
                                ?: "開始HP ${result.defenderStartHpRange.maxHp}"
                            Text(
                                text = "ダメージ ${result.minDamage} 〜 ${result.maxDamage} / $hpText (最大 ${result.defenderMaxHp})",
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
                                DetailResultHeaderRow(
                                    roleLabel = if (critResult.isCritApplied) "急所" else "通常",
                                    koSummaryJa = critResult.koSummaryJa,
                                    tone = critTone,
                                    minPercent = critResult.minPercent,
                                    maxPercent = critResult.maxPercent
                                )
                                DetailDamageBar(
                                    result = critResult,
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
            primaryIsCrit = result.isCritApplied,
            primaryTrace = result.traceLines,
            secondaryIsCrit = critResult?.isCritApplied ?: !result.isCritApplied,
            secondaryTrace = critResult?.traceLines.orEmpty(),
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
                    val typeBadgeWidth = rememberCompactTypePillBadgeWidth()
                    if (side.effectiveTypes.isEmpty()) {
                        Surface(
                            modifier = Modifier.width(typeBadgeWidth),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "タイプなし",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    } else {
                        side.effectiveTypes.forEach { type ->
                            TypePillBadge(
                                type = type.toVisualKey(),
                                compact = true,
                                modifier = Modifier.width(typeBadgeWidth)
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

private enum class ConditionTagRole {
    ATTACK,
    DEFENSE,
    NEUTRAL
}

private fun classifyConditionTagRole(tag: String): ConditionTagRole = when {
    tag.startsWith("防御") ||
        tag == "リフレクター" ||
        tag == "ひかりのかべ" ||
        tag == "オーロラベール" ||
        tag == "フレンドガード" ||
        tag == "相手まもる" -> ConditionTagRole.DEFENSE
    tag.startsWith("攻撃") ||
        tag == "てだすけ" ||
        tag == "急所" ||
        tag == "バッテリー" ||
        tag == "パワースポット" ||
        tag == "はがねのせいしん(味方)" ||
        tag == "プラス/マイナス(味方)" ||
        tag == "フラワーギフト(味方)" ||
        tag == "単体当て" ||
        tag == "範囲0.75x" ||
        tag.startsWith("たくわえる") ||
        tag.startsWith("威力") ||
        tag.endsWith("発動") -> ConditionTagRole.ATTACK
    else -> ConditionTagRole.NEUTRAL
}

@Composable
private fun DetailEnvironmentImpactTag(impact: EnvironmentImpact) {
    val typeColors = LocalTypeColorScheme.current
    val accent = typeColors[impact.toVisualKey()].accent
    val tagShape = RoundedCornerShape(9.dp)
    val bg = if (impact.isApplied) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
    }
    val fg = if (impact.isApplied) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (impact.isApplied) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val dotColor = if (impact.isApplied) accent else accent.copy(alpha = 0.55f)
    val labelStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum"
    )

    Surface(
        shape = tagShape,
        color = bg,
        contentColor = fg,
        border = BorderStroke(if (impact.isApplied) 1.dp else 0.8.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (impact.isApplied) 7.dp else 6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = impact.nameJa,
                style = labelStyle,
                fontWeight = if (impact.isApplied) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
            val summary = impact.effectSummaryJa
            if (impact.isApplied && !summary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = summary,
                        style = labelStyle.copy(fontSize = 11.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailConditionTag(tag: String) {
    val sectionTones = LocalSectionToneScheme.current
    val role = classifyConditionTagRole(tag)
    val bg = when (role) {
        ConditionTagRole.ATTACK -> sectionTones.attack.cardContainer
        ConditionTagRole.DEFENSE -> sectionTones.defense.cardContainer
        ConditionTagRole.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val fg = when (role) {
        ConditionTagRole.ATTACK -> sectionTones.attack.headerOnContainer
        ConditionTagRole.DEFENSE -> sectionTones.defense.headerOnContainer
        ConditionTagRole.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when (role) {
        ConditionTagRole.ATTACK -> sectionTones.attack.border
        ConditionTagRole.DEFENSE -> sectionTones.defense.border
        ConditionTagRole.NEUTRAL -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bg,
        contentColor = fg,
        border = BorderStroke(0.9.dp, borderColor)
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DetailResultHeaderRow(
    roleLabel: String,
    koSummaryJa: String,
    tone: TonalAccent,
    minPercent: Double,
    maxPercent: Double
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = roleLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Box(modifier = Modifier.weight(1f)) {
            Surface(
                shape = CircleShape,
                color = tone.container,
                contentColor = tone.onContainer
            ) {
                AutoShrinkSingleLineText(
                    text = koSummaryJa,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = tone.onContainer,
                    fontWeight = FontWeight.ExtraBold,
                    minFontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            text = String.format(Locale.JAPAN, "%.1f%% 〜 %.1f%%", minPercent, maxPercent),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun DetailDamageBar(
    result: DamageResult,
    barColor: androidx.compose.ui.graphics.Color
) {
    val safeMax = result.defenderMaxHp.coerceAtLeast(1).toFloat()
    val startHp = result.defenderStartHpRange.maxHp
    val remainingMax = result.remainingHpRange?.last ?: (startHp - result.minDamage)
    val remainingMin = result.remainingHpRange?.first ?: (startHp - result.maxDamage)
    val remMaxFrac = (remainingMax / safeMax).coerceIn(0f, 1f)
    val remMinFrac = (remainingMin / safeMax).coerceIn(0f, 1f)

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
    primaryIsCrit: Boolean,
    primaryTrace: List<CalculationTraceLine>,
    secondaryIsCrit: Boolean,
    secondaryTrace: List<CalculationTraceLine>,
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
                        text = if (primaryIsCrit) "■ 急所計算" else "■ 通常計算",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (primaryIsCrit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    TraceLineList(primaryTrace)

                    if (secondaryTrace.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (secondaryIsCrit) "■ 急所計算" else "■ 通常計算",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (secondaryIsCrit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        TraceLineList(secondaryTrace)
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
