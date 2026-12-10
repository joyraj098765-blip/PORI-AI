package com.poriai.app

import org.junit.Assert.assertFalse
import org.junit.Test

class PoriWebResearchTest {
    @Test fun rejectsNonHttpsUrls() {
        assertFalse(PoriWebResearch.isAllowedUrl("http://example.com"))
        assertFalse(PoriWebResearch.isAllowedUrl("file:///etc/passwd"))
    }

    @Test fun rejectsLocalAndPrivateAddressTargets() {
        assertFalse(PoriWebResearch.isAllowedUrl("https://localhost"))
        assertFalse(PoriWebResearch.isAllowedUrl("https://127.0.0.1"))
        assertFalse(PoriWebResearch.isAllowedUrl("https://10.0.0.1"))
        assertFalse(PoriWebResearch.isAllowedUrl("https://192.168.1.1"))
    }
}