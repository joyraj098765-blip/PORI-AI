package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PoriMathEngineTest {
    @Test fun evaluatesBasicOperations() {
        assertEquals("হিসাবের ফলাফল: 14", PoriMathEngine.evaluate("2 + 3 * 4"))
    }

    @Test fun evaluatesParenthesesAndExponent() {
        assertEquals("হিসাবের ফলাফল: 20", PoriMathEngine.evaluate("(2 + 3) * 4"))
        assertEquals("হিসাবের ফলাফল: 512", PoriMathEngine.evaluate("2^3^2"))
        assertEquals("হিসাবের ফলাফল: -4", PoriMathEngine.evaluate("-2^2"))
        assertEquals("হিসাবের ফলাফল: 0.25", PoriMathEngine.evaluate("2^-2"))
    }

    @Test fun supportsBengaliDigitsAndDivision() {
        assertEquals("হিসাবের ফলাফল: 4", PoriMathEngine.evaluate("১২ ÷ ৩"))
    }

    @Test fun rejectsDivisionByZeroAndNaturalLanguageGuessing() {
        assertNull(PoriMathEngine.evaluate("5 / 0"))
        assertNull(PoriMathEngine.evaluate("আজকে আবহাওয়া কেমন"))
    }
}
