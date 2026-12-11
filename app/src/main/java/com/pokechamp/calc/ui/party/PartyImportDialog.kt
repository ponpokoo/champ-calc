package com.pokechamp.calc.ui.party

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.pokechamp.calc.R
import com.pokechamp.calc.data.master.ImportedPartyMember
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.ItemCategory
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.ui.components.AppTopHeaderBar
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.ExpressiveConnectedButtonGroup
import com.pokechamp.calc.ui.components.ItemSpriteIcon
import com.pokechamp.calc.ui.components.PokemonSpriteIcon
import com.pokechamp.calc.ui.components.SlimPillButton
import com.pokechamp.calc.ui.components.SystemNavigationBarProtection
import com.pokechamp.calc.ui.components.TypePillBadge
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.toVisualKey

@Composable
internal fun PartyImportDialog(state: PartyImportState, callbacks: PartyScreenCallbacks) {
    val preview = state.preview
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    fun handleBackOrDismiss() {
        if (state.isSaving) return
        focusManager.clearFocus()
        if (preview != null) {
            callbacks.onUpdatePartyImport { it.copy(preview = null) }
        } else {
            callbacks.onDismissPartyImport()
        }
    }

    Dialog(
        onDismissRequest = ::handleBackOrDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, dialogView)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }

        BackHandler {
            handleBackOrDismiss()
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Shared 48dp Top Header Bar unified with Editor & Main screens
                AppTopHeaderBar(
                    contentPadding = PaddingValues(start = 4.dp, end = 12.dp),
                    horizontalSpacing = 4.dp
                ) {
                    IconButton(
                        onClick = ::handleBackOrDismiss,
                        enabled = !state.isSaving,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(
                                if (preview == null) R.drawable.ic_close else R.drawable.ic_arrow_back
                            ),
                            contentDescription = if (preview == null) "閉じる" else "入力に戻る",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    AutoShrinkSingleLineText(
                        text = if (preview == null) "パーティをインポート" else "取り込み内容の確認",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )

                    if (preview == null || preview.canSave) {
                        val actionEnabled = if (preview == null) state.text.isNotBlank() else !state.isSaving
                        val actionLabel = when {
                            preview == null -> "内容を確認"
                            state.isSaving -> "保存中..."
                            else -> "新規保存"
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = actionEnabled,
                                    role = Role.Button,
                                    onClickLabel = actionLabel,
                                    onClick = {
                                        focusManager.clearFocus()
                                        if (preview == null) {
                                            callbacks.onPreviewPartyImport()
                                        } else {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            callbacks.onSavePartyImport()
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (actionEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                },
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shadowElevation = if (actionEnabled) 2.dp else 0.dp,
                                modifier = Modifier.height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (preview != null) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_save),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = actionLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Horizontal))
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (preview == null) {
                        // Step 1: Paste / Input Step
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ポケソル・Showdown テキスト",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SlimPillButton(
                                    label = "貼り付け",
                                    iconRes = R.drawable.ic_content_copy,
                                    iconSize = 14.dp,
                                    horizontalPadding = 10.dp,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClickLabel = "クリップボードから貼り付け",
                                    onClick = {
                                        val clip = clipboard.getText()?.text
                                        if (clip.isNullOrBlank()) {
                                            Toast.makeText(context, "クリップボードにテキストがありません", Toast.LENGTH_SHORT).show()
                                        } else {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            callbacks.onUpdatePartyImport { it.copy(text = clip) }
                                        }
                                    }
                                )
                                SlimPillButton(
                                    label = "クリア",
                                    enabled = state.text.isNotBlank(),
                                    horizontalPadding = 10.dp,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    onClickLabel = "入力をクリア",
                                    onClick = {
                                        callbacks.onUpdatePartyImport { it.copy(text = "") }
                                    }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.text,
                            onValueChange = { text -> callbacks.onUpdatePartyImport { it.copy(text = text) } },
                            placeholder = {
                                Text(
                                    text = "ポケソルの構築テキスト、または Pokémon Showdown のチームテキストをここに貼り付けてください。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 10,
                            maxLines = 18
                        )

                        if (state.text.lineSequence().any { it.trimStart().startsWith("EVs:", true) }) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .toggleable(
                                            value = state.showdownChampions,
                                            role = Role.Checkbox,
                                            onValueChange = { checked ->
                                                callbacks.onUpdatePartyImport { it.copy(showdownChampions = checked) }
                                            }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(checked = state.showdownChampions, onCheckedChange = null)
                                    Text(
                                        text = "ShowdownのChampionsチーム（EVs欄をSPとして解釈）",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else {
                        // Step 2: Rich Preview & Party Meta Step
                        preview.error?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        state.saveError?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (preview.canSave) {

                            val countText = if (preview.memberCount == preview.members.size) {
                                "${preview.memberCount}体"
                            } else {
                                "${preview.members.size}体中 ${preview.memberCount}体"
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "${countText}を新規パーティとして保存します",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )

                                    if (preview.members.any { it.notes.isNotEmpty() }) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "⚠ 取り込みに関する注意があります。各ポケモンの注記を確認してください。",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = state.name,
                                        onValueChange = { name -> callbacks.onUpdatePartyImport { it.copy(name = name) } },
                                        placeholder = { Text("パーティ名（任意・未入力なら自動命名）") },
                                        singleLine = true,
                                        enabled = !state.isSaving,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    ExpressiveConnectedButtonGroup(
                                        items = BattleFormat.entries,
                                        selectedItem = state.format,
                                        onSelect = { format -> callbacks.onUpdatePartyImport { it.copy(format = format) } },
                                        labelProvider = { it.labelJa },
                                        minHeight = 42.dp
                                    )
                                }
                            }
                        }

                        // Preview cards matching PartyDetailSlotCard style
                        preview.members.forEach { member ->
                            ImportedMemberPreviewCard(member = member)
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Spacer(Modifier.windowInsetsBottomHeight(edgeToEdgeSystemInsets))
                }
            }
            SystemNavigationBarProtection(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ImportedMemberPreviewCard(member: ImportedPartyMember) {
    val species = member.species


    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (species != null) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (species != null) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (species == null) {
                Text(
                    text = member.sourceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            } else {
                val displayName = if (member.nickname.isNotBlank()) {
                    "${member.nickname}（${species.nameJa}）"
                } else {
                    species.nameJa
                }
                val isMega = species.isMega
                val item = member.item
                val showItemBadge = item != null && !(isMega && item.category == ItemCategory.MEGA_STONE)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PokemonSpriteIcon(
                            species = species,
                            isMegaEvolved = isMega,
                            size = 48.dp
                        )
                        if (showItemBadge && item != null) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(20.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                                shadowElevation = 1.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    ItemSpriteIcon(
                                        itemId = item.id,
                                        category = item.category,
                                        size = 15.dp
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            TypePillBadge(type = species.primaryType.toVisualKey(), compact = true)
                            val sec = species.secondaryType
                            if (sec != null && sec != species.primaryType) {
                                TypePillBadge(type = sec.toVisualKey(), compact = true)
                            }
                        }

                        Text(
                            text = "${item?.nameJa ?: "道具なし"}・${member.nature.labelJa}・${member.ability?.nameJa ?: "特性なし"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val spText = StatType.entries
                            .filter { member.spread[it] > 0 }
                            .joinToString(" ") { "${it.shortLabel}${member.spread[it]}" }
                            .ifBlank { "SP無振り" }
                        Text(
                            text = spText,
                            style = ExpressiveTextStyles.statNumeric.copy(
                                fontSize = 13.sp,
                                lineHeight = 16.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val validMoves = member.moves.filterNotNull()
                if (validMoves.isNotEmpty()) {
                    PartyMoveMiniGrid(moves = validMoves)
                }
            }

            if (member.notes.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (species != null) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    contentColor = if (species != null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        member.notes.forEach { note ->
                            Text(
                                text = "・$note",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
