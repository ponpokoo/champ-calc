package com.pokechamp.calc.ui.components

import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.VoiceTarget
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import org.junit.Assert.*
import org.junit.Test

class VoiceJournalTest {
    private var book = VoiceBook()
    private var time = 0L
    private val trace = VoiceRecorder({ book.enabled }, { time }) { book = it(book) }

    @Test fun retriesAndSegmentsAreOneAttemptAndMissingTimingIsNotZero() {
        val state = CalcUiState()
        trace.start(null, state)
        time = 100
        trace.speech()
        time = 350
        trace.first("partial")
        trace.received("segment", listOf("ガブ", "株"), "")
        time = 500
        trace.start(null, state)
        trace.first("final")
        time = 900
        trace.speechEnd()
        time = 1200
        trace.received("final", listOf("地震 アシレーヌ"), "ガブ")
        trace.applied(ParsedVoiceCommand("ガブ 地震 アシレーヌ"), true)
        trace.end("自動反映")
        trace.end("取消")
        val first = book.entries.single()
        assertEquals(1, first.restarts)
        assertEquals(2, first.steps.size)
        assertEquals(350L, first.firstTextMs)
        assertEquals(300L, first.endToApplyMs)
        trace.start(VoiceTarget.FIELD, state)
        trace.end("認識エラー 3")
        val stats = book.summary()
        assertEquals(2, stats.total)
        assertEquals(2, stats.ratings["未評価"])
        assertEquals(1, stats.outcomes["エラー"])
        assertEquals(1, stats.outcomes["自動反映"])
        assertEquals(1, stats.endToApplySamples)
        assertEquals(300L, stats.medianEndToApplyMs)
        assertEquals(350L, stats.medianFirstTextMs)
    }

    @Test fun pauseResetAndRatingDoNotAddAttempts() {
        book = VoiceBook(enabled = false)
        trace.start(null, CalcUiState())
        trace.end("認識エラー 3")
        assertTrue(book.entries.isEmpty())
        book = VoiceBook()
        trace.start(VoiceTarget.ATTACK, CalcUiState())
        trace.end("ログを表示")
        assertTrue(book.entries.isEmpty())
        trace.start(null, CalcUiState())
        trace.end("無音タイムアウト", "ボーマンダ")
        val id = book.entries.single().id
        book = book.update(id) { it.copy(rating = "途中終了") }
        assertEquals(1, book.summary().ratings["途中終了"])
        assertEquals(1, book.summary().outcomes["時間切れ"])
        assertNull(book.summary().medianFirstTextMs)
        assertEquals("ボーマンダ", book.entries.single().partial)
    }

    @Test fun countUnknownOncePerAttemptAndBoundHistory() {
        val step = RecognitionStep("final", 120, listOf("不明"), "", warnings = listOf("未認識「不明」"))
        repeat(501) { book = book.append(VoiceEntry("まとめて", null, id = it.toString(), steps = listOf(step, step))) }
        assertEquals(500, book.summary().unknown["不明"])
        assertEquals("500", book.entries.first().id)
        assertEquals("1", book.entries.last().id)
    }
}
