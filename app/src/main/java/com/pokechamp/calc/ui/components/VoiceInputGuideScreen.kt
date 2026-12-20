package com.pokechamp.calc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokechamp.calc.R
import com.pokechamp.calc.ui.theme.AppThemeMode
import com.pokechamp.calc.ui.theme.ChampUiTokens
import com.pokechamp.calc.ui.theme.ChampionsCalcTheme
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import kotlinx.coroutines.launch

@Composable
fun VoiceInputGuideScreen(
    onBack: () -> Unit,
    canTryVoice: Boolean,
    onTryVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sections = VoiceInputGuideCatalog.sections
    val systemInsets = edgeToEdgeSystemInsets
    val bottomInset = with(LocalDensity.current) { systemInsets.getBottom(this).toDp() }
    val listState = rememberLazyListState()
    val chipRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()

    val activeSectionIndex by remember(sections.size) {
        derivedStateOf {
            when {
                sections.isEmpty() -> 0
                !listState.canScrollForward && listState.firstVisibleItemIndex > 0 -> sections.lastIndex
                listState.firstVisibleItemIndex == 0 -> 0
                else -> (listState.firstVisibleItemIndex - 1).coerceIn(0, sections.lastIndex)
            }
        }
    }

    LaunchedEffect(activeSectionIndex) {
        val visible = chipRowState.layoutInfo.visibleItemsInfo.any { it.index == activeSectionIndex }
        if (!visible) {
            if (reduceMotion) {
                chipRowState.scrollToItem(activeSectionIndex)
            } else {
                chipRowState.animateScrollToItem(activeSectionIndex)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        VoiceGuideTopBar(
            canTryVoice = canTryVoice,
            onBack = onBack,
            onTryVoice = onTryVoice
        )

        VoiceGuideTocBar(
            sections = sections,
            activeIndex = activeSectionIndex,
            chipRowState = chipRowState,
            reduceMotion = reduceMotion,
            onSelectSection = { sectionIndex ->
                val targetListIndex = sectionIndex + 1
                coroutineScope.launch {
                    if (reduceMotion) {
                        listState.scrollToItem(targetListIndex)
                    } else {
                        listState.animateScrollToItem(targetListIndex)
                    }
                }
            },
            modifier = Modifier.windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal))
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(systemInsets.only(WindowInsetsSides.Horizontal)),
            contentPadding = PaddingValues(
                start = ChampUiTokens.ListScreenHorizontalPadding,
                top = 12.dp,
                end = ChampUiTokens.ListScreenHorizontalPadding,
                bottom = 20.dp + bottomInset
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "intro") {
                VoiceGuideIntroCard(intro = VoiceInputGuideCatalog.intro)
            }

            itemsIndexed(
                items = sections,
                key = { _, section -> section.id.name }
            ) { _, section ->
                VoiceGuideSectionCard(section = section)
            }
        }
    }
}

@Composable
private fun VoiceGuideTopBar(
    canTryVoice: Boolean,
    onBack: () -> Unit,
    onTryVoice: () -> Unit
) {
    AppTopHeaderBar(
        contentPadding = PaddingValues(start = 6.dp, end = 10.dp),
        horizontalSpacing = 4.dp
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "前の画面に戻る",
                    onClick = onBack
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = "戻る",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }

        Text(
            text = "音声入力ガイド",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (canTryVoice) {
            SlimPillButton(
                label = "試す",
                onClick = onTryVoice,
                iconRes = R.drawable.ic_mic,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                onClickLabel = "音声入力を開く"
            )
        }
    }
}

@Composable
private fun VoiceGuideTocBar(
    sections: List<VoiceGuideSection>,
    activeIndex: Int,
    chipRowState: androidx.compose.foundation.lazy.LazyListState,
    reduceMotion: Boolean,
    onSelectSection: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorSpec = if (reduceMotion) {
        ExpressiveMotion.reducedMotionSpec<androidx.compose.ui.graphics.Color>()
    } else {
        ExpressiveMotion.fastEffects()
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                state = chipRowState,
                contentPadding = PaddingValues(horizontal = ChampUiTokens.ListScreenHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(
                    items = sections,
                    key = { _, section -> "toc_${section.id.name}" }
                ) { index, section ->
                    val isSelected = index == activeIndex
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        animationSpec = colorSpec,
                        label = "voiceGuideTocBg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = colorSpec,
                        label = "voiceGuideTocFg"
                    )
                    val borderColor = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .semantics { selected = isSelected }
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "${section.id.title}へ移動",
                                onClick = { onSelectSection(index) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = bgColor,
                            contentColor = fgColor,
                            border = BorderStroke(if (isSelected) 1.dp else 0.8.dp, borderColor),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = section.id.chipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun VoiceGuideIntroCard(intro: VoiceGuideIntro) {
    Surface(
        shape = ChampUiTokens.CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = ChampUiTokens.subtleBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = intro.headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = ChampUiTokens.SubCardShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = intro.firstExampleCaption,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = intro.firstExample,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                intro.steps.forEachIndexed { index, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceGuideSectionCard(section: VoiceGuideSection) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = section.id.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = ChampUiTokens.CardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = ChampUiTokens.subtleBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                section.blocks.forEachIndexed { index, block ->
                    VoiceGuideBlockContent(
                        block = block,
                        showTopDividerForSubHeading = index > 0
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceGuideBlockContent(
    block: VoiceGuideBlock,
    showTopDividerForSubHeading: Boolean
) {
    when (block) {
        is VoiceGuideBlock.LeadText -> {
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        is VoiceGuideBlock.SubHeading -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showTopDividerForSubHeading) {
                    Spacer(Modifier.height(2.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                }
                Text(
                    text = block.text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        is VoiceGuideBlock.SpeechExample -> {
            SpeechExampleCard(phrase = block.phrase, caption = block.caption)
        }

        is VoiceGuideBlock.ExampleRows -> {
            ExampleRowsCard(rows = block.rows)
        }

        is VoiceGuideBlock.StatReadingGrid -> {
            StatReadingGridContent(pairs = block.pairs)
        }

        is VoiceGuideBlock.TwoColumnTable -> {
            TwoColumnTableCard(table = block)
        }

        is VoiceGuideBlock.ChipGroup -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = block.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    block.items.forEach { item ->
                        Surface(
                            shape = ChampUiTokens.SmallBadgeShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = ChampUiTokens.subtleBorder()
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        is VoiceGuideBlock.BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "・",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        is VoiceGuideBlock.NoteBox -> {
            Surface(
                shape = ChampUiTokens.ControlShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        is VoiceGuideBlock.FaqList -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                block.items.forEach { faq ->
                    Surface(
                        shape = ChampUiTokens.SubCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = ChampUiTokens.subtleBorder(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = faq.question,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = faq.answer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeechExampleCard(
    phrase: String,
    caption: String?
) {
    Surface(
        shape = ChampUiTokens.SubCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = ChampUiTokens.subtleBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mic),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = phrase,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 23.dp)
                )
            }
        }
    }
}

@Composable
private fun ExampleRowsCard(rows: List<VoiceGuideRow>) {
    Surface(
        shape = ChampUiTokens.SubCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = ChampUiTokens.subtleBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (row.isSpeechPrimary) {
                        Text(
                            text = row.primary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = row.secondary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = row.primary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = row.secondary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatReadingGridContent(
    pairs: List<Pair<VoiceGuideStatReading, VoiceGuideStatReading>>
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        pairs.forEach { (left, right) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatReadingCell(item = left, modifier = Modifier.weight(1f))
                StatReadingCell(item = right, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatReadingCell(
    item: VoiceGuideStatReading,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = ChampUiTokens.ControlShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = ChampUiTokens.subtleBorder(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = ChampUiTokens.SmallBadgeShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(
                    text = item.symbol,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                AutoShrinkSingleLineText(
                    text = item.reading,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    minFontSize = 11.sp
                )
                AutoShrinkSingleLineText(
                    text = item.statName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minFontSize = 9.5.sp
                )
            }
        }
    }
}

@Composable
private fun TwoColumnTableCard(table: VoiceGuideBlock.TwoColumnTable) {
    Surface(
        shape = ChampUiTokens.SubCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = ChampUiTokens.subtleBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = table.leftHeader,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.15f)
                )
                Text(
                    text = table.rightHeader,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.85f)
                )
            }
            table.rows.forEachIndexed { index, (left, right) ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutoShrinkSingleLineText(
                        text = left,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        minFontSize = 11.sp,
                        modifier = Modifier.weight(1.15f)
                    )
                    AutoShrinkSingleLineText(
                        text = right,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        minFontSize = 11.sp,
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceInputGuideScreenPreview() {
    ChampionsCalcTheme(themeMode = AppThemeMode.LIGHT, dynamicColor = false) {
        VoiceInputGuideScreen(
            onBack = {},
            canTryVoice = true,
            onTryVoice = {}
        )
    }
}
