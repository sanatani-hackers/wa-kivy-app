package kt.sanatani.wapower.core

import kt.sanatani.wapower.db.NewsletterEntity
import kt.sanatani.wapower.db.NewsletterMessageEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.jni.NeonizeBridge
import kt.sanatani.wapower.proto.NeonizeProtos
import org.json.JSONObject

data class OfficialPrivacySnapshot(
    val lastSeen: String = "contacts",
    val online: String = "all",
    val profilePhoto: String = "contacts",
    val aboutStatus: String = "contacts",
    val groupAdd: String = "all",
    val callAdd: String = "all",
    val readReceipts: String = "all",
)

object ProtocolEventMappers {

    fun privacyValueToWire(setting: NeonizeProtos.PrivacySettings.PrivacySetting): String = when (setting) {
        NeonizeProtos.PrivacySettings.PrivacySetting.ALL -> "all"
        NeonizeProtos.PrivacySettings.PrivacySetting.CONTACTS -> "contacts"
        NeonizeProtos.PrivacySettings.PrivacySetting.CONTACT_BLACKLIST -> "contact_blacklist"
        NeonizeProtos.PrivacySettings.PrivacySetting.MATCH_LAST_SEEN -> "match_last_seen"
        NeonizeProtos.PrivacySettings.PrivacySetting.KNOWN -> "known"
        NeonizeProtos.PrivacySettings.PrivacySetting.NONE -> "none"
        NeonizeProtos.PrivacySettings.PrivacySetting.UNDEFINED -> "contacts"
    }

    fun privacySnapshotFromProto(ps: NeonizeProtos.PrivacySettings): OfficialPrivacySnapshot = OfficialPrivacySnapshot(
        lastSeen = privacyValueToWire(ps.lastSeen),
        online = privacyValueToWire(ps.online),
        profilePhoto = privacyValueToWire(ps.profile),
        aboutStatus = privacyValueToWire(ps.status),
        groupAdd = privacyValueToWire(ps.groupAdd),
        callAdd = privacyValueToWire(ps.callAdd),
        readReceipts = privacyValueToWire(ps.readReceipts),
    )

    fun newsletterEntityFromMetadata(meta: NeonizeProtos.NewsletterMetadata): NewsletterEntity? {
        val jid = NeonizeBridge.jidToString(meta.id)
        if (jid.isBlank()) return null
        val tm = meta.threadMeta
        val avatarUrl = when {
            tm.hasPicture() && tm.picture.url.isNotBlank() -> tm.picture.url
            tm.hasPreview() && tm.preview.url.isNotBlank() -> tm.preview.url
            else -> ""
        }
        val roleName = if (meta.hasViewerMeta()) meta.viewerMeta.role.name else "SUBSCRIBER"
        val muted = meta.hasViewerMeta() && meta.viewerMeta.mute == NeonizeProtos.NewsletterMuteState.ON
        return NewsletterEntity(
            jid = normalizeJid(jid),
            name = tm.name.text.trim().ifBlank { jid.substringBefore('@') },
            description = tm.description.text.trim(),
            inviteCode = tm.inviteCode.trim(),
            subscriberCount = tm.subscriberCount,
            verification = tm.verificationState.name,
            role = roleName,
            muted = muted,
            avatarPath = avatarUrl,
            updatedAt = System.currentTimeMillis() / 1000L,
        )
    }

    fun newsletterMessageFromProto(
        newsletterJidRaw: String,
        msg: NeonizeProtos.NewsletterMessage,
        tsSec: Long = System.currentTimeMillis() / 1000L,
    ): NewsletterMessageEntity {
        val jid = normalizeJid(newsletterJidRaw)
        val serverId = msg.messageServerID
        val extracted = if (msg.hasMessage()) MessagePayloadExtractor.extractPayload(msg.message) else null
        val reactionsObj = JSONObject()
        for (rx in msg.reactionCountsList) {
            if (rx.type.isNotBlank() && rx.count > 0) {
                reactionsObj.put(rx.type, rx.count)
            }
        }
        return NewsletterMessageEntity(
            id = "$jid:$serverId",
            newsletterId = jid,
            serverId = serverId,
            ts = if (tsSec > 0) tsSec else (System.currentTimeMillis() / 1000L),
            msgType = extracted?.msgType ?: "text",
            body = extracted?.body.orEmpty().ifBlank { "[Channel Post #$serverId]" },
            viewsCount = msg.viewsCount,
            reactionsJson = reactionsObj.toString(),
        )
    }
}
