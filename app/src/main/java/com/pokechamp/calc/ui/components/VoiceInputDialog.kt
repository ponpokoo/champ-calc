package com.pokechamp.calc.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pokechamp.calc.BuildConfig
import com.pokechamp.calc.R
import com.pokechamp.calc.data.voice.VoiceModel
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.VoiceFieldNeeded
import com.pokechamp.calc.ui.calc.chooseVoiceCommand
import com.pokechamp.calc.ui.calc.missingVoiceFields
import com.pokechamp.calc.ui.calc.parseVoice
import com.pokechamp.calc.ui.calc.previewVoice
import com.pokechamp.calc.ui.calc.quickMovesFor
import com.pokechamp.calc.ui.calc.voiceDraftFor
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.LocalTypeColorScheme
import com.pokechamp.calc.ui.theme.PokemonTypeColorScheme
import com.pokechamp.calc.ui.theme.SectionCardTone
import com.pokechamp.calc.ui.theme.toVisualKey
import java.io.IOException
import kotlinx.coroutines.delay

data class VoiceInitialDraft(
    val text: String = "",
    val choices: List<String> = emptyList(),
    val errorMessage: String? = null,
    val startTyping: Boolean = false,
    val autoListen: Boolean = false
)

internal data class VoiceDialogCallbacks(
    val onCommitCommand: (ParsedVoiceCommand) -> Unit,
    val onDismiss: () -> Unit,
    val onOpenGuide: () -> Unit = {}
)

private enum class VoiceSlotAttention {
    NORMAL,
    NEEDS_CHECK,
    MISSING
}

private data class VoiceAdjustSlotAnalysis(
    val conflictFields: Set<VoiceFieldNeeded>,
    val slotWarnings: Map<VoiceFieldNeeded, String>,
    val unmappedWarnings: List<String>
)

private fun analyzeVoiceAdjust(
    state: CalcUiState,
    allChoices: List<String>,
    effectiveCommand: ParsedVoiceCommand?,
    warnings: List<String>,
    hasManualOverride: Boolean
): VoiceAdjustSlotAnalysis {
    val conflicts = linkedSetOf<VoiceFieldNeeded>()
    if (allChoices.size >= 2 && !hasManualOverride && state.catalog != null) {
        val parsed = allChoices.map { state.parseVoice(it, defending = false, target = null) }
        if (parsed.map { it.attackerSpecies?.id }.distinct().size > 1 ||
            parsed.map { it.attack to it.attackerActualStats }.distinct().size > 1
        ) {
            conflicts += VoiceFieldNeeded.ATTACKER
        }
        if (parsed.map { it.move?.id }.distinct().size > 1) {
            conflicts += VoiceFieldNeeded.MOVE
        }
        if (parsed.map { it.defenderSpecies?.id }.distinct().size > 1 ||
            parsed.map { Triple(it.defense, it.defenderActualStats, it.defenderHpPercent) }.distinct().size > 1
        ) {
            conflicts += VoiceFieldNeeded.DEFENDER
        }
    }

    val atkName = effectiveCommand?.attackerSpecies?.nameJa
    val defName = effectiveCommand?.defenderSpecies?.nameJa
    val slotWarnings = linkedMapOf<VoiceFieldNeeded, String>()
    val unmapped = mutableListOf<String>()
    warnings.forEach { warning ->
        val matchesAtk = atkName != null && warning.contains(atkName)
        val matchesDef = defName != null && warning.contains(defName)
        when {
            matchesAtk && !matchesDef -> slotWarnings.putIfAbsent(VoiceFieldNeeded.ATTACKER, warning)
            matchesDef && !matchesAtk -> slotWarnings.putIfAbsent(VoiceFieldNeeded.DEFENDER, warning)
            else -> unmapped += warning
        }
    }
    return VoiceAdjustSlotAnalysis(
        conflictFields = conflicts,
        slotWarnings = slotWarnings,
        unmappedWarnings = unmapped
    )
}

private fun buildDiffChoiceText(
    option: String,
    allOptions: List<String>,
    mutedColor: Color,
    highlightColor: Color
): AnnotatedString {
    val tokens = option.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty() || allOptions.size < 2) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
                append(option)
            }
        }
    }
    val allTokenLists = allOptions.map { it.trim().split(Regex("\\s+")).filter { tok -> tok.isNotEmpty() } }
    val sameLength = allTokenLists.all { it.size == tokens.size }
    val commonSet = if (sameLength) null else allTokenLists.map { it.toSet() }.reduce { acc, set -> acc intersect set }

    return buildAnnotatedString {
        tokens.forEachIndexed { index, token ->
            if (index > 0) append(" ")
            val isCommon = if (sameLength) {
                allTokenLists.all { it[index] == token }
            } else {
                token in commonSet.orEmpty()
            }
            if (isCommon) {
                withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Medium)) {
                    append(token)
                }
            } else {
                withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.ExtraBold)) {
                    append(token)
                }
            }
        }
    }
}

private enum class VoiceDialogPhase {
    CHECKING_MODEL,
    DOWNLOAD_PROMPT,
    DOWNLOADING,
    PERMISSION,
    STARTING,
    LISTENING,
    PROCESSING,
    ADJUST,
    ERROR
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceInputDialog(
    player: VoicePlayer,
    state: CalcUiState,
    callbacks: VoiceDialogCallbacks
) {
    val context = LocalContext.current
    val directory = remember(context) { context.noBackupFilesDir }
    val haptics = LocalHapticFeedback.current
    val trace = rememberVoiceTrace()
    val reduceMotion = rememberReduceMotion()
    val sectionTones = LocalSectionToneScheme.current
    val typeColors = LocalTypeColorScheme.current
    val freshState = remember(state) { state.voiceDraftFor(null) }
    val currentFreshState by rememberUpdatedState(freshState)
    val currentCallbacks by rememberUpdatedState(callbacks)

    var phase by remember {
        mutableStateOf(VoiceDialogPhase.CHECKING_MODEL)
    }
    var downloadRequested by rememberSaveable { mutableStateOf(false) }
    var downloadFailed by remember { mutableStateOf(false) }
    var downloadPercent by remember { mutableIntStateOf(0) }
    var recognizer by remember { mutableStateOf<VoiceRecognizer?>(null) }
    var feedback by remember { mutableStateOf<VoiceFeedback?>(null) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var deadline by remember { mutableStateOf<Long?>(null) }
    var speaking by remember { mutableStateOf(false) }
    var ending by remember { mutableStateOf(false) }
    var restart by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var editableText by rememberSaveable { mutableStateOf("") }
    var choices by remember { mutableStateOf(emptyList<String>()) }
    var slotAttacker by remember { mutableStateOf<PokemonSpecies?>(null) }
    var slotMove by remember { mutableStateOf<MoveData?>(null) }
    var slotDefender by remember { mutableStateOf<PokemonSpecies?>(null) }
    var picker by remember { mutableStateOf<VoiceFieldNeeded?>(null) }
    val earlyRetry = remember { EarlySpeechRetry() }

    val parsedFromText = remember(freshState.catalog, editableText) {
        if (editableText.isBlank() || freshState.catalog == null) null
        else freshState.parseVoice(editableText, defending = false, target = null)
    }
    val effectiveCommand = remember(parsedFromText, slotAttacker, slotMove, slotDefender, editableText) {
        val base = parsedFromText ?: if (slotAttacker != null || slotMove != null || slotDefender != null) {
            ParsedVoiceCommand(rawText = editableText)
        } else {
            null
        }
        base?.copy(
            attackerSpecies = slotAttacker ?: base.attackerSpecies,
            move = slotMove ?: base.move,
            defenderSpecies = slotDefender ?: base.defenderSpecies
        )?.takeUnless { it.isEmpty }
    }
    val missingFields = remember(freshState, effectiveCommand) {
        effectiveCommand?.let { freshState.missingVoiceFields(it) }
            ?: listOf(VoiceFieldNeeded.ATTACKER, VoiceFieldNeeded.MOVE, VoiceFieldNeeded.DEFENDER)
    }
    val previewWarnings = remember(freshState, effectiveCommand) {
        effectiveCommand?.let { freshState.previewVoice(it).warnings }.orEmpty()
    }
    val allChoices = remember(choices, parsedFromText) {
        (choices + parsedFromText?.alternatives.orEmpty()).distinct().filter { it.isNotBlank() }
    }
    val hasParserAmbiguity = !parsedFromText?.alternatives.isNullOrEmpty() &&
        slotAttacker == null && slotMove == null && slotDefender == null
    val canApplyAdjust = effectiveCommand != null && missingFields.isEmpty() && !hasParserAmbiguity

    fun clearSlotOverrides() {
        slotAttacker = null
        slotMove = null
        slotDefender = null
    }

    fun releaseRecognizer(cancel: Boolean) {
        val active = recognizer ?: return
        recognizer = null
        if (cancel) runCatching { active.cancel() }
        runCatching { active.destroy() }
    }

    fun stopListeningSilently(reason: String) {
        trace?.end(reason)
        restart = false
        deadline = null
        speaking = false
        audioLevel = 0f
        releaseRecognizer(cancel = true)
    }

    fun cancelAndDismiss(reason: String = "キャンセル") {
        stopListeningSilently(reason)
        currentCallbacks.onDismiss()
    }

    fun fail(message: String, prompt: VoicePrompt = VoicePrompt.FAILED) {
        player.prompt(prompt)
        restart = false
        deadline = null
        speaking = false
        audioLevel = 0f
        errorMessage = message
        phase = VoiceDialogPhase.ERROR
    }

    fun startListening(announce: Boolean = true) {
        if (recognizer != null) return
        if (announce) earlyRetry.reset()
        val stateNow = currentFreshState
        if (stateNow.catalog == null) {
            fail("データの読み込み中です。少し待ってからもう一度お試しください。")
            return
        }
        trace?.start(null, stateNow)
        ending = false
        speaking = false
        errorMessage = null
        phase = VoiceDialogPhase.STARTING

        val sr = runCatching {
            HubertSupport.create(context)
        }.getOrElse {
            trace?.end("開始失敗")
            fail("音声認識を開始できませんでした。もう一度お試しください。")
            return
        }
        recognizer = sr
        feedback = null
        sr.setFeedbackListener { update ->
            if (recognizer === sr) feedback = update
        }
        val startedAt = SystemClock.elapsedRealtime()
        var speechAt: Long? = null
        var receivedText = false
        fun recordFirstText(source: String) {
            if (!BuildConfig.DEBUG || receivedText) return
            trace?.first(source)
            receivedText = true
            val now = SystemClock.elapsedRealtime()
            Log.d("VoiceTiming", "dialog first=$source startMs=${now - startedAt} speechMs=${speechAt?.let { now - it }}")
        }

        sr.setRecognitionListener(object : RecognitionListener {
            private fun ordered(block: () -> Unit) {
                if (recognizer === sr) block()
            }

            override fun onReadyForSpeech(params: Bundle?) {
                if (recognizer !== sr || phase != VoiceDialogPhase.STARTING) return
                if (announce) sr.expectReadyTone = player.ready()
                phase = VoiceDialogPhase.LISTENING
                if (deadline == null) deadline = SystemClock.elapsedRealtime() + VOICE_DRAFT_WAIT_MS
            }

            override fun onBeginningOfSpeech() = ordered {
                if (recognizer !== sr || ending || phase == VoiceDialogPhase.PROCESSING) return@ordered
                if (speechAt == null) speechAt = SystemClock.elapsedRealtime()
                trace?.speech()
                speaking = true
                deadline = null
                phase = VoiceDialogPhase.LISTENING
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (recognizer === sr && phase == VoiceDialogPhase.LISTENING) {
                    audioLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onEndOfSpeech() = ordered {
                trace?.speechEnd()
                if (speaking) deadline = null
                audioLevel = 0f
                phase = VoiceDialogPhase.PROCESSING
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit

            override fun onResults(results: Bundle?) = ordered {
                val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty().filter { it.isNotBlank() }
                if (candidates.isNotEmpty()) {
                    recordFirstText("final")
                    trace?.received("final", candidates, "")
                }
                if (recognizer !== sr) return@ordered
                releaseRecognizer(cancel = false)
                deadline = null
                speaking = false
                audioLevel = 0f
                if (candidates.isEmpty()) {
                    trace?.end("候補なし")
                    fail("音声を聞き取れませんでした。もう一度話してください。", VoicePrompt.RETRY)
                    return@ordered
                }
                val activeState = currentFreshState
                val commands = candidates.map { activeState.parseVoice(it, defending = false, target = null) }
                val baseDecision = activeState.chooseVoiceCommand(commands, target = null)
                val decision = if (results?.getBoolean("hubert.hold") == true) {
                    baseDecision.copy(
                        autoApply = false,
                        ambiguous = true,
                        alternatives = results.getStringArrayList("hubert.options").orEmpty()
                    )
                } else {
                    baseDecision
                }
                trace?.decided(activeState, decision)
                val best = decision.best
                val mergedChoices = (
                    listOfNotNull(best?.rawText) +
                        decision.alternatives +
                        best?.alternatives.orEmpty() +
                        candidates
                    ).distinct().take(5)
                if (decision.autoApply && best != null) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    trace?.applied(best, automatic = true)
                    trace?.end("自動反映")
                    currentCallbacks.onCommitCommand(best)
                } else {
                    player.prompt(if (best == null) VoicePrompt.RETRY else adjustmentPrompt(
                        activeState.missingVoiceFields(best), activeState.previewVoice(best).warnings, decision.ambiguous
                    ))
                    trace?.end("認識保留")
                    clearSlotOverrides()
                    editableText = best?.rawText ?: candidates.first()
                    choices = mergedChoices
                    errorMessage = if (decision.ambiguous) "候補を確認してください" else null
                    phase = VoiceDialogPhase.ADJUST
                }
            }

            override fun onError(error: Int) = ordered {
                releaseRecognizer(cancel = false)
                audioLevel = 0f
                val silent = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                val elapsed = speechAt?.let { SystemClock.elapsedRealtime() - it }
                if (silent && earlyRetry.allow(elapsed, receivedText, ending)) {
                    trace?.earlyRetry(error, requireNotNull(elapsed))
                    speaking = false
                    deadline = null
                    restart = true
                    return@ordered
                }
                if (silent && !ending && !speaking && (deadline ?: 0L) > SystemClock.elapsedRealtime()) {
                    restart = true
                    return@ordered
                }
                deadline = null
                trace?.end("認識エラー $error")
                fail(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "音声を聞き取れませんでした。もう一度話してください。"
                        SpeechRecognizer.ERROR_AUDIO -> "マイクの入力に失敗しました。もう一度お試しください。"
                        SpeechRecognizer.ERROR_CLIENT -> "音声モデルの処理に失敗しました。もう一度お試しください。"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "マイクの使用が許可されていません。"
                        else -> "音声認識に失敗しました。もう一度話してください。"
                    },
                    if (silent) VoicePrompt.RETRY else VoicePrompt.FAILED
                )
            }
        })

        runCatching { sr.startListening() }.onFailure {
            trace?.end("開始失敗")
            releaseRecognizer(cancel = true)
            fail("音声認識を開始できませんでした。もう一度お試しください。")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startListening()
        } else {
            trace?.end("権限拒否")
            fail("マイクの使用が許可されていません。")
        }
    }

    fun startOrRequestPermission() {
        player.stop()
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            startListening()
        } else {
            phase = VoiceDialogPhase.PERMISSION
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun retryVoiceFromAdjust() {
        player.stop()
        clearSlotOverrides()
        editableText = ""
        choices = emptyList()
        errorMessage = null
        phase = VoiceDialogPhase.CHECKING_MODEL
    }

    fun stopListening() {
        trace?.stopping("手動停止")
        ending = true
        deadline = null
        if (phase == VoiceDialogPhase.PROCESSING) return
        if (phase != VoiceDialogPhase.LISTENING || !speaking) {
            cancelAndDismiss("手動停止")
            return
        }
        val active = recognizer ?: return
        phase = VoiceDialogPhase.PROCESSING
        runCatching { active.stopListening() }.onFailure {
            trace?.end("停止失敗")
            releaseRecognizer(cancel = true)
            fail("音声の処理に失敗しました。もう一度話してください。")
        }
    }

    fun confirmAdjust() {
        val command = effectiveCommand ?: return
        if (!canApplyAdjust) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        trace?.applied(command, automatic = false)
        trace?.end("手動反映")
        currentCallbacks.onCommitCommand(command)
    }

    DisposableEffect(Unit) {
        onDispose {
            trace?.end("画面終了")
            releaseRecognizer(cancel = true)
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && phase != VoiceDialogPhase.ADJUST) {
                cancelAndDismiss("バックグラウンド")
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(phase, downloadRequested) {
        if (phase != VoiceDialogPhase.CHECKING_MODEL && !downloadRequested) return@LaunchedEffect
        try {
            if (phase == VoiceDialogPhase.CHECKING_MODEL) {
                if (VoiceModel.installed(directory)) {
                    startOrRequestPermission()
                    return@LaunchedEffect
                }
                phase = VoiceDialogPhase.DOWNLOAD_PROMPT
            }
            if (downloadRequested) {
                downloadFailed = false
                phase = VoiceDialogPhase.DOWNLOADING
                VoiceModel.download(directory) { downloadPercent = it }
                downloadRequested = false
                startOrRequestPermission()
            }
        } catch (_: IOException) {
            downloadRequested = false
            player.prompt(VoicePrompt.FAILED)
            downloadFailed = true
            phase = VoiceDialogPhase.DOWNLOAD_PROMPT
        }
    }

    LaunchedEffect(restart) {
        if (restart) {
            delay(if (deadline == null) 80 else 300)
            if (restart) {
                restart = false
                startListening(announce = false)
            }
        }
    }

    LaunchedEffect(deadline) {
        val until = deadline ?: return@LaunchedEffect
        delay((until - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        if (deadline == until && !speaking && phase != VoiceDialogPhase.PROCESSING) {
            trace?.end("無音タイムアウト")
            releaseRecognizer(cancel = true)
            fail("音声を聞き取れませんでした。もう一度話してください。", VoicePrompt.RETRY)
        }
    }

    LaunchedEffect(phase, recognizer) {
        if (phase == VoiceDialogPhase.STARTING || phase == VoiceDialogPhase.PROCESSING) {
            delay(30_000L)
            trace?.end("応答タイムアウト")
            releaseRecognizer(cancel = true)
            fail("音声認識が応答しません。もう一度お試しください。")
        }
    }

    // Show quick picker sheets cleanly without overlapping a Dialog window.
    val activePicker = picker
    val catalog = freshState.catalog
    if (activePicker != null && catalog != null) {
        val currentAttacker = effectiveCommand?.attackerSpecies
        if (activePicker == VoiceFieldNeeded.MOVE && currentAttacker != null) {
            MoveQuickPickerSheet(
                title = "技を選択",
                catalog = catalog,
                species = currentAttacker,
                format = freshState.field.format,
                prioritizeDamaging = true,
                recommendedIds = freshState.quickMovesFor(currentAttacker).map { it.id },
                initialLearnableOnly = true,
                damageCalculableOnly = true,
                onSelect = { selected ->
                    slotMove = selected
                    errorMessage = null
                    picker = null
                },
                onDismiss = { picker = null }
            )
        } else if (activePicker != VoiceFieldNeeded.MOVE) {
            PokemonQuickPickerSheet(
                title = "${activePicker.label}を選択",
                catalog = catalog,
                recentIds = freshState.recentPokemonIds,
                format = freshState.field.format,
                onSelect = { selected ->
                    if (activePicker == VoiceFieldNeeded.ATTACKER) slotAttacker = selected
                    else slotDefender = selected
                    errorMessage = null
                    picker = null
                },
                onDismiss = { picker = null }
            )
        }
        return
    }

    val isListening = phase == VoiceDialogPhase.LISTENING
    val silence = (feedback as? VoiceFeedback.Silence)?.fraction
        ?.takeIf { isListening && speaking && it >= 0.2f }
    val activeVoice = phase == VoiceDialogPhase.STARTING ||
        phase == VoiceDialogPhase.LISTENING ||
        phase == VoiceDialogPhase.PROCESSING ||
        restart
    val smoothedAudioLevel by animateFloatAsState(
        targetValue = if (isListening) audioLevel else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "voiceDialogAudioLevel"
    )
    val accentColor = MaterialTheme.colorScheme.primary
    val borderColor by animateColorAsState(
        targetValue = when {
            phase == VoiceDialogPhase.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            activeVoice -> accentColor.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec() else ExpressiveMotion.fastEffects(),
        label = "voiceDialogBorder"
    )

    Dialog(
        onDismissRequest = { cancelAndDismiss("閉じる") },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .voiceAmbientGlow(
                        accentColor = accentColor,
                        audioLevel = smoothedAudioLevel,
                        active = activeVoice,
                        reduceMotion = reduceMotion
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = null,
                        tint = if (phase == VoiceDialogPhase.ERROR) MaterialTheme.colorScheme.error else accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    AutoShrinkSingleLineText(
                        text = if (phase == VoiceDialogPhase.ADJUST) "認識内容の調整" else "音声入力",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (trace != null) {
                        trace.Button(Modifier) {
                            if (activeVoice) {
                                stopListeningSilently("ログを表示")
                                phase = VoiceDialogPhase.ADJUST
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (phase != VoiceDialogPhase.CHECKING_MODEL && phase != VoiceDialogPhase.DOWNLOADING) {
                            IconButton(
                                onClick = {
                                    stopListeningSilently("ガイドを開く")
                                    player.stop()
                                    currentCallbacks.onOpenGuide()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_help_outline),
                                    contentDescription = "音声入力ガイドを開く",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { cancelAndDismiss("閉じる") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "音声入力を閉じる",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (phase) {
                        VoiceDialogPhase.CHECKING_MODEL -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 240.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "音声モデルを確認中…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                )
                            }
                        }

                        VoiceDialogPhase.DOWNLOAD_PROMPT -> {
                            Text(
                                text = "GitHub から音声モデル（約91 MiB）をダウンロードします。以降はオフラインで使えます。音声は端末内で処理します。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "「ガブリアス じしん アシレーヌ」のように、攻撃側・技・相手をまとめて話してください。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (downloadFailed) {
                                Text(
                                    text = "モデルを保存できませんでした。通信状態と空き容量を確認してください。",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { cancelAndDismiss("キャンセル") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("キャンセル")
                                }
                                Button(
                                    onClick = {
                                        downloadPercent = 0
                                        downloadRequested = true
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (downloadFailed) "再試行" else "ダウンロード", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        VoiceDialogPhase.DOWNLOADING -> {
                            Text(
                                text = "HuBERT v4 をダウンロード中　$downloadPercent%",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                            LinearProgressIndicator(
                                progress = { downloadPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { cancelAndDismiss("ダウンロード中止") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("キャンセル")
                                }
                            }
                        }

                        VoiceDialogPhase.PERMISSION,
                        VoiceDialogPhase.STARTING,
                        VoiceDialogPhase.LISTENING,
                        VoiceDialogPhase.PROCESSING -> {
                            val statusText = if (restart) {
                                "マイクを再開中…"
                            } else when (phase) {
                                VoiceDialogPhase.PERMISSION -> "マイクの許可を待っています"
                                VoiceDialogPhase.STARTING -> "マイクを準備中…"
                                VoiceDialogPhase.LISTENING -> when {
                                    silence != null -> "発話の終了待ち…"
                                    speaking -> "聞き取り中…"
                                    else -> "話しかけてください"
                                }
                                VoiceDialogPhase.PROCESSING ->
                                    (feedback as? VoiceFeedback.Stage)?.label ?: "音声を文字に変換中…"
                                else -> ""
                            }

                            val haloSize = if (reduceMotion || !isListening) {
                                80.dp
                            } else {
                                (76f + smoothedAudioLevel * 18f).dp
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(96.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isListening || phase == VoiceDialogPhase.STARTING) {
                                        Box(
                                            modifier = Modifier
                                                .size(haloSize)
                                                .clip(CircleShape)
                                                .background(
                                                    accentColor.copy(
                                                        alpha = if (reduceMotion) 0.14f else (0.10f + smoothedAudioLevel * 0.18f)
                                                    )
                                                )
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(68.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (phase == VoiceDialogPhase.PROCESSING) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 3.dp,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            } else {
                                                VoiceWaveformBars(
                                                    audioLevel = smoothedAudioLevel,
                                                    accentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    active = isListening || phase == VoiceDialogPhase.STARTING,
                                                    reduceMotion = reduceMotion
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                )

                                val hintTitle = when {
                                    phase == VoiceDialogPhase.PROCESSING -> "認識結果をまとめています"
                                    isListening && speaking -> "話し終わると自動で変換します"
                                    else -> "「ガブリアス じしん アシレーヌ」"
                                }
                                val hintSubtitle = when {
                                    phase == VoiceDialogPhase.PROCESSING -> "そのまま少しお待ちください"
                                    isListening && speaking -> "途中で切り上げる場合は「停止」を押してください"
                                    else -> "攻撃側・技・相手をまとめて話す"
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = hintTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = hintSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                VoiceEdgeProgressLine(
                                    deadline = if (isListening) deadline else null,
                                    silenceRemaining = silence?.let { 1f - it },
                                    durationMs = VOICE_DRAFT_WAIT_MS,
                                    indeterminate = phase == VoiceDialogPhase.STARTING ||
                                        phase == VoiceDialogPhase.PROCESSING ||
                                        phase == VoiceDialogPhase.PERMISSION ||
                                        restart,
                                    accentColor = accentColor,
                                    reduceMotion = reduceMotion,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }

                            Spacer(Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isListening && speaking) Arrangement.SpaceBetween else Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { cancelAndDismiss("キャンセル") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("キャンセル")
                                }

                                if (isListening && speaking) {
                                    Button(
                                        onClick = { stopListening() },
                                        enabled = !ending,
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("停止", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        VoiceDialogPhase.ADJUST -> {
                            val hasManualOverride = slotAttacker != null || slotMove != null || slotDefender != null
                            val analysis = remember(freshState, allChoices, effectiveCommand, previewWarnings, hasManualOverride) {
                                analyzeVoiceAdjust(
                                    state = freshState,
                                    allChoices = allChoices,
                                    effectiveCommand = effectiveCommand,
                                    warnings = previewWarnings,
                                    hasManualOverride = hasManualOverride
                                )
                            }
                            val showChoices = allChoices.size > 1 || (allChoices.isNotEmpty() && editableText !in allChoices)
                            val explicitError = errorMessage?.takeUnless { it == "候補を確認してください" }
                            val isAmbiguousNotice = (errorMessage == "候補を確認してください" || analysis.conflictFields.isNotEmpty()) &&
                                !hasManualOverride

                            val noticeStyle: VoiceSlotAttention
                            val noticeText: String
                            when {
                                missingFields.isNotEmpty() -> {
                                    noticeStyle = VoiceSlotAttention.MISSING
                                    noticeText = "「${missingFields.joinToString("・") { it.label }}」が聞き取れませんでした（タップして選択）"
                                }
                                explicitError != null -> {
                                    noticeStyle = VoiceSlotAttention.MISSING
                                    noticeText = explicitError
                                }
                                previewWarnings.isNotEmpty() -> {
                                    noticeStyle = VoiceSlotAttention.NEEDS_CHECK
                                    noticeText = if (analysis.unmappedWarnings.isNotEmpty()) {
                                        "${analysis.unmappedWarnings.first()}（確認して反映できます）"
                                    } else {
                                        val warnTargets = analysis.slotWarnings.keys.joinToString("・") { it.label }
                                        "${warnTargets}の数値・条件を確認してください（そのまま反映可）"
                                    }
                                }
                                isAmbiguousNotice -> {
                                    noticeStyle = VoiceSlotAttention.NEEDS_CHECK
                                    noticeText = if (analysis.conflictFields.isNotEmpty()) {
                                        "「${analysis.conflictFields.joinToString("・") { it.label }}」の候補が分かれています"
                                    } else {
                                        "候補を確認してください"
                                    }
                                }
                                else -> {
                                    noticeStyle = VoiceSlotAttention.NORMAL
                                    noticeText = "変えたい項目をタップしてください"
                                }
                            }

                            VoiceAdjustNoticeBanner(
                                text = noticeText,
                                attention = noticeStyle
                            )

                            // 1. Candidate chips first with diff tokens highlighted
                            if (showChoices) {
                                val choiceHeading = if (analysis.conflictFields.size == 1) {
                                    "${analysis.conflictFields.first().label}の候補から選ぶ"
                                } else {
                                    "候補から選ぶ"
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = choiceHeading,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        allChoices.forEach { option ->
                                            val selected = editableText == option && !hasManualOverride
                                            val chipMuted = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.68f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            val chipHighlight = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                            val chipText = remember(option, allChoices, chipMuted, chipHighlight) {
                                                buildDiffChoiceText(
                                                    option = option,
                                                    allOptions = allChoices,
                                                    mutedColor = chipMuted,
                                                    highlightColor = chipHighlight
                                                )
                                            }
                                            Surface(
                                                onClick = {
                                                    editableText = option
                                                    clearSlotOverrides()
                                                    errorMessage = null
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                                },
                                                border = BorderStroke(
                                                    width = if (selected) 1.5.dp else 0.9.dp,
                                                    color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
                                                )
                                            ) {
                                                Text(
                                                    text = chipText,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. 3-slot direct picker controls: Attacker / Move / Defender
                            val atkLabels = remember(effectiveCommand) {
                                buildList {
                                    effectiveCommand?.attackerActualStats?.forEach { (stat, v) -> add("${stat.shortLabel}$v") }
                                    addAll(effectiveCommand?.attack?.labels.orEmpty())
                                }
                            }
                            val defLabels = remember(effectiveCommand) {
                                buildList {
                                    effectiveCommand?.defenderActualStats?.forEach { (stat, v) -> add("${stat.shortLabel}$v") }
                                    addAll(effectiveCommand?.defense?.labels.orEmpty())
                                    effectiveCommand?.defenderHpPercent?.let { add("HP$it%") }
                                }
                            }
                            val fieldLabels = remember(effectiveCommand) {
                                buildList {
                                    val field = effectiveCommand?.field ?: return@buildList
                                    field.weather?.takeIf { it != Weather.NONE }?.let { add(it.labelJa) }
                                    field.terrain?.takeIf { it != Terrain.NONE }?.let { add(it.labelJa) }
                                    addAll(field.labels)
                                }.distinct()
                            }

                            fun attentionFor(field: VoiceFieldNeeded): VoiceSlotAttention = when {
                                field in missingFields -> VoiceSlotAttention.MISSING
                                field in analysis.conflictFields || field in analysis.slotWarnings -> VoiceSlotAttention.NEEDS_CHECK
                                else -> VoiceSlotAttention.NORMAL
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                VoiceAdjustPokemonSlotRow(
                                    roleLabel = "攻撃",
                                    tone = sectionTones.attack,
                                    species = effectiveCommand?.attackerSpecies,
                                    extraLabels = atkLabels,
                                    attention = attentionFor(VoiceFieldNeeded.ATTACKER),
                                    inlineWarning = analysis.slotWarnings[VoiceFieldNeeded.ATTACKER],
                                    onClick = { picker = VoiceFieldNeeded.ATTACKER }
                                )
                                VoiceAdjustMoveSlotRow(
                                    move = effectiveCommand?.move,
                                    typeColors = typeColors,
                                    attention = attentionFor(VoiceFieldNeeded.MOVE),
                                    onClick = {
                                        if (effectiveCommand?.attackerSpecies == null) {
                                            errorMessage = "先に攻撃側を選択してください"
                                        } else {
                                            picker = VoiceFieldNeeded.MOVE
                                        }
                                    }
                                )
                                VoiceAdjustPokemonSlotRow(
                                    roleLabel = "防御",
                                    tone = sectionTones.defense,
                                    species = effectiveCommand?.defenderSpecies,
                                    extraLabels = defLabels,
                                    attention = attentionFor(VoiceFieldNeeded.DEFENDER),
                                    inlineWarning = analysis.slotWarnings[VoiceFieldNeeded.DEFENDER],
                                    onClick = { picker = VoiceFieldNeeded.DEFENDER }
                                )
                            }

                            if (fieldLabels.isNotEmpty()) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    fieldLabels.forEach { label ->
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val applyButtonLabel = when {
                                missingFields.isNotEmpty() -> "${missingFields.first().label}を選択"
                                hasParserAmbiguity -> "候補を選択"
                                else -> "反映"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { retryVoiceFromAdjust() },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mic),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("話し直す")
                                }
                                Button(
                                    onClick = { confirmAdjust() },
                                    enabled = canApplyAdjust,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(applyButtonLabel, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        VoiceDialogPhase.ERROR -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_warning),
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = errorMessage ?: "音声を聞き取れませんでした。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { cancelAndDismiss("閉じる") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("閉じる")
                                }
                                Button(
                                    onClick = { startOrRequestPermission() },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("もう一度", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceAdjustNoticeBanner(
    text: String,
    attention: VoiceSlotAttention
) {
    val bgColor = when (attention) {
        VoiceSlotAttention.MISSING -> MaterialTheme.colorScheme.errorContainer
        VoiceSlotAttention.NEEDS_CHECK -> MaterialTheme.colorScheme.primaryContainer
        VoiceSlotAttention.NORMAL -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val fgColor = when (attention) {
        VoiceSlotAttention.MISSING -> MaterialTheme.colorScheme.onErrorContainer
        VoiceSlotAttention.NEEDS_CHECK -> MaterialTheme.colorScheme.onPrimaryContainer
        VoiceSlotAttention.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when (attention) {
        VoiceSlotAttention.MISSING -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        VoiceSlotAttention.NEEDS_CHECK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        VoiceSlotAttention.NORMAL -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val iconRes = when (attention) {
        VoiceSlotAttention.MISSING -> R.drawable.ic_warning
        VoiceSlotAttention.NEEDS_CHECK -> R.drawable.ic_info
        VoiceSlotAttention.NORMAL -> R.drawable.ic_info
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun VoiceAdjustStatusBadge(attention: VoiceSlotAttention) {
    if (attention == VoiceSlotAttention.NORMAL) return
    val isMissing = attention == VoiceSlotAttention.MISSING
    Surface(
        shape = CircleShape,
        color = if (isMissing) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (isMissing) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Text(
            text = if (isMissing) "未設定" else "要確認",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun VoiceAdjustPokemonSlotRow(
    roleLabel: String,
    tone: SectionCardTone,
    species: PokemonSpecies?,
    extraLabels: List<String>,
    attention: VoiceSlotAttention,
    inlineWarning: String?,
    onClick: () -> Unit
) {
    val containerColor = when (attention) {
        VoiceSlotAttention.MISSING -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        VoiceSlotAttention.NEEDS_CHECK -> MaterialTheme.colorScheme.surfaceContainerLowest
        VoiceSlotAttention.NORMAL -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderStroke = when (attention) {
        VoiceSlotAttention.MISSING -> BorderStroke(1.6.dp, MaterialTheme.colorScheme.error)
        VoiceSlotAttention.NEEDS_CHECK -> BorderStroke(1.6.dp, MaterialTheme.colorScheme.primary)
        VoiceSlotAttention.NORMAL -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = tone.headerContainer,
                contentColor = tone.headerOnContainer
            ) {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (species != null) {
                PokemonSpriteIcon(
                    species = species,
                    isMegaEvolved = species.isMega,
                    size = 28.dp
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                AutoShrinkSingleLineText(
                    text = species?.nameJa ?: "未設定（タップして選択）",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (species != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
                if (extraLabels.isNotEmpty()) {
                    Text(
                        text = extraLabels.joinToString(" / "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (inlineWarning != null) {
                    Text(
                        text = inlineWarning,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            VoiceAdjustStatusBadge(attention)
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = "${roleLabel}を変更",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun VoiceAdjustMoveSlotRow(
    move: MoveData?,
    typeColors: PokemonTypeColorScheme,
    attention: VoiceSlotAttention,
    onClick: () -> Unit
) {
    val typeVisual = move?.type?.toVisualKey()?.let { typeColors[it] }
    val containerColor = when (attention) {
        VoiceSlotAttention.MISSING -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        VoiceSlotAttention.NEEDS_CHECK -> MaterialTheme.colorScheme.surfaceContainerLowest
        VoiceSlotAttention.NORMAL -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderStroke = when (attention) {
        VoiceSlotAttention.MISSING -> BorderStroke(1.6.dp, MaterialTheme.colorScheme.error)
        VoiceSlotAttention.NEEDS_CHECK -> BorderStroke(1.6.dp, MaterialTheme.colorScheme.primary)
        VoiceSlotAttention.NORMAL -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = "技",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            AutoShrinkSingleLineText(
                text = move?.nameJa ?: "未設定（タップして選択）",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (move != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.weight(1f)
            )
            if (move != null && typeVisual != null) {
                Surface(
                    shape = CircleShape,
                    color = typeVisual.container,
                    contentColor = typeVisual.onContainer
                ) {
                    Text(
                        text = move.type.labelJa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            VoiceAdjustStatusBadge(attention)
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = "技を変更",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
