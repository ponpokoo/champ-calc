package com.pokechamp.calc.ui.components

import android.app.Instrumentation
import android.os.Bundle
import android.os.Debug
import com.pokechamp.calc.PokeChampApp
import com.pokechamp.calc.ui.calc.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

class HubertBenchmark : Instrumentation() {
    private var threads = 4
    private var count = 60
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        threads = arguments?.getString("threads")?.toInt() ?: 4
        count = arguments?.getString("count")?.toInt() ?: 60
        start()
    }
    override fun onStart() {
        try {
            waitForIdleSync()
            val app = targetContext.applicationContext as PokeChampApp
            val state = CalcUiState(isLoading=false, catalog=app.container.masterDataRepository.loadBlocking(), isVoiceInputSheetOpen=true)
            val cases = context.assets.open("cases.tsv").bufferedReader().use { it.readLines() }
            check(cases.size == 60)
            val start = System.nanoTime()
            HubertEngine(app,threads).use { engine ->
                val load = (System.nanoTime()-start)/1000000
                app.openFileOutput("bench$threads.tsv",0).bufferedWriter().use { out ->
                    out.appendLine("load\t$load")
                    for (line in cases.take(count)) {
                        val (id,label) = line.split('\t')
                        val data = context.assets.open("$id.pcm").use { it.readBytes() }
                        val audio = FloatArray(data.size/4)
                        ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(audio)
                        val ref = state.parseVoice(label)
                        val t = System.nanoTime()
                        val result = engine.recognize(audio,state)
                        val batch = repairCandidates("",listOf(result.text)) { voiceRepair(app,state,it) }
                        val raw = VoiceSegments(state).resolve("",batch.answers,null)
                        val decision = raw.withRepair(batch.chosen(raw))
                        val cmd = decision.best ?: state.parseVoice(result.text)
                        val elapsed = (System.nanoTime()-t)/1000000
                        val correct = cmd.toSummaryJa()==ref.toSummaryJa() && cmd.attackerActualStats==ref.attackerActualStats &&
                            cmd.defenderActualStats==ref.defenderActualStats
                        val grade = if (result.hold.isNotEmpty() || !decision.autoApply) "保留" else if (correct) "正解" else "誤確定"
                        out.appendLine(listOf(id,grade,result.acousticMs,result.searchMs,elapsed,Debug.getPss(),result.text,
                            ref.toSummaryJa(),cmd.toSummaryJa(),result.hold,result.choices.joinToString(" / ")).joinToString("\t"))
                        out.flush()
                    }
                }
            }
            finish(-1,Bundle().apply { putString("stream","Completed $count cases") })
        } catch (t: Throwable) {
            finish(0,Bundle().apply { putString("stream",t.stackTraceToString()) })
        }
    }
}
