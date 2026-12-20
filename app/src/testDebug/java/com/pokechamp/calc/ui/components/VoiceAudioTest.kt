package com.pokechamp.calc.ui.components

import org.junit.Assert.*
import org.junit.Test

class VoiceAudioTest {
    private val silence = ShortArray(VoiceAudio.FRAME)
    private val speech = ShortArray(VoiceAudio.FRAME) { 2000 }

    @Test fun readyToneDoesNotTriggerSpeechOrHideAnImmediateVoice() {
        val wav = java.io.File("src/main/assets/voice/output/mic_ready.wav").readBytes()
        val pcm = java.nio.ByteBuffer.wrap(wav).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        // The bundled cue is 48 kHz mono, input frames are 16 kHz.
        val cue = ShortArray((wav.size - 44) / 6) { pcm.getShort(44 + it * 6) }
        for (offset in listOf(0, 80, 160, 240)) {
            val audio = VoiceAudio(expectReadyTone = true)
            repeat(15) { frame ->
                audio.append(ShortArray(VoiceAudio.FRAME) {
                    cue.getOrNull(frame * VoiceAudio.FRAME + it - offset) ?: 0
                })
            }
            assertFalse(audio.speaking)
            repeat(3) { audio.append(speech) }
            assertTrue(audio.speaking)
        }
        val immediate = VoiceAudio(expectReadyTone = true)
        repeat(3) { immediate.append(speech) }
        assertTrue(immediate.speaking)
    }

    @Test fun silenceProgressTracksActualEndpointAndResetsOnSpeech() {
        val audio = VoiceAudio()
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
        val audio = VoiceAudio()
        repeat(100) { audio.append(silence) }
        audio.append(ShortArray(VoiceAudio.FRAME) { 100 })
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
        val audio = VoiceAudio()
        audio.append(speech)
        repeat(300) { audio.append(silence) }
        assertFalse(audio.speaking)
        assertEquals(20 * VoiceAudio.FRAME, audio.waveform().size)
        repeat(25 * 50) { if (!audio.finished) audio.append(speech) }
        assertTrue(audio.finished)
        assertEquals(25 * VoiceAudio.RATE, audio.waveform().size)
    }
}
