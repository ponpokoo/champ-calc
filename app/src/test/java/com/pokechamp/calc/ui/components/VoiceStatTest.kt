package com.pokechamp.calc.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceStatTest {
    @Test fun repeatedStatMustNotBeRepairedIntoAnExtraStat() {
        assertTrue(hasRepeatedVoiceStat("ボスゴドラ A10 A30 D12"))
        assertTrue(hasRepeatedVoiceStat("H20 H30"))
        assertFalse(hasRepeatedVoiceStat("ボスゴドラ H30 D12"))
        assertFalse(hasRepeatedVoiceStat("ガブリアス A10 じしん ボスゴドラ A30"))
    }
}
