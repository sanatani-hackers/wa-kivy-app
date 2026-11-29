package kt.sanatani.wapower.core

import kt.sanatani.wapower.db.WaDatabase
import kt.sanatani.wapower.jni.NeonizeBridge
import kt.sanatani.wapower.proto.NeonizeProtos
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Step2FoundationTest {

    @Test
    fun inferSenderPlatform_identifiesKnownClientIdSignatures() {
        assertEquals("WA power (Local)", WaDisplayFormatter.inferSenderPlatform("local_123456_abc"))
        assertEquals("WhatsApp Web / Multi-Device", WaDisplayFormatter.inferSenderPlatform("3EB0A1B2C3D4E5F60718"))
        assertEquals("iOS (WhatsApp)", WaDisplayFormatter.inferSenderPlatform("3A1234567890ABCDEF"))
        assertEquals("Android (Official)", WaDisplayFormatter.inferSenderPlatform("0123456789ABCDEF0123456789ABCDEF"))
        assertEquals("Desktop / Companion", WaDisplayFormatter.inferSenderPlatform("1234567890ABCDEF12"))
    }

    @Test
    fun extractPayload_capturesIsForwardedFlagFromContextInfo() {
        val fwdMsg = WAWebProtobufsE2E.Message.newBuilder()
            .setExtendedTextMessage(
                WAWebProtobufsE2E.ExtendedTextMessage.newBuilder()
                    .setText("Forwarded update")
                    .setContextInfo(
                        WAWebProtobufsE2E.ContextInfo.newBuilder()
                            .setIsForwarded(true)
                            .setForwardingScore(2)
                            .build()
                    )
                    .build()
            )
            .build()
        val parsedFwd = MessagePayloadExtractor.extractPayload(fwdMsg)
        assertNotNull(parsedFwd)
        assertTrue(parsedFwd!!.isForwarded)

        val normalMsg = WAWebProtobufsE2E.Message.newBuilder()
            .setExtendedTextMessage(
                WAWebProtobufsE2E.ExtendedTextMessage.newBuilder()
                    .setText("Direct message")
                    .build()
            )
            .build()
        val parsedNormal = MessagePayloadExtractor.extractPayload(normalMsg)
        assertNotNull(parsedNormal)
        assertFalse(parsedNormal!!.isForwarded)
    }

    @Test
    fun protocolEventMappers_convertPrivacyAndNewsletterProtosCleanly() {
        val ps = NeonizeProtos.PrivacySettings.newBuilder()
            .setGroupAdd(NeonizeProtos.PrivacySettings.PrivacySetting.CONTACTS)
            .setLastSeen(NeonizeProtos.PrivacySettings.PrivacySetting.NONE)
            .setStatus(NeonizeProtos.PrivacySettings.PrivacySetting.CONTACT_BLACKLIST)
            .setProfile(NeonizeProtos.PrivacySettings.PrivacySetting.CONTACTS)
            .setReadReceipts(NeonizeProtos.PrivacySettings.PrivacySetting.NONE)
            .setCallAdd(NeonizeProtos.PrivacySettings.PrivacySetting.KNOWN)
            .setOnline(NeonizeProtos.PrivacySettings.PrivacySetting.MATCH_LAST_SEEN)
            .build()
        val snap = ProtocolEventMappers.privacySnapshotFromProto(ps)
        assertEquals("none", snap.lastSeen)
        assertEquals("match_last_seen", snap.online)
        assertEquals("contacts", snap.groupAdd)
        assertEquals("known", snap.callAdd)
        assertEquals("none", snap.readReceipts)

        val meta = NeonizeProtos.NewsletterMetadata.newBuilder()
            .setID(NeonizeBridge.buildJid("120363999999@newsletter"))
            .setState(
                NeonizeProtos.WrappedNewsletterState.newBuilder()
                    .setType(NeonizeProtos.WrappedNewsletterState.NewsletterState.ACTIVE)
                    .build()
            )
            .setThreadMeta(
                NeonizeProtos.NewsletterThreadMetadata.newBuilder()
                    .setCreationTime(1700000000L)
                    .setInviteCode("abcXYZ")
                    .setName(
                        NeonizeProtos.NewsletterText.newBuilder()
                            .setText("Tech Updates")
                            .setID("1")
                            .setUpdateTime(1700000000L)
                            .build()
                    )
                    .setDescription(
                        NeonizeProtos.NewsletterText.newBuilder()
                            .setText("Daily releases")
                            .setID("2")
                            .setUpdateTime(1700000000L)
                            .build()
                    )
                    .setSubscriberCount(4200L)
                    .setVerificationState(NeonizeProtos.NewsletterThreadMetadata.NewsletterVerificationState.VERIFIED)
                    .setPreview(NeonizeProtos.ProfilePictureInfo.newBuilder().setURL("https://example.com/nl.jpg").build())
                    .setSettings(
                        NeonizeProtos.NewsletterSetting.newBuilder()
                            .setReactionCodes(
                                NeonizeProtos.NewsletterReactionSettings.newBuilder()
                                    .setValue(NeonizeProtos.NewsletterReactionSettings.NewsletterReactionsMode.ALL)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .setViewerMeta(
                NeonizeProtos.NewsletterViewerMetadata.newBuilder()
                    .setMute(NeonizeProtos.NewsletterMuteState.ON)
                    .setRole(NeonizeProtos.NewsletterRole.SUBSCRIBER)
                    .build()
            )
            .build()

        val nlEntity = ProtocolEventMappers.newsletterEntityFromMetadata(meta)
        assertNotNull(nlEntity)
        assertEquals("120363999999@newsletter", nlEntity!!.jid)
        assertEquals("Tech Updates", nlEntity.name)
        assertTrue(nlEntity.muted)
        assertEquals("https://example.com/nl.jpg", nlEntity.avatarPath)

        val nlMsgProto = NeonizeProtos.NewsletterMessage.newBuilder()
            .setMessageServerID(77L)
            .setViewsCount(910L)
            .addReactionCounts(NeonizeProtos.Reaction.newBuilder().setType("🔥").setCount(15L).build())
            .setMessage(WAWebProtobufsE2E.Message.newBuilder().setConversation("Release v0.3 soon").build())
            .build()
        val nlMsg = ProtocolEventMappers.newsletterMessageFromProto("120363999999@newsletter", nlMsgProto, 1700001111L)
        assertEquals("120363999999@newsletter:77", nlMsg.id)
        assertEquals("Release v0.3 soon", nlMsg.body)
        assertTrue(nlMsg.reactionsJson.contains("🔥"))
    }

    @Test
    fun subscribedEventsAndMigration_coverExtendedEventsAndTables() {
        val codes = NeonizeBridge.DEFAULT_SUBSCRIBED_EVENTS.map { it.toInt() }
        assertEquals(codes.distinct().size, codes.size)
        listOf(21, 22, 23, 25, 30, 31, 32, 33, 34, 35, 46, 47, 48, 49, 51, 53, 54, 62).forEach { expected ->
            assertTrue("Missing event code $expected", expected in codes)
        }

        val joinedSql = WaDatabase.MIGRATION_1_2_SQL.joinToString("\n")
        assertTrue(joinedSql.contains("ephemeral_duration_sec"))
        assertTrue(joinedSql.contains("is_starred"))
        assertTrue(joinedSql.contains("CREATE TABLE IF NOT EXISTS profile_history"))
        assertTrue(joinedSql.contains("CREATE TABLE IF NOT EXISTS scheduled_messages"))
        assertTrue(joinedSql.contains("CREATE TABLE IF NOT EXISTS newsletters"))
        assertTrue(joinedSql.contains("CREATE TABLE IF NOT EXISTS newsletter_messages"))
        assertTrue(joinedSql.contains("CREATE TABLE IF NOT EXISTS blocked_contacts"))
    }
}
