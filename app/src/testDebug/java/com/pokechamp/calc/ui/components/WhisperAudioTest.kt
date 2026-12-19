package com.pokechamp.calc.ui.components

import org.junit.Assert.*
import org.junit.Test

class WhisperAudioTest {
    private val silence = ShortArray(WhisperAudio.FRAME)
    private val speech = ShortArray(WhisperAudio.FRAME) { 2000 }

    @Test fun silenceProgressTracksActualEndpointAndResetsOnSpeech() {
        val audio = WhisperAudio()
        repeat(60) { audio.append(silence) }
        assertEquals(0f, audio.silenceFraction, 0f)
        repeat(3) { audio.append(speech) }
        repeat(30) { audio.append(silence) }
        assertEquals(0.5f, audio.silenceFraction, 0f)
        audio.append(speech)
        assertEquals(0f, audio.silenceFraction, 0f)
        repeat(60) { audio.append(silence) }
        assertTrue(audio.finished)
        assertEquals(1f, audio.silenceFraction, 0f)
    }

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
