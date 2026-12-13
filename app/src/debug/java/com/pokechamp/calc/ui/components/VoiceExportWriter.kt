package com.pokechamp.calc.ui.components

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.IOException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal data class SavedVoiceExport(val uri: Uri, val location: String, val size: Int)

private val exportJson = Json { encodeDefaults = true }

internal fun writeVoiceExport(
    resolver: ContentResolver, snapshot: VoiceExport, name: String, destination: Uri? = null
): SavedVoiceExport {
    require(snapshot.entries.isNotEmpty() && snapshot.entries.size == snapshot.summary.total)
    val bytes = exportJson.encodeToString(snapshot).encodeToByteArray()
    val uri = destination ?: if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("ダウンロードにファイルを作成できませんでした")
    } else throw IOException("保存先を選択してください")

    try {
        val output = resolver.openOutputStream(uri, "w") ?: throw IOException("ファイルを開けませんでした")
        output.use { it.write(bytes) }
        if (destination == null && Build.VERSION.SDK_INT >= 29) {
            val publish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            if (resolver.update(uri, publish, null, null) != 1) throw IOException("保存を完了できませんでした")
        }
        val actual = resolver.openInputStream(uri)?.use { it.readBytes() }
        if (!bytes.contentEquals(actual)) throw IOException("保存した内容が一致しませんでした")
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: throw IOException("保存したファイルを確認できませんでした")
        val location = if (destination == null) "ダウンロード/$displayName" else displayName
        return SavedVoiceExport(uri, location, bytes.size)
    } catch (failure: Exception) {
        // Only remove the new MediaStore row owned by this attempt.
        if (destination == null) runCatching { resolver.delete(uri, null, null) }
        throw failure
    }
}
