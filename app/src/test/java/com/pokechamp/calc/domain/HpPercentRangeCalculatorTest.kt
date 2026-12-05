package com.pokechamp.calc.domain

import com.pokechamp.calc.domain.engine.HpPercentRangeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HpPercentRangeCalculatorTest {

    @Test
    fun displayPercent_appliesFloorWithPositiveSub1PercentRescueTo1() {
        assertEquals(0, HpPercentRangeCalculator.displayPercent(0, 200))
        // 1/200 = 0.5% -> rescues to 1%
        assertEquals(1, HpPercentRangeCalculator.displayPercent(1, 200))
        // 2/200 = 1.0% -> 1%
        assertEquals(1, HpPercentRangeCalculator.displayPercent(2, 200))
        // 3/200 = 1.5% -> floors to 1%
        assertEquals(1, HpPercentRangeCalculator.displayPercent(3, 200))
        // 4/200 = 2.0% -> 2%
        assertEquals(2, HpPercentRangeCalculator.displayPercent(4, 200))
        // 199/200 = 99.5% -> floors to 99%
        assertEquals(99, HpPercentRangeCalculator.displayPercent(199, 200))
        assertEquals(100, HpPercentRangeCalculator.displayPercent(200, 200))
    }

    @Test
    fun inverseRange_matchesDocumentedExamples() {
        // Doc example: maxHp = 185, 42% -> [78, 79]
        val r42 = HpPercentRangeCalculator.hpRangeForPercent(42, 185)
        assertEquals(78, r42.minHp)
        assertEquals(79, r42.maxHp)
        assertTrue(r42.hasMultipleCandidates)
        assertEquals(2, r42.candidateCount)

        // Doc example: maxHp = 200, 52% -> [104, 105]
        val r52 = HpPercentRangeCalculator.hpRangeForPercent(52, 200)
        assertEquals(104, r52.minHp)
        assertEquals(105, r52.maxHp)

        // maxHp = 200, 1% -> [1, 3]
        val r1 = HpPercentRangeCalculator.hpRangeForPercent(1, 200)
        assertEquals(1, r1.minHp)
        assertEquals(3, r1.maxHp)

        // 100% is strictly full HP
        val r100 = HpPercentRangeCalculator.hpRangeForPercent(100, 185)
        assertEquals(185, r100.minHp)
        assertEquals(185, r100.maxHp)
        assertFalse(r100.hasMultipleCandidates)
    }

    @Test
    fun inverseRange_exhaustiveBijectionCheckAcrossMaxHpValues() {
        val sampleMaxHps = listOf(100, 135, 157, 185, 198, 200, 207, 255, 362)
        for (maxHp in sampleMaxHps) {
            for (pct in 1..100) {
                val range = HpPercentRangeCalculator.hpRangeForPercent(pct, maxHp)
                assertTrue("minHp <= maxHp failed for pct=$pct maxHp=$maxHp", range.minHp <= range.maxHp)

                // Every HP in [minHp, maxHp] must display as exactly pct
                for (hp in range.minHp..range.maxHp) {
                    assertEquals(
                        "hp=$hp / $maxHp should display $pct%",
                        pct,
                        HpPercentRangeCalculator.displayPercent(hp, maxHp)
                    )
                }

                // Immediately outside the range must NOT display as pct
                if (range.minHp > 0) {
                    val belowPct = HpPercentRangeCalculator.displayPercent(range.minHp - 1, maxHp)
                    assertTrue(
                        "hp=${range.minHp - 1} / $maxHp displayed $belowPct%, expected < $pct%",
                        belowPct < pct
                    )
                }
                if (range.maxHp < maxHp) {
                    val abovePct = HpPercentRangeCalculator.displayPercent(range.maxHp + 1, maxHp)
                    assertTrue(
                        "hp=${range.maxHp + 1} / $maxHp displayed $abovePct%, expected > $pct%",
                        abovePct > pct
                    )
                }
            }
        }
    }

    @Test
    fun inverseRange_handlesSmallMaxHpSafely() {
        // Shedinja maxHp = 1
        val shed1 = HpPercentRangeCalculator.hpRangeForPercent(1, 1)
        assertEquals(1, shed1.minHp)
        assertEquals(1, shed1.maxHp)

        val shed50 = HpPercentRangeCalculator.hpRangeForPercent(50, 1)
        assertEquals(1, shed50.minHp)
        assertEquals(1, shed50.maxHp)

        // Low maxHp = 50 (1% has no exact HP because 1/50 = 2%)
        val low1 = HpPercentRangeCalculator.hpRangeForPercent(1, 50)
        assertEquals(1, low1.minHp)
        assertEquals(1, low1.maxHp)
    }
}
