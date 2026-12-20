package com.pokechamp.calc.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import com.pokechamp.calc.ui.calc.QueueScreen
import com.pokechamp.calc.ui.calc.hasQueueEdits
import com.pokechamp.calc.ui.calc.manualAttackCount
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pokechamp.calc.R
import com.pokechamp.calc.data.local.CalcHistoryRepository
import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.UserPreferences
import com.pokechamp.calc.data.local.UserPreferencesRepository
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.ui.calc.CalcScreen
import com.pokechamp.calc.ui.calc.CalcViewModel
import com.pokechamp.calc.ui.components.AutoShrinkSingleLineText
import com.pokechamp.calc.ui.components.SystemNavigationBarProtection
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.restoreVoiceInputs
import com.pokechamp.calc.ui.components.rememberVoicePlayer
import com.pokechamp.calc.ui.components.VoiceDialogCallbacks
import com.pokechamp.calc.ui.components.VoiceInputDialog
import com.pokechamp.calc.ui.components.VoiceInputGuideScreen
import com.pokechamp.calc.ui.components.edgeToEdgeSystemInsets
import com.pokechamp.calc.ui.history.CalcHistoryScreen
import com.pokechamp.calc.ui.history.CalcHistoryViewModel
import com.pokechamp.calc.ui.party.PartyScreen
import com.pokechamp.calc.ui.party.PartyViewModel
import com.pokechamp.calc.ui.settings.SettingsScreen
import com.pokechamp.calc.ui.settings.SettingsViewModel
import com.pokechamp.calc.ui.theme.AppThemeMode
import com.pokechamp.calc.ui.theme.ChampionsCalcTheme
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class AppDestination(
    val labelJa: String,
    @DrawableRes val iconRes: Int
) {
    CALC("計算", R.drawable.ic_calculate),
    QUEUE("キュー", R.drawable.ic_queue_list),
    HISTORY("履歴", R.drawable.ic_history),
    PARTY("パーティ", R.drawable.ic_groups)
}

private val NavPillHeight = 60.dp
private val NavPillVerticalPadding = 6.dp

private enum class RootOverlay {
    MAIN,
    SETTINGS,
    VOICE_GUIDE
}

/**
 * Root Composable entry point for MainActivity.
 * Features a sleek Material 3 Expressive Floating 4-Tab Bottom Pill Navigation
 * (計算 / キュー / 履歴 / パーティ) shared cleanly across all screens with zero ads.
 */
@Composable
fun PokeChampAppRoot(
    localPartyRepository: LocalPartyRepository,
    userPreferencesRepository: UserPreferencesRepository,
    masterDataRepository: MasterDataRepository,
    calcHistoryRepository: CalcHistoryRepository,
    modifier: Modifier = Modifier
) {
    val prefs by userPreferencesRepository.preferences.collectAsState(initial = UserPreferences())
    var tabHistory by rememberSaveable { mutableStateOf(arrayListOf(AppDestination.CALC)) }
    val currentDestination = tabHistory.last()
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var isVoiceGuideOpen by rememberSaveable { mutableStateOf(false) }
    var voiceDialogOpen by remember { mutableStateOf(false) }
    var openedPartyId by rememberSaveable { mutableStateOf<Long?>(null) }
    var boxSearchFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val navPillFootprint = with(density) {
        (NavPillHeight.roundToPx() + 2 * NavPillVerticalPadding.roundToPx()).toDp()
    }
    val hideNavForSearch = currentDestination == AppDestination.PARTY && boxSearchFocused &&
        WindowInsets.ime.getBottom(density) > 0

    fun openTab(destination: AppDestination) {
        if (destination != tabHistory.last()) {
            tabHistory = ArrayList(tabHistory + destination)
        }
    }

    val isPartyDetailOpen = currentDestination == AppDestination.PARTY && openedPartyId != null
    BackHandler(enabled = isVoiceGuideOpen || isSettingsOpen || isPartyDetailOpen || tabHistory.size > 1) {
        when {
            isVoiceGuideOpen -> isVoiceGuideOpen = false
            isSettingsOpen -> isSettingsOpen = false
            tabHistory.last() == AppDestination.PARTY && openedPartyId != null -> openedPartyId = null
            tabHistory.size > 1 -> tabHistory = ArrayList(tabHistory.dropLast(1))
        }
    }

    val scrollScope = rememberCoroutineScope()
    val calcScrollState = rememberScrollState()
    val queueListState = rememberLazyListState()
    val queueContent = rememberSaveableStateHolder()
    val editScrollState = rememberScrollState()
    val historyListState = rememberLazyListState()
    val partyScreenState = rememberSaveableStateHolder()
    val partyScrollRequests = remember { Channel<Unit>(Channel.CONFLATED) }
    val partyScrollRequestsFlow = remember(partyScrollRequests) { partyScrollRequests.receiveAsFlow() }

    val calcViewModel: CalcViewModel = viewModel(
        factory = CalcViewModel.Factory(
            userPreferencesRepository = userPreferencesRepository,
            masterDataRepository = masterDataRepository,
            calcHistoryRepository = calcHistoryRepository,
            localPartyRepository = localPartyRepository
        )
    )

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            userPreferencesRepository = userPreferencesRepository,
            onDefaultBattleFormatChanged = calcViewModel::onDefaultBattleFormatChanged
        )
    )

    val calcState by calcViewModel.uiState.collectAsState()
    val settingsState by settingsViewModel.uiState.collectAsState()

    val voicePlayer = rememberVoicePlayer(prefs.voiceSounds)
    var spokenInputs by remember { mutableStateOf<CalcUiState?>(null) }
    LaunchedEffect(calcState, currentDestination, isSettingsOpen, isVoiceGuideOpen) {
        val spoken = spokenInputs ?: return@LaunchedEffect
        if (currentDestination != AppDestination.CALC || isSettingsOpen || isVoiceGuideOpen || calcState.queueEdit != null ||
            calcState.restoreVoiceInputs(spoken) != calcState) {
            voicePlayer.stopResult()
            spokenInputs = null
        }
    }

    var pendingTab by rememberSaveable { mutableStateOf<AppDestination?>(null) }

    LaunchedEffect(calcState.queueEdit) {
        if (calcState.queueEdit != null) {
            voicePlayer.stop()
            voiceDialogOpen = false
        }
    }

    fun finishEdit(save: Boolean, destination: AppDestination = AppDestination.QUEUE) {
        if (!calcViewModel.finishEdit(save)) return
        // Remove the temporary calculator visit from the back stack.
        if (tabHistory.last() == AppDestination.CALC && tabHistory.size > 1) {
            tabHistory = ArrayList(tabHistory.dropLast(1))
        }
        openTab(destination)
    }

    fun leaveEditor(destination: AppDestination) {
        if (calcState.hasQueueEdits) pendingTab = destination else finishEdit(false, destination)
    }

    BackHandler(enabled = calcState.queueEdit != null && !isSettingsOpen && !isVoiceGuideOpen) { leaveEditor(AppDestination.QUEUE) }

    ChampionsCalcTheme(
        themeMode = AppThemeMode.LIGHT,
        dynamicColor = prefs.dynamicColor
    ) {
        if (voiceDialogOpen && !isVoiceGuideOpen && calcState.queueEdit == null) {
            VoiceInputDialog(
                player = voicePlayer,
                state = calcState,
                callbacks = VoiceDialogCallbacks(
                    onCommitCommand = { command ->
                        voiceDialogOpen = false
                        voicePlayer.stop()
                        val summary = calcViewModel.onApplyVoiceCommand(command, keepListening = false)
                        if (summary.isNotEmpty()) {
                            val applied = calcViewModel.uiState.value
                            spokenInputs = applied
                            applied.damageResult?.let { voicePlayer.result(it.koSummaryJa) }
                        }
                        openTab(AppDestination.CALC)
                    },
                    onDismiss = {
                        voicePlayer.stop()
                        voiceDialogOpen = false
                    },
                    onOpenGuide = {
                        voicePlayer.stop()
                        voiceDialogOpen = false
                        isVoiceGuideOpen = true
                    }
                )
            )
        }
        pendingTab?.let { destination ->
            AlertDialog(
                onDismissRequest = { pendingTab = null },
                title = { Text("編集中の変更を破棄しますか？") },
                confirmButton = {
                    TextButton(onClick = { pendingTab = null; finishEdit(false, destination) }) {
                        Text("破棄", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = { pendingTab = null }) { Text("編集を続ける") } }
            )
        }
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            val activeOverlay = when {
                isVoiceGuideOpen -> RootOverlay.VOICE_GUIDE
                isSettingsOpen -> RootOverlay.SETTINGS
                else -> RootOverlay.MAIN
            }
            AnimatedContent(
                targetState = activeOverlay,
                transitionSpec = {
                    fadeIn(ExpressiveMotion.fastEffects()) togetherWith
                        fadeOut(ExpressiveMotion.fastEffects())
                },
                label = "rootOverlayTransition"
            ) { overlay ->
                when (overlay) {
                    RootOverlay.VOICE_GUIDE -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            VoiceInputGuideScreen(
                                onBack = { isVoiceGuideOpen = false },
                                canTryVoice = calcState.queueEdit == null && !calcState.isLoading && calcState.catalog != null,
                                onTryVoice = {
                                    isVoiceGuideOpen = false
                                    isSettingsOpen = false
                                    voicePlayer.stop()
                                    voiceDialogOpen = true
                                }
                            )
                            SystemNavigationBarProtection(Modifier.matchParentSize())
                        }
                    }

                    RootOverlay.SETTINGS -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            SettingsScreen(
                                state = settingsState,
                                onSetDefaultDoubles = settingsViewModel::setDefaultDoubles,
                                onSetVoiceSound = settingsViewModel::setVoiceSound,
                                onSetDynamicColor = settingsViewModel::setDynamicColor,
                                onOpenVoiceGuide = { isVoiceGuideOpen = true },
                                onBack = { isSettingsOpen = false }
                            )
                            SystemNavigationBarProtection(Modifier.matchParentSize())
                        }
                    }

                    RootOverlay.MAIN -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val listBottomInset = if (hideNavForSearch) {
                            0.dp
                        } else {
                            val systemInsets = edgeToEdgeSystemInsets
                            with(density) { systemInsets.getBottom(this).toDp() } + navPillFootprint
                        }

                        AnimatedContent(
                            modifier = Modifier.fillMaxSize(),
                            targetState = currentDestination,
                            transitionSpec = {
                                fadeIn(ExpressiveMotion.fastEffects()) togetherWith
                                    fadeOut(ExpressiveMotion.fastEffects())
                            },
                            label = "appDestinationTransition"
                        ) { dest ->
                            when (dest) {
                                AppDestination.CALC -> CalcScreen(
                                    state = calcState,
                                    callbacks = calcViewModel,
                                    onOpenQueue = { openTab(AppDestination.QUEUE) },
                                    onFinishEdit = { finishEdit(it) },
                                    onOpenSettings = {
                                        voiceDialogOpen = false
                                        isSettingsOpen = true
                                    },
                                    modifier = if (calcState.isVoiceInputSheetOpen) Modifier.fillMaxSize()
                                        else Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Vertical))
                                            .padding(bottom = navPillFootprint),
                                    scrollState = if (calcState.queueEdit != null) editScrollState else calcScrollState
                                )

                                AppDestination.QUEUE -> queueContent.SaveableStateProvider(dest) {
                                    QueueScreen(
                                        state = calcState,
                                        model = calcViewModel,
                                        timelineListState = queueListState,
                                        bottomInset = listBottomInset,
                                        onCalculate = { openTab(AppDestination.CALC) },
                                        onEdit = { id ->
                                            if (calcViewModel.startEdit(id)) {
                                                scrollScope.launch { editScrollState.scrollTo(0) }
                                                openTab(AppDestination.CALC)
                                            }
                                        }
                                    )
                                }

                                AppDestination.HISTORY -> {
                                    val historyViewModel: CalcHistoryViewModel = viewModel(
                                        factory = CalcHistoryViewModel.Factory(
                                            calcHistoryRepository = calcHistoryRepository,
                                            masterDataRepository = masterDataRepository
                                        )
                                    )
                                    val historyState by historyViewModel.uiState.collectAsState()
                                    CalcHistoryScreen(
                                        state = historyState,
                                        onSendToCalc = { item ->
                                            if (calcViewModel.loadFromHistory(item.entity)) {
                                                val queue = calcViewModel.uiState.value.timelineStart != null
                                                if (queue) scrollScope.launch { queueListState.scrollToItem(0) }
                                                openTab(if (queue) AppDestination.QUEUE else AppDestination.CALC)
                                            }
                                        },
                                        onTogglePin = historyViewModel::togglePinned,
                                        onDeleteItem = historyViewModel::deleteResult,
                                        onClearAll = historyViewModel::clearAll,
                                        onBuildShareAllText = historyViewModel::buildShareAllText,
                                        listState = historyListState,
                                        bottomInset = listBottomInset
                                    )
                                }

                                AppDestination.PARTY -> {
                                    val partyViewModel: PartyViewModel = viewModel(
                                        factory = PartyViewModel.Factory(
                                            localPartyRepository = localPartyRepository,
                                            masterDataRepository = masterDataRepository,
                                            onRequestLoadToCalc = { savedItem, asAttacker ->
                                                calcViewModel.loadFromSavedPokemon(savedItem, asAttacker)
                                                openTab(AppDestination.CALC)
                                            }
                                        )
                                    )
                                    val partyState by partyViewModel.uiState.collectAsState()
                                    partyScreenState.SaveableStateProvider(AppDestination.PARTY) {
                                        PartyScreen(
                                            state = partyState,
                                            callbacks = partyViewModel,
                                            openedPartyId = openedPartyId,
                                            onOpenPartyDetail = { partyId ->
                                                partyViewModel.onSelectParty(partyId)
                                                openedPartyId = partyId
                                            },
                                            onClosePartyDetail = { openedPartyId = null },
                                            scrollToTopRequests = partyScrollRequestsFlow,
                                            bottomInset = listBottomInset,
                                            onBoxSearchFocusChanged = { boxSearchFocused = it }
                                        )
                                    }
                                }
                            }
                        }
                        if (currentDestination != AppDestination.CALC) {
                            SystemNavigationBarProtection(Modifier.matchParentSize())
                        }
                        if (!hideNavForSearch && !(currentDestination == AppDestination.CALC && calcState.isVoiceInputSheetOpen)) {
                            FloatingTabNavBar(
                                current = currentDestination,
                                queueCount = calcState.timelineSteps.manualAttackCount(),
                                showVoiceButton = calcState.queueEdit == null,
                                voiceEnabled = !calcState.isLoading && calcState.catalog != null,
                                onOpenVoice = {
                                    voicePlayer.stop()
                                    voiceDialogOpen = true
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
                                onSelect = { destination ->
                                    if (destination != tabHistory.last()) {
                                        if (calcState.queueEdit != null) leaveEditor(destination) else openTab(destination)
                                    } else {
                                        when (destination) {
                                            AppDestination.CALC -> scrollScope.launch {
                                                calcScrollState.animateScrollTo(0)
                                            }
                                            AppDestination.QUEUE -> scrollScope.launch {
                                                queueListState.animateScrollToItem(0)
                                            }
                                            AppDestination.HISTORY -> scrollScope.launch {
                                                if (historyListState.canScrollBackward) {
                                                    historyListState.animateScrollToItem(0)
                                                }
                                            }
                                            AppDestination.PARTY -> {
                                                if (openedPartyId != null) openedPartyId = null
                                                else partyScrollRequests.trySend(Unit)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingTabNavBar(
    current: AppDestination,
    queueCount: Int,
    showVoiceButton: Boolean,
    voiceEnabled: Boolean,
    onOpenVoice: () -> Unit,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val insets = if (current == AppDestination.CALC) {
        Modifier.navigationBarsPadding()
    } else {
        Modifier.windowInsetsPadding(edgeToEdgeSystemInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(insets)
            .padding(horizontal = 14.dp, vertical = NavPillVerticalPadding),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(NavPillHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingTabNavItem(
                    dest = AppDestination.CALC,
                    selected = current == AppDestination.CALC,
                    queueCount = queueCount,
                    onSelect = onSelect,
                    modifier = Modifier.weight(1f)
                )
                FloatingTabNavItem(
                    dest = AppDestination.QUEUE,
                    selected = current == AppDestination.QUEUE,
                    queueCount = queueCount,
                    onSelect = onSelect,
                    modifier = Modifier.weight(1f)
                )

                if (showVoiceButton) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "音声入力を開く"
                            }
                            .clickable(enabled = voiceEnabled, onClick = onOpenVoice)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mic),
                                contentDescription = null,
                                tint = if (voiceEnabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                FloatingTabNavItem(
                    dest = AppDestination.HISTORY,
                    selected = current == AppDestination.HISTORY,
                    queueCount = queueCount,
                    onSelect = onSelect,
                    modifier = Modifier.weight(1f)
                )
                FloatingTabNavItem(
                    dest = AppDestination.PARTY,
                    selected = current == AppDestination.PARTY,
                    queueCount = queueCount,
                    onSelect = onSelect,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FloatingTabNavItem(
    dest: AppDestination,
    selected: Boolean,
    queueCount: Int,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val showQueueBadge = dest == AppDestination.QUEUE && queueCount > 0
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "navPillBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "navPillFg"
    )

    Surface(
        modifier = modifier
            .fillMaxSize()
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                contentDescription = if (showQueueBadge) {
                    "${dest.labelJa}、${queueCount}件"
                } else {
                    dest.labelJa
                }
            }
            .clickable { onSelect(dest) },
        shape = CircleShape,
        color = bgColor,
        contentColor = fgColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
        ) {
            BadgedBox(badge = {
                if (showQueueBadge) {
                    Badge(
                        modifier = Modifier.offset(x = 6.dp, y = (-2).dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface
                    ) {
                        Text(
                            text = queueCount.toString(),
                            style = ExpressiveTextStyles.microNumeric.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }) {
                Icon(
                    painter = painterResource(dest.iconRes),
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(19.dp)
                )
            }
            AutoShrinkSingleLineText(
                text = dest.labelJa,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = fgColor,
                minFontSize = 9.5.sp
            )
        }
    }
}
