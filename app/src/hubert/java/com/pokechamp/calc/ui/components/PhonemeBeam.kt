package com.pokechamp.calc.ui.components

import java.io.DataInputStream
import kotlin.math.*

internal data class Reading(val text: String, val score: Double)

private const val NONE = -1e20
private fun add(a: Double, b: Double): Double {
    val d = abs(a - b)
    return max(a, b) + if (d > 25) 0.0 else ln1p(exp(-d))
}

// One frame of CTC prefixes. Keep separate blank/nonblank paths for repeated phones.
private class Frame {
    private val keys = LongArray(65536)
    val slots = IntArray(keys.size)
    val blank = DoubleArray(keys.size)
    val phone = DoubleArray(keys.size)
    val scores = DoubleArray(keys.size)
    var size = 0
    fun key(i: Int) = keys[i] - 1
    fun reset() {
        for (i in 0 until size) keys[slots[i]] = 0
        size = 0
    }
    fun index(key: Long): Int {
        var j = ((key * -7046029254386353131L) ushr 48).toInt()
        while (keys[j] != 0L && keys[j] != key + 1) j = (j + 1) and 65535
        if (keys[j] == 0L) {
            check(size < keys.lastIndex)
            keys[j] = key + 1
            slots[size++] = j
            blank[j] = NONE
            phone[j] = NONE
        }
        return j
    }
    fun prune(width: Int) {
        for (i in 0 until size) {
            val j = slots[i]
            scores[j] = add(blank[j], phone[j])
        }
        var lo = 0
        var hi = size - 1
        while (lo < hi && hi >= width) {
            val pivot = scores[slots[(lo + hi) / 2]]
            var l = lo
            var r = hi
            while (l <= r) {
                while (scores[slots[l]] > pivot) l++
                while (scores[slots[r]] < pivot) r--
                if (l <= r) {
                    val t = slots[l]
                    slots[l++] = slots[r]
                    slots[r--] = t
                }
            }
            if (r >= width) hi = r else if (l < width) lo = l else break
        }
    }
}

internal class PhonemeBeam(input: DataInputStream) {
    private class Arc(val c: Int, val node: Int, val word: String)
    private val start = input.readInt()
    private val end1 = input.readInt()
    private val end2 = input.readInt()
    private val arcs = Array(input.readInt()) {
        Array(input.readInt()) {
            Arc(input.readInt(), input.readInt(), ByteArray(input.readInt()).also { input.readFully(it) }.decodeToString())
        }
    }
    private val buffers = arrayOf(Frame(), Frame())
    private val joinStat = Regex("([HABCDS]) ([+-]?\\d+)")
    fun decode(logits: Array<FloatArray>, width: Int): List<Reading> {
        val ids = HashMap<String, Int>()
        val words = ArrayList<String>()
        fun id(text: String) = ids.getOrPut(text) { words.add(text); words.lastIndex }
        id("")
        var current = buffers[0]
        var next = buffers[1]
        current.reset()
        val first = current.index(start.toLong() shl 6)
        current.blank[first] = 0.0
        current.scores[first] = 0.0
        val row = DoubleArray(48)
        for (frame in logits) {
            for (c in row.indices) row[c] = (frame[c] / 1.5f).toDouble()
            row[0] = add(add(row[0], row[46]), row[47])
            row[5] = add(row[5], row[9])
            row[6] = add(row[6], row[10])
            val peak = row.max()
            for (c in row.indices) row[c] -= peak
            next.reset()
            for (j in 0 until min(current.size, width)) {
                val k = current.slots[j]
                val key = current.key(k)
                val last = key.toInt() and 63
                val node = (key.toInt() ushr 6) and 0xffffff
                val prefix = (key ushr 30).toInt()
                val total = current.scores[k]
                val same = next.index(key)
                next.blank[same] = total + row[0]
                next.phone[same] = add(next.phone[same], current.phone[k] + row[last])
                for (arc in arcs[node]) {
                    val p = if (arc.word.isEmpty()) prefix else
                        id(if (prefix == 0) arc.word else words[prefix] + " " + arc.word)
                    val to = next.index((p.toLong() shl 30) + (arc.node.toLong() shl 6) + arc.c)
                    val value = (if (arc.c == last) current.blank[k] else total) + row[arc.c]
                    next.phone[to] = add(next.phone[to], value)
                }
            }
            next.prune(width)
            val swap = current
            current = next
            next = swap
        }
        val final = mutableMapOf<String, Double>()
        for (i in 0 until min(width, current.size)) {
            val k = current.slots[i]
            val key = current.key(k)
            val node = (key.toInt() ushr 6) and 0xffffff
            if (node == end1 || node == end2) {
                val text = joinStat.replace(words[(key ushr 30).toInt()], "$1$2")
                final[text] = add(final[text] ?: NONE, current.scores[k])
            }
        }
        return final.map { Reading(it.key, it.value) }.sortedByDescending { it.score }.take(8)
    }
}
