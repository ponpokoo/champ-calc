package com.pokechamp.calc.ui.components

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun VoiceJournalButton(modifier: Modifier, onOpen: () -> Unit) {
    val book by VoiceJournal.book.collectAsState()
    var open by rememberSaveable { mutableStateOf(false) }
    SlimPillButton(
        if (book.enabled) "集計 ${book.entries.size}" else "集計停止",
        onClick = { onOpen(); open = true },
        modifier = modifier, horizontalPadding = 4.dp, onClickLabel = "音声集計を開く"
    )
    if (!open) return
    Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                AppTopHeaderBar(edgeToEdge = false) {
                    Text("音声集計", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    SlimPillButton("閉じる", onClick = { open = false })
                }
                JournalBody(book)
            }
        }
    }
}

private fun Map<String, Int>.countsText() = entries.joinToString("　") { "${it.key} ${it.value}" }
private fun Long?.ms() = this?.let { "$it ms" } ?: "—"

@Composable
private fun RecognitionSettings() {
    val context = LocalContext.current
    val available = remember(context) { deviceVoiceAvailable(context) }
    val settings by VoiceJournal.options.collectAsState()
    Text("次の音声入力", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = settings.engine == VoiceEngine.SYSTEM, onClick = {
            VoiceJournal.options.value = settings.copy(engine = VoiceEngine.SYSTEM)
        }, label = { Text("通常認識") })
        FilterChip(selected = settings.engine == VoiceEngine.DEVICE, enabled = available, onClick = {
            VoiceJournal.options.value = settings.copy(engine = VoiceEngine.DEVICE)
        }, label = { Text("端末内認識") })
    }
    if (!available) Text("この端末では端末内認識を利用できません", style = MaterialTheme.typography.bodySmall)
    if (WhisperSupport.available) {
        FilterChip(selected = settings.engine == WhisperSupport.engine, onClick = {
            VoiceJournal.options.value = settings.copy(engine = WhisperSupport.engine)
        }, label = { Text(WhisperSupport.engine.label + "（試作）") })
    }
    if (settings.engine.bundled) {
        Text("端末内で話し終えてから文字に変換します。語句ヒントは使いません。", style = MaterialTheme.typography.bodySmall)
    } else if (Build.VERSION.SDK_INT >= 33) {
        FilterChip(selected = settings.hints, onClick = {
            VoiceJournal.options.value = settings.copy(hints = !settings.hints)
        }, label = { Text(if (settings.hints) "語句ヒントあり" else "語句ヒントなし") })
    } else Text("語句ヒントはAndroid 13以降で利用できます", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun JournalBody(book: VoiceBook) {
    val stats = remember(book) { book.summary() }
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var writing by remember { mutableStateOf(false) }
    fun save(name: String, uri: Uri? = null) {
        val snapshot = VoiceExport(stats, book.entries)
        if (snapshot.entries.isEmpty()) {
            message = "集計が空のため書き出せません"
            return
        }
        writing = true
        scope.launch {
            try {
                message = withContext(Dispatchers.IO) {
                    try {
                        val saved = writeVoiceExport(resolver, snapshot, name, uri)
                        "${snapshot.entries.size}件（${saved.size}バイト）を保存しました\n${saved.location}"
                    } catch (e: Exception) {
                        "書き出し失敗（${e.javaClass.simpleName}）\n${e.message.orEmpty()}"
                    }
                }
            } finally {
                writing = false
            }
        }
    }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        VoiceJournal.choosingDestination = false
        if (uri != null) save("", uri)
    }
    var confirm by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("集計をリセットしますか？") },
        text = { Text("今回の履歴と評価がすべて消えます。") },
        confirmButton = {
            TextButton(onClick = {
                VoiceJournal.change { it.copy(entries = emptyList()) }
                selected = null
                message = ""
                confirm = false
            }) { Text("リセット", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("キャンセル") } }
    )
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("最新500件を一時集計します。アプリを離れると集計は消えます。JSONには認識文・候補・補正・評価が含まれます。音声は保存しません。",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = { VoiceJournal.change { it.copy(enabled = !it.enabled) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (book.enabled) "集計を一時停止" else "集計を再開")
            }
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = stats.total > 0 && !writing,
                onClick = {
                    message = ""
                    val name = "ChampCalc-voice-${System.currentTimeMillis()}.json"
                    if (Build.VERSION.SDK_INT >= 29) {
                        save(name)
                    } else {
                        VoiceJournal.choosingDestination = true
                        try {
                            export.launch(name)
                        } catch (_: android.content.ActivityNotFoundException) {
                            VoiceJournal.choosingDestination = false
                            message = "保存先を選択できませんでした"
                        }
                    }
                }
            ) { Text(if (writing) "書き出し中…" else if (Build.VERSION.SDK_INT >= 29) "ダウンロードにJSONを保存" else "JSONを書き出す") }
            if (message.isNotEmpty()) Text(message)
        }
        item { Column { RecognitionSettings() } }
        item {
            Text("集計　${stats.total}件", style = MaterialTheme.typography.titleMedium)
            if (stats.total == 0) Text("閉じてマイクで入力すると、ここに集計が表示されます。")
            else {
                Text(stats.ratings.countsText())
                Text(stats.outcomes.countsText())
                Text(stats.modes.countsText())
                stats.comparison.forEach { (name, group) ->
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text("自動反映 ${group.applied}/${group.total}　早期再開 ${group.earlyRetries}件")
                    Text("初回認識 ${group.medianFirstTextMs.ms()}　終了から反映 ${group.medianEndToApplyMs.ms()}",
                        style = MaterialTheme.typography.bodySmall)
                    Text(group.ratings.countsText(), style = MaterialTheme.typography.bodySmall)
                }
                Text("辞書・場の補正 ${stats.withDictionaryCorrection}件　補正提案 ${stats.withRepairProposal}件")
                Text("初回認識の中央値　${stats.medianFirstTextMs.ms()}")
                Text("発話終了から自動反映　${stats.medianEndToApplyMs.ms()}（中央値・${stats.endToApplySamples}件）")
                if (stats.unknown.isNotEmpty()) Text("未認識上位　" + stats.unknown.entries.take(5)
                    .joinToString("　") { "${it.key} ${it.value}" })
                Text("終了理由　" + stats.endings.countsText())
                val rated = stats.total - (stats.ratings["未評価"] ?: 0)
                if (rated > 0) Text("評価済みの成功　${stats.ratings["成功"] ?: 0} / $rated 件")
                TextButton(onClick = { confirm = true }) { Text("集計をリセット") }
                Text("履歴　新しい順", style = MaterialTheme.typography.titleMedium)
            }
        }
        items(book.entries, key = { it.id }) { row ->
            val expanded = row.id == selected
            OutlinedCard(onClick = { selected = if (expanded) null else row.id }) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val time = remember(row.id) {
                        SimpleDateFormat("MM/dd HH:mm:ss", Locale.JAPAN).format(Date(row.startedAtEpochMs))
                    }
                    Text("$time　${row.mode}・${row.rating}", style = MaterialTheme.typography.labelLarge)
                    Text(row.steps.joinToString(" / ") { it.candidates.firstOrNull().orEmpty() }
                        .ifBlank { row.partial.ifBlank { "認識文なし" } })
                    Text("${row.outcome}　" + if (expanded) "閉じる" else "詳細・評価")
                    if (expanded) EntryDetails(row)
                }
            }
        }
    }
}

@Composable
private fun EntryDetails(row: VoiceEntry) {
    Text("${row.engine}認識　語句ヒント ${row.hintCounts.joinToString(" / ")}件")
    Text("終了　${row.endReason}　${row.durationMs.ms()}")
    Text("初回認識 ${row.firstTextMs.ms()}　再開 ${row.restarts}回")
    if (row.autoApplied.isNotEmpty()) Text("反映　" + row.autoApplied.joinToString(" / "))
    row.previous?.let { Text("前回　$it") }
    row.steps.forEach { step ->
        HorizontalDivider()
        step.selectedRank?.let { Text("採用した認識候補　第${it}候補") }
        if (step.candidates.size > 1) Text("別候補　" + step.candidates.drop(1).joinToString(" / "))
        Text("辞書　" + step.dictionarySummary.ifBlank { "該当なし" })
        if (step.dictionaryNotes.isNotEmpty()) Text(step.dictionaryNotes.joinToString("　"))
        if (step.dictionaryWarnings.isNotEmpty()) Text("補正前　" + step.dictionaryWarnings.joinToString("　"))
        if (step.repairs.isNotEmpty()) Text(step.repairs.joinToString("　"))
        step.matches.forEach { match ->
            Text("候補　${match.input} → ${match.first}（類似度 %.2f・次点 %s との差 %.2f）".format(
                Locale.JAPAN, match.similarity, match.second, match.gap
            ), style = MaterialTheme.typography.bodySmall)
        }
        Text("認識 ${step.atMs.ms()}　補正・解析 ${step.processingMs.ms()}", style = MaterialTheme.typography.bodySmall)
        Text("判定　${step.decision}　${step.parsed.orEmpty()}")
        if (step.missing.isNotEmpty()) Text("不足　" + step.missing.joinToString("・"))
        if (step.warnings.isNotEmpty()) Text(step.warnings.joinToString("　"))
    }
    row.manual?.let { Text("手動反映　$it") }
    Text("今回の評価（任意）", style = MaterialTheme.typography.labelLarge)
    listOf("成功", "誤認識", "不要な確認", "途中終了", "未評価").chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pair.forEach { rating ->
                FilterChip(selected = row.rating == rating, modifier = Modifier.weight(1f),
                    onClick = { VoiceJournal.change { it.update(row.id) { old -> old.copy(rating = rating) } } },
                    label = { Text(rating) })
            }
        }
    }
}
