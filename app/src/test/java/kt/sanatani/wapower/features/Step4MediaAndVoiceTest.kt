package kt.sanatani.wapower.features

import kt.sanatani.wapower.core.MediaAttachmentHelper
import kt.sanatani.wapower.core.MessagePayloadExtractor
import kt.sanatani.wapower.core.VoiceNoteWaveformHelper
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.ContactMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.Message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Step4MediaAndVoiceTest {

    @Test
    fun buildAndParseVCard_roundTripsNameAndPhone() {
        val vcard = MediaAttachmentHelper.buildVCard("Alisa Dev", "919876543210@s.whatsapp.net")
        assertTrue(vcard.contains("BEGIN:VCARD"))
        assertTrue(vcard.contains("FN:Alisa Dev"))
        assertTrue(vcard.contains("waid=919876543210"))

        val (parsedName, parsedPhone) = MediaAttachmentHelper.parseVCard(vcard)
        assertEquals("Alisa Dev", parsedName)
        assertEquals("+91 98765 43210", parsedPhone)
    }

    @Test
    fun extractPayload_handlesContactMessage() {
        val vcard = MediaAttachmentHelper.buildVCard("Rohan Sharma", "+91 98111 22333")
        val msg = Message.newBuilder()
            .setContactMessage(
                ContactMessage.newBuilder()
                    .setDisplayName("Rohan Sharma")
                    .setVcard(vcard)
                    .build()
            )
            .build()

        val extracted = MessagePayloadExtractor.extractPayload(msg)
        assertNotNull(extracted)
        assertEquals("contact", extracted!!.msgType)
        assertEquals("text/x-vcard", extracted.mediaMime)
        assertEquals("Contact: Rohan Sharma", extracted.preview)
        assertTrue(extracted.body.startsWith("Rohan Sharma"))
        assertEquals("Contact: Rohan Sharma", MessagePayloadExtractor.extractText(msg))
    }

    @Test
    fun waveformHelpers_normalizeFormatAndCycleSpeed() {
        val emptyWave = VoiceNoteWaveformHelper.normalizeWaveform(emptyList(), targetBars = 64)
        assertEquals(64, emptyWave.size)
        assertTrue(emptyWave.all { it.toInt() == 18 })

        val wave = VoiceNoteWaveformHelper.normalizeWaveform(listOf(100, 9000, 18000, 4500), targetBars = 16)
        assertEquals(16, wave.size)
        assertTrue(wave.all { (it.toInt() and 0xFF) in 4..100 })

        assertEquals("0:00", VoiceNoteWaveformHelper.formatDurationMs(0L))
        assertEquals("1:05", VoiceNoteWaveformHelper.formatDurationMs(65_400L))

        assertEquals(1.5f, VoiceNoteWaveformHelper.nextSpeed(1.0f), 0.01f)
        assertEquals(2.0f, VoiceNoteWaveformHelper.nextSpeed(1.5f), 0.01f)
        assertEquals(1.0f, VoiceNoteWaveformHelper.nextSpeed(2.0f), 0.01f)

        val bars = VoiceNoteWaveformHelper.extractBubbleBars(
            MessageEntity(id = "msg_voice_1", chatId = "123@s.whatsapp.net", msgType = "audio"),
            barCount = 28,
        )
        assertEquals(28, bars.size)
        assertTrue(bars.all { it in 0.15f..1.0f })
    }
}
