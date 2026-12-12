package com.pokechamp.calc.ui.calc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ExpressiveMorphToggleChip
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.toVisualKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FieldSectionCard(
    tone: SectionCardTone,
    field: FieldState,
    callbacks: CalcScreenCallbacks
) {
    val typeColors = LocalTypeColorScheme.current
    val selectedBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val selectedBorder = MaterialTheme.colorScheme.outline
    val unselectedBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val unselectedBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    val weatherOrder = remember {
        listOf(Weather.NONE, Weather.RAIN, Weather.SUN, Weather.SANDSTORM, Weather.SNOW)
    }
    val terrainOrder = remember {
        listOf(Terrain.NONE, Terrain.ELECTRIC, Terrain.GRASSY, Terrain.PSYCHIC, Terrain.MISTY)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = tone.cardContainer,
        border = BorderStroke(1.dp, tone.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section Colored Header Bar: "その他（場）"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tone.headerContainer)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_landscape),
                    contentDescription = null,
                    tint = tone.headerOnContainer,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "その他（場）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = tone.headerOnContainer
                )
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 対戦形式
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("対戦形式", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isSingles = field.format == BattleFormat.SINGLES
                        val isDoubles = field.format == BattleFormat.DOUBLES
                        val singlesShape = if (isSingles) RoundedCornerShape(12.dp) else CircleShape
                        val doublesShape = if (isDoubles) RoundedCornerShape(12.dp) else CircleShape

                        Surface(
                            shape = singlesShape,
                            color = if (isSingles) selectedBg else unselectedBg,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(
                                width = if (isSingles) 1.4.dp else 0.8.dp,
                                color = if (isSingles) selectedBorder else unselectedBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(singlesShape)
                                .clickable { callbacks.onSelectBattleFormat(BattleFormat.SINGLES) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_person),
                                    contentDescription = null,
                                    tint = if (isSingles) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = BattleFormat.SINGLES.labelJa,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSingles) FontWeight.Black else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            shape = doublesShape,
                            color = if (isDoubles) selectedBg else unselectedBg,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(
                                width = if (isDoubles) 1.4.dp else 0.8.dp,
                                color = if (isDoubles) selectedBorder else unselectedBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(doublesShape)
                                .clickable { callbacks.onSelectBattleFormat(BattleFormat.DOUBLES) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_groups),
                                    contentDescription = null,
                                    tint = if (isDoubles) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = BattleFormat.DOUBLES.labelJa,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isDoubles) FontWeight.Black else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // 天候: [なし | あめ | はれ | すな | ゆき]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("天候", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        weatherOrder.forEach { weather ->
                            val selected = field.weather == weather
                            val shape = if (selected) RoundedCornerShape(12.dp) else CircleShape
                            val dotColor = weather.toVisualKey()?.let { typeColors[it].accent }
                            val label = when (weather) {
                                Weather.SANDSTORM -> "すな"
                                else -> weather.labelJa
                            }
                            Surface(
                                shape = shape,
                                color = if (selected) selectedBg else unselectedBg,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.4.dp else 0.8.dp,
                                    color = if (selected) selectedBorder else unselectedBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(shape)
                                    .clickable { callbacks.onSelectWeather(weather) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                                ) {
                                    if (dotColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                    AutoShrinkSingleLineText(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        minFontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // フィールド: [なし | エレキ | グラス | サイコ | ミスト]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("フィールド", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        terrainOrder.forEach { terrain ->
                            val selected = field.terrain == terrain
                            val shape = if (selected) RoundedCornerShape(12.dp) else CircleShape
                            val dotColor = terrain.toVisualKey()?.let { typeColors[it].accent }
                            val label = when (terrain) {
                                Terrain.NONE -> "なし"
                                Terrain.ELECTRIC -> "エレキ"
                                Terrain.GRASSY -> "グラス"
                                Terrain.PSYCHIC -> "サイコ"
                                Terrain.MISTY -> "ミスト"
                            }
                            Surface(
                                shape = shape,
                                color = if (selected) selectedBg else unselectedBg,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.4.dp else 0.8.dp,
                                    color = if (selected) selectedBorder else unselectedBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(shape)
                                    .clickable { callbacks.onSelectTerrain(terrain) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                                ) {
                                    if (dotColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                    AutoShrinkSingleLineText(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        minFontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // その他の場の状態: じゅうりょく
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("場の状態", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpressiveMorphToggleChip(
                            label = "じゅうりょく",
                            selected = field.gravity,
                            onToggle = callbacks::onToggleGravity,
                            selectedContainerColor = selectedBg,
                            selectedContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
