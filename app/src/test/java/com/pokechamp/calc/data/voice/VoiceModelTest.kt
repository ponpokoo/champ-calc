package com.pokechamp.calc.data.voice

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VoiceModelTest {
    private val sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test fun verifiedFileReplacesPreviousOnlyAfterSuccess() = runBlocking {
        val folder = Files.createTempDirectory("voice-model").toFile()
        val target = File(folder, "test.onnx")
        try {
            target.writeText("old")
            for (data in listOf("ab", "abcd", "xyz")) {
                val failure = runCatching { VoiceModel.install(data.byteInputStream(), target, 3, sha) {} }
                assertTrue(failure.exceptionOrNull() is IOException)
                assertEquals("old", target.readText())
            }
            val cancelled = runCatching {
                VoiceModel.install("abc".byteInputStream(), target, 3, sha) { throw CancellationException() }
            }
            assertTrue(cancelled.exceptionOrNull() is CancellationException)
            assertEquals("old", target.readText())
            assertEquals(listOf(target), folder.listFiles()!!.toList())
            val progress = mutableListOf<Int>()
            VoiceModel.install("abc".byteInputStream(), target, 3, sha) { progress.add(it) }
            assertEquals(100, progress.last())
            assertEquals("abc", target.readText())
        } finally {
            target.delete()
            folder.delete()
        }
    }
}
