package com.poriai.app

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class PoriWebPage(val url: String, val title: String, val text: String)

/**
 * Read-only public-web page reader. It deliberately does not execute scripts,
 * submit forms, log in, or access private/local network addresses.
 */
internal object PoriWebResearch {
    fun readPublicPage(rawUrl: String, maxChars: Int = 14_000): PoriWebPage {
        val parsed = URL(rawUrl.trim())
        require(parsed.protocol.equals("https", true)) { "শুধু HTTPS ওয়েবসাইট বিশ্লেষণ করা যাবে।" }
        val host = parsed.host.lowercase(Locale.ROOT)
        require(host.isNotBlank() && host != "localhost" && !host.endsWith(".local")) {
            "এই ওয়েব ঠিকানাটি নিরাপদ নয়।"
        }
        require(!host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}"""))) {
            "সরাসরি IP ঠিকানা বিশ্লেষণ করা যাবে না।"
        }
        val connection = (parsed.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "PORI-AI-WebResearch/1.0")
            setRequestProperty("Accept", "text/html,application/xhtml+xml,text/plain")
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("ওয়েবসাইট HTTP $status উত্তর দিয়েছে।")
            val type = connection.contentType.orEmpty().lowercase(Locale.ROOT)
            if (!type.contains("text/html") && !type.contains("text/plain") && !type.contains("application/xhtml")) {
                throw IOException("এই ফাইলের ধরনটি এখন বিশ্লেষণ করা যাচ্ছে না: $type")
            }
            val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(1_000_000) }
            val title = Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)
                ?.replace(Regex("<[^>]+>"), " ")?.decodeEntities()?.trim().orEmpty().ifBlank { parsed.host }
            val body = html
                .replace(Regex("(?is)<(script|style|noscript|svg|nav|footer|header)[^>]*>.*?</\\1>"), " ")
                .replace(Regex("(?i)<(br|/p|/div|/li|/h[1-6]|/tr)[^>]*>"), "\\n")
                .replace(Regex("<[^>]+>"), " ")
                .decodeEntities()
                .replace(Regex("[\\t\\x0B\\f\\r ]+"), " ")
                .replace(Regex("\\n\\s*\\n+"), "\\n")
                .trim()
            if (body.isBlank()) throw IOException("ওয়েবপেজে পড়ার মতো লেখা পাওয়া যায়নি।")
            return PoriWebPage(parsed.toString(), title, body.take(maxChars))
        } finally {
            connection.disconnect()
        }
    }

    private fun String.decodeEntities(): String = this
        .replace("&nbsp;", " ", true)
        .replace("&amp;", "&", true)
        .replace("&lt;", "<", true)
        .replace("&gt;", ">", true)
        .replace("&quot;", "\"", true)
        .replace("&#39;", "'", true)
}
