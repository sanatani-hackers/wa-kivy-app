package kt.sanatani.wapower.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink

object WaMarkdown {

    private val INLINE_STYLES = mapOf(
        '*' to SpanStyle(fontWeight = FontWeight.SemiBold),
        '_' to SpanStyle(fontStyle = FontStyle.Italic),
        '~' to SpanStyle(textDecoration = TextDecoration.LineThrough),
        '`' to SpanStyle(fontFamily = FontFamily.Monospace),
    )

    private val URL_REGEX = Regex(
        """(?i)\b(?:https?://|www\.|wa\.me/)[^\s<>\]"']+"""
    )

    /**
     * Parses lightweight WhatsApp inline formatting (*bold*, _italic_, ~strike~, `mono`)
     * cleanly without stripping literal asterisks in math expressions (e.g. "2 * 3").
     */
    fun format(raw: String): AnnotatedString = formatInternal(raw, linkColor = null)

    /**
     * Parses WhatsApp inline formatting AND attaches clickable [LinkAnnotation.Url] spans
     * for HTTP(S), www., and wa.me/ links.
     */
    fun formatRich(raw: String, linkColor: Color = Color(0xFF8AB4D8)): AnnotatedString =
        formatInternal(raw, linkColor = linkColor)

    fun extractUrls(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return URL_REGEX.findAll(raw)
            .map { trimTrailingPunctuation(it.value) }
            .filter { it.length >= 6 }
            .map { normalizeHref(it) }
            .distinct()
            .toList()
    }

    fun extractFirstUrl(raw: String): String? = extractUrls(raw).firstOrNull()

    internal fun normalizeHref(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun trimTrailingPunctuation(rawUrl: String): String {
        var end = rawUrl.length
        while (end > 0 && rawUrl[end - 1] in charArrayOf('.', ',', ';', '!', '?', ')', ']')) {
            end--
        }
        return rawUrl.substring(0, end)
    }

    private fun formatInternal(raw: String, linkColor: Color?): AnnotatedString {
        if (raw.isEmpty()) return AnnotatedString(raw)
        val hasMd = '*' in raw || '_' in raw || '~' in raw || '`' in raw
        if (!hasMd && (linkColor == null || !URL_REGEX.containsMatchIn(raw))) {
            return AnnotatedString(raw)
        }
        if (linkColor == null) {
            return parseMarkdownSpans(raw)
        }

        val matches = URL_REGEX.findAll(raw).toList()
        if (matches.isEmpty()) {
            return parseMarkdownSpans(raw)
        }

        val linkStyles = TextLinkStyles(
            style = SpanStyle(
                color = linkColor,
                textDecoration = TextDecoration.Underline,
            )
        )
        return buildAnnotatedString {
            var cursor = 0
            for (match in matches) {
                val cleaned = trimTrailingPunctuation(match.value)
                val endIdx = match.range.first + cleaned.length
                if (match.range.first > cursor) {
                    append(parseMarkdownSpans(raw.substring(cursor, match.range.first)))
                }
                if (cleaned.length >= 6) {
                    val href = normalizeHref(cleaned)
                    withLink(LinkAnnotation.Url(url = href, styles = linkStyles)) {
                        append(cleaned)
                    }
                    cursor = endIdx
                } else {
                    append(parseMarkdownSpans(raw.substring(match.range.first, match.range.last + 1)))
                    cursor = match.range.last + 1
                }
            }
            if (cursor < raw.length) {
                append(parseMarkdownSpans(raw.substring(cursor)))
            }
        }
    }

    private fun parseMarkdownSpans(raw: String): AnnotatedString {
        if (raw.isEmpty() || ('*' !in raw && '_' !in raw && '~' !in raw && '`' !in raw)) {
            return AnnotatedString(raw)
        }
        return buildAnnotatedString {
            var i = 0
            val len = raw.length
            while (i < len) {
                if (raw.startsWith("```", i)) {
                    val end = raw.indexOf("```", i + 3)
                    if (end > i + 3) {
                        val content = raw.substring(i + 3, end)
                        pushStyle(SpanStyle(fontFamily = FontFamily.Monospace))
                        append(content)
                        pop()
                        i = end + 3
                        continue
                    }
                }
                val ch = raw[i]
                val style = INLINE_STYLES[ch]
                if (style != null && i + 2 < len && !raw[i + 1].isWhitespace()) {
                    val prevOk = i == 0 || !raw[i - 1].isLetterOrDigit()
                    if (prevOk) {
                        val close = findClosingDelimiter(raw, ch, i + 1)
                        if (close > i + 1) {
                            val inner = raw.substring(i + 1, close)
                            pushStyle(style)
                            append(parseMarkdownSpans(inner))
                            pop()
                            i = close + 1
                            continue
                        }
                    }
                }
                append(ch)
                i++
            }
        }
    }

    private fun findClosingDelimiter(text: String, delim: Char, startIdx: Int): Int {
        var j = startIdx
        val max = text.length
        while (j < max) {
            val c = text[j]
            if (c == '\n' && delim != '`') return -1
            if (c == delim && j > startIdx && !text[j - 1].isWhitespace()) {
                val nextOk = j + 1 == max || !text[j + 1].isLetterOrDigit()
                if (nextOk) return j
            }
            j++
        }
        return -1
    }
}
