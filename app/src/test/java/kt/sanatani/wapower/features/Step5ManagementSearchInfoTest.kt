package kt.sanatani.wapower.features

import kt.sanatani.wapower.core.ChatSearchHelper
import kt.sanatani.wapower.core.DisappearingOption
import kt.sanatani.wapower.core.MuteDurationOption
import kt.sanatani.wapower.db.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Step5ManagementSearchInfoTest {

    @Test
    fun findMatchingMessageIds_matchesCaseInsensitiveAndOriginalBodyNewestFirst() {
        val list = listOf(
            MessageEntity(id = "m1", chatId = "c@s.whatsapp.net", ts = 100L, body = "First Kotlin check"),
            MessageEntity(id = "m2", chatId = "c@s.whatsapp.net", ts = 200L, body = "Unrelated text"),
            MessageEntity(
                id = "m3",
                chatId = "c@s.whatsapp.net",
                ts = 300L,
                body = "This message was deleted",
                isDeleted = true,
                originalBody = "Secret KOTLIN key",
            ),
        )

        val hits = ChatSearchHelper.findMatchingMessageIds(list, "kotlin")
        assertEquals(listOf("m3", "m1"), hits)
        assertTrue(ChatSearchHelper.findMatchingMessageIds(list, "   ").isEmpty())
    }

    @Test
    fun extractChatLinksAndMediaDocFilters_partitionCorrectly() {
        val list = listOf(
            MessageEntity(id = "t1", chatId = "c", msgType = "text", body = "Check https://github.com/sanatani-hackers"),
            MessageEntity(id = "i1", chatId = "c", msgType = "image", mediaPath = "/tmp/pic.jpg"),
            MessageEntity(id = "i2", chatId = "c", msgType = "image", mediaPath = ""),
            MessageEntity(id = "d1", chatId = "c", msgType = "document", mediaPath = "/tmp/spec.pdf"),
            MessageEntity(id = "a1", chatId = "c", msgType = "audio", mediaPath = "/tmp/ptt.ogg"),
        )

        val links = ChatSearchHelper.extractChatLinks(list)
        assertEquals(1, links.size)
        assertEquals("https://github.com/sanatani-hackers", links.first().url)

        val media = ChatSearchHelper.filterChatMedia(list)
        assertEquals(listOf("i1"), media.map { it.id })

        val docs = ChatSearchHelper.filterChatDocs(list)
        assertEquals(listOf("a1", "d1"), docs.map { it.id })
    }

    @Test
    fun muteAndDisappearingLabels_formatAccurately() {
        val now = 1_700_000_000L
        assertEquals("Off", ChatSearchHelper.formatMuteRemainingLabel(0L, now))
        assertEquals("Off", ChatSearchHelper.formatMuteRemainingLabel(now - 5L, now))
        assertEquals("Muted (8h left)", ChatSearchHelper.formatMuteRemainingLabel(now + MuteDurationOption.HOURS_8.seconds, now))
        assertEquals("Muted (7d left)", ChatSearchHelper.formatMuteRemainingLabel(now + MuteDurationOption.WEEK_1.seconds, now))
        assertEquals("Muted always", ChatSearchHelper.formatMuteRemainingLabel(now + MuteDurationOption.ALWAYS.seconds, now))

        assertEquals("Off", DisappearingOption.labelForSeconds(0L))
        assertEquals("24 hours", DisappearingOption.labelForSeconds(86400L))
        assertEquals("7 days", DisappearingOption.labelForSeconds(7L * 86400L))
        assertEquals("90 days", DisappearingOption.labelForSeconds(90L * 86400L))
    }
}
