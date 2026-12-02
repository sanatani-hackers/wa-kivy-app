package kt.sanatani.wapower.features

import kt.sanatani.wapower.core.UpdatesAndProfileHelper
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.ui.components.MainTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Step6UpdatesProfilePrivacyTest {

    @Test
    fun mainTab_hasExpectedFiveBottomTabs() {
        assertEquals(
            listOf(MainTab.CHATS, MainTab.UPDATES, MainTab.CONTACTS, MainTab.CALLS, MainTab.TOOLS),
            MainTab.entries,
        )
    }

    @Test
    fun extractChannelInviteCode_handlesUrlsCodesAndJids() {
        assertEquals(
            "0029VaExampleInvite",
            UpdatesAndProfileHelper.extractChannelInviteCode("https://whatsapp.com/channel/0029VaExampleInvite?ref=share"),
        )
        assertEquals(
            "0029VaDirectCode",
            UpdatesAndProfileHelper.extractChannelInviteCode("0029VaDirectCode"),
        )
        assertEquals(
            "",
            UpdatesAndProfileHelper.extractChannelInviteCode("120363012345678901@newsletter"),
        )
    }

    @Test
    fun groupStatusesByPoster_prioritizesMineThenNewestContact() {
        val list = listOf(
            MessageEntity(id = "s1", chatId = "status@broadcast", senderId = "911111111111@s.whatsapp.net", ts = 100L, body = "Old"),
            MessageEntity(id = "s2", chatId = "status@broadcast", senderId = "912222222222@s.whatsapp.net", ts = 300L, body = "New"),
            MessageEntity(id = "s3", chatId = "status@broadcast", senderId = "me", fromMe = true, ts = 200L, body = "Mine"),
        )

        val grouped = UpdatesAndProfileHelper.groupStatusesByPoster(list, "919999999999@s.whatsapp.net")
        assertEquals(3, grouped.size)
        assertTrue(grouped[0].isMine)
        assertEquals("912222222222@s.whatsapp.net", grouped[1].posterJid)
        assertFalse(grouped[1].isMine)
        assertEquals("911111111111@s.whatsapp.net", grouped[2].posterJid)
    }

    @Test
    fun privacyAndCounts_formatHumanLabels() {
        assertEquals("Everyone", UpdatesAndProfileHelper.privacyValueLabel("all"))
        assertEquals("My contacts", UpdatesAndProfileHelper.privacyValueLabel("contacts"))
        assertEquals("Same as last seen", UpdatesAndProfileHelper.privacyValueLabel("match_last_seen"))
        assertEquals("Nobody", UpdatesAndProfileHelper.privacyValueLabel("none"))
        assertEquals("1.2K", UpdatesAndProfileHelper.formatSubscriberCount(1240L))
        assertEquals("2M", UpdatesAndProfileHelper.formatSubscriberCount(2_000_000L))
        assertTrue(UpdatesAndProfileHelper.OFFICIAL_PRIVACY_ROWS.any { it.settingKey == "last" })

        val rx = UpdatesAndProfileHelper.parseReactionCounts("{\"❤️\":12,\"👍\":3}")
        assertEquals(12, rx["❤️"])
        assertEquals(3, rx["👍"])

        assertTrue(WaDisplayFormatter.isNamelessRawLid("104183575367862@lid", "", "", ""))
        assertFalse(WaDisplayFormatter.isNamelessRawLid("104183575367862@lid", "Somnath", "", ""))
        assertFalse(WaDisplayFormatter.isNamelessRawLid("919876543210@s.whatsapp.net", "", "", ""))
    }
}
