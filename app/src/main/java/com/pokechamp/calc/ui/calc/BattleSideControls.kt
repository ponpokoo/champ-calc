package com.pokechamp.calc.ui.calc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.ui.components.AdaptivePokemonNameText
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.EffectiveTypeColumn
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.MegaFormPicker
import com.pokechamp.calc.ui.components.MegaToggleChip
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.SectionCardTone

@Composable
internal fun PokemonHeaderBlock(
    side: BattleSide,
    tone: SectionCardTone,
    allSpecies: List<PokemonSpecies>,
    onOpenPokemonPicker: (() -> Unit)?,
    onEditTypes: () -> Unit,
    onToggleMega: (String?) -> Unit,
    onToggleBattleForm: () -> Unit
) {
    val bs = side.species.baseStats
    val battleForm = BattleForm.fromSpecies(side.species)
    val megaForms = remember(side.species, allSpecies) {
        MegaItemSync.megaFormsFor(side.species, allSpecies)
    }
    val hasMega = megaForms.isNotEmpty() || side.species.isMega

    // Compact 2-row header: Left Sprite (48dp) + Center 2 rows (Name + Mega / Form / Base Stats) + Right Stacked Types
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(ChampUiTokens.SubCardShape)
                .clickable(enabled = onOpenPokemonPicker != null) { onOpenPokemonPicker?.invoke() },
            shape = ChampUiTokens.SubCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = ChampUiTokens.subtleBorder()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PokemonSpriteIcon(
                    species = side.species,
                    isMegaEvolved = side.gimmick is GimmickState.MegaEvolved || side.species.isMega,
                    size = 48.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    val nameStyle = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        lineHeight = 19.sp
                    )
                    val formSubStyle = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    )
                    val displayName = if (battleForm != null) {
                        side.species.nameJa.substringBefore('(').trimEnd()
                    } else {
                        side.species.nameJa
                    }
                    // Row 1: Pokemon Name (1 line if it fits, else semantic form wrap) + Inline Form / Mega Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AdaptivePokemonNameText(
                            nameJa = displayName,
                            isMega = side.species.isMega && battleForm == null,
                            primaryStyle = nameStyle,
                            secondaryStyle = formSubStyle,
                            modifier = Modifier.weight(1f)
                        )
                        if (battleForm != null) {
                            InlineBattleFormChip(
                                tone = tone,
                                form = battleForm,
                                onClick = onToggleBattleForm
                            )
                        } else if (hasMega) {
                            MegaFormPicker(side.species, side.itemId, megaForms, allSpecies, onToggleMega) { canChoose, stateDesc, clickLabel, onClick ->
                                MegaToggleChip(
                                    active = side.species.isMega,
                                    canChoose = canChoose,
                                    stateDesc = stateDesc,
                                    clickLabel = clickLabel,
                                    onClick = onClick,
                                    tone = tone
                                )
                            }
                        } else if (onOpenPokemonPicker != null) {
                            Text(
                                text = "▸",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Row 2: Compact hyphenated base stats (e.g. 108-130-95-80-85-102)
                    AutoShrinkSingleLineText(
                        text = "${bs.hp}-${bs.atk}-${bs.def}-${bs.spa}-${bs.spd}-${bs.spe}",
                        style = ExpressiveTextStyles.microNumeric.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        minFontSize = 8.sp,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Far Right: Stacked interactive type pills (2 rows matching the 56dp sprite height)
        EffectiveTypeColumn(
            types = side.effectiveTypes,
            isCustomized = side.customTypes != null,
            onClick = onEditTypes
        )
    }
}

@Composable
private fun InlineBattleFormChip(tone: SectionCardTone, form: BattleForm, onClick: () -> Unit) {
    val active = form.isAlternate
    val shape = if (active) RoundedCornerShape(10.dp) else CircleShape
    Surface(
        shape = shape,
        color = if (active) tone.headerContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = if (active) tone.headerOnContainer else tone.accent,
        border = BorderStroke(1.2.dp, tone.accent.copy(alpha = if (active) 0.9f else 0.55f)),
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .clickable(
                role = Role.Button,
                onClickLabel = "${form.other.label}に切り替え",
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = form.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun SectionPickerChip(
    prefix: String,
    value: String,
    canClear: Boolean = false,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(ChampUiTokens.ControlShape)
            .clickable(onClick = onClick),
        shape = ChampUiTokens.ControlShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = ChampUiTokens.subtleBorder()
    ) {
        Row(
            modifier = Modifier.padding(
                start = 8.dp,
                end = if (canClear && onClear != null) 3.dp else 8.dp,
                top = 5.dp,
                bottom = 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            AutoShrinkSingleLineText(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                minFontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            if (canClear && onClear != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "${prefix}をなしにする",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SectionItemPickerChip(
    prefix: String,
    value: String,
    itemId: String?,
    itemCategory: ItemCategory?,
    canClear: Boolean = false,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(ChampUiTokens.ControlShape)
            .clickable(onClick = onClick),
        shape = ChampUiTokens.ControlShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = ChampUiTokens.subtleBorder()
    ) {
        Row(
            modifier = Modifier.padding(
                start = 8.dp,
                end = if (canClear && onClear != null) 3.dp else 8.dp,
                top = 5.dp,
                bottom = 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!itemId.isNullOrBlank()) {
                ItemSpriteIcon(
                    itemId = itemId,
                    category = itemCategory,
                    size = 18.dp
                )
            } else {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            AutoShrinkSingleLineText(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                minFontSize = 10.sp,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f)
            )
            if (canClear && onClear != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "${prefix}をなしにする",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

internal fun shouldShowGroundedToggle(side: BattleSide): Boolean =
    side.isGroundedOverride == true ||
        PokemonType.FLYING in side.effectiveTypes ||
        (side.abilityActive && BattleIds.isLevitateAbility(side.abilityId)) ||
        (side.itemActive && side.itemId == BattleIds.AIR_BALLOON)

internal fun conditionalAbilityToggleLabel(abilityId: String?, isAttacker: Boolean): String? = when (abilityId) {
    BattleIds.GUTS -> if (isAttacker) "こんじょう発動" else null
    BattleIds.TOXIC_BOOST -> if (isAttacker) "どくぼうそう発動" else null
    BattleIds.FLASH_FIRE -> if (isAttacker) "もらいび発動" else null
    BattleIds.BLAZE -> if (isAttacker) "もうか発動" else null
    BattleIds.TORRENT -> if (isAttacker) "げきりゅう発動" else null
    BattleIds.OVERGROW -> if (isAttacker) "しんりょく発動" else null
    BattleIds.SWARM -> if (isAttacker) "むしのしらせ発動" else null
    BattleIds.ANALYTIC -> if (isAttacker) "アナライズ発動" else null
    BattleIds.PROTOSYNTHESIS -> "こだいかっせい発動"
    BattleIds.QUARK_DRIVE -> "クォークチャージ発動"
    BattleIds.UNBURDEN -> "かるわざ発動"
    BattleIds.SLOW_START -> "スロースタート発動"
    else -> null
}
