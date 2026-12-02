package kt.sanatani.wapower.features

import kt.sanatani.wapower.core.SavedFileCategory
import kt.sanatani.wapower.core.SavedFileEntry
import kt.sanatani.wapower.core.WaFileManager
import kt.sanatani.wapower.core.WaLocationHelper
import kt.sanatani.wapower.core.WaPinnedMessageStore
import kt.sanatani.wapower.core.WaPollHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Step9FileManagerAndFeaturesTest {

    @Test
    fun waFileManager_classifiesSummarizesAndFiltersByContactAndCategory() {
        val entries = listOf(
            SavedFileEntry(
                path = "/data/files/media_cache/a.jpg",
                fileName = "a.jpg",
                chatJid = "911111111111@s.whatsapp.net",
                contactLabel = "Aarav",
                category = SavedFileCategory.PHOTOS,
                mimeType = "image/jpeg",
                sizeBytes = 2_000_000L,
                timestampMs = 2000L,
            ),
            SavedFileEntry(
                path = "/data/files/view_once_inline/vo.mp4",
                fileName = "vo.mp4",
                chatJid = "911111111111@s.whatsapp.net",
                contactLabel = "Aarav",
                category = SavedFileCategory.VIEW_ONCE,
                mimeType = "video/mp4",
                sizeBytes = 5_000_000L,
                timestampMs = 3000L,
            ),
            SavedFileEntry(
                path = "/data/files/status_vault/st.jpg",
                fileName = "st.jpg",
                chatJid = "912222222222@s.whatsapp.net",
                contactLabel = "Meera",
                category = SavedFileCategory.STATUS_VAULT,
                mimeType = "image/jpeg",
                sizeBytes = 1_000_000L,
                timestampMs = 4000L,
                isArchivedOld = true,
            ),
        )

        val summaries = WaFileManager.summarizeByContact(entries)
        assertEquals(2, summaries.size)
        assertEquals("Aarav", summaries[0].contactLabel)
        assertEquals(7_000_000L, summaries[0].totalBytes)
        assertEquals(2, summaries[0].fileCount)

        val allPhotos = WaFileManager.filterEntries(entries, null, SavedFileCategory.PHOTOS, "")
        assertEquals(1, allPhotos.size)

        val aaravViewOnce = WaFileManager.filterEntries(entries, "911111111111@s.whatsapp.net", SavedFileCategory.VIEW_ONCE, "")
        assertEquals(1, aaravViewOnce.size)
        assertEquals("vo.mp4", aaravViewOnce[0].fileName)

        val searchMeera = WaFileManager.filterEntries(entries, null, SavedFileCategory.ALL, "meera")
        assertEquals(1, searchMeera.size)
    }

    @Test
    fun pollAndLocationHelpers_roundTripCleanly() {
        val encPoll = WaPollHelper.encode("Lunch?", listOf("Pizza", "Biryani"), allowMultiple = false)
        val decPoll = WaPollHelper.decode(encPoll)
        assertNotNull(decPoll)
        assertEquals("Lunch?", decPoll!!.question)
        assertEquals(listOf("Pizza", "Biryani"), decPoll.options)
        assertEquals(false, decPoll.allowMultiple)

        val encLoc = WaLocationHelper.encode(28.6139, 77.2090, "India Gate", "New Delhi")
        val decLoc = WaLocationHelper.decode(encLoc)
        assertNotNull(decLoc)
        assertEquals("India Gate", decLoc!!.name)
        assertEquals(28.6139, decLoc.latitude, 0.0001)
    }

    @Test
    fun pinnedMessageStore_pinsAndUnpinsNormalizedChat() {
        WaPinnedMessageStore.unpin("919999999999@s.whatsapp.net")
        WaPinnedMessageStore.pin("919999999999:5@s.whatsapp.net", "m1", "Meet at 6pm", "Aarav", 86400)
        val stored = WaPinnedMessageStore.pinned.value["919999999999@s.whatsapp.net"]
        assertNotNull(stored)
        assertEquals("m1", stored!!.msgId)
        WaPinnedMessageStore.unpin("919999999999@s.whatsapp.net")
        assertNull(WaPinnedMessageStore.pinned.value["919999999999@s.whatsapp.net"])
    }

    @Test
    fun fileManager_classifyAndSizeFormatting_handlesVaultAndCallDirs() {
        assertEquals(
            SavedFileCategory.VIEW_ONCE,
            WaFileManager.classifyCategory("/x/view_once_inline/a.jpg", "image", "image/jpeg", false, "c@s.whatsapp.net"),
        )
        assertEquals(
            SavedFileCategory.CALL_RECS,
            WaFileManager.classifyCategory("/x/call_recordings/c.wav", "audio", "audio/wav", false, ""),
        )
        assertTrue(WaFileManager.formatFileSize(1_572_864L).contains("1.50 MB"))
    }
}
