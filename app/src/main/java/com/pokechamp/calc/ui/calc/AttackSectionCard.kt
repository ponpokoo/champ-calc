package com.pokechamp.calc.ui.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.engine.hasStatusAbilityBoost
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DamageResult
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.ui.components.ContextualSpeedPanel
import com.pokechamp.calc.ui.components.ContextualSpeedState
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.components.NatureAndStageRow
import com.pokechamp.calc.ui.components.StatAndSpStepperRow
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.toVisualKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AttackSectionCard(
    tone: SectionCardTone,
    attacker: BattleSide,
    defender: BattleSide,
    move: MoveData,
    quickMoves: List<MoveData>,
    field: FieldState,
    damageResult: DamageResult?,
    allSpecies: List<PokemonSpecies>,
    allAbilities: List<AbilityData>,
    allItems: List<ItemData>,
    callbacks: CalcScreenCallbacks
) {
    val stats = StatCalculator.calculateAll(attacker)
    var showAllyAbilitiesSheet by remember { mutableStateOf(false) }
    val primaryAtkStat = move.attackStat
    val abilityName = allAbilities.firstOrNull { it.id == attacker.abilityId }?.nameJa ?: "なし"
    val item = allItems.firstOrNull { it.id == attacker.itemId }
    val itemName = item?.nameJa ?: "なし"

    Surface(
        shape = ChampUiTokens.CardShape,
        color = tone.cardContainer,
        border = BorderStroke(ChampUiTokens.SubtleBorderWidth, tone.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Colored Header Bar: "攻撃" + "パーティから呼ぶ"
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
                        painter = painterResource(R.drawable.ic_swords),
                        contentDescription = null,
                        tint = tone.headerOnContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "攻撃",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = tone.headerOnContainer
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = tone.accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { callbacks.onOpenPartyPicker(asAttacker = true) }
                ) {
                    Text(
                        text = "パーティから呼ぶ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(ChampUiTokens.CardInnerPadding),
                verticalArrangement = Arrangement.spacedBy(ChampUiTokens.SectionRowSpacing)
            ) {
                // Unified Pokemon Header: Large Sprite (56dp) + Name + Base Stats, and Types + Single Mega Cycle Button
                PokemonHeaderBlock(
                    side = attacker,
                    tone = tone,
                    allSpecies = allSpecies,
                    onOpenPokemonPicker = { callbacks.onOpenPicker(CalcPickerTarget.ATTACKER_POKEMON) },
                    onEditTypes = { callbacks.onOpenTypeEditor(asAttacker = true) },
                    onToggleMega = callbacks::onToggleAttackerMega,
                    onToggleBattleForm = { callbacks.onToggleBattleForm(asAttacker = true) }
                )

                val usesDefenderAttack = move.usesDefenderAttack
                val statSource = if (usesDefenderAttack) defender else attacker
                val editActualStat = if (usesDefenderAttack) callbacks::onSetDefenderActualStat
                    else callbacks::onSetAttackerActualStat
                val stepActualStat = if (usesDefenderAttack) callbacks::onStepDefenderActualStat
                    else callbacks::onStepAttackerActualStat
                val editSp = if (usesDefenderAttack) callbacks::onDefenderSpChange
                    else callbacks::onAttackerSpChange
                val editNature = if (usesDefenderAttack) callbacks::onDefenderNatureSignChange
                    else callbacks::onAttackerNatureSignChange
                val editStage = if (usesDefenderAttack) callbacks::onDefenderStageChange
                    else callbacks::onAttackerStageChange

                if (usesDefenderAttack) {
                    Text(
                        text = "攻撃(防御側)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                StatAndSpStepperRow(
                    statLabel = when {
                        usesDefenderAttack -> null
                        primaryAtkStat == StatType.DEF -> "防御"
                        primaryAtkStat == StatType.SPA -> "特攻"
                        else -> "攻撃"
                    },
                    actualStat = if (usesDefenderAttack) StatCalculator.calculateAll(defender)[primaryAtkStat]
                        else stats[primaryAtkStat],
                    sp = statSource.spread[primaryAtkStat],
                    onSetActualStat = { editActualStat(primaryAtkStat, it) },
                    onStepActualStat = { stepActualStat(primaryAtkStat, it) },
                    onSpChange = { editSp(primaryAtkStat, it) },
                    accentColor = tone.accent,
                    resetKey = "${statSource.species.id}_${primaryAtkStat}_${usesDefenderAttack}"
                )
                NatureAndStageRow(
                    natureSign = statSource.nature.modifierFor(primaryAtkStat).toSign(),
                    onNatureSignChange = { editNature(primaryAtkStat, it) },
                    stage = statSource.stages[primaryAtkStat],
                    onStageChange = { editStage(primaryAtkStat, it) }
                )

                // Ability & Item Pickers (with 1-tap clear × when selected)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionPickerChip(
                        prefix = "特性",
                        value = abilityName,
                        canClear = attacker.abilityId != null,
                        onClear = { callbacks.onSelectAttackerAbility(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.ATTACKER_ABILITY) },
                        modifier = Modifier.weight(1f)
                    )
                    SectionItemPickerChip(
                        prefix = "道具",
                        value = itemName,
                        itemId = item?.id,
                        itemCategory = item?.category,
                        canClear = attacker.itemId != null,
                        onClear = { callbacks.onSelectAttackerItem(null) },
                        onClick = { callbacks.onOpenPicker(CalcPickerTarget.ATTACKER_ITEM) },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(
                    visible = attacker.abilityId == BattleIds.SUPREME_OVERLORD,
                    enter = expandVertically(ExpressiveMotion.expandVerticalSpec()) + fadeIn(ExpressiveMotion.fastEffects()),
                    exit = shrinkVertically(ExpressiveMotion.expandVerticalSpec()) + fadeOut(ExpressiveMotion.fastEffects())
                ) {
                    SupremeOverlordPanel(
                        count = field.powerConditions.alliedFaintCountOnEntry,
                        onSelect = callbacks::onSetSupremeOverlordCount
                    )
                }

                HorizontalDivider(color = tone.border.copy(alpha = 0.6f))

                AttackMoveRow(
                    move = move,
                    finalPower = damageResult?.finalMovePower ?: move.basePower,
                    effectiveMoveType = damageResult?.effectiveMoveType ?: move.type,
                    attacker = attacker,
                    defender = defender,
                    attackerMaxHp = stats.hp,
                    field = field,
                    tone = tone,
                    callbacks = callbacks
                )

                // Quick 4-Move 1-Tap Chips Row
                if (quickMoves.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickMoves.take(4).forEach { qm ->
                            val selected = qm.id == move.id
                            val qPal = LocalTypeColorScheme.current[qm.type.toVisualKey()]
                            val chipBg = if (selected) {
                                qPal.container
                                    .copy(alpha = 0.24f)
                                    .compositeOver(MaterialTheme.colorScheme.surfaceContainerLowest)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                            Surface(
                                shape = if (selected) ChampUiTokens.ControlShape else CircleShape,
                                color = chipBg,
                                border = BorderStroke(
                                    width = if (selected) 1.1.dp else ChampUiTokens.SubtleBorderWidth,
                                    color = if (selected) {
                                        qPal.accent.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    }
                                ),
                                modifier = Modifier
                                    .heightIn(min = 29.dp)
                                    .clip(if (selected) ChampUiTokens.ControlShape else CircleShape)
                                    .clickable { callbacks.onSelectMove(qm) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val powerText = if (qm.basePower > 0) "${qm.basePower}" else "変"
                                    Text(
                                        text = buildAnnotatedString {
                                            append(qm.nameJa)
                                            append(" ")
                                            withStyle(
                                                SpanStyle(
                                                    color = qPal.accent,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            ) {
                                                append(powerText)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            qPal.onContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // STRICT CONTEXTUAL SPEED UI: ONLY appears when Gyro Ball / Electro Ball is selected!
                val defStats = StatCalculator.calculateAll(defender)
                val speedDetail = damageResult?.speedDetail
                val isGyroBall = move.specialRule == MoveSpecialRule.GYRO_BALL
                val attackerPresetLabel = if (isGyroBall) "自分最遅" else "自分最速"
                val attackerPresetSpeed = if (isGyroBall) {
                    StatCalculator.calculateOtherStat(attacker.species.baseStats.spe, 0, NatureModifier.DOWN)
                } else {
                    StatCalculator.calculateOtherStat(
                        attacker.species.baseStats.spe,
                        StatSpread.MAX_PER_STAT,
                        NatureModifier.UP
                    )
                }
                val defenderPresetLabel = if (isGyroBall) "相手最速" else "相手無振"
                val defenderPresetSpeed = if (isGyroBall) {
                    StatCalculator.calculateOtherStat(
                        defender.species.baseStats.spe,
                        StatSpread.MAX_PER_STAT,
                        NatureModifier.UP
                    )
                } else {
                    StatCalculator.calculateOtherStat(defender.species.baseStats.spe, 0, NatureModifier.NEUTRAL)
                }
                ContextualSpeedPanel(
                    state = ContextualSpeedState(
                        visible = move.isSpeedDependent,
                        attackerSpeed = speedDetail?.attackerEffectiveSpeed ?: stats.spe,
                        defenderSpeed = speedDetail?.defenderEffectiveSpeed ?: defStats.spe,
                        attackerPresetLabel = attackerPresetLabel,
                        attackerPresetSpeed = attackerPresetSpeed,
                        isAttackerPresetActive = field.powerConditions.attackerSpeedOverride == attackerPresetSpeed,
                        defenderPresetLabel = defenderPresetLabel,
                        defenderPresetSpeed = defenderPresetSpeed,
                        isDefenderPresetActive = field.powerConditions.defenderSpeedOverride == defenderPresetSpeed,
                        resetKey = Triple(attacker.species.id, defender.species.id, move.id)
                    ),
                    onAttackerSpeedChange = callbacks::onSetAttackerSpeedOverride,
                    onDefenderSpeedChange = callbacks::onSetDefenderSpeedOverride
                )

                // Attack Checkboxes / Toggle Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val atkConditionalAbility = conditionalAbilityToggleLabel(attacker.abilityId, isAttacker = true)
                    if (atkConditionalAbility != null) {
                        val isOn = when (attacker.abilityId) {
                            BattleIds.GUTS, BattleIds.TOXIC_BOOST -> attacker.hasStatusAbilityBoost()
                            BattleIds.SLOW_START -> attacker.abilityActive
                            else -> attacker.isAbilityBoosted
                        }
                        ExpressiveMorphToggleChip(
                            label = atkConditionalAbility,
                            selected = isOn,
                            onToggle = callbacks::onToggleAttackerAbilityBoosted,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    if (shouldShowGroundedToggle(attacker)) {
                        ExpressiveMorphToggleChip(
                            label = "接地",
                            selected = attacker.isGroundedOverride == true,
                            onToggle = callbacks::onToggleAttackerGrounded,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    ExpressiveMorphToggleChip(
                        label = "やけど",
                        selected = attacker.status == StatusCondition.BURN,
                        onToggle = callbacks::onToggleAttackerBurn,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "急所",
                        selected = field.isCriticalHit,
                        onToggle = callbacks::onToggleCriticalHit,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    ExpressiveMorphToggleChip(
                        label = "てだすけ",
                        selected = field.attackerSide.helpingHand,
                        onToggle = callbacks::onToggleHelpingHand,
                        selectedContainerColor = tone.headerContainer,
                        selectedContentColor = tone.headerOnContainer
                    )
                    if (field.format == BattleFormat.DOUBLES) {
                        val allyCount = field.attackerSide.activeAllyAbilityCount()
                        ExpressiveMorphToggleChip(
                            label = if (allyCount > 0) "味方の特性（${allyCount}件）" else "味方の特性",
                            selected = allyCount > 0,
                            onToggle = { showAllyAbilitiesSheet = true },
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                    if (field.format == BattleFormat.DOUBLES && move.isSpread) {
                        ExpressiveMorphToggleChip(
                            label = "単体当て(1.0x)",
                            selected = field.isSingleTargetOverride,
                            onToggle = callbacks::onToggleSingleTargetOverride,
                            selectedContainerColor = tone.headerContainer,
                            selectedContentColor = tone.headerOnContainer
                        )
                    }
                }
            }
        }
    }

    if (showAllyAbilitiesSheet && field.format == BattleFormat.DOUBLES) {
        AllyAbilitiesBottomSheet(
            attackerSide = field.attackerSide,
            onTogglePowerSpot = callbacks::onTogglePowerSpot,
            onToggleBattery = callbacks::onToggleBattery,
            onToggleSteelySpirit = callbacks::onToggleSteelySpirit,
            onTogglePlusMinus = callbacks::onTogglePlusMinus,
            onToggleFlowerGift = callbacks::onToggleFlowerGift,
            onDismiss = { showAllyAbilitiesSheet = false }
        )
    }
}

private data class AllyAbilityOption(
    val title: String,
    val conditionDesc: String,
    val checked: Boolean,
    val onToggle: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllyAbilitiesBottomSheet(
    attackerSide: com.pokechamp.calc.domain.model.SideConditions,
    onTogglePowerSpot: () -> Unit,
    onToggleBattery: () -> Unit,
    onToggleSteelySpirit: () -> Unit,
    onTogglePlusMinus: () -> Unit,
    onToggleFlowerGift: () -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = listOf(
        AllyAbilityOption(
            title = "パワースポット",
            conditionDesc = "条件: 味方の攻撃技の威力 1.3倍",
            checked = attackerSide.powerSpot,
            onToggle = onTogglePowerSpot
        ),
        AllyAbilityOption(
            title = "バッテリー",
            conditionDesc = "条件: 味方の特殊技の威力 1.3倍",
            checked = attackerSide.battery,
            onToggle = onToggleBattery
        ),
        AllyAbilityOption(
            title = "はがねのせいしん",
            conditionDesc = "条件: はがねタイプ技の威力 1.5倍（本人特性とは別枠で重複）",
            checked = attackerSide.steelySpirit,
            onToggle = onToggleSteelySpirit
        ),
        AllyAbilityOption(
            title = "プラス／マイナス",
            conditionDesc = "条件: 攻撃側の特性がプラスまたはマイナス時に特攻 1.5倍",
            checked = attackerSide.plusMinus,
            onToggle = onTogglePlusMinus
        ),
        AllyAbilityOption(
            title = "フラワーギフト",
            conditionDesc = "条件: 天候がはれ時に物理攻撃（ボディプレス除く）の攻撃 1.5倍（本人特性とは別枠で重複）",
            checked = attackerSide.flowerGift,
            onToggle = onToggleFlowerGift
        )
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "味方の特性（ダブル）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "味方の場にいるポケモンの特性による火力補正（本人の特性と別枠で判定）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            options.forEachIndexed { index, opt ->
                val shape = ListItemDefaults.segmentedShapes(index = index, count = options.size).shape
                Surface(
                    shape = shape,
                    color = if (opt.checked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .clickable { opt.onToggle() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = opt.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = opt.conditionDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = opt.checked,
                            onCheckedChange = { opt.onToggle() }
                        )
                    }
                }
            }
        }
    }
}
