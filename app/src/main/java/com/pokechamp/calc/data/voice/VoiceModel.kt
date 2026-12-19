package com.pokechamp.calc.data.voice

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object VoiceModel {
    private const val NAME = "hubert-v4-int8.onnx"
    private const val URL_BASE = "https://github.com/ponpokoo/champ-calc/releases/download/voice-hubert-v4-1/"
    private const val SIZE = 95_190_484L
    private const val SHA = "9f165406271e0877f68657a5aa7b3b134483cbc91ecfc0386fb9b7af6b08e889"

    private val transfer = Mutex()

    fun file(directory: File) = File(directory, NAME)

    suspend fun installed(directory: File) = withContext(Dispatchers.IO) {
        val model = file(directory)
        model.length() == SIZE && model.inputStream().use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(65536)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
            digest.digest().toHexString() == SHA
        }
    }

    suspend fun download(directory: File, progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        transfer.withLock {
            val connection = URL(URL_BASE + NAME).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15000
                connection.readTimeout = 20000
                connection.setRequestProperty("Accept-Encoding", "identity")
                if (connection.responseCode != 200) throw IOException("HTTP " + connection.responseCode)
                connection.inputStream.use { install(it, file(directory), SIZE, SHA, progress) }
            } finally {
                connection.disconnect()
            }
        }
    }

    // Publish only a complete, verified model. Keep any previous file on failure.
    internal suspend fun install(
        input: InputStream, target: File, size: Long, expected: String, progress: (Int) -> Unit
    ) {
        // A retry after process death truncates the old partial download.
        val temp = File(target.parentFile, target.name + ".part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(65536)
            var total = 0L
            var last = -1
            temp.outputStream().buffered().use { output ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > size) throw IOException("Unexpected model size")
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    val percent = (100 * total / size).toInt()
                    if (last != percent) {
                        progress(percent)
                        last = percent
                    }
                }
            }
            if (total != size || digest.digest().toHexString() != expected) {
                throw IOException("Model integrity check failed")
            }
            currentCoroutineContext().ensureActive()
            if (!temp.renameTo(target)) throw IOException("Cannot install model")
        } finally {
            temp.delete()
        }
    }
}
