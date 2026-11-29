package kt.sanatani.wapower.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chats",
    indices = [
        Index(value = ["archived", "pinned", "last_ts"], name = "idx_chats_sort"),
    ],
)
data class ChatEntity(
    @PrimaryKey
    @ColumnInfo(name = "jid")
    val jid: String,
    @ColumnInfo(name = "name")
    val name: String = "",
    @ColumnInfo(name = "is_group")
    val isGroup: Boolean = false,
    @ColumnInfo(name = "last_msg_id")
    val lastMsgId: String = "",
    @ColumnInfo(name = "last_preview")
    val lastPreview: String = "",
    @ColumnInfo(name = "last_ts")
    val lastTs: Long = 0L,
    @ColumnInfo(name = "unread_count")
    val unreadCount: Int = 0,
    @ColumnInfo(name = "muted_until")
    val mutedUntil: Long = 0L,
    @ColumnInfo(name = "pinned")
    val pinned: Boolean = false,
    @ColumnInfo(name = "archived")
    val archived: Boolean = false,
    @ColumnInfo(name = "avatar_path")
    val avatarPath: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L,
    @ColumnInfo(name = "ephemeral_duration_sec")
    val ephemeralDurationSec: Long = 0L,
    @ColumnInfo(name = "is_parent_community")
    val isParentCommunity: Boolean = false,
    @ColumnInfo(name = "linked_parent_jid")
    val linkedParentJid: String = "",
)

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["chat_id", "ts", "id"], name = "idx_msg_chat_ts"),
    ],
)
data class MessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "chat_id")
    val chatId: String,
    @ColumnInfo(name = "sender_id")
    val senderId: String = "",
    @ColumnInfo(name = "from_me")
    val fromMe: Boolean = false,
    @ColumnInfo(name = "ts")
    val ts: Long = 0L,
    @ColumnInfo(name = "msg_type")
    val msgType: String = "text",
    @ColumnInfo(name = "body")
    val body: String = "",
    @ColumnInfo(name = "media_path")
    val mediaPath: String = "",
    @ColumnInfo(name = "media_mime")
    val mediaMime: String = "",
    @ColumnInfo(name = "quoted_id")
    val quotedId: String = "",
    @ColumnInfo(name = "reactions_json")
    val reactionsJson: String = "{}",
    @ColumnInfo(name = "receipt_status")
    val receiptStatus: String = "sent",
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "original_body")
    val originalBody: String = "",
    @ColumnInfo(name = "is_edited")
    val isEdited: Boolean = false,
    @ColumnInfo(name = "is_view_once")
    val isViewOnce: Boolean = false,
    @ColumnInfo(name = "raw_json")
    val rawJson: String = "",
    @ColumnInfo(name = "is_starred")
    val isStarred: Boolean = false,
    @ColumnInfo(name = "delivered_ts")
    val deliveredTs: Long = 0L,
    @ColumnInfo(name = "read_ts")
    val readTs: Long = 0L,
    @ColumnInfo(name = "sender_platform")
    val senderPlatform: String = "",
    @ColumnInfo(name = "is_forwarded")
    val isForwarded: Boolean = false,
)

@Entity(
    tableName = "contacts",
    indices = [
        Index(value = ["full_name", "push_name", "phone"], name = "idx_contacts_name"),
    ],
)
data class ContactEntity(
    @PrimaryKey
    @ColumnInfo(name = "jid")
    val jid: String,
    @ColumnInfo(name = "phone")
    val phone: String = "",
    @ColumnInfo(name = "push_name")
    val pushName: String = "",
    @ColumnInfo(name = "full_name")
    val fullName: String = "",
    @ColumnInfo(name = "business_name")
    val businessName: String = "",
    @ColumnInfo(name = "about")
    val about: String = "",
    @ColumnInfo(name = "avatar_path")
    val avatarPath: String = "",
    @ColumnInfo(name = "is_online")
    val isOnline: Boolean = false,
    @ColumnInfo(name = "is_typing")
    val isTyping: Boolean = false,
    @ColumnInfo(name = "last_seen_ts")
    val lastSeenTs: Long = 0L,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L,
    @ColumnInfo(name = "typing_media")
    val typingMedia: String = "",
)

@Entity(
    tableName = "call_log",
    indices = [
        Index(value = ["started_at"], name = "idx_call_started_at"),
    ],
)
data class CallLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "call_id")
    val callId: String,
    @ColumnInfo(name = "peer_jid")
    val peerJid: String,
    @ColumnInfo(name = "direction")
    val direction: String = "in",
    @ColumnInfo(name = "is_video")
    val isVideo: Boolean = false,
    @ColumnInfo(name = "status")
    val status: String = "ringing",
    @ColumnInfo(name = "started_at")
    val startedAt: Long = 0L,
    @ColumnInfo(name = "ended_at")
    val endedAt: Long = 0L,
    @ColumnInfo(name = "duration_sec")
    val durationSec: Long = 0L,
)

@Entity(
    tableName = "profile_history",
    indices = [
        Index(value = ["jid", "changed_at"], name = "idx_profile_history_jid"),
    ],
)
data class ProfileHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "jid")
    val jid: String,
    @ColumnInfo(name = "field_type")
    val fieldType: String, // "dp" | "bio" | "push_name"
    @ColumnInfo(name = "old_value")
    val oldValue: String = "",
    @ColumnInfo(name = "new_value")
    val newValue: String = "",
    @ColumnInfo(name = "changed_at")
    val changedAt: Long = 0L,
)

@Entity(
    tableName = "scheduled_messages",
    indices = [
        Index(value = ["status", "send_at_sec"], name = "idx_scheduled_status"),
    ],
)
data class ScheduledMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "chat_id")
    val chatId: String,
    @ColumnInfo(name = "body")
    val body: String,
    @ColumnInfo(name = "quoted_id")
    val quotedId: String = "",
    @ColumnInfo(name = "send_at_sec")
    val sendAtSec: Long,
    @ColumnInfo(name = "status")
    val status: String = "pending", // pending | sent | failed | cancelled
    @ColumnInfo(name = "created_at")
    val createdAt: Long = 0L,
)

@Entity(tableName = "newsletters")
data class NewsletterEntity(
    @PrimaryKey
    @ColumnInfo(name = "jid")
    val jid: String,
    @ColumnInfo(name = "name")
    val name: String = "",
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "invite_code")
    val inviteCode: String = "",
    @ColumnInfo(name = "subscriber_count")
    val subscriberCount: Long = 0L,
    @ColumnInfo(name = "verification")
    val verification: String = "",
    @ColumnInfo(name = "role")
    val role: String = "SUBSCRIBER",
    @ColumnInfo(name = "muted")
    val muted: Boolean = false,
    @ColumnInfo(name = "avatar_path")
    val avatarPath: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "newsletter_messages",
    indices = [
        Index(value = ["newsletter_id", "ts"], name = "idx_nl_msg_ts"),
    ],
)
data class NewsletterMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String, // "${newsletterId}:${serverId}"
    @ColumnInfo(name = "newsletter_id")
    val newsletterId: String,
    @ColumnInfo(name = "server_id")
    val serverId: Long = 0L,
    @ColumnInfo(name = "ts")
    val ts: Long = 0L,
    @ColumnInfo(name = "msg_type")
    val msgType: String = "text",
    @ColumnInfo(name = "body")
    val body: String = "",
    @ColumnInfo(name = "media_path")
    val mediaPath: String = "",
    @ColumnInfo(name = "views_count")
    val viewsCount: Long = 0L,
    @ColumnInfo(name = "reactions_json")
    val reactionsJson: String = "{}",
    @ColumnInfo(name = "raw_json")
    val rawJson: String = "",
)

@Entity(tableName = "blocked_contacts")
data class BlockedContactEntity(
    @PrimaryKey
    @ColumnInfo(name = "jid")
    val jid: String,
    @ColumnInfo(name = "blocked_at")
    val blockedAt: Long = 0L,
)

data class ChatListRow(
    @Embedded val chat: ChatEntity,
    @ColumnInfo(name = "contact_full_name") val contactFullName: String? = null,
    @ColumnInfo(name = "contact_push_name") val contactPushName: String? = null,
    @ColumnInfo(name = "contact_phone") val contactPhone: String? = null,
    @ColumnInfo(name = "contact_avatar") val contactAvatar: String? = null,
    @ColumnInfo(name = "is_online") val isOnline: Boolean = false,
    @ColumnInfo(name = "is_typing") val isTyping: Boolean = false,
    @ColumnInfo(name = "last_seen_ts") val lastSeenTs: Long = 0L,
    @ColumnInfo(name = "contact_typing_media") val contactTypingMedia: String? = null,
    @ColumnInfo(name = "contact_about") val contactAbout: String? = null,
) {
    val displayName: String
        get() = kt.sanatani.wapower.core.WaDisplayFormatter.resolveDisplayName(
            rawName = chat.name,
            jid = chat.jid,
            contactFullName = contactFullName,
            contactPushName = contactPushName,
            contactPhone = contactPhone,
        )

    val resolvedAvatar: String
        get() = chat.avatarPath.ifBlank { contactAvatar.orEmpty() }

    val isRecordingAudio: Boolean
        get() = isTyping && contactTypingMedia == "audio"
}

data class UnreadMessageRef(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "sender_id") val senderId: String,
)
