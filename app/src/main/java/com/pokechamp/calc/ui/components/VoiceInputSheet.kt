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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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

/**
 * Offline-friendly voice input sheet using Android's standard SpeechRecognizer.
 * Shows live parsed Attack/Defense chips while speaking and lets the user confirm
 * or lightly edit before applying to the calculator.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceInputSheet(
    speciesList: List<PokemonSpecies>,
    movesList: List<MoveData>,
    onApplyCandidates: (List<String>) -> String?,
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

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isListening by remember { mutableStateOf(false) }
    var showFormatGuide by remember { mutableStateOf(false) }
    var recognizedCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var editableText by remember { mutableStateOf("") }
    var isManuallyEdited by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("マイクを押して話してください") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val activeCandidates = remember(recognizedCandidates, editableText, isManuallyEdited) {
        when {
            isManuallyEdited -> listOf(editableText).filter { it.isNotBlank() }
            recognizedCandidates.isNotEmpty() -> recognizedCandidates
            editableText.isNotBlank() -> listOf(editableText)
            else -> emptyList()
        }
    }

    val liveParsed: ParsedVoiceCommand? = remember(activeCandidates, speciesList, movesList) {
        if (activeCandidates.isEmpty()) {
            null
        } else {
            VoiceCommandParser.parseBest(
                candidates = activeCandidates,
                speciesList = speciesList,
                movesList = movesList
            )
        }
    }

    val recognizer = remember(context, recognitionAvailable) {
        if (recognitionAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    fun startListening() {
        val sr = recognizer
        if (sr == null) {
            errorMessage = "この端末では音声認識サービスを利用できません。下の入力欄からテキスト入力できます。"
            return
        }
        errorMessage = null
        recognizedCandidates = emptyList()
        editableText = ""
        isManuallyEdited = false
        statusMessage = "聞き取り中… 話しかけてください"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        runCatching {
            sr.cancel()
            sr.startListening(intent)
            isListening = true
        }.onFailure {
            isListening = false
            errorMessage = "音声認識を開始できませんでした。もう一度お試しください。"
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        isListening = false
    }

    fun confirmAndApply() {
        if (activeCandidates.isEmpty()) return
        val summary = onApplyCandidates(activeCandidates)
        if (summary != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onApplied(summary)
        } else {
            errorMessage = "ポケモン名・実数値・技名・HP%を読み取れませんでした。"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            startListening()
        } else {
            errorMessage = "マイク権限が許可されていません。下のテキスト欄から直接入力できます。"
        }
    }

    DisposableEffect(recognizer) {
        if (recognizer != null) {
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    statusMessage = "話してください…"
                }

                override fun onBeginningOfSpeech() {
                    statusMessage = "聞き取り中…"
                }

                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    isListening = false
                    statusMessage = "認識結果を確認中…"
                }

                override fun onError(error: Int) {
                    isListening = false
                    statusMessage = "もう一度話すか、下の欄から入力できます"
                    errorMessage = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "音声を聞き取れませんでした。もう一度お試しください。"
                        SpeechRecognizer.ERROR_AUDIO -> "マイクの入力に失敗しました。"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "マイク権限が必要です。"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "オフライン音声認識が利用できません。端末の日本語音声データをダウンロードするか、下の欄に入力してください。"
                        else -> "音声認識エラーが発生しました（コード: $error）。"
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        .orEmpty()
                    if (matches.isEmpty()) {
                        errorMessage = "音声を聞き取れませんでした。"
                        statusMessage = "もう一度話してください"
                        return
                    }
                    recognizedCandidates = matches
                    isManuallyEdited = false
                    val best = VoiceCommandParser.parseBest(matches, speciesList, movesList)
                    editableText = best?.rawText ?: matches.first()
                    if (best != null && !best.isEmpty) {
                        errorMessage = null
                        statusMessage = "認識できました。内容を確認して反映してください"
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else {
                        statusMessage = "条件を認識できませんでした"
                        errorMessage = "下の入力欄で修正するか、もう一度話してください。"
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partials = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        .orEmpty()
                        .filter { it.isNotBlank() }
                    if (partials.isNotEmpty()) {
                        recognizedCandidates = partials
                        editableText = partials.first()
                        isManuallyEdited = false
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
        onDispose {
            runCatching {
                recognizer?.cancel()
                recognizer?.destroy()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!recognitionAvailable) {
            errorMessage = "この端末では音声認識サービスを利用できません。下の入力欄からコマンドを入力できます。"
        } else if (hasAudioPermission) {
            startListening()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                    Text(
                        text = "例: ガブリアス A182 地震 ヒードラン HP100%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                    modifier = Modifier.heightIn(min = 36.dp)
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
                    } else if (liveParsed != null && !liveParsed.isEmpty) {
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
                            } else if (liveParsed != null && !liveParsed.isEmpty) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier.size(10.dp)
                        ) {}
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    if (liveParsed != null && !liveParsed.isEmpty) {
                        ParsedCommandPreview(
                            parsed = liveParsed,
                            attackTone = sectionTones.attack,
                            defenseTone = sectionTones.defense
                        )
                    } else {
                        Text(
                            text = "聞き取ったポケモン・実数値・技・HP%がここにリアルタイム表示されます",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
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
                    isManuallyEdited = true
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("認識テキスト（編集可）") },
                placeholder = {
                    Text(
                        text = "ガブリアスA182地震 ヒードランHP100%",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { confirmAndApply() })
            )

            // Bottom one-hand primary actions: Re-record/Stop (48dp+) + Confirm & Apply (48dp+)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isListening) {
                            stopListening()
                        } else if (hasAudioPermission) {
                            startListening()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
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
                            contentDescription = if (isListening) "音声入力を停止" else "もう一度話す",
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isListening) "停止" else "話す",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = { confirmAndApply() },
                    enabled = liveParsed != null && !liveParsed.isEmpty && !isListening,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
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
