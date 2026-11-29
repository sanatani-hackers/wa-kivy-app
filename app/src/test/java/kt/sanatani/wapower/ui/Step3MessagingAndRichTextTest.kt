package kt.sanatani.wapower.ui

import kt.sanatani.wapower.core.LinkPreviewFetcher
import kt.sanatani.wapower.ui.components.WaMarkdown
import kt.sanatani.wapower.ui.components.dayBucketKey
import kt.sanatani.wapower.ui.components.formatDateDividerLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Step3MessagingAndRichTextTest {

    @Test
    fun waMarkdown_extractUrlsAndRichFormatCleanlyHandleUrlsAndPunctuation() {
        val urls = WaMarkdown.extractUrls("Check https://github.com/sanatani-hackers/wa-kivy-app, or www.example.org/docs!")
        assertEquals(
            listOf(
                "https://github.com/sanatani-hackers/wa-kivy-app",
                "https://www.example.org/docs",
            ),
            urls,
        )

        val rich = WaMarkdown.formatRich("Open *docs* at https://example.org/guide?a=1!")
        assertEquals("Open docs at https://example.org/guide?a=1!", rich.text)
        val linkAnnotations = rich.getLinkAnnotations(0, rich.length)
        assertEquals(1, linkAnnotations.size)
        assertTrue(rich.spanStyles.any { it.start < it.end })
    }

    @Test
    fun linkPreviewFetcher_parsesOpenGraphAndTitleFallbacksSafely() {
        val html = """
            <html>
              <head>
                <title>Fallback Title</title>
                <meta property="og:title" content="WA Power &amp; Neonize" />
                <meta property="og:description" content="Fast &quot;native&quot; WhatsApp client" />
                <meta property="og:image" content="https://cdn.example.com/preview.png" />
              </head>
            </html>
        """.trimIndent()
        val data = LinkPreviewFetcher.parseHtmlMeta("https://www.example.com/post", html)
        assertNotNull(data)
        assertEquals("example.com", data!!.domain)
        assertEquals("WA Power & Neonize", data.title)
        assertEquals("Fast \"native\" WhatsApp client", data.description)
        assertEquals("https://cdn.example.com/preview.png", data.imageUrl)

        assertNull(LinkPreviewFetcher.parseHtmlMeta("https://example.com", "<html><body>No title</body></html>"))
    }

    @Test
    fun dateDividerLabels_identifyTodayYesterdayAndCalendarBuckets() {
        val nowSec = System.currentTimeMillis() / 1000L
        val yesterdaySec = nowSec - 86_400L
        val olderSec = nowSec - (5L * 86_400L)

        assertEquals("Today", formatDateDividerLabel(nowSec))
        assertEquals("Yesterday", formatDateDividerLabel(yesterdaySec))
        assertNotEquals("Today", formatDateDividerLabel(olderSec))
        assertNotEquals(dayBucketKey(nowSec), dayBucketKey(yesterdaySec))
    }
}
