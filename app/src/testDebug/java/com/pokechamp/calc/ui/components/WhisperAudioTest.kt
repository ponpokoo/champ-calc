package com.pokechamp.calc.ui.components

import org.junit.Assert.*
import org.junit.Test

class WhisperAudioTest {
    private val silence = ShortArray(WhisperAudio.FRAME)
    private val speech = ShortArray(WhisperAudio.FRAME) { 2000 }

    @Test fun preRollRetainsQuietOnsetAndStopsAfterSustainedSilence() {
        val audio = WhisperAudio()
        repeat(100) { audio.append(silence) }
        audio.append(ShortArray(WhisperAudio.FRAME) { 100 })
        repeat(2) { audio.append(speech) }
        assertFalse(audio.speaking)
        audio.append(speech)
        assertTrue(audio.speaking)
        repeat(50) { audio.append(silence) }
        audio.append(speech)
        repeat(59) { audio.append(silence) }
        assertFalse(audio.finished)
        audio.append(silence)
        assertTrue(audio.finished)
        assertTrue(audio.waveform().any { it == 100f / 32768 })
    }

    @Test fun ignoresSingleClickAndBoundsLongUtterances() {
        val audio = WhisperAudio()
        audio.append(speech)
        repeat(300) { audio.append(silence) }
        assertFalse(audio.speaking)
        assertEquals(20 * WhisperAudio.FRAME, audio.waveform().size)
        repeat(25 * 50) { if (!audio.finished) audio.append(speech) }
        assertTrue(audio.finished)
        assertEquals(25 * WhisperAudio.RATE, audio.waveform().size)
    }
}
