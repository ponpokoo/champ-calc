package com.pokechamp.calc.ui.components

import ai.onnxruntime.*
import android.content.Context
import com.pokechamp.calc.ui.calc.*
import java.io.DataInputStream
import com.pokechamp.calc.data.voice.VoiceModel
import java.nio.FloatBuffer
import kotlin.math.*

internal data class HubertAnswer(val text: String, val hold: String, val choices: List<String>,
                                val acousticMs: Long, val searchMs: Long)

// A repeated stat can be a false start. Changing its letter could invent another stat.
private val repeatedStat = Regex("""(?:^| )([HABCDS])\d+ \1\d+(?: |$)""")
internal fun hasRepeatedVoiceStat(text: String) = repeatedStat.containsMatchIn(text)

internal class HubertEngine(context: Context, threads: Int = 4) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val beam = DataInputStream(context.assets.open("voice/grammar.bin").buffered()).use { PhonemeBeam(it) }
    private val session = OrtSession.SessionOptions().use { options ->
        options.setIntraOpNumThreads(threads)
        options.setInterOpNumThreads(1)
        val file = VoiceModel.file(context.noBackupFilesDir)
        env.createSession(file.path, options)
    }
    override fun close() = session.close()
    private fun infer(audio: FloatArray, rate: Double): Array<FloatArray> {
        val samples = if (rate == 1.0) audio else FloatArray(ceil(audio.size / rate).toInt()) { i ->
            val pos = i * rate
            val a = pos.toInt().coerceAtMost(audio.lastIndex)
            (audio[a] + (audio[min(a + 1,audio.lastIndex)] - audio[a]) * (pos - a)).toFloat()
        }
        val mean = samples.average()
        val scale = sqrt(samples.sumOf { (it-mean)*(it-mean) } / samples.size + 1e-7)
        val x = FloatArray(samples.size) { ((samples[it]-mean)/scale).toFloat() }
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(1,x.size.toLong())).use { tensor ->
            session.run(mapOf("audio" to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                (result[0].value as Array<Array<FloatArray>>)[0]
            }
        }
    }
    private val stat = Regex("[HABCDS]\\d+")
    private val consecutive = Regex("[HABCDS]\\d+ [HABCDS]\\d+")
    private fun signature(s: String) = s.split(' ').filterNot { stat.matches(it) }
    private fun oneLetter(a: String,b: String): Boolean {
        val diffs = a.indices.filter { a.getOrNull(it) != b.getOrNull(it) }
        return a.length == b.length && diffs.size == 1 &&
            a[diffs.first()] in "HABCDS" && b[diffs.first()] in "HABCDS"
    }
    // Require competing readings of both the stat letter and its numeric value.
    private fun ambiguousStat(top: String, alt: String, readings: List<Reading>): Boolean {
        if (!oneLetter(top, alt)) return false
        val index = top.indices.first { top[it] != alt[it] }
        val token = stat.findAll(top).firstOrNull { it.range.first == index } ?: return false
        val prefix = top.substring(0, index + 1)
        val suffix = top.substring(token.range.last + 1)
        return readings.drop(1).any {
            val text = it.text
            readings.first().score - it.score < ln(5.0) &&
                text.length > prefix.length + suffix.length &&
                text.startsWith(prefix) && text.endsWith(suffix) &&
                text.substring(prefix.length, text.length - suffix.length).all { c -> c.isDigit() }
        }
    }

    // Similar endings can survive both speed retries even when the name is wrong.
    private fun similarName(a: String, b: String): Boolean {
        val left = a.split(' ')
        val right = b.split(' ')
        if (left.size != right.size) return false
        val i = left.indices.singleOrNull { left[it] != right[it] } ?: return false
        return left[i].all { it in 'ァ'..'ヿ' } && right[i].all { it in 'ァ'..'ヿ' } &&
            left[i].commonSuffixWith(right[i]).length >= 3
    }

    // Phone ids follow the pinned Japanese HuBERT v4 vocabulary.
    private fun restart(x: Array<FloatArray>): Array<FloatArray>? {
        val groups = mutableListOf<MutableList<Pair<Int,Int>>>()
        var prev = -1
        x.forEachIndexed { j, row ->
            val c = row.indices.maxBy { row[it] }
            if (c in 4..45 && c != prev) {
                if (groups.isEmpty() || j - groups.last().last().first >= 15) groups.add(mutableListOf())
                groups.last().add(j to when(c) { 9 -> 5; 10 -> 6; else -> c })
            }
            prev = c
        }
        for ((l,r) in groups.zipWithNext()) {
            if (r.first().first - l.last().first > 45 || r.size < 5) continue
            val a = l.map { it.second }
            val b = r.map { it.second }
            var cut = -1
            if (a.size <= 6 && a.take(3) == b.take(3) && a.take(3) in listOf(
                    listOf(7,7,26),listOf(7,7,31),listOf(7,5,31),listOf(30,5,5),listOf(19,5,5),listOf(16,5,5))) cut=0
            if (a.size >= 6 && 35 in b.take(4) && a.take(2) in listOf(
                    listOf(7,7),listOf(7,5),listOf(30,5),listOf(19,5),listOf(16,5))) {
                for (k in 2 until min(a.size-3,6)) if (a.subList(k,k+4)==b.take(4)) { cut=k; break }
            }
            if (cut >= 0) return x.copyOfRange(0,max(0,l[cut].first-1)) + x.copyOfRange(r.first().first-1,x.size)
        }
        return null
    }

    @Synchronized fun recognize(
        audio: FloatArray, state: CalcUiState, report: (VoiceFeedback.Stage) -> Unit = {}
    ): HubertAnswer {
        report(VoiceFeedback.Stage.ANALYZING)
        val start = System.nanoTime()
        val logits = infer(audio,1.0)
        val acoustic = System.nanoTime()-start
        report(VoiceFeedback.Stage.MATCHING)
        var a = beam.decode(logits,256)
        var b = beam.decode(logits,512)
        var top = b.firstOrNull()?.text.orEmpty()
        fun answer(hold: String = "") = HubertAnswer(top,hold,b.take(3).map { it.text },
            acoustic/1000000,(System.nanoTime()-start-acoustic)/1000000)
        if (top.isEmpty() || a.firstOrNull()?.text != top) return answer("探索幅で不一致")
        val validCache = mutableMapOf<String,Boolean>()
        fun valid(text:String) = validCache.getOrPut(text) {
            val cmd = state.parseVoice(text)
            state.chooseVoiceCommand(listOf(cmd)).autoApply && state.previewVoice(cmd).warnings.isEmpty()
        }
        if (consecutive.containsMatchIn(top)) {
            restart(logits)?.let { retry ->
                report(VoiceFeedback.Stage.RETRYING)
                val small = beam.decode(retry,256)
                val large = beam.decode(retry,512)
                val candidate = large.firstOrNull()?.text ?: return answer("言い直し")
                if (candidate != small.firstOrNull()?.text || signature(candidate)!=signature(top) || !valid(candidate))
                    return answer("言い直し")
                a=small
                b=large
                top=candidate
            }
        }
        if (hasRepeatedVoiceStat(top)) return answer("能力値を確認")
        if (!valid(top)) {
            val replacements = listOf(a,b).map { list ->
                list.filter { list.first().score-it.score <= ln(3.0) && valid(it.text) }.singleOrNull()?.text
            }
            val alt = replacements.first()
            if (alt==null || alt!=replacements.last() || !oneLetter(top,alt)) return answer("能力値を確認")
            top=alt
            return answer()
        }
        for (list in listOf(a,b)) for (other in list.drop(1)) {
            val gap = list.first().score - other.score
            if (gap >= ln(12.0)) break
            val limit = when {
                gap < ln(5.0) && ambiguousStat(top, other.text, list) -> ln(5.0)
                similarName(top, other.text) -> ln(12.0)
                signature(other.text) != signature(top) -> ln(2.0)
                else -> ln(1.2)
            }
            if (gap < limit && valid(other.text)) return answer("候補が僅差")
        }
        if (b.drop(1).any { b.first().score-it.score < 2.31 && signature(it.text)!=signature(top) }) {
            report(VoiceFeedback.Stage.RETRYING)
            for (rate in listOf(.95,1.05)) {
                val retry = beam.decode(infer(audio,rate),512).firstOrNull()
                if (retry==null || signature(retry.text)!=signature(top)) return answer("再認識で不一致")
            }
        }
        return answer()
    }
}
