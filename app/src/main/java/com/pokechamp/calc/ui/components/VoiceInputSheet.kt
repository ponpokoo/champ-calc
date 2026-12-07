package com.pokechamp.calc.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.pokechamp.calc.domain.engine.VoiceCommandParser
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.ui.theme.ExpressiveMotion
import com.pokechamp.calc.ui.theme.ExpressiveTextStyles
import com.pokechamp.calc.ui.theme.LocalSectionToneScheme
import com.pokechamp.calc.ui.theme.SectionCardTone

private enum class VoicePhase { IDLE, PERMISSION, STARTING, LISTENING, PROCESSING }
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceInputSheet(
    speciesList: List<PokemonSpecies>,
    movesList: List<MoveData>,
    onApplyCommand: (ParsedVoiceCommand) -> String,
    onApplied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val sectionTones = LocalSectionToneScheme.current
    @Suppress("DEPRECATION")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val recognitionAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    var hasAudioPermission by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var phase by remember { mutableStateOf(VoicePhase.IDLE) }
    var showFormatGuide by remember { mutableStateOf(false) }
    var editableText by rememberSaveable { mutableStateOf("") }
    var partialText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var keyboardRequested by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val textFocus = remember { FocusRequester() }
    val parser = remember(speciesList, movesList) {
        VoiceCommandParser.IndexedParser(speciesList, movesList)
    }
    val currentParser by rememberUpdatedState(parser)

    val parsed = remember(parser, editableText) {
        parser.parse(editableText).takeUnless { it.isEmpty }
    }
    val busy = phase != VoicePhase.IDLE
    val isListening = phase == VoicePhase.LISTENING
    val statusMessage = when (phase) {
        VoicePhase.IDLE -> when {
            parsed != null -> "反映する条件を確認してください"
            editableText.isNotBlank() -> "入力内容を確認してください"
            else -> "話すか、手入力してください"
        }
        VoicePhase.PERMISSION -> "マイクの許可を待っています"
        VoicePhase.STARTING -> "マイクを準備中…"
        VoicePhase.LISTENING -> "聞き取り中… 話してください"
        VoicePhase.PROCESSING -> "音声を文字に変換中…"
    }

    fun releaseRecognizer(cancel: Boolean) {
        val active = recognizer ?: return
        recognizer = null
        if (cancel) runCatching { active.cancel() }
        runCatching { active.destroy() }
    }

    fun switchToKeyboard() {
        if (editableText.isBlank() && partialText.isNotBlank()) editableText = partialText
        releaseRecognizer(cancel = true)
        phase = VoicePhase.IDLE
        partialText = ""
        keyboardRequested = true
    }

    fun startListening() {
        if (recognizer != null) return
        keyboard?.hide()
        focusManager.clearFocus()
        partialText = ""
        errorMessage = null
        phase = VoicePhase.STARTING

        val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrElse {
            phase = VoicePhase.IDLE
            errorMessage = "音声認識を開始できませんでした。手入力も使えます。"
            return
        }
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (recognizer === sr && phase == VoicePhase.STARTING) phase = VoicePhase.LISTENING
            }

            override fun onBeginningOfSpeech() {
                if (recognizer === sr && phase == VoicePhase.STARTING) phase = VoicePhase.LISTENING
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onEndOfSpeech() {
                if (recognizer === sr) phase = VoicePhase.PROCESSING
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== sr) return
                partialText = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() } ?: partialText
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== sr) return
                releaseRecognizer(cancel = false)
                phase = VoicePhase.IDLE
                val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty().filter { it.isNotBlank() }
                if (candidates.isEmpty()) {
                    if (editableText.isBlank()) editableText = partialText
                    errorMessage = "音声を聞き取れませんでした。もう一度話すか、手入力してください。"
                } else {
                    val best = currentParser.parseBest(candidates)
                    editableText = best?.rawText ?: candidates.first()
                    errorMessage = null
                }
                partialText = ""
            }

            override fun onError(error: Int) {
                if (recognizer !== sr) return
                releaseRecognizer(cancel = false)
                phase = VoicePhase.IDLE
                if (editableText.isBlank()) editableText = partialText
                partialText = ""
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) hasAudioPermission = false
                errorMessage = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "音声を聞き取れませんでした。もう一度話すか、手入力してください。"
                    SpeechRecognizer.ERROR_AUDIO -> "マイクの入力に失敗しました。手入力も使えます。"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "マイクの使用が許可されていません。手入力も使えます。"
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "音声認識サービスに接続できません。通信を確認するか、手入力してください。"
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "日本語の音声認識を利用できません。手入力してください。"
                    else -> "音声認識に失敗しました。もう一度話すか、手入力してください。"
                }
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        runCatching { sr.startListening(intent) }.onFailure {
            releaseRecognizer(cancel = true)
            phase = VoicePhase.IDLE
            errorMessage = "音声認識を開始できませんでした。もう一度お試しください。"
        }
    }

    fun stopListening() {
        val active = recognizer ?: return
        phase = VoicePhase.PROCESSING
        runCatching { active.stopListening() }.onFailure {
            releaseRecognizer(cancel = true)
            phase = VoicePhase.IDLE
            if (editableText.isBlank()) editableText = partialText
            partialText = ""
            errorMessage = "音声の処理に失敗しました。もう一度話すか、手入力してください。"
        }
    }

    fun confirmAndApply() {
        if (phase != VoicePhase.IDLE) return
        val command = parsed?.takeIf { it.rawText == editableText } ?: return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onApplied(onApplyCommand(command))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            startListening()
        } else {
            phase = VoicePhase.IDLE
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
        onDispose { releaseRecognizer(cancel = true) }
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
        } else if (editableText.isBlank()) {
            startOrRequestPermission()
        }
    }

    val micContainerColor by animateColorAsState(
        targetValue = if (isListening) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "voiceMicBg"
    )
    val micContentColor by animateColorAsState(
        targetValue = if (isListening) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "voiceMicFg"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + compact format guide toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "音声でまとめて入力",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { showFormatGuide = !showFormatGuide },
                    shape = CircleShape,
                    color = if (showFormatGuide) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (showFormatGuide) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (showFormatGuide) "閉じる" else "入力例",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showFormatGuide) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "攻撃ポケモン 実数値 技名　防御ポケモン 実数値 HP%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• 両側: ガブリアス A182 地震 ヒードラン HP100%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• 攻撃のみ: ガブリアス A182 地震",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• 防御のみ: 防御 ヒードラン H198 B126 HP80%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live recognition status + real-time parsed chips card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = if (isListening) 1.5.dp else 1.dp,
                    color = if (isListening) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                    } else if (!busy && parsed != null) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isListening) {
                                MaterialTheme.colorScheme.error
                            } else if (!busy && parsed != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier.size(10.dp)
                        ) {}
                        Text(
                            text = statusMessage,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        TextButton(onClick = { switchToKeyboard() }) {
                            Text("手入力")
                        }
                    }

                    if (!busy && parsed != null) {
                        ParsedCommandPreview(
                            parsed = parsed,
                            attackTone = sectionTones.attack,
                            defenseTone = sectionTones.defense
                        )
                    } else if (busy && partialText.isNotBlank()) {
                        Text(
                            text = partialText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Editable transcript box (shows what was heard & lets user tweak any word)
            OutlinedTextField(
                value = editableText,
                onValueChange = {
                    editableText = it
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth().focusRequester(textFocus),
                readOnly = busy,
                maxLines = 3,
                label = { Text("入力内容") },
                isError = !busy && editableText.isNotBlank() && parsed == null,
                supportingText = if (!busy && editableText.isNotBlank() && parsed == null) {
                    { Text("条件を読み取れません。ポケモン名、技名、実数値、HP%を確認してください。") }
                } else null,
                placeholder = {
                    Text(
                        text = "ガブリアスA182地震 ヒードランHP100%",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { confirmAndApply() })
            )

            // Voice controls and explicit confirmation.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (recognitionAvailable) Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isListening) stopListening() else startOrRequestPermission()
                    },
                    enabled = isListening || !busy,
                    shape = RoundedCornerShape(14.dp),
                    color = micContainerColor,
                    contentColor = micContentColor,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when {
                                isListening -> "停止"
                                !hasAudioPermission -> "マイクを許可"
                                editableText.isNotBlank() || errorMessage != null -> "話し直す"
                                else -> "話す"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = { confirmAndApply() },
                    enabled = !busy && parsed != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "この内容で反映",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParsedCommandPreview(
    parsed: ParsedVoiceCommand,
    attackTone: SectionCardTone,
    defenseTone: SectionCardTone
) {
    val hasAttack = parsed.attackerSpecies != null ||
        parsed.attackerActualStats.isNotEmpty() ||
        parsed.move != null
    val hasDefense = parsed.defenderSpecies != null ||
        parsed.defenderActualStats.isNotEmpty() ||
        parsed.defenderHpPercent != null

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasAttack) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "攻撃側",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = attackTone.accent
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parsed.attackerSpecies?.let { sp ->
                        ParsedChip(
                            containerColor = attackTone.headerContainer,
                            contentColor = attackTone.headerOnContainer,
                            leadingContent = {
                                PokemonSpriteIcon(
                                    species = sp,
                                    isMegaEvolved = sp.isMega,
                                    size = 20.dp
                                )
                            },
                            text = sp.nameJa
                        )
                    }
                    parsed.attackerActualStats.forEach { (stat, value) ->
                        ParsedChip(
                            containerColor = attackTone.cardContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            borderColor = attackTone.border,
                            text = "${stat.shortLabel()}$value",
                            isNumeric = true
                        )
                    }
                    parsed.move?.let { move ->
                        ParsedChip(
                            containerColor = attackTone.cardContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            borderColor = attackTone.border,
                            text = "技: ${move.nameJa}"
                        )
                    }
                }
            }
        }

        if (hasDefense) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "防御側",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = defenseTone.accent
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parsed.defenderSpecies?.let { sp ->
                        ParsedChip(
                            containerColor = defenseTone.headerContainer,
                            contentColor = defenseTone.headerOnContainer,
                            leadingContent = {
                                PokemonSpriteIcon(
                                    species = sp,
                                    isMegaEvolved = sp.isMega,
                                    size = 20.dp
                                )
                            },
                            text = sp.nameJa
                        )
                    }
                    parsed.defenderActualStats.forEach { (stat, value) ->
                        ParsedChip(
                            containerColor = defenseTone.cardContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            borderColor = defenseTone.border,
                            text = "${stat.shortLabel()}$value",
                            isNumeric = true
                        )
                    }
                    parsed.defenderHpPercent?.let { pct ->
                        ParsedChip(
                            containerColor = defenseTone.cardContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            borderColor = defenseTone.border,
                            text = "HP$pct%",
                            isNumeric = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParsedChip(
    containerColor: Color,
    contentColor: Color,
    text: String,
    borderColor: Color? = null,
    isNumeric: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        contentColor = contentColor,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingContent != null) {
                leadingContent()
            }
            Text(
                text = text,
                style = if (isNumeric) ExpressiveTextStyles.microNumeric else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

private fun StatType.shortLabel(): String = when (this) {
    StatType.HP -> "H"
    StatType.ATK -> "A"
    StatType.DEF -> "B"
    StatType.SPA -> "C"
    StatType.SPD -> "D"
    StatType.SPE -> "S"
}
