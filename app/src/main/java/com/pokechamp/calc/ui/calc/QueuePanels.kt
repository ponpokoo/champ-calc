package com.pokechamp.calc.ui.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.engine.resolveDamageMove
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.components.AbilityQuickPickerSheet
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ItemQuickPickerSheet
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.NatureSegmentedSelector
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.StatAndSpStepperRow
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme

internal fun List<TimelineStep.AttackSnapshot>.queueStats(
    defender: BattleSide,
    attacking: Boolean
): List<StatType> = buildSet {
    if (!attacking) add(StatType.HP)
    for (step in this@queueStats) {
        val move = resolveDamageMove(step.attacker, step.defenderFor(defender), step.move, step.field)
        if (!attacking) {
            add(move.defenseStat)
            if (move.usesDefenderAttack) add(StatType.ATK)
        } else if (!move.usesDefenderAttack) {
            add(move.attackStat)
        }
        if (move.isSpeedDependent) add(StatType.SPE)
    }
    if (!attacking && size == 1) addAll(listOf(StatType.DEF, StatType.SPD))
}.sortedBy { it.ordinal }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QueuePanels(state: CalcUiState, model: CalcViewModel, onEditHp: () -> Unit) {
    val start = state.timelineStart ?: return
    val attacks = state.timelineSteps.filterIsInstance<TimelineStep.AttackSnapshot>()
    val groups = attacks.groupBy { it.attacker.species.queueIdentityKey }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val active = groups[selected] ?: groups.values.firstOrNull()
    val startHpText = state.timelineResult?.startHpRange?.let { range ->
        val hpText = if (range.hasMultipleCandidates) "${range.minHp}〜${range.maxHp}" else "${range.maxHp}"
        val compact = LocalConfiguration.current.screenWidthDp < 380 || LocalDensity.current.fontScale > 1.1f
        if (compact) "開始HP $hpText/${start.maxHp}" else "開始HP $hpText/${start.maxHp}（${range.percent}%）"
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BuildPanel(
            state = state,
            model = model,
            side = start.defender,
            attacks = attacks,
            attacking = false,
            subtitle = startHpText,
            onEditHp = onEditHp
        )
        if (active != null) {
            BuildPanel(
                state = state,
                model = model,
                side = active.first().attacker,
                attacks = active,
                attacking = true
            ) {
                if (groups.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        groups.forEach { (id, rows) ->
                            val isSelected = rows === active
                            val attackerSide = rows.first().attacker
                            Surface(
                                shape = CircleShape,
                                color = ChampUiTokens.neutralContainer(isSelected),
                                contentColor = ChampUiTokens.neutralContent(isSelected),
                                border = ChampUiTokens.neutralBorder(isSelected),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(CircleShape)
                                    .clickable { selected = id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PokemonSpriteIcon(
                                        species = attackerSide.species,
                                        isMegaEvolved = attackerSide.gimmick is GimmickState.MegaEvolved || attackerSide.species.isMega,
                                        size = 20.dp
                                    )
                                    Text(
                                        text = attackerSide.species.nameJa,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        val berry = (listOf(start.defender) + attacks.filter { it.enabled }.map { it.defenderFor(start.defender) })
            .any { it.itemActive && it.itemId in listOf(BattleIds.SITRUS_BERRY, BattleIds.ORAN_BERRY) }
        if (berry && state.timelineSteps.any {
                it is TimelineStep.FixedEvent && it.enabled && it.eventType == FixedEventType.SITRUS_BERRY
            }
        ) {
            Surface(
                shape = ChampUiTokens.ControlShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = ChampUiTokens.subtleBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_warning),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "きのみの自動回復と手動のオボン回復が両方設定されています。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildPanel(
    state: CalcUiState,
    model: CalcViewModel,
    side: BattleSide,
    attacks: List<TimelineStep.AttackSnapshot>,
    attacking: Boolean,
    subtitle: String? = null,
    onEditHp: (() -> Unit)? = null,
    selector: @Composable () -> Unit = {}
) {
    val start = state.timelineStart ?: return
    val tones = LocalSectionToneScheme.current
    val tone = if (attacking) tones.attack else tones.defense
    val label = if (attacking) "攻撃側" else "防御側"
    val badgeLabel = if (attacking) "攻撃" else "防御"
    val roleIcon = if (attacking) R.drawable.ic_swords else R.drawable.ic_shield
    var expanded by rememberSaveable { mutableStateOf(false) }
    var both by rememberSaveable { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "queuePanelExpandArrow"
    )
    val primary = attacks.queueStats(start.defender, attacking)
    val stats = StatCalculator.calculateAll(side)
    val summary = primary.joinToString(" ") { it.shortLabel + stats[it] }
    val category = attacks.firstOrNull()?.let {
        resolveDamageMove(it.attacker, it.defenderFor(start.defender), it.move, it.field).category
    }
    fun adjust(next: BattleSide) = model.adjust(attacking, side, next)

    Surface(
        shape = ChampUiTokens.SubCardShape,
        color = tone.cardContainer,
        border = BorderStroke(ChampUiTokens.SubtleBorderWidth, tone.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = tone.headerContainer,
                    contentColor = tone.headerOnContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            painter = painterResource(roleIcon),
                            contentDescription = null,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                PokemonSpriteIcon(
                    species = side.species,
                    isMegaEvolved = side.gimmick is GimmickState.MegaEvolved || side.species.isMega,
                    size = 30.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = side.species.nameJa,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle != null) {
                        AutoShrinkSingleLineText(
                            text = subtitle,
                            style = ExpressiveTextStyles.microNumeric.copy(fontSize = 11.sp, lineHeight = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = summary,
                    style = ExpressiveTextStyles.microNumeric.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                    contentDescription = if (expanded) "${label}の個体調整を閉じる" else "${label}の個体調整を開く",
                    tint = tone.accent,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(arrowRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(ExpressiveMotion.defaultEffects()) + fadeIn(ExpressiveMotion.fastEffects()),
                exit = shrinkVertically(ExpressiveMotion.defaultEffects()) + fadeOut(ExpressiveMotion.fastEffects())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = tone.border.copy(alpha = 0.55f))
                    selector()

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = ChampUiTokens.subtleBorder()
                        ) {
                            Text(
                                text = "残りSP ${side.spread.remaining}/66",
                                style = ExpressiveTextStyles.microNumeric.copy(fontSize = 11.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        if (onEditHp != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = tone.accent,
                                border = BorderStroke(0.9.dp, tone.border),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onEditHp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_edit),
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "HP編集",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        if (!attacking && !primary.containsAll(listOf(StatType.DEF, StatType.SPD))) {
                            Surface(
                                shape = CircleShape,
                                color = if (both) tone.accent else MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = if (both) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                                border = if (both) null else ChampUiTokens.subtleBorder(),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { both = !both }
                            ) {
                                Text(
                                    text = "B/D両方",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = ChampUiTokens.neutralContainer(all),
                            contentColor = ChampUiTokens.neutralContent(all),
                            border = ChampUiTokens.neutralBorder(all),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { all = !all }
                        ) {
                            Text(
                                text = if (all) "必要な能力のみ" else "全能力を表示",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (all) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val visible = when {
                        all -> StatType.entries
                        !attacking && both -> (primary + listOf(StatType.DEF, StatType.SPD)).distinct().sortedBy { it.ordinal }
                        else -> primary
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (stat in visible) key(side.species.id, stat) {
                            StatAndSpStepperRow(
                                queueLayout = true,
                                statLabel = statLabelJa(stat),
                                actualStat = stats[stat],
                                sp = side.spread[stat],
                                onSetActualStat = { adjust(side.withActualStat(stat, it, category)) },
                                onStepActualStat = { adjust(side.stepActualStat(stat, it)) },
                                onSpChange = { adjust(side.copy(spread = side.spread.withStat(stat, it, enforceTotalCap = true))) },
                                accentColor = tone.accent,
                                resetKey = side.species.id + stat.name
                            )
                            if (stat != StatType.HP) {
                                NatureSegmentedSelector(
                                    natureSign = side.nature.modifierFor(stat).toSign(),
                                    onNatureSignChange = { sign ->
                                        adjust(side.copy(nature = resolveNatureForStatSign(side.nature, stat, sign, category)))
                                    },
                                    touchHeight = 40.dp,
                                    visualHeight = 32.dp
                                )
                            }
                        }
                    }

                    QueueEquipment(state, side, ::adjust)
                }
            }
        }
    }
}

@Composable
private fun QueueEquipment(state: CalcUiState, side: BattleSide, adjust: (BattleSide) -> Unit) {
    var itemOpen by remember { mutableStateOf(false) }
    var abilityOpen by remember { mutableStateOf(false) }
    val item = state.allItems.firstOrNull { it.id == side.itemId }
    val ability = state.allAbilities.firstOrNull { it.id == side.abilityId }
    val locked = MegaItemSync.requiredMegaStoneIdFor(side.species, state.allSpecies) != null
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionPickerChip(
            prefix = "特性",
            value = ability?.nameJa ?: "なし",
            onClick = { abilityOpen = true },
            modifier = Modifier.weight(1f)
        )
        if (locked) {
            Surface(
                shape = ChampUiTokens.ControlShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = ChampUiTokens.subtleBorder(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!item?.id.isNullOrBlank()) {
                        ItemSpriteIcon(
                            itemId = item.id,
                            category = item.category,
                            size = 18.dp
                        )
                    }
                    AutoShrinkSingleLineText(
                        text = item?.nameJa ?: "メガストーン",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        minFontSize = 10.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "固定",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            SectionItemPickerChip(
                prefix = "道具",
                value = item?.nameJa ?: "なし",
                itemId = item?.id,
                itemCategory = item?.category,
                onClick = { itemOpen = true },
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (abilityOpen) {
        AbilityQuickPickerSheet(
            title = "特性を選択",
            abilities = state.allAbilities,
            speciesAbilityIds = side.species.orderedAbilityIds(state.timelineStart?.field?.format ?: state.field.format),
            onSelect = { adjust(side.withAbility(it)) },
            onDismiss = { abilityOpen = false }
        )
    }
    if (itemOpen) {
        ItemQuickPickerSheet(
            items = state.allItems,
            compatibleMegaStoneIds = MegaItemSync.megaFormsFor(side.species, state.allSpecies).map { it.requiredItemId }.toSet(),
            onSelect = { adjust(side.copy(itemId = it?.id, itemActive = it != null)) },
            onDismiss = { itemOpen = false }
        )
    }
}

private enum class QueueBadgeGroup {
    ATTACK,
    DEFENSE,
    FIELD
}

private data class QueueBadgeItem(
    val label: String,
    val group: QueueBadgeGroup
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QueueBadges(step: TimelineStep.AttackSnapshot, start: TimelineStart, first: BattleSide?) {
    val tones = LocalSectionToneScheme.current
    val def = step.defenderFor(start.defender)
    val field = step.field
    val badges = buildList {
        fun collectSide(side: BattleSide, base: BattleSide?, group: QueueBadgeGroup) {
            for (stat in StatType.entries.drop(1)) {
                val rank = side.stages[stat]
                if (rank != 0) add(QueueBadgeItem(stat.shortLabel + (if (rank > 0) "+" else "") + rank, group))
            }
            if (base != null && base.itemId != side.itemId) {
                add(QueueBadgeItem(if (side.itemId == null) "道具なし" else "道具変更", group))
            }
            if (base != null && base.species.id != side.species.id) {
                add(QueueBadgeItem(side.species.nameJa, group))
            }
            if (side.status != StatusCondition.NONE) {
                add(QueueBadgeItem(side.status.labelJa, group))
            }
        }
        collectSide(step.attacker, first, QueueBadgeGroup.ATTACK)
        collectSide(def, start.defender, QueueBadgeGroup.DEFENSE)
        if (field.isCriticalHit) add(QueueBadgeItem("急所", QueueBadgeGroup.FIELD))
        if (field.attackerSide.helpingHand) add(QueueBadgeItem("てだすけ", QueueBadgeGroup.FIELD))
        if (field.defenderSide.run { reflect || lightScreen || auroraVeil }) add(QueueBadgeItem("壁", QueueBadgeGroup.FIELD))
        if (field.weather != Weather.NONE) add(QueueBadgeItem(field.weather.labelJa, QueueBadgeGroup.FIELD))
        if (field.terrain != Terrain.NONE) add(QueueBadgeItem(field.terrain.labelJa, QueueBadgeGroup.FIELD))
    }
    if (badges.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            badges.forEach { badge ->
                val (containerColor, contentColor, border) = when (badge.group) {
                    QueueBadgeGroup.ATTACK -> Triple(
                        tones.attack.headerContainer,
                        tones.attack.headerOnContainer,
                        BorderStroke(0.7.dp, tones.attack.border)
                    )
                    QueueBadgeGroup.DEFENSE -> Triple(
                        tones.defense.headerContainer,
                        tones.defense.headerOnContainer,
                        BorderStroke(0.7.dp, tones.defense.border)
                    )
                    QueueBadgeGroup.FIELD -> Triple(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        null
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = containerColor,
                    contentColor = contentColor,
                    border = border
                ) {
                    Text(
                        text = badge.label,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
