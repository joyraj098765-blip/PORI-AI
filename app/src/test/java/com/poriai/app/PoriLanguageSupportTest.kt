package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PoriLanguageSupportTest {
    @Test fun detectsBengaliScript() {
        assertEquals(PoriLanguageSupport.BENGALI, PoriLanguageSupport.detectLanguageTag("তুমি কেমন আছো?"))
    }

    @Test fun detectsEnglishScript() {
        assertEquals(PoriLanguageSupport.ENGLISH, PoriLanguageSupport.detectLanguageTag("Hello, how are you?"))
    }

    @Test fun detectsArabicScript() {
        assertEquals(PoriLanguageSupport.ARABIC, PoriLanguageSupport.detectLanguageTag("مرحبا كيف حالك"))
    }

    @Test fun defaultsToBengaliWhenNoLettersExist() {
        assertEquals(PoriLanguageSupport.BENGALI, PoriLanguageSupport.detectLanguageTag("123 !!!"))
    }
}
