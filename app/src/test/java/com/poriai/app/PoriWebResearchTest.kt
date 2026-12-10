package com.poriai.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoriWebResearchTest {
    @Test fun extractsReadableTextAndRemovesScriptsAndNavigation() {
        val html = "<html><head><title>Example &amp; Co</title><script>SECRET_TOKEN</script></head>" +
            "<body><nav>Menu</nav><h1>News</h1><p>Hello &amp; world</p></body></html>"
        val text = PoriWebResearch.extractReadableText(html)
        assertEquals("Example & Co", PoriWebResearch.extractTitle(html))
        assertTrue(text.contains("News"))
        assertTrue(text.contains("Hello & world"))
        assertFalse(text.contains("SECRET_TOKEN"))
        assertFalse(text.contains("Menu"))
    }

    @Test fun extractsOnlySameHostHttpsLinks() {
        val html = "<a href=\"/news\">News</a><a href=\"https://example.com/about\">About</a>" +
            "<a href=\"https://other.example/private\">External</a><a href=\"javascript:alert(1)\">Script</a>"
        val links = PoriWebResearch.extractLinks(html, "https://example.com/")
        assertEquals(listOf("https://example.com/news", "https://example.com/about"), links)
    }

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