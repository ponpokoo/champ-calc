package com.pokechamp.calc.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NumericTextFieldSupportTest {

    @Test
    fun absorbsTapCursorPlacementImmediatelyAfterFocusGain() {
        val current = numericTextFieldValue("183").withAllSelected()
        val tapUpdate = TextFieldValue(text = "183", selection = TextRange(1, 1))

        val (next, nextAbsorb) = resolveNumericTextFieldChange(
            current = current,
            incoming = tapUpdate,
            maxDigits = 3,
            absorbInitialSelectionChange = true
        )

        assertEquals("183", next.text)
        assertEquals(TextRange(0, 3), next.selection)
        assertFalse(nextAbsorb)
    }

    @Test
    fun replacesTextWhenUserTypesDigitOverAllSelectedValue() {
        val current = numericTextFieldValue("183").withAllSelected()
        val typed = TextFieldValue(text = "2", selection = TextRange(1, 1))

        val (next, nextAbsorb) = resolveNumericTextFieldChange(
            current = current,
            incoming = typed,
            maxDigits = 3,
            absorbInitialSelectionChange = true
        )

        assertEquals("2", next.text)
        assertEquals(TextRange(1, 1), next.selection)
        assertFalse(nextAbsorb)
    }

    @Test
    fun filtersNonDigitsAndClampsMaxDigitsAndSelection() {
        val current = numericTextFieldValue("32")
        val pasted = TextFieldValue(text = "12a34", selection = TextRange(5, 5))

        val (next, _) = resolveNumericTextFieldChange(
            current = current,
            incoming = pasted,
            maxDigits = 2,
            absorbInitialSelectionChange = false
        )

        assertEquals("12", next.text)
        assertEquals(TextRange(2, 2), next.selection)
    }
}
