package com.pokechamp.calc.ui.components

import kotlin.math.sqrt

// 20 ms PCM frames. Keep the lead-in even when the first syllable is quiet.
internal class WhisperAudio {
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
        frame.copyInto(samples, size)
        size += FRAME
    }

    fun waveform() = FloatArray(size) { samples[it] / 32768f }
}
