package com.pokechamp.calc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pokechamp.calc.data.voice.VoiceModel
import java.io.IOException

@Composable
internal fun VoiceModelDialog(onReady: () -> Unit, onDismiss: () -> Unit) {
    val directory = LocalContext.current.noBackupFilesDir
    var requested by rememberSaveable { mutableStateOf(false) }
    var checking by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var percent by remember { mutableIntStateOf(0) }
    val ready by rememberUpdatedState(onReady)
    LaunchedEffect(requested) {
        try {
            if (checking && VoiceModel.installed(directory)) {
                ready()
                return@LaunchedEffect
            }
            checking = false
            if (requested) {
                VoiceModel.download(directory) { percent = it }
                ready()
            }
        } catch (_: IOException) {
            checking = false
            requested = false
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("音声入力") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    checking -> Text("音声モデルを確認中…")
                    requested -> {
                        Text("HuBERT v4 をダウンロード中　$percent%")
                        LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    else -> {
                        Text("GitHub から音声モデル（約91 MiB）をダウンロードします。以降はオフラインで使えます。音声は端末内で処理します。")
                        Text("「ガブリアス じしん アシレーヌ」のように、攻撃側・技・相手をまとめて話してください。")
                        if (failed) Text("モデルを保存できませんでした。通信状態と空き容量を確認してください。",
                            color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            if (!requested && !checking) TextButton(onClick = { percent = 0; requested = true }) {
                Text(if (failed) "再試行" else "ダウンロード")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } }
    )
}
