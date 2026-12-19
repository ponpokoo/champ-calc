package com.pokechamp.calc.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.style.TextOverflow
import com.pokechamp.calc.ui.calc.VoiceTarget
import com.pokechamp.calc.ui.calc.acceptedBy
import com.pokechamp.calc.ui.calc.voicePreviewResult
import com.pokechamp.calc.ui.calc.voiceDraftFor
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.pokechamp.calc.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableFloatStateOf
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.rememberCoroutineScope
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pokechamp.calc.R
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.model.*
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.ui.calc.CalcScreenCallbacks
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.VoiceSegments
import com.pokechamp.calc.ui.calc.chooseVoiceCommand
import com.pokechamp.calc.ui.calc.previewVoice
import com.pokechamp.calc.ui.calc.VoiceDecision
import com.pokechamp.calc.ui.calc.VoiceFieldNeeded
import com.pokechamp.calc.ui.calc.completeVoice
import com.pokechamp.calc.ui.calc.missingVoiceFields
import com.pokechamp.calc.ui.calc.parseVoice
import com.pokechamp.calc.ui.calc.quickMovesFor
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.TypeVisualKey
import com.pokechamp.calc.ui.theme.toVisualKey

private enum class VoicePhase { IDLE, PERMISSION, STARTING, LISTENING, PROCESSING }
private enum class VoiceStageMode { EDITING, STAGE_ONE, STAGE_TWO }
internal data class VoiceInputCallbacks(
    val onSwap: () -> Unit,
    val onBeginEdit: () -> Unit,
    val onUndoEdit: () -> Unit,
    val onApplyCommand: (ParsedVoiceCommand, Boolean) -> String,
    val onApplied: (String) -> Unit,
    val onDismiss: () -> Unit,
    val onOpenDetailDialog: () -> Unit = {},
    val calcCallbacks: CalcScreenCallbacks? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceInputSheet(
    state: CalcUiState,
    modifier: Modifier,
    callbacks: VoiceInputCallbacks,
    createRecognizer: (android.content.Context, VoiceRequest) -> VoiceRecognizer = ::AndroidVoiceRecognizer,
    isAvailable: (android.content.Context) -> Boolean = SpeechRecognizer::isRecognitionAvailable
) = VoiceInputContent(state, modifier, callbacks, createRecognizer, isAvailable)

// Keep Compose's default-argument handling out of the large screen method.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceInputContent(
    committed: CalcUiState,
    modifier: Modifier,
    callbacks: VoiceInputCallbacks,
    createRecognizer: (android.content.Context, VoiceRequest) -> VoiceRecognizer,
    isAvailable: (android.content.Context) -> Boolean
) {
    val onSwap = callbacks.onSwap
    val onBeginEdit = callbacks.onBeginEdit
    val onUndoEdit = callbacks.onUndoEdit
    val onApplyCommand = callbacks.onApplyCommand
    val onApplied = callbacks.onApplied
    val onDismiss = callbacks.onDismiss
    val onOpenDetailDialog = callbacks.onOpenDetailDialog
    val context = LocalContext.current
    val trace = rememberVoiceTrace()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val sectionTones = LocalSectionToneScheme.current
    val recognitionAvailable = remember(context) {
        isAvailable(context) || (BuildConfig.DEBUG && deviceVoiceAvailable(context)) || trace?.whisperAvailable == true
    }

    var hasAudioPermission by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var phase by remember { mutableStateOf(VoicePhase.IDLE) }
    var inputTarget by rememberSaveable { mutableStateOf<VoiceTarget?>(null) }
    var selectedTarget by rememberSaveable { mutableStateOf<VoiceTarget?>(null) }
    var newDraft by rememberSaveable { mutableStateOf(false) }
    var startNewMic by remember { mutableStateOf(false) }
    val state = remember(committed, newDraft) {
        if (newDraft) committed.voiceDraftFor(null) else committed
    }
    var typing by rememberSaveable { mutableStateOf(false) }
    var canUndo by rememberSaveable { mutableStateOf(false) }
    var editableText by rememberSaveable { mutableStateOf("") }
    var partialText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var recognizer by remember { mutableStateOf<VoiceRecognizer?>(null) }
    var keyboardRequested by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val textFocus = remember { FocusRequester() }
    var choices by remember { mutableStateOf(emptyList<String>()) }
    val currentState by rememberUpdatedState(state)
    var picker by remember { mutableStateOf<VoiceFieldNeeded?>(null) }
    var restart by remember { mutableStateOf(false) }
    val earlyRetry = remember { EarlySpeechRetry() }
    var ending by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<VoiceFeedback?>(null) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var segmented by remember { mutableStateOf(false) }
    var deadline by remember { mutableStateOf<Long?>(null) }
    var manualSide by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val live = state.liveVoiceInput
    val windowMs = when {
        !state.isVoiceFollowUp -> VOICE_DRAFT_WAIT_MS
        segmented -> VOICE_SILENCE_MS.toLong()
        else -> 3000L
    }
    val busy = phase != VoicePhase.IDLE || restart
    val uncorrected = remember(state.catalog, state.selectedMove, state.isVoiceFollowUp, live, editableText, manualSide, inputTarget) {
        if (editableText.isBlank()) null
        else state.parseVoice(editableText, manualSide ?: live?.endsOnDefense ?: false, inputTarget)
    }
    val needsRepair = BuildConfig.DEBUG && !busy && inputTarget != VoiceTarget.FIELD &&
        uncorrected != null && uncorrected.warnings.isNotEmpty() && uncorrected.alternatives.isEmpty()
    var repair by remember(editableText, inputTarget, state, needsRepair) { mutableStateOf<VoiceRepair?>(null) }
    LaunchedEffect(editableText, inputTarget, state, needsRepair) {
        if (!needsRepair) return@LaunchedEffect
        val line = editableText
        delay(160)
        repair = withContext(Dispatchers.Default) { voiceRepair(context, state, line) }
            ?: VoiceRepair(line, emptyList())
    }
    val parsed = remember(repair, uncorrected, manualSide, live) {
        val fix = repair
        if (fix == null || fix.notes.isEmpty()) uncorrected?.takeUnless { it.isEmpty }
        else state.parseVoice(fix.text, manualSide ?: live?.endsOnDefense ?: false).withRepair(fix)
    }
    val awaitingChoice = needsRepair && repair == null || !repair?.alternatives.isNullOrEmpty() ||
        !parsed?.alternatives.isNullOrEmpty()
    val missing = parsed?.let { state.missingVoiceFields(it) }.orEmpty()
    val warnings = remember(parsed, state) { parsed?.let { state.previewVoice(it).warnings }.orEmpty() }
    val defending = manualSide ?: live?.endsOnDefense ?: false
    val draftNow by rememberUpdatedState(parsed)
    val isListening = phase == VoicePhase.LISTENING
    // Suppress short syllable gaps. The bar tracks the real silence timeout.
    val silence = (feedback as? VoiceFeedback.Silence)?.fraction
        ?.takeIf { isListening && speaking && it >= 0.2f }
    val statusMessage = if (restart) "マイクを再開中…" else when (phase) {
        VoicePhase.IDLE -> when {
            missing.isNotEmpty() -> "あと " + missing.joinToString("・") { it.label }
            parsed != null -> "反映する条件を確認してください"
            editableText.isNotBlank() -> "入力内容を確認してください"
            else -> if (state.isVoiceFollowUp) "追加する入力先を選択" else "攻撃側・技・相手を入力"
        }
        VoicePhase.PERMISSION -> "マイクの許可を待っています"
        VoicePhase.STARTING -> "マイクを準備中…"
        VoicePhase.LISTENING -> when {
            silence != null -> "発話の終了待ち…"
            speaking -> "聞き取り中…"
            state.isVoiceFollowUp -> "追加の条件を受付中"
            else -> "発話を受付中"
        }
        VoicePhase.PROCESSING -> (feedback as? VoiceFeedback.Stage)?.label ?: "音声を文字に変換中…"
    }

    fun releaseRecognizer(cancel: Boolean) {
        val active = recognizer ?: return
        recognizer = null
        segmented = false
        if (cancel) runCatching { active.cancel() }
        runCatching { active.destroy() }
    }

    fun pauseInput(reason: String = "中断") {
        trace?.end(reason, partialText)
        restart = false
        deadline = null
        speaking = false
        audioLevel = 0f
        releaseRecognizer(cancel = true)
        phase = VoicePhase.IDLE
    }

    fun finishInput(reason: String = "受付終了") {
        pauseInput(reason)
        inputTarget = null
        manualSide = null
    }

    fun clearDraft() {
        finishInput("取消")
        startNewMic = false
        newDraft = false
        partialText = ""
        editableText = ""
        choices = emptyList()
        errorMessage = null
        typing = false
    }

    fun discardNewDraft() {
        if (newDraft) clearDraft()
    }

    fun leaveMode() {
        pauseInput("通常表示へ")
        onDismiss()
        committed.liveVoiceInput?.let { onApplied(it.toSummaryJa()) }
    }

    fun commit(command: ParsedVoiceCommand, haptic: Boolean = false) {
        if (newDraft && committed.voiceDraftFor(null).missingVoiceFields(command).isNotEmpty()) return
        if (haptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val applied = onApplyCommand(command, true)
        if (applied.isNotEmpty()) trace?.applied(command, haptic)
        newDraft = false
        canUndo = true
        editableText = ""
        choices = emptyList()
        errorMessage = null
        typing = false
        focusManager.clearFocus()
    }

    fun switchToKeyboard() {
        pauseInput("手入力へ")
        if (partialText.isNotBlank()) {
            val target = missing.firstOrNull()
            if (target != null && parsed != null) editableText = state.completeVoice(parsed, partialText, target).rawText
            else if (editableText.isBlank()) editableText = partialText
        }
        partialText = ""
        typing = true
        keyboardRequested = true
    }

    fun accept(decision: VoiceDecision, fallback: String, voice: Boolean) {
        val best = decision.best
        editableText = best?.rawText ?: fallback
        if (best != null && !state.isVoiceFollowUp) manualSide = null
        choices = decision.alternatives
        errorMessage = if (decision.ambiguous) "候補を確認してください" else null
        if (best == null) {
            if (voice) discardNewDraft()
            return
        }
        if (voice && missing.isNotEmpty() && best == parsed) {
            errorMessage = "入力済みの条件を残しました。${missing.first().label}を選ぶか、もう一度話してください。"
            return
        }
        if (!best.acceptedBy(inputTarget)) {
            errorMessage = "選択した入力先と条件が一致しません"
        } else if (decision.autoApply) {
            commit(best, haptic = voice)
            finishInput("自動反映")
        } else if (voice && !ending && !decision.ambiguous && best.alternatives.isEmpty()) {
            restart = currentState.missingVoiceFields(best).isNotEmpty() && best != parsed
        } else if (voice && ending && currentState.missingVoiceFields(best).isNotEmpty()) {
            discardNewDraft()
        }
    }

    fun fill(target: VoiceFieldNeeded, answer: String) {
        pauseInput()
        picker = null
        partialText = ""
        val prefix = when (target) {
            VoiceFieldNeeded.ATTACKER -> "攻撃側 "
            VoiceFieldNeeded.DEFENDER -> "防御側 "
            VoiceFieldNeeded.MOVE -> ""
        }
        val filled = if (parsed == null || state.isVoiceFollowUp) state.parseVoice(prefix + answer, false)
            else if (target == VoiceFieldNeeded.ATTACKER) state.parseVoice("攻撃側 $answer ${parsed.rawText}", false)
            else state.parseVoice("${parsed.rawText} $prefix$answer", false)
        accept(state.chooseVoiceCommand(listOf(filled)), filled.rawText, voice = false)
    }

    fun startListening() {
        if (recognizer != null) return
        if (!restart) earlyRetry.reset()
        trace?.start(inputTarget, currentState)
        val options = trace?.options ?: VoiceOptions()
        val hints = if (!options.engine.bundled && options.hints && android.os.Build.VERSION.SDK_INT >= 33)
            currentState.recognitionHints(inputTarget, draftNow) else emptyList()
        val request = VoiceRequest(options.engine, hints)
        trace?.requested(request)
        ending = false
        speaking = false
        keyboard?.hide()
        focusManager.clearFocus()
        partialText = ""
        errorMessage = null
        phase = VoicePhase.STARTING

        val sr = runCatching {
            if (request.engine.bundled) requireNotNull(trace).whisper(context)
            else createRecognizer(context, request)
        }.getOrElse {
            trace?.end("開始失敗")
            phase = VoicePhase.IDLE
            deadline = null
            discardNewDraft()
            errorMessage = if (request.onDevice) "端末内認識を開始できません。集計で通常認識に切り替えてください。"
                else "音声認識を開始できませんでした。手入力も使えます。"
            return
        }
        recognizer = sr
        feedback = null
        sr.setFeedbackListener { update ->
            if (recognizer === sr && request.engine == VoiceEngine.HUBERT) feedback = update
        }
        val startedAt = SystemClock.elapsedRealtime()
        var speechAt: Long? = null
        var receivedText = false
        fun recordFirstText(source: String) {
            if (!BuildConfig.DEBUG || receivedText) return
            trace?.first(source)
            receivedText = true
            val now = SystemClock.elapsedRealtime()
            Log.d("VoiceTiming", "first=$source startMs=${now - startedAt} speechMs=${speechAt?.let { now - it }}")
        }
        sr.setRecognitionListener(object : RecognitionListener {
            private val segments = VoiceSegments(currentState)

            // Keep segment, final and end events ordered while the model runs off the UI thread.
            private val order = Mutex()
            private fun ordered(block: suspend () -> Unit) {
                scope.launch {
                    order.withLock { if (recognizer === sr) block() }
                }
            }

            private suspend fun correction(answers: List<String>): VoiceCandidates {
                if (!BuildConfig.DEBUG || inputTarget == VoiceTarget.FIELD || answers.isEmpty())
                    return repairCandidates("", answers, null)
                val snapshot = segments.state
                val prefix = editableText
                return withContext(Dispatchers.Default) {
                    repairCandidates(prefix, answers) { voiceRepair(context, snapshot, it) }
                }
            }

            override fun onSegmentResults(segmentResults: Bundle) = ordered { segment(segmentResults) }

            private suspend fun segment(segmentResults: Bundle) {
                if (recognizer !== sr) return
                val answers = segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty().filter { it.isNotBlank() }
                if (answers.isEmpty()) return
                recordFirstText("segment")
                trace?.received("segment", answers, editableText)
                val before = segments.state
                segmented = true
                val batch = correction(answers)
                if (recognizer !== sr) return
                val result = segments.resolve(editableText, batch.answers, manualSide, inputTarget, batch.includesDraft)
                val decision = result.withRepair(batch.chosen(result))
                trace?.decided(before, batch, decision)
                val best = decision.best
                partialText = ""
                speaking = false
                choices = decision.alternatives
                errorMessage = if (decision.ambiguous) "候補を確認してください" else null
                if (decision.autoApply && best != null) {
                    commit(best, haptic = true)
                } else {
                    editableText = best?.rawText ?: "$editableText ${answers.first()}".trim()
                    val side = best ?: segments.state.parseVoice(editableText)
                    if (inputTarget == null && side.sideSpecified) manualSide = side.endsOnDefense
                    if (side.alternatives.isNotEmpty() || batch.hasChoices(result)) {
                        pauseInput("候補確認")
                        return
                    }
                }
                if (!ending) {
                    phase = VoicePhase.LISTENING
                    deadline = SystemClock.elapsedRealtime() +
                        if (segments.state.isVoiceFollowUp) VOICE_SILENCE_MS.toLong() else VOICE_DRAFT_WAIT_MS
                }
            }

            override fun onEndOfSegmentedSession() = ordered { endSession() }
            private fun endSession() {
                if (recognizer !== sr) return
                releaseRecognizer(cancel = false)
                phase = VoicePhase.IDLE
                speaking = false
                audioLevel = 0f
                if (partialText.isNotBlank()) {
                    editableText = "$editableText $partialText".trim()
                    partialText = ""
                }
                if (!ending && (deadline ?: 0L) > SystemClock.elapsedRealtime() && !segments.state.isVoiceFollowUp) {
                    restart = true
                    return
                }
                deadline = null
                trace?.end(if (ending) "受付終了" else "区間終了", editableText)
                if (newDraft) {
                    val draft = segments.state.parseVoice(editableText)
                    if (segments.state.missingVoiceFields(draft).isNotEmpty()) clearDraft()
                } else if (editableText.isBlank()) finishInput()
            }

            override fun onReadyForSpeech(params: Bundle?) {
                if (recognizer !== sr || phase != VoicePhase.STARTING) return
                phase = VoicePhase.LISTENING
                if (deadline == null) deadline = SystemClock.elapsedRealtime() + windowMs
            }

            override fun onBeginningOfSpeech() = ordered { beginSpeech() }
            private fun beginSpeech() {
                if (recognizer !== sr || ending || (!segmented && phase == VoicePhase.PROCESSING)) return
                if (speechAt == null) speechAt = SystemClock.elapsedRealtime()
                trace?.speech()
                speaking = true
                deadline = null
                phase = VoicePhase.LISTENING
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (recognizer === sr && phase == VoicePhase.LISTENING) {
                    audioLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }
            }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onEndOfSpeech() = ordered { endSpeech() }
            private fun endSpeech() {
                if (recognizer === sr) {
                    trace?.speechEnd()
                    if (speaking) deadline = null
                    audioLevel = 0f
                    phase = VoicePhase.PROCESSING
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = ordered { partial(partialResults) }
            private fun partial(partialResults: Bundle?) {
                if (recognizer !== sr) return
                partialText = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() } ?: partialText
                if (partialText.isNotBlank() && !ending) {
                    recordFirstText("partial")
                    if (segmented) phase = VoicePhase.LISTENING
                    speaking = true
                    deadline = null
                }
            }

            override fun onResults(results: Bundle?) = ordered { finalResults(results) }
            private suspend fun finalResults(results: Bundle?) {
                if (recognizer !== sr) return
                val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty().filter { it.isNotBlank() }
                if (candidates.isNotEmpty()) recordFirstText("final")
                if (candidates.isNotEmpty()) trace?.received("final", candidates, editableText)
                val batch = correction(candidates)
                if (recognizer !== sr) return
                releaseRecognizer(cancel = false)
                phase = VoicePhase.IDLE
                deadline = null
                speaking = false
                audioLevel = 0f
                if (candidates.isEmpty()) {
                    trace?.end("候補なし", partialText)
                    if (newDraft) {
                        clearDraft()
                        return
                    }
                    if (currentState.liveVoiceInput != null && partialText.isBlank() && editableText.isBlank()) {
                        finishInput()
                        return
                    }
                    if (editableText.isBlank()) editableText = partialText
                    errorMessage = "音声を聞き取れませんでした。もう一度話すか、手入力してください。"
                } else {
                    val stateNow = currentState
                    val draft = draftNow
                    val target = draft?.let { stateNow.missingVoiceFields(it).firstOrNull() }
                    val commands = batch.answers.mapIndexed { index, answer ->
                        if (inputTarget == VoiceTarget.FIELD) stateNow.parseVoice(answer, target = inputTarget)
                        else if (index in batch.includesDraft) stateNow.parseVoice(answer, manualSide ?: false)
                        else if (draft != null && target != null) stateNow.completeVoice(draft, answer, target)
                        else if (!stateNow.isVoiceFollowUp && manualSide == true) {
                            stateNow.parseVoice("防御側 $answer")
                        } else stateNow.parseVoice(answer, manualSide ?: stateNow.liveVoiceInput?.endsOnDefense ?: false)
                    }
                    val first = commands.first()
                    if (first.isEmpty && first.sideSpecified && first.warnings.isEmpty()) {
                        if (inputTarget == null) manualSide = first.endsOnDefense
                        if (draft != null) editableText = "${draft.rawText} ${first.rawText}"
                        restart = !ending && inputTarget == null
                        if (!restart && stateNow.isVoiceFollowUp) finishInput()
                    } else {
                        val result = stateNow.chooseVoiceCommand(commands, inputTarget)
                        val repaired = result.withRepair(batch.chosen(result))
                        val held = request.engine == VoiceEngine.HUBERT &&
                            results?.getBoolean("hubert.hold") == true
                        val decision = if (held) repaired.copy(autoApply = false, ambiguous = true,
                            alternatives = results.getStringArrayList("hubert.options").orEmpty()) else repaired
                        trace?.decided(stateNow, batch, decision)
                        // Keep the draft visible for selection, even if no token parsed.
                        accept(decision, candidates.first(), voice = !batch.hasChoices(result) &&
                            decision.best?.alternatives.isNullOrEmpty())
                    }
                    if (!restart) trace?.end("認識確定")
                }
                partialText = ""
            }

            override fun onError(error: Int) = ordered { handleError(error) }
            private fun handleError(error: Int) {
                if (recognizer !== sr) return
                releaseRecognizer(cancel = false)
                phase = VoicePhase.IDLE
                audioLevel = 0f
                if (partialText.isNotBlank()) editableText = "$editableText $partialText".trim()
                partialText = ""
                val silent = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                val elapsed = speechAt?.let { SystemClock.elapsedRealtime() - it }
                if (silent && earlyRetry.allow(elapsed, receivedText, ending)) {
                    trace?.earlyRetry(error, requireNotNull(elapsed))
                    speaking = false
                    deadline = null
                    restart = true
                    return
                }
                if (silent && !ending && !speaking && (deadline ?: 0L) > SystemClock.elapsedRealtime()) {
                    restart = true
                    return
                }
                deadline = null
                trace?.end("認識エラー $error", editableText)
                if (silent && currentState.liveVoiceInput != null && editableText.isBlank()) {
                    finishInput()
                    return
                }
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) hasAudioPermission = false
                discardNewDraft()
                errorMessage = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "音声を聞き取れませんでした。もう一度話すか、手入力してください。"
                    SpeechRecognizer.ERROR_AUDIO -> "マイクの入力に失敗しました。手入力も使えます。"
                    SpeechRecognizer.ERROR_CLIENT -> if (request.engine.bundled)
                        request.engine.label + "の処理に失敗しました。集計で通常認識に戻せます。" else "音声認識に失敗しました。"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "マイクの使用が許可されていません。手入力も使えます。"
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "音声認識サービスに接続できません。通信を確認するか、手入力してください。"
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> if (request.onDevice)
                        "端末内で日本語を認識できません。集計で通常認識に切り替えてください。"
                        else "日本語の音声認識を利用できません。手入力してください。"
                    else -> "音声認識に失敗しました。もう一度話すか、手入力してください。"
                }
            }
        })

        runCatching { sr.startListening() }.onFailure {
            pauseInput("開始失敗")
            discardNewDraft()
            errorMessage = "音声認識を開始できませんでした。もう一度お試しください。"
        }
    }

    fun stopListening(reason: String = "手動停止") {
        trace?.stopping(reason)
        ending = true
        deadline = null
        if (!segmented && currentState.liveVoiceInput != null && !speaking && phase != VoicePhase.PROCESSING) {
            finishInput()
            return
        }
        if (phase == VoicePhase.PROCESSING) return
        if (phase != VoicePhase.LISTENING || (!speaking && !segmented)) {
            finishInput()
            discardNewDraft()
            return
        }
        val active = recognizer ?: return
        phase = VoicePhase.PROCESSING
        runCatching { active.stopListening() }.onFailure {
            trace?.end("停止失敗", partialText)
            releaseRecognizer(cancel = true)
            phase = VoicePhase.IDLE
            if (editableText.isBlank()) editableText = partialText
            partialText = ""
            discardNewDraft()
            errorMessage = "音声の処理に失敗しました。もう一度話すか、手入力してください。"
        }
    }

    fun confirmAndApply() {
        if (phase != VoicePhase.IDLE || missing.isNotEmpty()) return
        val command = parsed ?: return
        if (awaitingChoice) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!command.acceptedBy(inputTarget)) return
        commit(command)
        finishInput()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (phase != VoicePhase.PERMISSION) return@rememberLauncherForActivityResult
        hasAudioPermission = granted
        if (granted) {
            startListening()
        } else {
            phase = VoicePhase.IDLE
            discardNewDraft()
            errorMessage = "マイクの使用が許可されていません。手入力も使えます。"
        }
    }

    fun startOrRequestPermission() {
        hasAudioPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            startListening()
        } else {
            phase = VoicePhase.PERMISSION
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            trace?.end("画面終了", partialText)
            releaseRecognizer(cancel = true)
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                pauseInput("バックグラウンド")
                if (!typing) discardNewDraft()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(restart) {
        if (restart) {
            delay(if (deadline == null) 80 else 300)
            if (restart && recognitionAvailable && hasAudioPermission && !keyboardRequested) startListening()
            restart = false
        }
    }

    LaunchedEffect(deadline) {
        val until = deadline ?: return@LaunchedEffect
        delay((until - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        if (deadline == until && !speaking && phase != VoicePhase.PROCESSING) {
            if (!segmented || newDraft) trace?.end("無音タイムアウト", partialText)
            if (newDraft) clearDraft()
            else if (segmented) stopListening("無音タイムアウト")
            else if (currentState.liveVoiceInput != null && editableText.isBlank()) finishInput()
            else {
                pauseInput()
                errorMessage = "受付を停止しました。続きから入力できます。"
            }
        }
    }

    LaunchedEffect(phase, recognizer) {
        if (phase == VoicePhase.STARTING || phase == VoicePhase.PROCESSING) {
            delay(if (trace?.options?.engine?.bundled == true) 30_000L else 8000L)
            pauseInput("応答タイムアウト")
            discardNewDraft()
            errorMessage = "音声認識が応答しません。再試行するか、手入力してください。"
        }
    }

    LaunchedEffect(keyboardRequested) {
        if (keyboardRequested) {
            textFocus.requestFocus()
            keyboard?.show()
            keyboardRequested = false
        }
    }

    LaunchedEffect(Unit) {
        if (!recognitionAvailable) {
            errorMessage = "この端末では音声認識サービスを利用できません。手入力してください。"
        } else if (editableText.isBlank() && !state.isVoiceFollowUp && !typing) {
            startOrRequestPermission()
        }
    }

    // Start only after recomposition so the listener captures the fresh draft, not
    // the previous result's follow-up state or its last active side.
    LaunchedEffect(startNewMic) {
        if (startNewMic) {
            startNewMic = false
            startOrRequestPermission()
        }
    }

    fun begin(target: VoiceTarget?, text: Boolean = false) {
        if (state.isVoiceFollowUp) {
            clearDraft()
            onBeginEdit()
            newDraft = target == null
        }
        inputTarget = target
        manualSide = target?.let { it == VoiceTarget.DEFENSE }
        if (text) switchToKeyboard()
        else if (newDraft) startNewMic = true
        else startOrRequestPermission()
    }

    val transcript = partialText
    var provisional by remember(state, transcript, editableText, defending) {
        mutableStateOf<ParsedVoiceCommand?>(null)
    }
    LaunchedEffect(state, transcript, editableText, defending, inputTarget) {
        if (transcript.isBlank()) return@LaunchedEffect
        val line = "$editableText $transcript".trim()
        provisional = withContext(Dispatchers.Default) {
            val fix = if (inputTarget == VoiceTarget.FIELD) null else voiceRepair(context, state, line)
            state.parseVoice(fix?.text ?: line, defending, inputTarget).withRepair(fix)
        }
    }
    val draft = provisional ?: parsed
    val allowed = draft?.acceptedBy(inputTarget) != false
    val previewCommand = draft?.takeIf { allowed && choices.isEmpty() && !typing && busy }
    var preview by remember(state, previewCommand) { mutableStateOf<CalcUiState?>(null) }
    LaunchedEffect(state, previewCommand) {
        if (previewCommand != null) {
            preview = withContext(Dispatchers.Default) { state.voicePreviewResult(previewCommand) }
        }
    }
    val result = preview ?: state.takeIf { it.isVoiceFollowUp }
    val ready = state.isVoiceFollowUp
    val visibleDraft = draft.takeIf { allowed }
    val attacker = visibleDraft?.attackerSpecies ?: result?.attacker?.species
    val defender = visibleDraft?.defenderSpecies ?: result?.defender?.species
    val move = visibleDraft?.move ?: result?.selectedMove
    val count = listOfNotNull(attacker, defender, move).size
    val checking = !busy && (typing || editableText.isNotBlank() && (ready || parsed == null ||
        missing.isEmpty() || choices.isNotEmpty() || parsed.warnings.isNotEmpty()))

    BackHandler {
        if (newDraft || checking || busy && ready) clearDraft() else leaveMode()
    }
    val target = picker
    val catalog = state.catalog
    if (target != null && catalog != null) {
        if (target == VoiceFieldNeeded.MOVE && attacker != null) {
            MoveQuickPickerSheet(
                title = "技を選択", catalog = catalog, species = attacker, format = state.field.format,
                prioritizeDamaging = true, recommendedIds = state.quickMovesFor(attacker).map { it.id },
                initialLearnableOnly = true, damageCalculableOnly = true,
                onSelect = { fill(target, it.nameJa) }, onDismiss = { picker = null }
            )
        } else if (target != VoiceFieldNeeded.MOVE) {
            PokemonQuickPickerSheet(
                title = "${target.label}を選択", catalog = catalog, recentIds = state.recentPokemonIds,
                format = state.field.format, onSelect = { fill(target, it.nameJa) }, onDismiss = { picker = null }
            )
        }
    }
    fun pick(field: VoiceFieldNeeded) {
        if (busy && transcript.isNotBlank()) editableText = "$editableText $transcript".trim()
        pauseInput()
        partialText = ""
        if (!ready && parsed != null && field !in missing) {
            switchToKeyboard()
            return
        }
        if (ready) {
            clearDraft()
            onBeginEdit()
        }
        if (field == VoiceFieldNeeded.MOVE && attacker == null) {
            errorMessage = "先に攻撃側を選択してください"
        } else picker = field
    }

    val reduceMotion = rememberReduceMotion()
    val activeTarget = if (busy || checking) inputTarget else if (ready) selectedTarget else null
    val activeAccentColor = when (activeTarget) {
        VoiceTarget.ATTACK -> sectionTones.attack.accent
        VoiceTarget.DEFENSE -> sectionTones.defense.accent
        else -> MaterialTheme.colorScheme.primary
    }
    val activeOnAccentColor = when (activeTarget) {
        VoiceTarget.ATTACK, VoiceTarget.DEFENSE -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val effectColorSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec<Color>() else ExpressiveMotion.fastEffects()
    val animatedAccentColor by animateColorAsState(
        targetValue = activeAccentColor,
        animationSpec = effectColorSpec,
        label = "voiceActiveAccent"
    )
    val dockBorderTarget = when {
        busy && activeTarget == VoiceTarget.ATTACK -> sectionTones.attack.accent.copy(alpha = 0.72f)
        busy && activeTarget == VoiceTarget.DEFENSE -> sectionTones.defense.accent.copy(alpha = 0.72f)
        busy -> MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
        checking -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        activeTarget == VoiceTarget.ATTACK -> sectionTones.attack.border
        activeTarget == VoiceTarget.DEFENSE -> sectionTones.defense.border
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val dockBorderColor by animateColorAsState(
        targetValue = dockBorderTarget,
        animationSpec = effectColorSpec,
        label = "voiceDockBorder"
    )
    val smoothedAudioLevel by animateFloatAsState(
        targetValue = if (isListening) audioLevel else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "voiceGlowLevel"
    )

    val hasResultCard = result?.attacker != null && result.defender != null && result.selectedMove != null
    val stageMode = when {
        checking -> VoiceStageMode.EDITING
        hasResultCard -> VoiceStageMode.STAGE_TWO
        else -> VoiceStageMode.STAGE_ONE
    }
    val fieldChips = voiceFieldChips(result ?: state, visibleDraft.takeIf { preview == null })

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        AppTopHeaderBar(edgeToEdge = false, contentPadding = PaddingValues(horizontal = 10.dp)) {
            SlimPillButton("攻防交代", onClick = {
                clearDraft()
                onSwap()
                canUndo = false
            }, enabled = ready && !busy && !checking, iconRes = R.drawable.ic_swap_vert)
            if (trace == null) {
                AutoShrinkSingleLineText("音声入力", MaterialTheme.typography.titleMedium,
                    Modifier.weight(1f), fontWeight = FontWeight.Bold)
            } else {
                trace.Button(Modifier.weight(1f)) { if (busy) pauseInput("ログを表示") }
            }
            SlimPillButton("通常表示へ", onClick = { leaveMode() })
        }

        // Main Stage: Stage 1 (Vertical 3-step cards) <-> Stage 2 (Hero Result + 2-col + Collapsible Conditions) <-> Editing (Compact 1-row Summary)
        AnimatedContent(
            targetState = stageMode,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(ExpressiveMotion.reducedMotionSpec()) togetherWith
                        fadeOut(ExpressiveMotion.reducedMotionSpec())
                } else {
                    (fadeIn(ExpressiveMotion.fastEffects()) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = ExpressiveMotion.defaultSpatial()
                    )) togetherWith (fadeOut(ExpressiveMotion.fastEffects()) + scaleOut(
                        targetScale = 0.98f,
                        animationSpec = ExpressiveMotion.fastEffects()
                    ))
                }
            },
            label = "voiceStageTransition",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { mode ->
            when (mode) {
                VoiceStageMode.EDITING -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Top
                    ) {
                        VoiceCompactEditSummaryBar(
                            attacker = attacker,
                            move = move,
                            defender = defender,
                            result = result?.damageResult,
                            inputTarget = inputTarget
                        )
                    }
                }

                VoiceStageMode.STAGE_ONE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoiceStageOneFocusStack(
                            slots = VoiceStageOneSlots(
                                attacker = attacker,
                                attackerSide = result?.attacker,
                                attackerLabels = voiceLabels(result, draft, true),
                                move = move,
                                defender = defender,
                                defenderSide = result?.defender,
                                defenderLabels = voiceLabels(result, draft, false),
                                fieldChips = fieldChips
                            ),
                            actions = VoiceStageOneActions(
                                onPickAttacker = { pick(VoiceFieldNeeded.ATTACKER) },
                                onPickMove = { pick(VoiceFieldNeeded.MOVE) },
                                onPickDefender = { pick(VoiceFieldNeeded.DEFENDER) }
                            ),
                            reduceMotion = reduceMotion
                        )
                    }
                }

                VoiceStageMode.STAGE_TWO -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Fixed top Hero Result Card (remains visible while scrolling details)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            VoiceHeroResultCard(
                                result = result?.damageResult,
                                isPreview = preview != null,
                                canOpenDetail = ready && preview == null && !busy && result?.damageResult != null,
                                reduceMotion = reduceMotion,
                                onOpenDetail = onOpenDetailDialog
                            )
                        }

                        // Scrollable 2-col Attacker/Defender + Move bar + Collapsible Quick Conditions
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                VoiceSideMiniCard(
                                    roleLabel = "攻撃",
                                    tone = sectionTones.attack,
                                    species = attacker,
                                    side = result?.attacker,
                                    labels = voiceLabels(result, draft, true),
                                    highlighted = activeTarget == VoiceTarget.ATTACK,
                                    reduceMotion = reduceMotion,
                                    onPickSpecies = { pick(VoiceFieldNeeded.ATTACKER) },
                                    onEditConditions = { if (ready) begin(VoiceTarget.ATTACK, true) else switchToKeyboard() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                VoiceSideMiniCard(
                                    roleLabel = "防御",
                                    tone = sectionTones.defense,
                                    species = defender,
                                    side = result?.defender,
                                    labels = voiceLabels(result, draft, false),
                                    highlighted = activeTarget == VoiceTarget.DEFENSE,
                                    reduceMotion = reduceMotion,
                                    onPickSpecies = { pick(VoiceFieldNeeded.DEFENDER) },
                                    onEditConditions = { if (ready) begin(VoiceTarget.DEFENSE, true) else switchToKeyboard() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }

                            VoiceMoveBar(
                                move = move,
                                finalPower = result?.damageResult?.finalMovePower,
                                effectiveType = result?.damageResult?.effectiveMoveType?.toVisualKey(),
                                highlighted = activeTarget == VoiceTarget.ATTACK && move == null,
                                reduceMotion = reduceMotion,
                                onPickMove = { pick(VoiceFieldNeeded.MOVE) }
                            )

                            VoiceCollapsibleConditionBar(
                                state = state,
                                calcCallbacks = callbacks.calcCallbacks,
                                chips = fieldChips,
                                highlighted = activeTarget == VoiceTarget.FIELD,
                                reduceMotion = reduceMotion,
                                onEditField = { if (ready) begin(VoiceTarget.FIELD, true) else switchToKeyboard() }
                            )

                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }

        // Bottom Control Dock: seamlessly morphs between Listening / Idle / Inline Edit-Confirm
        Surface(
            color = if (checking) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            tonalElevation = if (checking) 2.dp else 3.dp,
            shadowElevation = if (busy || checking) 8.dp else 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .voiceAmbientGlow(
                        accentColor = animatedAccentColor,
                        audioLevel = smoothedAudioLevel,
                        active = busy,
                        reduceMotion = reduceMotion
                    )
                    .windowInsetsPadding(
                        WindowInsets.ime.union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Bottom)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) {
                        VoiceEdgeProgressLine(
                            deadline = if (isListening) deadline else null,
                            silenceRemaining = silence?.let { 1f - it },
                            durationMs = windowMs,
                            indeterminate = phase == VoicePhase.STARTING || phase == VoicePhase.PROCESSING || restart,
                            accentColor = animatedAccentColor,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(3.dp)
                                .background(dockBorderColor.copy(alpha = 0.7f), CircleShape)
                        )
                    }
                }

                val message = errorMessage ?: if (!allowed) "選択した入力先と条件が一致しません"
                    else if (checking) warnings.firstOrNull() else null

                if (checking) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (message != null || inputTarget != null) {
                            Text(
                                text = message ?: listOfNotNull(inputTarget?.label, statusMessage).joinToString(" "),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (needsRepair) {
                            val fix = repair
                            val label = when {
                                fix == null -> "AI判定中…"
                                fix.alternatives.isNotEmpty() -> "AI候補を選んでください"
                                fix.notes.isEmpty() -> "AI補正を保留しました"
                                else -> fix.notes.joinToString("　")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_auto_awesome),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val allAlternatives = (parsed?.alternatives.orEmpty() + choices + repair?.alternatives.orEmpty()).distinct()
                        if (allAlternatives.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allAlternatives.forEach { option ->
                                    Surface(
                                        onClick = { editableText = option; choices = emptyList(); errorMessage = null },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = option,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = editableText,
                            onValueChange = {
                                editableText = it; choices = emptyList(); errorMessage = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().focusRequester(textFocus),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    when (inputTarget) {
                                        VoiceTarget.ATTACK -> "例: 鉢巻 / Aプラス2 / じしん"
                                        VoiceTarget.DEFENSE -> "例: 図太い H32 20 / HP75%"
                                        VoiceTarget.FIELD -> "例: 雨 / 光の壁 / ステロ"
                                        null -> if (ready) "追加または新しい条件を入力" else "例: ガブリアス A182 地震 アシレーヌ"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { confirmAndApply() })
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { clearDraft() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("キャンセル")
                            }
                            Button(
                                onClick = { confirmAndApply() },
                                enabled = allowed && parsed != null && missing.isEmpty() && !awaitingChoice,
                                shape = CircleShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("この内容で反映", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Upper dynamic status/transcript/selector area grows upward while bottom action row stays anchored
                        AnimatedContent(
                            targetState = busy,
                            contentAlignment = Alignment.BottomCenter,
                            transitionSpec = {
                                fadeIn(ExpressiveMotion.reducedMotionSpec()) togetherWith
                                    fadeOut(ExpressiveMotion.reducedMotionSpec())
                            },
                            label = "voiceDockUpperArea",
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(
                                    animationSpec = if (reduceMotion) ExpressiveMotion.reducedMotionSpec()
                                    else ExpressiveMotion.expandVerticalSpec()
                                )
                        ) { isBusy ->
                            if (isBusy) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        VoiceWaveformBars(
                                            audioLevel = smoothedAudioLevel,
                                            accentColor = animatedAccentColor,
                                            active = isListening || phase == VoicePhase.STARTING,
                                            reduceMotion = reduceMotion
                                        )
                                        Text(
                                            text = message ?: listOfNotNull(activeTarget?.label, statusMessage).joinToString("・"),
                                            modifier = Modifier
                                                .weight(1f)
                                                .semantics { liveRegion = LiveRegionMode.Polite },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    VoiceLiveTranscriptText(
                                        committedText = editableText,
                                        partialText = transcript,
                                        placeholder = when (activeTarget) {
                                            VoiceTarget.ATTACK -> "「鉢巻」「Aプラス2」「冷ビ」"
                                            VoiceTarget.DEFENSE -> "「図太い H32 20」「HP75%」"
                                            VoiceTarget.FIELD -> "「雨」「光の壁」「ステロ」"
                                            null -> "「ガブリアス A182 地震 アシレーヌ」"
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            } else {
                                val correctionLine = live?.corrections?.joinToString("　").orEmpty()
                                val hasUpperContent = message != null || (ready && correctionLine.isNotBlank()) || ready
                                if (hasUpperContent) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (message != null) {
                                            Text(
                                                text = message,
                                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        if (ready && correctionLine.isNotBlank()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_auto_awesome),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                AutoShrinkSingleLineText(
                                                    text = correctionLine,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        if (ready) {
                                            VoiceSlidingTargetSelector(
                                                selectedTarget = selectedTarget,
                                                reduceMotion = reduceMotion,
                                                onSelect = { selectedTarget = it }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Anchored bottom action bar: fixed 3-slot Box so primary button never shifts horizontally or vertically
                        val micLabel = when {
                            busy -> "停止"
                            !ready -> if (parsed == null) "まとめて話す" else "続きを話す"
                            selectedTarget == VoiceTarget.ATTACK -> "攻撃を話す"
                            selectedTarget == VoiceTarget.DEFENSE -> "防御を話す"
                            selectedTarget == VoiceTarget.FIELD -> "場を話す"
                            else -> "まとめて話す"
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    if (busy || !ready) switchToKeyboard() else begin(selectedTarget, true)
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("手入力")
                            }

                            VoicePrimaryMicButton(
                                label = micLabel,
                                accentColor = activeAccentColor,
                                onAccentColor = activeOnAccentColor,
                                enabled = if (busy) !ending else recognitionAvailable,
                                reduceMotion = reduceMotion,
                                showMicIcon = !busy,
                                onClick = {
                                    if (busy) stopListening() else begin(if (ready) selectedTarget else null)
                                },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .widthIn(min = 152.dp)
                            )

                            if (ready || newDraft) {
                                if (busy || newDraft) {
                                    TextButton(
                                        onClick = { clearDraft() },
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("取消")
                                    }
                                } else {
                                    TextButton(
                                        onClick = { clearDraft(); onUndoEdit(); canUndo = false },
                                        enabled = canUndo,
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("元に戻す")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun voiceLabels(state: CalcUiState?, draft: ParsedVoiceCommand?, attack: Boolean): List<String> {
    val side = if (attack) state?.attacker else state?.defender
    val input = if (attack) draft?.attack else draft?.defense
    val actual = if (attack) draft?.attackerActualStats else draft?.defenderActualStats
    return buildList {
        if (side == null || state == null) {
            actual?.forEach { (stat, n) -> add("${stat.shortLabel}$n") }
            addAll(input?.labels.orEmpty())
            if (!attack) draft?.defenderHpPercent?.let { add("HP$it%") }
        } else {
            val stats = StatCalculator.calculateAll(side)
            val move = state.damageResult?.move ?: state.selectedMove
            val key = if (attack) move?.attackStat ?: StatType.ATK else move?.defenseStat ?: StatType.DEF
            if (!attack) add("H${stats.hp}")
            add("${key.shortLabel}${stats[key]}")
            if (side.nature != Nature.SERIOUS) add(side.nature.labelJa)
            state.allItems.firstOrNull { it.id == side.itemId }?.let { add(it.nameJa) }
            val investments = mutableListOf<String>()
            StatType.entries.forEach { stat ->
                if (side.spread[stat] > 0 && (!attack || stat == key || stat !in listOf(StatType.ATK, StatType.SPA))) {
                    investments.add("${stat.shortLabel}${side.spread[stat]}")
                }
                val rank = side.stages[stat]
                if (rank != 0) add("${stat.shortLabel}${if (rank > 0) "+" else ""}$rank")
            }
            if (investments.isNotEmpty()) add("SP " + investments.joinToString(" "))
            if (!attack && state.defenderHpInput.percent != 100) add("HP${state.defenderHpInput.percent}%")
            if (side.status == StatusCondition.BURN) add("やけど")
        }
    }
}

private fun weatherTypeDot(weather: Weather): TypeVisualKey? = when (weather) {
    Weather.SUN -> TypeVisualKey.FIRE
    Weather.RAIN -> TypeVisualKey.WATER
    Weather.SANDSTORM -> TypeVisualKey.ROCK
    Weather.SNOW -> TypeVisualKey.ICE
    Weather.NONE -> null
}

private fun terrainTypeDot(terrain: Terrain): TypeVisualKey? = when (terrain) {
    Terrain.ELECTRIC -> TypeVisualKey.ELECTRIC
    Terrain.GRASSY -> TypeVisualKey.GRASS
    Terrain.PSYCHIC -> TypeVisualKey.PSYCHIC
    Terrain.MISTY -> TypeVisualKey.FAIRY
    Terrain.NONE -> null
}

private fun voiceFieldChips(state: CalcUiState, draft: ParsedVoiceCommand?): List<VoiceFieldChipData> {
    val chips = mutableListOf<VoiceFieldChipData>()
    val seen = mutableSetOf<String>()
    fun addChip(label: String, dot: TypeVisualKey? = null) {
        if (seen.add(label)) chips += VoiceFieldChipData(label, dot)
    }
    val field = state.field
    if (field.weather != Weather.NONE) addChip(field.weather.labelJa, weatherTypeDot(field.weather))
    if (field.terrain != Terrain.NONE) addChip(field.terrain.labelJa, terrainTypeDot(field.terrain))
    if (field.isCriticalHit) addChip("急所")
    if (field.defenderSide.reflect) addChip("リフレクター")
    if (field.defenderSide.lightScreen) addChip("ひかりのかべ")
    if (field.defenderSide.auroraVeil) addChip("オーロラベール")
    val appliedFixed = state.damageResult?.appliedFixedDamage.orEmpty()
    appliedFixed.forEach { ev -> addChip("${ev.labelJa} ${-ev.damage}") }
    if (appliedFixed.none { it.labelJa == "ステルスロック" } &&
        state.singleFixedSteps.any { it is TimelineStep.FixedEvent && it.enabled && it.eventType == FixedEventType.STEALTH_ROCK }
    ) {
        addChip("ステロ")
    }
    if (draft != null) {
        draft.field.weather?.let { if (it != Weather.NONE) addChip(it.labelJa, weatherTypeDot(it)) }
        draft.field.terrain?.let { if (it != Terrain.NONE) addChip(it.labelJa, terrainTypeDot(it)) }
        draft.field.labels.forEach { addChip(it) }
    }
    return chips
}
