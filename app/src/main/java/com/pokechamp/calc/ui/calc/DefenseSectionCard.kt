package com.pokechamp.calc.ui.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.HpPercentRangeCalculator
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderDamageCondition
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.ui.components.DefenderHpGauge
import com.pokechamp.calc.ui.components.DefenderHpGaugeState
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.HpBoundaryInfo
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.NatureAndStageRow
import com.pokechamp.calc.ui.components.StatAndSpStepperRow
import com.pokechamp.calc.ui.components.fixedEventItemId
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.SectionCardTone

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DefenseSectionCard(
    tone: SectionCardTone,
    defender: BattleSide,
    move: MoveData,
    state: CalcUiState,
    callbacks: CalcScreenCallbacks
) {
    val editing = state.queueEdit != null
    val field = state.field
    val damageResult = state.damageResult
    val defenderHpPercent = state.defenderHpInput.percent
    val fixedSteps = state.singleFixedSteps
    val showBothDefenseStats = state.showBothDefenseStats
    val allSpecies = state.allSpecies
    val allAbilities = state.allAbilities
    val allItems = state.allItems
    val haptics = LocalHapticFeedback.current
    val stats = StatCalculator.calculateAll(defender)
    val primaryDefStat = move.defenseStat
    val secondaryDefStat = if (primaryDefStat == StatType.DEF) StatType.SPD else StatType.DEF
    val abilityName = allAbilities.firstOrNull { it.id == defender.abilityId }?.nameJa ?: "なし"
    val item = allItems.firstOrNull { it.id == defender.itemId }
    val itemName = item?.nameJa ?: "なし"
    val wallLabel = if (field.format == BattleFormat.DOUBLES) "2/3" else "1/2"
    val fixedCounts = remember(fixedSteps) {
        fixedSteps.filterIsInstance<TimelineStep.FixedEvent>()
            .filter { it.enabled }
            .groupingBy { it.eventType }
            .eachCount()
    }

    Surface(
        shape = ChampUiTokens.CardShape,
        color = tone.cardContainer,
        border = BorderStroke(ChampUiTokens.SubtleBorderWidth, tone.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Colored Header Bar: "防御" + B/D両方 + パーティから呼ぶ
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tone.headerContainer)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield),
                        contentDescription = null,
                        tint = tone.headerOnContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "防御",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = tone.headerOnContainer
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (showBothDefenseStats) tone.accent else MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = if (showBothDefenseStats) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { callbacks.onToggleShowBothDefenseStats() }
                    ) {
                        Text(
                            text = "B/D両方",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (editing) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = "対象固定",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = tone.accent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { callbacks.onOpenPartyPicker(asAttacker = false) }
                        ) {
                            Text(
                                text = "パーティから呼ぶ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(ChampUiTokens.CardInnerPadding),
                verticalArrangement = Arrangement.spacedBy(ChampUiTokens.SectionRowSpacing)
            ) {
                PokemonHeaderBlock(
                    side = defender,
                    tone = tone,
                    allSpecies = allSpecies,
                    onOpenPokemonPicker = if (editing) null else ({ callbacks.onOpenPicker(CalcPickerTarget.DEFENDER_POKEMON) }),
                    onEditTypes = { callbacks.onOpenTypeEditor(asAttacker = false) },
                    onToggleMega = callbacks::onToggleDefenderMega,
                    onToggleBattleForm = { callbacks.onToggleBattleForm(asAttacker = false) }
                )

                // Compact 1-row Direct-Editable HP Row
                StatAndSpStepperRow(
                    statLabel = "HP",
                    actualStat = stats.hp,
                    sp = defender.spread.hp,
                    onSetActualStat = { target -> callbacks.onSetDefenderActualStat(StatType.HP, target) },
                    onStepActualStat = { delta -> callbacks.onStepDefenderActualStat(StatType.HP, delta) },
                    onSpChange = { callbacks.onDefenderSpChange(StatType.HP, it) },
                    accentColor = tone.accent,
                    resetKey = "${defender.species.id}_HP"
                )

                // Compact 1-row Direct-Editable Primary Defense Stat Row
                StatAndSpStepperRow(
                    statLabel = if (primaryDefStat == StatType.SPD) "特防" else "防御",
                    actualStat = stats[primaryDefStat],
                    sp = defender.spread[primaryDefStat],
                    onSetActualStat = { target -> callbacks.onSetDefenderActualStat(primaryDefStat, target) },
                    onStepActualStat = { delta -> callbacks.onStepDefenderActualStat(primaryDefStat, delta) },
                    onSpChange = { callbacks.onDefenderSpChange(primaryDefStat, it) },
                    accentColor = tone.accent,
                    resetKey = "${defender.species.id}_${primaryDefStat}"
                )

                // Optional Secondary Defense Stat Row
                AnimatedVisibility(
                    visible = showBothDefenseStats,
                    enter = expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
                    exit = shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects())
                ) {
                    StatAndSpStepperRow(
                        statLabel = if (secondaryDefStat == StatType.SPD) "特防" else "防御",
                        actualStat = stats[secondaryDefStat],
                        sp = defender.spread[secondaryDefStat],
                        onSetActualStat = { target -> callbacks.onSetDefenderActualStat(secondaryDefStat, target) },
                        onStepActualStat = { delta -> callbacks.onStepDefenderActualStat(secondaryDefStat, delta) },
                        onSpChange = { callbacks.onDefenderSpChange(secondaryDefStat, it) },
                        accentColor = tone.accent,
                        resetKey = "${defender.species.id}_${secondaryDefStat}"
                    )
                }

                // Nature [0.9 | 1.0 | 1.1] + Rank Stage [±0 ▼ ▲]
                NatureAndStageRow(
                    natureSign = defender.nature.modifierFor(primaryDefStat).toSign(),
                    onNatureSignChange = { callbacks.onDefenderNatureSignChange(primaryDefStat, it) },
                    stage = defender.stages[primaryDefStat],
                    onStageChange = { callbacks.onDefenderStageChange(primaryDefStat, it) }
                )

                // Ability & Item Pickers (with 1-tap clear × when selected)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionPickerChip(
                        prefix = "特性",
                        value = abilityName,
                        canClear = defender.abilityId != null,
                        onClear = { callbacks.onSelectDefenderAbility(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.DEFENDER_ABILITY) },
                        modifier = Modifier.weight(1f)
                    )
                    SectionItemPickerChip(
                        prefix = "道具",
                        value = itemName,
                        itemId = item?.id,
                        itemCategory = item?.category,
                        canClear = defender.itemId != null,
                        onClear = { callbacks.onSelectDefenderItem(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.DEFENDER_ITEM) },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = tone.border.copy(alpha = 0.55f))

                if (!editing) {
                    val hpRange = HpPercentRangeCalculator.hpRangeForPercent(defenderHpPercent, stats.hp)
                    val boundaryInfo = damageResult
                        ?.takeIf { it.hasHpBoundaryDivergence }
                        ?.let { res ->
                            HpBoundaryInfo(
                                minHp = res.defenderStartHpRange.minHp,
                                maxHp = res.defenderStartHpRange.maxHp,
                                conservativeKoProbability = res.singleTurnKoProbability,
                                optimisticKoProbability = res.singleTurnKoProbabilityOptimistic
                            )
                        }
                    DefenderHpGauge(
                        state = DefenderHpGaugeState(
                            startHpPercent = defenderHpPercent,
                            maxHp = stats.hp,
                            startHpMin = hpRange.minHp,
                            startHpMax = hpRange.maxHp,
                            hasRecoveryBerry = item?.id == BattleIds.SITRUS_BERRY || item?.id == BattleIds.ORAN_BERRY,
                            boundaryInfo = boundaryInfo
                        ),
                        onHpPercentChange = callbacks::onDefenderHpPercentChange
                    )
                }

                // Defense Toggle Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val defConditionalAbility = conditionalAbilityToggleLabel(defender.abilityId, isAttacker = false)
                    if (defConditionalAbility != null) {
                        val isOn = if (defender.abilityId == BattleIds.SLOW_START) {
                            defender.abilityActive
                        } else {
                            defender.isAbilityBoosted
                        }
                        ExpressiveMorphToggleChip(
                            label = defConditionalAbility,
                            selected = isOn,
                            onToggle = callbacks::onToggleDefenderAbilityBoosted,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    if (shouldShowGroundedToggle(defender)) {
                        ExpressiveMorphToggleChip(
                            label = "接地",
                            selected = defender.isGroundedOverride == true,
                            onToggle = callbacks::onToggleDefenderGrounded,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    ExpressiveMorphToggleChip(
                        label = "まもる",
                        selected = field.isProtectActive,
                        onToggle = callbacks::onToggleProtectActive,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "リフレクター ($wallLabel)",
                        selected = field.defenderSide.reflect,
                        onToggle = callbacks::onToggleReflect,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "ひかりのかべ ($wallLabel)",
                        selected = field.defenderSide.lightScreen,
                        onToggle = callbacks::onToggleLightScreen,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "オーロラベール ($wallLabel)",
                        selected = field.defenderSide.auroraVeil,
                        onToggle = callbacks::onToggleAuroraVeil,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "フレンドガード",
                        selected = field.defenderSide.friendGuard,
                        onToggle = callbacks::onToggleFriendGuard,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                }

                // Fixed-Event Chips for 定数ダメージ (recovery events are handled in the Additive Queue sheet)
                if (!editing) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "定数ダメージ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DAMAGE_QUICK_FIXED_EVENTS.take(5).forEach { chip ->
                            val count = fixedCounts[chip.type] ?: 0
                            val active = count > 0
                            val spriteItemId = fixedEventItemId(chip.type)
                            val shape = if (active) ChampUiTokens.ControlShape else CircleShape
                            val chipLabel = when {
                                count > 1 -> "${chip.shortLabel} ×$count"
                                active -> "✓ ${chip.shortLabel}"
                                else -> chip.shortLabel
                            }
                            Surface(
                                shape = shape,
                                color = ChampUiTokens.neutralContainer(active),
                                contentColor = ChampUiTokens.neutralContent(active),
                                border = ChampUiTokens.neutralBorder(active),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(shape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        callbacks.onToggleSingleFixedEvent(chip.type)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (spriteItemId != null) {
                                        ItemSpriteIcon(
                                            itemId = spriteItemId,
                                            category = ItemCategory.FIXED_EVENT,
                                            size = 17.dp,
                                            tintFallback = ChampUiTokens.neutralContent(active)
                                        )
                                    }
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
                DefenderDamageCondition.forMove(move.id)?.let { condition ->
                    val selected = field.powerConditions.defenderDamageCondition == condition
                    ExpressiveMorphToggleChip(
                        label = condition.labelJa,
                        selected = selected,
                        onToggle = { callbacks.onToggleDefenderDamageCondition(condition) },
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer,
                        modifier = Modifier.minimumInteractiveComponentSize().semantics {
                            stateDescription = if (selected) "オン" else "オフ"
                        }
                    )
                }
            }
        }
    }
}
