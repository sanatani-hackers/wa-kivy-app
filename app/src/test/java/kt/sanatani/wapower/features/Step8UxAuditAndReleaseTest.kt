package kt.sanatani.wapower.features

import kt.sanatani.wapower.core.WaDraftStore
import kt.sanatani.wapower.core.WaUxPolishHelper
import kt.sanatani.wapower.db.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Step8UxAuditAndReleaseTest {

    @Test
    fun senderColorForJid_isDeterministicAcrossDeviceSuffixes() {
        val c1 = WaUxPolishHelper.senderColorForJid("919999999999@s.whatsapp.net")
        val c2 = WaUxPolishHelper.senderColorForJid("919999999999:12@s.whatsapp.net")
        assertEquals(c1, c2)
    }

    @Test
    fun editAndRevokeWindows_enforceExpectedWhatsAppCutoffs() {
        val now = 2_000_000L
        assertTrue(WaUxPolishHelper.canEditWithinWindow(now - 300L, now))
        assertFalse(WaUxPolishHelper.canEditWithinWindow(now - 1_000L, now))
        assertTrue(WaUxPolishHelper.canDeleteForEveryone(now - 100_000L, now))
        assertFalse(WaUxPolishHelper.canDeleteForEveryone(now - 300_000L, now))
    }

    @Test
    fun groupMembersSubtitle_collectsDistinctRecentNonMeNames() {
        val msgs = listOf(
            MessageEntity(id = "1", chatId = "g@g.us", senderId = "111@s.whatsapp.net", fromMe = false),
            MessageEntity(id = "2", chatId = "g@g.us", senderId = "me", fromMe = true),
            MessageEntity(id = "3", chatId = "g@g.us", senderId = "222@s.whatsapp.net", fromMe = false),
            MessageEntity(id = "4", chatId = "g@g.us", senderId = "111@s.whatsapp.net", fromMe = false),
        )
        val label = WaUxPolishHelper.groupMembersSubtitle(msgs, { jid ->
            when {
                jid.startsWith("111") -> "Aarav"
                jid.startsWith("222") -> "Meera"
                else -> "Member"
            }
        })
        assertEquals("Aarav, Meera", label)
        assertEquals("Group conversation", WaUxPolishHelper.groupMembersSubtitle(emptyList(), { "" }))
    }

    @Test
    fun draftStore_persistsNormalizedAndClearsBlank() {
        WaDraftStore.clearAll()
        WaDraftStore.setDraft("919876543210:4@s.whatsapp.net", "Hey check this")
        assertEquals("Hey check this", WaDraftStore.getDraft("919876543210@s.whatsapp.net"))
        WaDraftStore.setDraft("919876543210@s.whatsapp.net", "   ")
        assertEquals("", WaDraftStore.getDraft("919876543210@s.whatsapp.net"))
    }
}
