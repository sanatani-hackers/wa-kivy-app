package kt.sanatani.wapower.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

object WaMarkdown {

    private val INLINE_STYLES = mapOf(
        '*' to SpanStyle(fontWeight = FontWeight.SemiBold),
        '_' to SpanStyle(fontStyle = FontStyle.Italic),
        '~' to SpanStyle(textDecoration = TextDecoration.LineThrough),
        '`' to SpanStyle(fontFamily = FontFamily.Monospace),
    )

    /**
     * Parses lightweight WhatsApp inline formatting (*bold*, _italic_, ~strike~, `mono`)
     * cleanly without stripping literal asterisks in math expressions (e.g. "2 * 3").
     */
    fun format(raw: String): AnnotatedString {
        if (raw.isEmpty() || (
                '*' !in raw && '_' !in raw && '~' !in raw && '`' !in raw
            )
        ) {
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
                    // Valid word boundary start if beginning or preceded by whitespace/punctuation
                    val prevOk = i == 0 || !raw[i - 1].isLetterOrDigit()
                    if (prevOk) {
                        val close = findClosingDelimiter(raw, ch, i + 1)
                        if (close > i + 1) {
                            val inner = raw.substring(i + 1, close)
                            pushStyle(style)
                            append(format(inner))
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
