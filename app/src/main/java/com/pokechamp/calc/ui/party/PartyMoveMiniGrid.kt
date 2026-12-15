package com.pokechamp.calc.ui.party

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.toVisualKey

@Composable
internal fun PartyMoveMiniGrid(
    moves: List<MoveData>,
    modifier: Modifier = Modifier
) {
    val visibleMoves = moves.take(4)
    val rows = visibleMoves.chunked(2)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { rowMoves ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowMoves.forEach { move ->
                    PartyMoveChip(
                        move = move,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowMoves.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun PartyMoveChip(
    move: MoveData,
    modifier: Modifier = Modifier
) {
    val typeColors = LocalTypeColorScheme.current
    val dotColor = typeColors[move.type.toVisualKey()].accent
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = ChampUiTokens.subtleBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = move.nameJa,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Minimal neutral pill button matching CalcHistoryCard's action button, using only
 * a subtle role-tinted border to distinguish Attack / Defense cleanly without icons.
 */
@Composable
internal fun PartyCalcSendButton(
    isAttack: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val sectionTones = LocalSectionToneScheme.current
    val borderColor = if (isAttack) sectionTones.attack.border else sectionTones.defense.border
    val label = if (isAttack) "攻撃へ" else "防御へ"
    val onClickLabel = if (isAttack) "攻撃側として計算画面へ送る" else "防御側として計算画面へ送る"
    val alpha = if (enabled) 1f else 0.45f

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = alpha),
            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            border = BorderStroke(1.dp, borderColor.copy(alpha = alpha)),
            modifier = Modifier.height(32.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
