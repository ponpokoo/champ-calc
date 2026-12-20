package com.pokechamp.calc.ui.components

import com.pokechamp.calc.ui.calc.VoiceFieldNeeded
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceOutputTest {
    @Test fun matchesBundledClipsAndRoundedLimits() {
        val files = mutableSetOf<String>()
        for (hits in 1..9) {
            assertEquals(listOf("results/sure_$hits.ogg"), voiceResultClips("確定${hits}発"))
            files += voiceResultClips("確定${hits}発")
            if (hits > 2) {
                assertEquals(listOf("results/roll_$hits.ogg"), voiceResultClips("乱数${hits}発"))
                files += voiceResultClips("乱数${hits}発")
            }
        }
        for (hits in 1..2) for (n in 0..1000) {
            val clips = voiceResultClips("乱数${hits}発 (${n/10}.${n%10}%)")
            val name = when (n) {
                0 -> "below"
                1000 -> "above"
                else -> "pct_" + n.toString().padStart(3, '0')
            }
            assertEquals(listOf("results/roll_$hits.ogg", "percent/$name.ogg"), clips)
            files += clips
        }
        for (label in listOf("確定10発", "乱数15発")) {
            assertEquals(listOf("results/ten_plus.ogg"), voiceResultClips(label))
            files += voiceResultClips(label)
        }
        files += voiceResultClips("無効")
        files += voiceResultClips("0ダメージ")
        assertTrue(voiceResultClips("計算対象外").isEmpty())
        files += VoicePrompt.entries.map { "guidance/${it.clip}.ogg" }
        files += "mic_ready.wav"
        val dir = File("src/main/assets/voice/output")
        assertEquals(1031, files.size)
        assertEquals(files, dir.walk().filter { it.isFile && it.length() > 0 }
            .map { it.relativeTo(dir).invariantSeparatorsPath }.toSet())
    }

    @Test fun guidanceUsesActualMissingSlotsAndWarnings() {
        val all = VoiceFieldNeeded.entries
        assertEquals(VoicePrompt.MISSING, adjustmentPrompt(all, emptyList(), false))
        assertEquals(VoicePrompt.CHOOSE, adjustmentPrompt(all, emptyList(), true))
        assertEquals(VoicePrompt.VALUES, adjustmentPrompt(emptyList(), listOf("合計SP超過"), false))
        for (field in all) {
            assertEquals(field.name, adjustmentPrompt(listOf(field), emptyList(), false).name)
        }
    }
}
