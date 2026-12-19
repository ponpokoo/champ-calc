package com.pokechamp.calc.data.voice

import java.io.DataInputStream
import java.io.InputStream
import java.text.Normalizer
import kotlin.math.sqrt

/** Inference for the fixed architecture packed by scripts/voice_android.py. */
internal class VoiceCnn(input: InputStream) {
    private class Layer(val weights: FloatArray, val bias: FloatArray)
    private class Entry(val name: String, val kana: String, val base: Boolean, val vector: FloatArray)
    data class Match(val name: String, val score: Float, val gap: Float, val passes: Boolean, val secondName: String, val move: Boolean)

    private val alphabet: String
    private val embeddings: FloatArray
    private val filters: List<Layer>
    private val head: Layer
    private val speciesCount: Int
    private val entries: List<Entry>

    init {
        val stream = DataInputStream(input.buffered())
        fun floats(n: Int) = FloatArray(n) { stream.readFloat() }
        fun layer(width: Int, outputs: Int) = Layer(floats(width * outputs), floats(outputs))
        require(stream.readInt() == 0x56433031)
        alphabet = stream.readUTF()
        embeddings = floats((alphabet.length + 2) * 64)
        filters = listOf(3, 5, 7).map { layer(it * 64, 64) }
        head = layer(192, 96)
        speciesCount = stream.readUnsignedShort()
        entries = List(stream.readUnsignedShort()) {
            Entry(stream.readUTF(), stream.readUTF(), stream.readBoolean(), floats(96))
        }
    }

    private fun embed(query: String): FloatArray {
        // Three zero rows on either side for the widest convolution.
        val x = FloatArray(30 * 64)
        query.forEachIndexed { i, c ->
            val offset = (alphabet.indexOf(c) + 2) * 64
            embeddings.copyInto(x, (i + 3) * 64, offset, offset + 64)
        }
        val pooled = FloatArray(192)
        filters.forEachIndexed { index, layer ->
            val radius = index + 1
            val width = (radius * 2 + 1) * 64
            for (channel in 0 until 64) {
                var best = 0f
                // All windows past the last character have the same (bias-only) value.
                for (pos in 0..minOf(23, query.length + radius)) {
                    val start = (pos + 3 - radius) * 64
                    var sum = layer.bias[channel]
                    for (k in 0 until width) sum += x[start + k] * layer.weights[channel * width + k]
                    best = maxOf(best, sum)
                }
                pooled[index * 64 + channel] = best
            }
        }
        val result = head.bias.copyOf()
        var norm = 0f
        for (i in result.indices) {
            for (k in pooled.indices) result[i] += pooled[k] * head.weights[i * 192 + k]
            norm += result[i] * result[i]
        }
        val length = sqrt(norm).coerceAtLeast(1e-12f)
        for (i in result.indices) result[i] /= length
        return result
    }

    // Split unspaced utterances only at complete names. Never split a Mega prefix from its base.
    private val anchors by lazy {
        entries.map { voiceKana(it.name) }.filter { it.length >= 3 }.sortedByDescending { it.length }
    }
    fun split(word: String, conditions: List<Pair<String, String>>): List<String> {
        if (word.length < 7 || word in anchors) return listOf(word)
        if (conditions.any { it.first == word }) return listOf(word)
        for (anchor in anchors.asSequence() + conditions.asSequence().map { it.first }) {
            if (word.startsWith(anchor) && word.length - anchor.length >= 4)
                return listOf(anchor) + split(word.drop(anchor.length), conditions)
            if (word.endsWith(anchor) && word.length - anchor.length >= 4)
                return split(word.dropLast(anchor.length), conditions) + anchor
            val i = word.indexOf(anchor)
            if (i >= 4 && word.length - i - anchor.length >= 4)
                return split(word.take(i), conditions) + anchor + split(word.drop(i + anchor.length), conditions)
        }
        return listOf(word)
    }

    private val ambiguousMega by lazy {
        entries.filter { it.name.startsWith("メガ") && it.name.last() in "XYZ" }
            .map { it.name.dropLast(1) }.toSet()
    }

    fun hasMegaVariants(name: String) = name in ambiguousMega || name.last() in "XYZ" && name.dropLast(1) in ambiguousMega

    fun search(query: String, move: Boolean? = null): Match? {
        if (!query.matches(Regex("[ぁ-ゖー]{4,24}"))) return null
        val vector = embed(query)
        var first = -2f
        var second = -2f
        var best = 0
        var runnerUp = 0
        val range = when (move) {
            true -> speciesCount until entries.size
            false -> 0 until speciesCount
            null -> entries.indices
        }
        for (i in range) {
            val ref = entries[i].vector
            var score = 0f
            for (k in vector.indices) score += vector[k] * ref[k]
            if (score > first) {
                runnerUp = best
                second = first
                first = score
                best = i
            } else if (score > second) {
                runnerUp = i
                second = score
            }
        }
        val entry = entries[best]
        val target = entry.kana
        val mega = query.startsWith("めが")
        val compatible = if (mega) {
            !entry.base && entry.name.startsWith("メガ") && entry.name !in ambiguousMega
        } else entry.base && !target.startsWith("めが")
        val stem = if (mega) query.drop(2) else query
        val expected = if (mega) target.drop(2) else target
        val passes = compatible && target.matches(Regex("[ぁ-ゖー]+")) && '(' !in entry.name &&
            accepts(stem, expected, first, first - second, mega)
        return Match(entry.name, first, first - second, passes, entries[runnerUp].name, best >= speciesCount)
    }

    // The shared Mega prefix is not evidence for the identity of a species.
    private fun accepts(input: String, name: String, score: Float, gap: Float, mega: Boolean): Boolean {
        if (score < .58f || gap < .07f) return false
        val a = sound(input)
        val b = sound(name)
        val edits = distance(a, b)
        val length = minOf(a.length, b.length)
        if (edits > 2) return false
        if (length >= 5) return a.windowed(2).any { it in b }
        // With fewer sounds, avoid matching ordinary speech such as ちょっと.
        if (score < .70f || gap < .15f) return false
        if (length < 4) return mega && length == 3 && edits <= 1 &&
            (name.startsWith(input.take(2)) || name.endsWith(input.takeLast(2)))
        return a.windowed(2).any { it in b } &&
            (edits <= 1 || distance(a.replace("ー", ""), b.replace("ー", "")) <= 1)
    }

    private val longVowel = Regex("([うくすつぬふむゆるぐずづぶぷゅおこそとのほもよろごぞどぼぽょ])う")
    private fun sound(word: String) = word.replace(
        longVowel, "$1ー"
    ).replace('ぢ', 'じ').replace('づ', 'ず')

    // Conditions are not in the trained search index. Encode only close master
    // readings on demand, never cache microphone transcripts.
    private val conditionVectors = java.util.concurrent.ConcurrentHashMap<String, FloatArray>()

    fun condition(query: String, readings: List<Pair<String, String>>): String? {
        if (query.length !in 3..24) return null
        val input = sound(query)
        val close = readings.filter { (key, _) ->
            if (kotlin.math.abs(key.length - input.length) > 1) return@filter false
            val target = sound(key)
            input == target || (minOf(input.length, target.length) >= 4 &&
                (input.take(2) == target.take(2) || input.takeLast(2) == target.takeLast(2)) &&
                distance(input, target) == 1)
        }
        val name = close.map { it.second }.distinct().singleOrNull() ?: return null
        if (close.any { sound(it.first) == input }) return name
        val vector = embed(query)
        return name.takeIf {
            close.any { (key, _) ->
                val ref = conditionVectors.getOrPut(key) { embed(key) }
                var score = 0f
                for (i in vector.indices) score += vector[i] * ref[i]
                score >= .55f
            }
        }
    }

    private fun distance(a: String, b: String): Int {
        val row = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            var diagonal = row[0]
            row[0] = i + 1
            for (j in b.indices) {
                val previous = row[j + 1]
                row[j + 1] = minOf(previous + 1, row[j] + 1, diagonal + if (a[i] == b[j]) 0 else 1)
                diagonal = previous
            }
        }
        return row.last()
    }
}

internal fun voiceKana(text: String): String = buildString {
    for (c in Normalizer.normalize(text, Normalizer.Form.NFKC)) {
        if (!c.isWhitespace()) append(if (c in 'ァ'..'ヶ') c - 96 else c.lowercaseChar())
    }
}
