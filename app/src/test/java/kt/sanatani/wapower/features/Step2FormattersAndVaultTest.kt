package kt.sanatani.wapower.features

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.ui.components.WaMarkdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Step2FormattersAndVaultTest {

    @Test
    fun isStatusBroadcast_detectsStatusJidsCaseInsensitively() {
        assertTrue(WaDisplayFormatter.isStatusBroadcast("status@broadcast"))
        assertTrue(WaDisplayFormatter.isStatusBroadcast("STATUS@BROADCAST"))
        assertFalse(WaDisplayFormatter.isStatusBroadcast("919876543210@s.whatsapp.net"))
        assertFalse(WaDisplayFormatter.isStatusBroadcast(null))
    }

    @Test
    fun phoneToChatJid_normalizesFormattedNumbersAndPreservesExplicitJids() {
        assertEquals(
            "919876543210@s.whatsapp.net",
            WaDisplayFormatter.phoneToChatJid("+91 98765-43210"),
        )
        assertEquals(
            "1203630255555@g.us",
            WaDisplayFormatter.phoneToChatJid("1203630255555@g.us"),
        )
        assertEquals(
            "",
            WaDisplayFormatter.phoneToChatJid("   "),
        )
    }

    @Test
    fun formatPhoneDisplay_stripsJidSuffixAndFormatsDigits() {
        val formatted = WaDisplayFormatter.formatPhoneDisplay("919876543210@s.whatsapp.net")
        assertTrue(formatted.startsWith("+"))
        assertFalse(formatted.contains("@"))
        assertTrue(formatted.filter(Char::isDigit).endsWith("919876543210"))
    }

    @Test
    fun resolveDisplayName_prefersSavedContactsOverRawLidOrJid() {
        val fromFullName = WaDisplayFormatter.resolveDisplayName(
            rawName = "12345678901234@lid",
            jid = "12345678901234@lid",
            contactFullName = "Aarav Sharma",
            contactPushName = "Aarav",
            contactPhone = "919811112222",
        )
        assertEquals("Aarav Sharma", fromFullName)

        val fromPhone = WaDisplayFormatter.resolveDisplayName(
            rawName = "12345678901234@lid",
            jid = "12345678901234@lid",
            contactFullName = null,
            contactPushName = "",
            contactPhone = "919811112222",
        )
        assertFalse(fromPhone.contains("@lid"))
        assertTrue(fromPhone.contains("98111"))

        val lidFallback = WaDisplayFormatter.resolveDisplayName(
            rawName = "99887766554433@lid",
            jid = "99887766554433@lid",
        )
        assertFalse(lidFallback.contains("@lid"))
        assertTrue(lidFallback.isNotBlank())
    }

    @Test
    fun hashVaultPin_isDeterministicAndSaltedHex() {
        val first = WaDisplayFormatter.hashVaultPin("2580")
        val second = WaDisplayFormatter.hashVaultPin("2580")
        val other = WaDisplayFormatter.hashVaultPin("1234")

        assertEquals(64, first.length)
        assertEquals(first, second)
        assertNotEquals(first, other)
        assertNotEquals("2580", first)
    }

    @Test
    fun powerSettingsStore_roundTripsStringListsSafely() {
        val encoded = PowerSettingsStore.encodeStringList(
            listOf("111@s.whatsapp.net", "222@g.us"),
        )
        assertEquals(
            listOf("111@s.whatsapp.net", "222@g.us"),
            PowerSettingsStore.decodeStringList(encoded),
        )
        assertEquals(emptyList<String>(), PowerSettingsStore.decodeStringList(null))
        assertEquals(emptyList<String>(), PowerSettingsStore.decodeStringList("not-json"))
    }

    @Test
    fun waMarkdown_parsesBoldItalicStrikeMonoAndPreservesMathAsterisks() {
        val styled = WaMarkdown.format("Hello *bold* _italic_ ~strike~ `code`")
        assertEquals("Hello bold italic strike code", styled.text)
        assertTrue(styled.spanStyles.any { it.item.fontWeight == FontWeight.SemiBold })
        assertTrue(styled.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
        assertTrue(styled.spanStyles.any { it.item.textDecoration == TextDecoration.LineThrough })
        assertTrue(styled.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })

        val math = WaMarkdown.format("Result is 2 * 3 * 4")
        assertEquals("Result is 2 * 3 * 4", math.text)
        assertFalse(math.spanStyles.any { it.item.fontWeight != null })
    }
}
