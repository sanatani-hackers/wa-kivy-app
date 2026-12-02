package kt.sanatani.wapower.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

object ReceiptRank {
    fun rankOf(status: String): Int = when (status) {
        "", "pending", "failed" -> 0
        "sent" -> 1
        "delivered" -> 2
        "read" -> 3
        "played" -> 4
        else -> 0
    }
}

fun normalizeJid(jid: String?): String {
    val s = jid.orEmpty().trim()
    val at = s.indexOf('@')
    if (at < 0) return s
    val userPart = s.substring(0, at)
    val server = s.substring(at + 1)
    val cleanUser = userPart.substringBefore(':')
    return "$cleanUser@$server"
}

@Dao
interface ChatDao {
    @Query(
        """
        SELECT ch.*,
               ct.full_name AS contact_full_name,
               ct.push_name AS contact_push_name,
               ct.phone AS contact_phone,
               ct.avatar_path AS contact_avatar,
               COALESCE(ct.is_online, 0) AS is_online,
               COALESCE(ct.is_typing, 0) AS is_typing,
               COALESCE(ct.last_seen_ts, 0) AS last_seen_ts,
               ct.typing_media AS contact_typing_media,
               ct.about AS contact_about
        FROM chats ch
        LEFT JOIN contacts ct ON ct.jid = ch.jid
        WHERE ch.archived = 0 AND ch.jid != 'status@broadcast'
        ORDER BY ch.pinned DESC, ch.last_ts DESC, ch.updated_at DESC
        """
    )
    fun observeActiveChats(): Flow<List<ChatListRow>>

    @Query(
        """
        SELECT ch.*,
               ct.full_name AS contact_full_name,
               ct.push_name AS contact_push_name,
               ct.phone AS contact_phone,
               ct.avatar_path AS contact_avatar,
               COALESCE(ct.is_online, 0) AS is_online,
               COALESCE(ct.is_typing, 0) AS is_typing,
               COALESCE(ct.last_seen_ts, 0) AS last_seen_ts,
               ct.typing_media AS contact_typing_media,
               ct.about AS contact_about
        FROM chats ch
        LEFT JOIN contacts ct ON ct.jid = ch.jid
        WHERE ch.archived = 1 AND ch.jid != 'status@broadcast'
        ORDER BY ch.pinned DESC, ch.last_ts DESC, ch.updated_at DESC
        """
    )
    fun observeArchivedChats(): Flow<List<ChatListRow>>

    @Query(
        """
        SELECT ch.*,
               ct.full_name AS contact_full_name,
               ct.push_name AS contact_push_name,
               ct.phone AS contact_phone,
               ct.avatar_path AS contact_avatar,
               COALESCE(ct.is_online, 0) AS is_online,
               COALESCE(ct.is_typing, 0) AS is_typing,
               COALESCE(ct.last_seen_ts, 0) AS last_seen_ts,
               ct.typing_media AS contact_typing_media,
               ct.about AS contact_about
        FROM chats ch
        LEFT JOIN contacts ct ON ct.jid = ch.jid
        WHERE ch.is_parent_community = 1
        ORDER BY ch.name COLLATE NOCASE ASC
        """
    )
    fun observeCommunities(): Flow<List<ChatListRow>>

    @Query(
        """
        SELECT ch.*,
               ct.full_name AS contact_full_name,
               ct.push_name AS contact_push_name,
               ct.phone AS contact_phone,
               ct.avatar_path AS contact_avatar,
               COALESCE(ct.is_online, 0) AS is_online,
               COALESCE(ct.is_typing, 0) AS is_typing,
               COALESCE(ct.last_seen_ts, 0) AS last_seen_ts,
               ct.typing_media AS contact_typing_media,
               ct.about AS contact_about
        FROM chats ch
        LEFT JOIN contacts ct ON ct.jid = ch.jid
        WHERE ch.linked_parent_jid = :parentJid
        ORDER BY ch.last_ts DESC, ch.name COLLATE NOCASE ASC
        """
    )
    fun observeSubGroups(parentJid: String): Flow<List<ChatListRow>>

    @Query("SELECT COUNT(*) FROM chats WHERE jid != 'status@broadcast'")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM chats WHERE jid = 'status@broadcast'")
    suspend fun deleteStatusBroadcastChat()

    @Query("DELETE FROM chats WHERE jid = :jid")
    suspend fun deleteChatByJid(jid: String)

    @Query("SELECT * FROM chats WHERE jid = :jid LIMIT 1")
    suspend fun getByJid(jid: String): ChatEntity?

    @Query(
        """
        SELECT ch.*,
               ct.full_name AS contact_full_name,
               ct.push_name AS contact_push_name,
               ct.phone AS contact_phone,
               ct.avatar_path AS contact_avatar,
               COALESCE(ct.is_online, 0) AS is_online,
               COALESCE(ct.is_typing, 0) AS is_typing,
               COALESCE(ct.last_seen_ts, 0) AS last_seen_ts,
               ct.typing_media AS contact_typing_media,
               ct.about AS contact_about
        FROM chats ch
        LEFT JOIN contacts ct ON ct.jid = ch.jid
        WHERE ch.jid = :jid
        LIMIT 1
        """
    )
    fun observeChat(jid: String): Flow<ChatListRow?>

    @Query("UPDATE chats SET pinned = :pinned, updated_at = :now WHERE jid = :jid")
    suspend fun setPinned(jid: String, pinned: Boolean, now: Long = System.currentTimeMillis() / 1000L)

    @Query("UPDATE chats SET archived = :archived, updated_at = :now WHERE jid = :jid")
    suspend fun setArchived(jid: String, archived: Boolean, now: Long = System.currentTimeMillis() / 1000L)

    @Query("UPDATE chats SET muted_until = :mutedUntil, updated_at = :now WHERE jid = :jid")
    suspend fun setMutedUntil(jid: String, mutedUntil: Long, now: Long = System.currentTimeMillis() / 1000L)

    @Query("UPDATE chats SET ephemeral_duration_sec = :durationSec, updated_at = :now WHERE jid = :jid")
    suspend fun setEphemeralDuration(jid: String, durationSec: Long, now: Long = System.currentTimeMillis() / 1000L)

    @Query("UPDATE chats SET is_parent_community = :isParent, linked_parent_jid = :linkedParentJid, updated_at = :now WHERE jid = :jid")
    suspend fun setCommunityLinks(
        jid: String,
        isParent: Boolean,
        linkedParentJid: String,
        now: Long = System.currentTimeMillis() / 1000L,
    )

    @Query("UPDATE chats SET avatar_path = :avatarPath, updated_at = :now WHERE jid = :jid")
    suspend fun updateAvatarPath(jid: String, avatarPath: String, now: Long = System.currentTimeMillis() / 1000L)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(chat: ChatEntity)

    @Query("UPDATE chats SET unread_count = 0, updated_at = :now WHERE jid = :jid")
    suspend fun clearUnread(jid: String, now: Long = System.currentTimeMillis() / 1000L)

    @Query("UPDATE chats SET unread_count = CASE WHEN unread_count > 0 THEN unread_count ELSE 1 END, updated_at = :now WHERE jid = :jid")
    suspend fun markUnread(jid: String, now: Long = System.currentTimeMillis() / 1000L)

    @Transaction
    suspend fun upsertChat(
        jidRaw: String,
        name: String? = null,
        isGroup: Boolean? = null,
        lastMsgId: String? = null,
        lastPreview: String? = null,
        lastTs: Long? = null,
        unreadCount: Int? = null,
        unreadDelta: Int = 0,
        mutedUntil: Long? = null,
        pinned: Boolean? = null,
        archived: Boolean? = null,
        avatarPath: String? = null,
        ephemeralDurationSec: Long? = null,
        isParentCommunity: Boolean? = null,
        linkedParentJid: String? = null,
    ) {
        val jid = normalizeJid(jidRaw)
        if (jid.isBlank()) return
        val now = System.currentTimeMillis() / 1000L
        val existing = getByJid(jid)
        if (existing == null) {
            insertOrReplace(
                ChatEntity(
                    jid = jid,
                    name = name?.trim().orEmpty(),
                    isGroup = isGroup ?: jid.endsWith("@g.us"),
                    lastMsgId = lastMsgId.orEmpty(),
                    lastPreview = lastPreview.orEmpty(),
                    lastTs = lastTs ?: 0L,
                    unreadCount = unreadCount ?: maxOf(0, unreadDelta),
                    mutedUntil = mutedUntil ?: 0L,
                    pinned = pinned ?: false,
                    archived = archived ?: false,
                    avatarPath = avatarPath.orEmpty(),
                    updatedAt = now,
                    ephemeralDurationSec = ephemeralDurationSec ?: 0L,
                    isParentCommunity = isParentCommunity ?: false,
                    linkedParentJid = linkedParentJid.orEmpty(),
                )
            )
            return
        }

        val newUnread = when {
            unreadCount != null -> maxOf(0, unreadCount)
            unreadDelta != 0 -> maxOf(0, existing.unreadCount + unreadDelta)
            else -> existing.unreadCount
        }
        var newTs = existing.lastTs
        var newMid = existing.lastMsgId
        var newPrev = existing.lastPreview
        if (lastTs != null && lastTs >= newTs) {
            newTs = lastTs
            if (lastMsgId != null) newMid = lastMsgId
            if (lastPreview != null) newPrev = lastPreview
        } else if (lastPreview != null && newPrev.isBlank()) {
            newPrev = lastPreview
        }

        insertOrReplace(
            existing.copy(
                name = name?.takeIf { it.isNotBlank() }?.trim() ?: existing.name,
                isGroup = isGroup ?: existing.isGroup,
                lastMsgId = newMid,
                lastPreview = newPrev,
                lastTs = newTs,
                unreadCount = newUnread,
                mutedUntil = mutedUntil ?: existing.mutedUntil,
                pinned = pinned ?: existing.pinned,
                archived = archived ?: existing.archived,
                avatarPath = avatarPath?.takeIf { it.isNotBlank() } ?: existing.avatarPath,
                updatedAt = now,
                ephemeralDurationSec = ephemeralDurationSec ?: existing.ephemeralDurationSec,
                isParentCommunity = isParentCommunity ?: existing.isParentCommunity,
                linkedParentJid = linkedParentJid ?: existing.linkedParentJid,
            )
        )
    }
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chat_id = :chatId ORDER BY ts ASC, id ASC")
    fun observeMessages(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chat_id = 'status@broadcast' ORDER BY ts DESC, id DESC")
    fun observeStatusMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE is_starred = 1 ORDER BY ts DESC")
    fun observeAllStarredMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chat_id = :chatId AND is_starred = 1 ORDER BY ts DESC")
    fun observeChatStarredMessages(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE is_deleted = 1 ORDER BY ts DESC LIMIT 300")
    fun observeDeletedVaultMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE is_edited = 1 ORDER BY ts DESC LIMIT 300")
    fun observeEditedVaultMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE is_view_once = 1 AND media_path != '' ORDER BY ts DESC LIMIT 300")
    fun observeViewOnceVaultMessages(): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM messages
        WHERE chat_id != 'status@broadcast' AND (body LIKE '%' || :query || '%' OR original_body LIKE '%' || :query || '%')
        ORDER BY ts DESC LIMIT 120
        """
    )
    suspend fun searchMessagesGlobal(query: String): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MessageEntity?

    @Query("SELECT id, sender_id FROM messages WHERE chat_id = :chatId AND from_me = 0 AND receipt_status != 'read'")
    suspend fun getUnreadIncomingRefs(chatId: String): List<UnreadMessageRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(msg: MessageEntity)

    @Query("UPDATE messages SET receipt_status = 'read' WHERE chat_id = :chatId AND from_me = 0")
    suspend fun markIncomingReadLocal(chatId: String)

    @Query("UPDATE messages SET is_starred = :starred WHERE id = :msgId")
    suspend fun setStarred(msgId: String, starred: Boolean)

    @Query("UPDATE messages SET media_path = :mediaPath, media_mime = CASE WHEN :mediaMime != '' THEN :mediaMime ELSE media_mime END WHERE id = :msgId")
    suspend fun updateMediaPath(msgId: String, mediaPath: String, mediaMime: String = "")

    @Query("SELECT * FROM messages WHERE chat_id = :chatId ORDER BY ts ASC, id ASC")
    suspend fun getMessagesForChat(chatId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE media_path != ''")
    suspend fun getMessagesWithMedia(): List<MessageEntity>

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM messages WHERE chat_id = :chatId")
    suspend fun deleteAllForChat(chatId: String)

    @Transaction
    suspend fun upsertMessage(incoming: MessageEntity) {
        val normChat = normalizeJid(incoming.chatId)
        val normSender = normalizeJid(incoming.senderId)
        if (incoming.id.isBlank() || normChat.isBlank()) return

        val existing = getById(incoming.id)
        if (existing == null) {
            insertOrReplace(incoming.copy(chatId = normChat, senderId = normSender))
            return
        }

        val finalReceipt = if (ReceiptRank.rankOf(incoming.receiptStatus) >= ReceiptRank.rankOf(existing.receiptStatus)) {
            incoming.receiptStatus
        } else {
            existing.receiptStatus
        }

        insertOrReplace(
            existing.copy(
                senderId = normSender.ifBlank { existing.senderId },
                fromMe = incoming.fromMe,
                ts = if (incoming.ts > 0) incoming.ts else existing.ts,
                msgType = incoming.msgType.ifBlank { existing.msgType },
                body = if (existing.isDeleted) existing.body else incoming.body.ifBlank { existing.body },
                mediaPath = incoming.mediaPath.ifBlank { existing.mediaPath },
                mediaMime = incoming.mediaMime.ifBlank { existing.mediaMime },
                quotedId = incoming.quotedId.ifBlank { existing.quotedId },
                reactionsJson = if (existing.reactionsJson != "{}") existing.reactionsJson else incoming.reactionsJson,
                receiptStatus = finalReceipt,
                isViewOnce = existing.isViewOnce || incoming.isViewOnce,
                rawJson = incoming.rawJson.ifBlank { existing.rawJson },
                isStarred = existing.isStarred || incoming.isStarred,
                deliveredTs = maxOf(existing.deliveredTs, incoming.deliveredTs),
                readTs = maxOf(existing.readTs, incoming.readTs),
                senderPlatform = incoming.senderPlatform.ifBlank { existing.senderPlatform },
                isForwarded = existing.isForwarded || incoming.isForwarded,
            )
        )
    }

    @Transaction
    suspend fun replaceOptimisticMessage(localId: String, serverId: String, serverTs: Long) {
        val existing = getById(localId) ?: return
        if (serverId.isNotBlank() && serverId != localId) {
            deleteById(localId)
            insertOrReplace(
                existing.copy(
                    id = serverId,
                    ts = if (serverTs > 0) serverTs else existing.ts,
                    receiptStatus = "sent",
                )
            )
        } else {
            insertOrReplace(existing.copy(receiptStatus = "sent"))
        }
    }

    @Transaction
    suspend fun markMessageDeleted(msgId: String, fallbackChatId: String = ""): String {
        val existing = getById(msgId) ?: return normalizeJid(fallbackChatId)
        val orig = existing.originalBody.ifBlank { existing.body }
        insertOrReplace(existing.copy(isDeleted = true, originalBody = orig))
        return existing.chatId
    }

    @Transaction
    suspend fun markMessageEdited(msgId: String, newBody: String, fallbackChatId: String = ""): String {
        val existing = getById(msgId) ?: return normalizeJid(fallbackChatId)
        val orig = existing.originalBody.ifBlank { existing.body }
        insertOrReplace(existing.copy(isEdited = true, originalBody = orig, body = newBody))
        return existing.chatId
    }

    @Transaction
    suspend fun addReaction(msgId: String, senderIdRaw: String, emoji: String): String {
        val existing = getById(msgId) ?: return ""
        val senderClean = normalizeJid(senderIdRaw)
        val obj = runCatching { JSONObject(existing.reactionsJson.ifBlank { "{}" }) }.getOrElse { JSONObject() }
        if (emoji.isNotEmpty()) {
            obj.put(senderClean, emoji)
        } else {
            obj.remove(senderClean)
        }
        insertOrReplace(existing.copy(reactionsJson = obj.toString()))
        return existing.chatId
    }

    @Transaction
    suspend fun updateReceipt(
        chatIdRaw: String,
        msgIds: List<String>,
        status: String,
        receiptTs: Long = 0L,
    ) {
        if (msgIds.isEmpty()) return
        val chatId = normalizeJid(chatIdRaw)
        val newRank = ReceiptRank.rankOf(status)
        val effectiveTs = if (receiptTs > 0L) receiptTs else (System.currentTimeMillis() / 1000L)
        for (mid in msgIds) {
            val row = getById(mid) ?: continue
            if (row.chatId == chatId && newRank > ReceiptRank.rankOf(row.receiptStatus)) {
                insertOrReplace(
                    row.copy(
                        receiptStatus = status,
                        deliveredTs = if (status == "delivered" && row.deliveredTs == 0L) effectiveTs else row.deliveredTs,
                        readTs = if ((status == "read" || status == "played") && row.readTs == 0L) effectiveTs else row.readTs,
                    )
                )
            }
        }
    }
}

@Dao
interface ContactDao {
    @Query(
        """
        SELECT * FROM contacts
        ORDER BY CASE WHEN full_name != '' THEN full_name WHEN push_name != '' THEN push_name ELSE jid END COLLATE NOCASE ASC
        """
    )
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT COUNT(*) FROM contacts")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM contacts WHERE jid = :jid LIMIT 1")
    suspend fun getByJid(jid: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE jid = :jid LIMIT 1")
    fun observeByJid(jid: String): Flow<ContactEntity?>

    @Query("UPDATE contacts SET avatar_path = :avatarPath, updated_at = :now WHERE jid = :jid")
    suspend fun updateAvatarPath(jid: String, avatarPath: String, now: Long = System.currentTimeMillis() / 1000L)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(contact: ContactEntity)

    @Transaction
    suspend fun upsertContact(
        jidRaw: String,
        phone: String = "",
        pushName: String = "",
        fullName: String = "",
        businessName: String = "",
        about: String = "",
        avatarPath: String = "",
    ) {
        val jid = normalizeJid(jidRaw)
        if (jid.isBlank()) return
        val resolvedPhone = phone.ifBlank {
            if ('@' in jid && !jid.endsWith("@g.us")) jid.substringBefore('@') else ""
        }
        val now = System.currentTimeMillis() / 1000L
        val existing = getByJid(jid)
        if (existing == null) {
            insertOrReplace(
                ContactEntity(
                    jid = jid,
                    phone = resolvedPhone,
                    pushName = pushName,
                    fullName = fullName,
                    businessName = businessName,
                    about = about,
                    avatarPath = avatarPath,
                    updatedAt = now,
                )
            )
            return
        }
        insertOrReplace(
            existing.copy(
                phone = resolvedPhone.ifBlank { existing.phone },
                pushName = pushName.ifBlank { existing.pushName },
                fullName = fullName.ifBlank { existing.fullName },
                businessName = businessName.ifBlank { existing.businessName },
                about = about.ifBlank { existing.about },
                avatarPath = avatarPath.ifBlank { existing.avatarPath },
                updatedAt = now,
            )
        )
    }

    @Transaction
    suspend fun setPresence(jidRaw: String, isOnline: Boolean, lastSeenTs: Long?) {
        val jid = normalizeJid(jidRaw)
        if (jid.isBlank()) return
        if (getByJid(jid) == null) {
            upsertContact(jid)
        }
        val row = getByJid(jid) ?: return
        insertOrReplace(
            row.copy(
                isOnline = isOnline,
                isTyping = if (!isOnline) false else row.isTyping,
                typingMedia = if (!isOnline) "" else row.typingMedia,
                lastSeenTs = lastSeenTs?.takeIf { it > 0L } ?: row.lastSeenTs,
                updatedAt = System.currentTimeMillis() / 1000L,
            )
        )
    }

    @Transaction
    suspend fun setTyping(jidRaw: String, isTyping: Boolean, media: String = "text") {
        val jid = normalizeJid(jidRaw)
        if (jid.isBlank()) return
        if (getByJid(jid) == null) {
            upsertContact(jid)
        }
        val row = getByJid(jid) ?: return
        insertOrReplace(
            row.copy(
                isTyping = isTyping,
                typingMedia = if (isTyping) media else "",
                updatedAt = System.currentTimeMillis() / 1000L,
            )
        )
    }
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_log ORDER BY started_at DESC")
    fun observeCallLogs(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: CallLogEntity)
}

@Dao
interface ProfileHistoryDao {
    @Query("SELECT * FROM profile_history WHERE jid = :jid ORDER BY changed_at DESC")
    fun observeForJid(jid: String): Flow<List<ProfileHistoryEntity>>

    @Query("SELECT * FROM profile_history ORDER BY changed_at DESC LIMIT 200")
    fun observeAll(): Flow<List<ProfileHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ProfileHistoryEntity)
}

@Dao
interface ScheduledMessageDao {
    @Query("SELECT * FROM scheduled_messages WHERE chat_id = :chatId ORDER BY send_at_sec ASC")
    fun observeForChat(chatId: String): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE status = 'pending' ORDER BY send_at_sec ASC")
    fun observePending(): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE status = 'pending' AND send_at_sec <= :nowSec ORDER BY send_at_sec ASC")
    suspend fun getDueMessages(nowSec: Long): List<ScheduledMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ScheduledMessageEntity)

    @Query("UPDATE scheduled_messages SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("DELETE FROM scheduled_messages WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface NewsletterDao {
    @Query("SELECT * FROM newsletters ORDER BY updated_at DESC, name COLLATE NOCASE ASC")
    fun observeSubscribed(): Flow<List<NewsletterEntity>>

    @Query("SELECT * FROM newsletters WHERE jid = :jid LIMIT 1")
    fun observeOne(jid: String): Flow<NewsletterEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<NewsletterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: NewsletterEntity)

    @Query("UPDATE newsletters SET muted = :muted WHERE jid = :jid")
    suspend fun setMuted(jid: String, muted: Boolean)

    @Query("DELETE FROM newsletters WHERE jid = :jid")
    suspend fun deleteByJid(jid: String)

    @Query("SELECT * FROM newsletter_messages WHERE newsletter_id = :newsletterId ORDER BY ts DESC")
    fun observeMessages(newsletterId: String): Flow<List<NewsletterMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(items: List<NewsletterMessageEntity>)

    @Query("DELETE FROM newsletter_messages WHERE newsletter_id = :newsletterId")
    suspend fun deleteMessagesForNewsletter(newsletterId: String)
}

@Dao
interface BlockedContactDao {
    @Query("SELECT * FROM blocked_contacts ORDER BY blocked_at DESC")
    fun observeBlocked(): Flow<List<BlockedContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<BlockedContactEntity>)

    @Query("DELETE FROM blocked_contacts")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(jids: List<String>) {
        val now = System.currentTimeMillis() / 1000L
        clearAll()
        upsertAll(jids.distinct().map { BlockedContactEntity(jid = normalizeJid(it), blockedAt = now) })
    }
}
