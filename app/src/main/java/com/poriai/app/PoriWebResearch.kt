package com.poriai.app

import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Locale
import java.io.BufferedReader
import java.io.InputStreamReader

data class PoriWebPage(val url: String, val title: String, val text: String, val links: List<String> = emptyList())

/** Read-only public HTTPS reader. Scripts are never executed and forms are never submitted. */
internal object PoriWebResearch {
    fun isAllowedUrl(rawUrl: String): Boolean = runCatching {
        val parsed = URL(rawUrl.trim())
        parsed.protocol.equals("https", true) && parsed.host.isNotBlank() && isPublicHost(parsed.host)
    }.getOrDefault(false)

    fun readPublicPage(rawUrl: String, maxChars: Int = 14_000): PoriWebPage {
        var current = URL(rawUrl.trim())
        repeat(5) { redirectCount ->
            require(current.protocol.equals("https", true)) { "শুধু HTTPS ওয়েবসাইট বিশ্লেষণ করা যাবে।" }
            require(isPublicHost(current.host)) { "এই ওয়েব ঠিকানাটি নিরাপদ নয় বা ব্যক্তিগত নেটওয়ার্কে নির্দেশ করছে।" }
            val connection = (current.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 18_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "PORI-AI-WebResearch/1.0")
                setRequestProperty("Accept", "text/html,application/xhtml+xml,text/plain")
            }
            try {
                val status = connection.responseCode
                if (status in listOf(301, 302, 303, 307, 308)) {
                    if (redirectCount == 4) throw IOException("ওয়েবসাইট অতিরিক্ত redirect দিয়েছে।")
                    val location = connection.getHeaderField("Location") ?: throw IOException("Redirect URL পাওয়া যায়নি।")
                    current = URL(current, location)
                    return@repeat
                }
                if (status !in 200..299) throw IOException("ওয়েবসাইট HTTP $status উত্তর দিয়েছে।")
                val type = connection.contentType.orEmpty().lowercase(Locale.ROOT)
                if (!type.contains("text/html") && !type.contains("text/plain") && !type.contains("application/xhtml")) {
                    throw IOException("এই ফাইলের ধরনটি এখন বিশ্লেষণ করা যাচ্ছে না: $type")
                }
                val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { readBounded(it, 1_000_000) }
                val title = extractTitle(html, current.host)
                val body = extractReadableText(html)
                if (body.isBlank()) throw IOException("ওয়েবপেজে পড়ার মতো লেখা পাওয়া যায়নি।")
                return PoriWebPage(current.toString(), title, body.take(maxChars), extractLinks(html, current.toString()))
            } finally { connection.disconnect() }
        }
        throw IOException("ওয়েবপেজ খোলা যায়নি।")
    }

    /** Fetches the entry page plus at most two same-host HTTPS links; never submits forms. */
    fun readPublicWebsite(rawUrl: String, maxPages: Int = 3): List<PoriWebPage> {
        require(maxPages in 1..3) { "একবারে সর্বোচ্চ ৩টি পেজ পড়া যাবে।" }
        val first = readPublicPage(rawUrl)
        val pages = mutableListOf(first)
        first.links.take(maxPages - 1).forEach { link ->
            if (pages.size < maxPages) runCatching { readPublicPage(link) }.getOrNull()?.let(pages::add)
        }
        return pages.distinctBy { it.url }
    }

    internal fun extractLinks(html: String, baseUrl: String): List<String> {
        val base = URL(baseUrl)
        val hrefs = Regex("(?is)<a[^>]*href=\\\"([^\\\"]+)\\\"").findAll(html).map { it.groupValues[1] }
        return hrefs.mapNotNull { value ->
            val raw = value.decodeEntities().trim()
            if (raw.isBlank() || raw.startsWith("#") || raw.startsWith("javascript:", true) ||
                raw.startsWith("mailto:", true) || raw.startsWith("tel:", true) || raw.startsWith("data:", true)) return@mapNotNull null
            runCatching { URL(base, raw) }.getOrNull()?.takeIf {
                it.protocol.equals("https", true) && it.host.equals(base.host, true)
            }?.toString()?.substringBefore("#")
        }.distinct().take(12).toList()
    }
    internal fun extractTitle(html: String, fallback: String = "Website"): String =
        Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)
            ?.replace(Regex("<[^>]+>"), " ")?.decodeEntities()?.trim().orEmpty().ifBlank { fallback }

    internal fun extractReadableText(html: String): String = html
        .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
        .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
        .replace(Regex("(?is)<noscript[^>]*>.*?</noscript>"), " ")
        .replace(Regex("(?is)<svg[^>]*>.*?</svg>"), " ")
        .replace(Regex("(?is)<nav[^>]*>.*?</nav>"), " ")
        .replace(Regex("(?is)<footer[^>]*>.*?</footer>"), " ")
        .replace(Regex("(?is)<header[^>]*>.*?</header>"), " ")
        .replace(Regex("(?i)<(br|/p|/div|/li|/h[1-6]|/tr)[^>]*>"), "\n")
        .replace(Regex("<[^>]+>"), " ")
        .decodeEntities()
        .replace(Regex("""[\t\x0B\f\r ]+"""), " ")
        .replace(Regex("""\n\s*\n+"""), "\n")
        .trim()

    private fun isPublicHost(host: String): Boolean {
        val normalized = host.lowercase(Locale.ROOT).trimEnd('.')
        if (normalized == "localhost" || normalized.endsWith(".localhost") || normalized.endsWith(".local") || normalized.endsWith(".internal")) return false
        return try {
            val addresses = InetAddress.getAllByName(normalized)
            addresses.isNotEmpty() && addresses.all { address ->
                !address.isAnyLocalAddress && !address.isLoopbackAddress && !address.isLinkLocalAddress &&
                    !address.isSiteLocalAddress && !address.isMulticastAddress
            }
        } catch (_: Exception) { false }
    }

    private fun readBounded(reader: BufferedReader, maxChars: Int): String {
        val out = StringBuilder()
        val buffer = CharArray(8192)
        while (out.length < maxChars) {
            val count = reader.read(buffer, 0, minOf(buffer.size, maxChars - out.length))
            if (count < 0) break
            out.append(buffer, 0, count)
        }
        return out.toString()
    }

    private fun String.decodeEntities(): String = this
        .replace("&nbsp;", " ", true).replace("&amp;", "&", true)
        .replace("&lt;", "<", true).replace("&gt;", ">", true)
        .replace("&quot;", "\"", true).replace("&#39;", "'", true)
}