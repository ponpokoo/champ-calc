package com.pokechamp.calc.ui.components

import kotlin.math.sqrt

// 20 ms PCM frames. Keep the lead-in even when the first syllable is quiet.
internal class VoiceAudio(expectReadyTone: Boolean = false) {
    private var cueFrames = if (expectReadyTone) 30 else 0
    companion object {
        const val RATE = 16000
        const val FRAME = RATE / 50
        private const val PRE = 20 * FRAME
        private const val MAX = RATE * 25
        private const val END_FRAMES = 60
    }

    private val samples = ShortArray(MAX)
    private var size = 0
    private var loud = 0
    private var quiet = 0
    private var noise = 70.0
    var speaking = false
        private set
    val finished get() = size >= MAX || quiet >= END_FRAMES
    val silenceFraction get() = quiet.toFloat() / END_FRAMES
    var rms = 0.0
        private set

    fun append(frame: ShortArray) {
        require(frame.size == FRAME && !finished)
        rms = sqrt(frame.sumOf { it.toDouble() * it } / FRAME)
        // Only reject frames dominated by the two notes of mic_ready.wav. Do not
        // discard a fixed time window: a user can start speaking immediately.
        if (cueFrames > 0 && !speaking) {
            cueFrames--
            if (rms > 0 && toneEnergy(frame, 523.25) + toneEnergy(frame, 784.0) > rms * rms * 0.7) {
                rms = 0.0
            }
        }
        val audible = rms > maxOf(180.0, noise * if (speaking) 2 else 3)
        if (!speaking) {
            if (!audible) noise += (rms - noise) * 0.06
            loud = if (audible) loud + 1 else 0
            speaking = loud >= 3
            if (size >= PRE) {
                samples.copyInto(samples, 0, FRAME, size)
                size -= FRAME
            }
        }
        if (speaking) quiet = if (audible) 0 else quiet + 1
        if (rms == 0.0) samples.fill(0, size, size + FRAME) else frame.copyInto(samples, size)
        size += FRAME
    }

    // Goertzel power at a single frequency, in squared RMS units.
    private fun toneEnergy(frame: ShortArray, hz: Double): Double {
        val coefficient = 2 * kotlin.math.cos(2 * Math.PI * hz / RATE)
        var previous = 0.0
        var older = 0.0
        for (sample in frame) {
            val current = sample + coefficient * previous - older
            older = previous
            previous = current
        }
        return 2 * (previous * previous + older * older - coefficient * previous * older) / (FRAME * FRAME)
    }

    fun waveform() = FloatArray(size) { samples[it] / 32768f }
}
