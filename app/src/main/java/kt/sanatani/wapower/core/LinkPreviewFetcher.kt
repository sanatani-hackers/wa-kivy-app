package kt.sanatani.wapower.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class LinkPreviewData(
    val url: String,
    val domain: String,
    val title: String,
    val description: String = "",
    val imageUrl: String = "",
)

object LinkPreviewFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cache = ConcurrentHashMap<String, LinkPreviewData?>()

    private val OG_TITLE_RE = Regex(
        """(?is)<meta[^>]+(?:property|name)\s*=\s*["'](?:og:title|twitter:title)["'][^>]+content\s*=\s*["']([^"']+)["']""",
    )
    private val OG_TITLE_ALT_RE = Regex(
        """(?is)<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["'](?:og:title|twitter:title)["']""",
    )
    private val HTML_TITLE_RE = Regex("""(?is)<title[^>]*>(.*?)</title>""")
    private val OG_DESC_RE = Regex(
        """(?is)<meta[^>]+(?:property|name)\s*=\s*["'](?:og:description|twitter:description|description)["'][^>]+content\s*=\s*["']([^"']+)["']""",
    )
    private val OG_DESC_ALT_RE = Regex(
        """(?is)<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["'](?:og:description|twitter:description|description)["']""",
    )
    private val OG_IMAGE_RE = Regex(
        """(?is)<meta[^>]+(?:property|name)\s*=\s*["'](?:og:image|twitter:image)["'][^>]+content\s*=\s*["']([^"']+)["']""",
    )

    suspend fun fetchPreview(url: String): LinkPreviewData? {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        cache[cleanUrl]?.let { return it }
        if (cache.containsKey(cleanUrl)) return null

        return withContext(Dispatchers.IO) {
            val data = runCatching {
                val req = Request.Builder()
                    .url(cleanUrl)
                    .header("User-Agent", "WhatsApp/2.24.20 A")
                    .header("Accept", "text/html,application/xhtml+xml")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val ctype = resp.header("Content-Type").orEmpty().lowercase()
                    if ("html" !in ctype) return@use null
                    val bodyStream = resp.body?.byteStream() ?: return@use null
                    val buf = ByteArray(96 * 1024)
                    var total = 0
                    while (total < buf.size) {
                        val read = bodyStream.read(buf, total, buf.size - total)
                        if (read <= 0) break
                        total += read
                    }
                    parseHtmlMeta(cleanUrl, String(buf, 0, total, Charsets.UTF_8))
                }
            }.getOrNull()

            if (cache.size > 120) cache.clear()
            if (data != null) {
                cache[cleanUrl] = data
            }
            data
        }
    }

    internal fun parseHtmlMeta(url: String, html: String): LinkPreviewData? {
        val domain = runCatching { URI(url).host.orEmpty().removePrefix("www.") }
            .getOrDefault("")
            .ifBlank { url }
        val rawTitle = OG_TITLE_RE.find(html)?.groupValues?.getOrNull(1)
            ?: OG_TITLE_ALT_RE.find(html)?.groupValues?.getOrNull(1)
            ?: HTML_TITLE_RE.find(html)?.groupValues?.getOrNull(1)
        val title = decodeHtmlEntities(rawTitle.orEmpty()).trim().take(140)
        if (title.isEmpty()) return null

        val rawDesc = OG_DESC_RE.find(html)?.groupValues?.getOrNull(1)
            ?: OG_DESC_ALT_RE.find(html)?.groupValues?.getOrNull(1)
        val desc = decodeHtmlEntities(rawDesc.orEmpty()).trim().take(200)
        val img = OG_IMAGE_RE.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return LinkPreviewData(
            url = url,
            domain = domain,
            title = title,
            description = desc,
            imageUrl = if (img.startsWith("http")) img else "",
        )
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
}
