package kt.sanatani.wapower.core

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.protobuf.ByteString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kt.sanatani.wapower.calls.CallController
import kt.sanatani.wapower.db.BlockedContactEntity
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.NewsletterEntity
import kt.sanatani.wapower.db.NewsletterMessageEntity
import kt.sanatani.wapower.db.ProfileHistoryEntity
import kt.sanatani.wapower.db.ScheduledMessageEntity
import kt.sanatani.wapower.db.WaDatabase
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.features.AiAssistantFeature
import kt.sanatani.wapower.features.AntiDeleteHandler
import kt.sanatani.wapower.features.AntiViewOnceHandler
import kt.sanatani.wapower.features.AutoResponderFeature
import kt.sanatani.wapower.features.CommandRouter
import kt.sanatani.wapower.features.ParsedCommand
import kt.sanatani.wapower.features.PowerToolsState
import kt.sanatani.wapower.features.ReminderFeature
import kt.sanatani.wapower.jni.NeonizeBridge
import kt.sanatani.wapower.proto.NeonizeProtos
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.AudioMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.ContactMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.ContextInfo
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.DocumentMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.ExtendedTextMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.ImageMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.LocationMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.Message as E2EMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.PollCreationMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.ProtocolMessage
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E.VideoMessage
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class WhatsAppCheckResult(
    val ok: Boolean,
    val registered: Boolean,
    val jid: String = "",
    val phone: String = "",
    val error: String = "",
)

private data class QuadStatusPayload(
    val bytes: ByteArray,
    val mime: String,
    val w: Int,
    val h: Int,
)

data class GroupParticipantUi(
    val jid: String,
    val lid: String,
    val phone: String,
    val displayName: String,
    val isAdmin: Boolean,
    val isSuperAdmin: Boolean,
)

data class GroupInfoUi(
    val jid: String,
    val name: String,
    val topic: String,
    val topicId: String,
    val isAnnounce: Boolean,
    val isLocked: Boolean,
    val ephemeralSec: Long,
    val inviteLink: String,
    val participants: List<GroupParticipantUi>,
    val iAmAdmin: Boolean,
)

class WaRepository(
    context: Context,
    private val sessionUuid: String,
    private val powerState: StateFlow<PowerToolsState> = MutableStateFlow(PowerToolsState()),
    val aiAssistant: AiAssistantFeature = AiAssistantFeature(),
    private val callControllerProvider: () -> CallController? = { null },
    private val onToggleAiChat: (String, Boolean) -> Unit = { _, _ -> },
    private val onTogglePinLocal: (String, Boolean) -> Unit = { _, _ -> },
    private val onLog: (String) -> Unit,
) : DefaultLifecycleObserver {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val db: WaDatabase = WaDatabase.getInstance(appContext)
    val ghostPolicy = GhostPolicy(appContext)
    val antiDeleteHandler = AntiDeleteHandler(appContext, db, onLog)
    val antiViewOnceHandler = AntiViewOnceHandler(appContext, sessionUuid, onLog)
    val reminderFeature = ReminderFeature(
        context = appContext,
        scope = scope,
        onDueSendMessage = { jid, text -> sendTextMessage(jid, text) },
        onLog = onLog,
    )
    private val autoResponder = AutoResponderFeature()
    private val processedCmdIds = ConcurrentHashMap.newKeySet<String>()
    private val sentBotReplyTexts = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var appInForeground = true

    @Volatile
    var activeViewingChatJid: String? = null

    @Volatile
    private var resyncDoneThisSession = false

    private var bgIdleJob: Job? = null

    val syncMachine = SyncStateMachine(
        scope = scope,
        fallbackDelayMs = 3500L,
        onReadyCallback = { onSessionReady() },
    )

    val syncState: StateFlow<SyncState> = syncMachine.state
    val ghostConfig: StateFlow<GhostConfig> = ghostPolicy.config

    val activeChats: Flow<List<ChatListRow>> = db.chatDao().observeActiveChats()
    val archivedChats: Flow<List<ChatListRow>> = db.chatDao().observeArchivedChats()
    val communities: Flow<List<ChatListRow>> = db.chatDao().observeCommunities()
    val statusMessages: Flow<List<MessageEntity>> = db.messageDao().observeStatusMessages()
    val starredMessages: Flow<List<MessageEntity>> = db.messageDao().observeAllStarredMessages()
    val deletedVaultMessages: Flow<List<MessageEntity>> = db.messageDao().observeDeletedVaultMessages()
    val editedVaultMessages: Flow<List<MessageEntity>> = db.messageDao().observeEditedVaultMessages()
    val viewOnceVaultMessages: Flow<List<MessageEntity>> = db.messageDao().observeViewOnceVaultMessages()
    val newsletters: Flow<List<NewsletterEntity>> = db.newsletterDao().observeSubscribed()
    val blockedContacts: Flow<List<BlockedContactEntity>> = db.blockedContactDao().observeBlocked()
    val contacts: Flow<List<ContactEntity>> = db.contactDao().observeContacts()
    val chatCount: Flow<Int> = db.chatDao().observeCount()
    val messageCount: Flow<Int> = db.messageDao().observeCount()
    val contactCount: Flow<Int> = db.contactDao().observeCount()

    private val _officialPrivacy = MutableStateFlow<OfficialPrivacySnapshot?>(null)
    val officialPrivacy: StateFlow<OfficialPrivacySnapshot?> = _officialPrivacy.asStateFlow()

    private val avatarLookupAttempted = ConcurrentHashMap.newKeySet<String>()

    fun observeChat(chatJid: String): Flow<ChatListRow?> =
        db.chatDao().observeChat(normalizeJid(chatJid))

    fun observeMessages(chatJid: String): Flow<List<MessageEntity>> =
        db.messageDao().observeMessages(normalizeJid(chatJid))

    fun observeSubGroups(communityJid: String): Flow<List<ChatListRow>> =
        db.chatDao().observeSubGroups(normalizeJid(communityJid))

    fun observeNewsletterMessages(newsletterJid: String): Flow<List<NewsletterMessageEntity>> =
        db.newsletterDao().observeMessages(normalizeJid(newsletterJid))

    fun observeProfileHistory(jid: String): Flow<List<ProfileHistoryEntity>> =
        db.profileHistoryDao().observeForJid(normalizeJid(jid))

    fun observeScheduledMessages(chatJid: String): Flow<List<ScheduledMessageEntity>> =
        db.scheduledMessageDao().observeForChat(normalizeJid(chatJid))

    fun observeChatStarredMessages(chatJid: String): Flow<List<MessageEntity>> =
        db.messageDao().observeChatStarredMessages(normalizeJid(chatJid))

    private val outboundQueue = OutboundQueue(
        scope = scope,
        awaitReady = { syncMachine.awaitReady() && NeonizeBridge.isConnected(sessionUuid) },
        sendTyping = { chatJid, composing -> sendTypingIfAllowed(chatJid, composing) },
        sendActual = { job -> performSend(job) },
    )

    init {
        outboundQueue.start()
        scope.launch {
            runCatching { db.chatDao().deleteStatusBroadcastChat() }
        }
        scope.launch(Dispatchers.Main) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this@WaRepository)
        }
        scope.launch {
            ghostPolicy.config.drop(1).collect { cfg ->
                if (syncState.value == SyncState.READY || syncState.value == SyncState.WS_CONNECTED) {
                    applyPresence(if (cfg.ghostPresence) false else appInForeground)
                }
            }
        }
        scope.launch {
            while (true) {
                delay(15_000L)
                runCatching { dispatchDueScheduledMessages() }
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        bgIdleJob?.cancel()
        bgIdleJob = null
        appInForeground = true
        if (syncState.value == SyncState.READY && ghostPolicy.guard.allowPresence()) {
            scope.launch { applyPresence(true) }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        appInForeground = false
        bgIdleJob?.cancel()
        bgIdleJob = scope.launch {
            delay(4000L)
            if (!appInForeground) {
                applyPresence(false)
            }
        }
    }

    fun onConnecting() {
        resyncDoneThisSession = false
        syncMachine.onConnecting()
    }

    fun onStopped() {
        resyncDoneThisSession = false
        syncMachine.onStopped()
    }

    fun onConnected() {
        syncMachine.onWsConnected()
    }

    suspend fun handleProtoEvent(code: Int, payload: ByteArray) {
        when (code) {
            3 -> onConnected()
            6, 12 -> syncMachine.onConnecting()
            13 -> handleHistorySync(payload)
            17 -> handleMessageEvent(payload)
            18 -> handleReceiptEvent(payload)
            19 -> handleChatPresenceEvent(payload)
            20 -> handlePresenceEvent(payload)
            21 -> handleJoinedGroupEvent(payload)
            22 -> handleGroupInfoEvent(payload)
            23 -> handlePictureEvent(payload)
            25 -> handlePrivacySettingsEvent(payload)
            26 -> syncMachine.onOfflineSyncPreview()
            27 -> syncMachine.onOfflineSyncCompleted()
            30 -> handleBlocklistEvent(payload)
            31 -> handleBlocklistChangeEvent(payload)
            32 -> handleNewsletterJoinEvent(payload)
            33 -> handleNewsletterLeaveEvent(payload)
            34 -> handleNewsletterMuteChangeEvent(payload)
            35 -> handleNewsletterLiveUpdateEvent(payload)
            46 -> handleArchiveEvent(payload)
            47 -> handlePinEvent(payload)
            48 -> handleMuteEvent(payload)
            49 -> handleMarkChatReadEvent(payload)
            51 -> handleDeleteChatEvent(payload)
            52 -> handleDeleteForMeEvent(payload)
            53 -> handleStarEvent(payload)
            54 -> handleClearChatEvent(payload)
            56 -> syncMachine.onAppStateSyncComplete()
            58 -> handleContactSyncEvent(payload)
            59 -> handlePushNameEvent(payload)
            62 -> handleUserAboutEvent(payload)
        }
    }

    private suspend fun onSessionReady() {
        onLog("SyncState READY")
        applyPresence(null)
        if (!resyncDoneThisSession) {
            resyncDoneThisSession = true
            scope.launch { resyncContacts() }
        }
    }

    fun applyPresence(explicitOnline: Boolean?) {
        if (!NeonizeBridge.isConnected(sessionUuid)) return
        val wantOnline = if (!ghostPolicy.guard.allowPresence()) {
            false
        } else {
            explicitOnline ?: appInForeground
        }
        if (wantOnline) {
            NeonizeBridge.setPassive(sessionUuid, false)
            NeonizeBridge.sendPresence(sessionUuid, available = true)
        } else {
            NeonizeBridge.sendPresence(sessionUuid, available = false)
        }
    }

    fun sendTypingIfAllowed(chatJid: String, composing: Boolean) {
        if (!ghostPolicy.guard.allowTyping()) return
        if (!NeonizeBridge.isConnected(sessionUuid)) return
        NeonizeBridge.sendChatPresence(sessionUuid, chatJid, composing = composing, isAudio = false)
    }

    suspend fun markChatRead(chatJidRaw: String, force: Boolean = false) {
        val chatJid = normalizeJid(chatJidRaw)
        if (chatJid.isBlank()) return
        if (!force) {
            if (!ghostPolicy.guard.allowMarkRead()) {
                onLog("Ghost Read suppressed MarkRead for $chatJid")
                return
            }
            val ps = powerState.value
            if (chatJid in ps.chatGhostReadAlwaysJids || chatJid in ps.blueTickAfterReplyJids) {
                onLog("Per-chat stealth suppressed MarkRead for $chatJid")
                return
            }
        }
        val refs = db.messageDao().getUnreadIncomingRefs(chatJid)
        if (refs.isNotEmpty() && NeonizeBridge.isConnected(sessionUuid)) {
            val grouped = refs.groupBy { it.senderId.ifBlank { chatJid } }
            for ((sender, items) in grouped) {
                NeonizeBridge.markRead(
                    uuid = sessionUuid,
                    messageIds = items.map { it.id },
                    chatJid = chatJid,
                    senderJid = sender,
                    receiptType = "read",
                )
            }
        }
        db.messageDao().markIncomingReadLocal(chatJid)
        db.chatDao().clearUnread(chatJid)
        WaNotificationHelper.clearChatNotification(appContext, chatJid)
    }

    suspend fun sendTextMessage(chatJidRaw: String, text: String, quotedId: String = ""): Boolean {
        val chatJid = normalizeJid(chatJidRaw)
        if (chatJid.isBlank() || text.isBlank()) return false
        val ps = powerState.value
        if (chatJid in ps.blueTickAfterReplyJids &&
            chatJid !in ps.chatGhostReadAlwaysJids &&
            !ghostPolicy.config.value.ghostRead
        ) {
            markChatRead(chatJid, force = true)
        }
        val localId = "local_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val nowSec = System.currentTimeMillis() / 1000L

        db.messageDao().upsertMessage(
            MessageEntity(
                id = localId,
                chatId = chatJid,
                senderId = "",
                fromMe = true,
                ts = nowSec,
                msgType = "text",
                body = text,
                quotedId = quotedId,
                receiptStatus = "pending",
            )
        )
        db.chatDao().upsertChat(
            jidRaw = chatJid,
            isGroup = chatJid.endsWith("@g.us"),
            lastMsgId = localId,
            lastPreview = text,
            lastTs = nowSec,
            unreadDelta = 0,
        )

        return outboundQueue.enqueue(
            OutboundJob(
                chatJid = chatJid,
                text = text,
                localMsgId = localId,
                quotedId = quotedId,
            )
        )
    }

    private suspend fun performSend(job: OutboundJob) {
        val msg = if (job.quotedId.isNotBlank()) {
            val quotedRow = db.messageDao().getById(job.quotedId)
            val ctxBuilder = ContextInfo.newBuilder()
                .setStanzaID(job.quotedId)
            if (quotedRow != null) {
                val participant = when {
                    quotedRow.senderId.isNotBlank() -> quotedRow.senderId
                    quotedRow.fromMe -> NeonizeBridge.getMe(sessionUuid)?.let {
                        if (it.hasJID()) NeonizeBridge.jidToString(it.jid) else ""
                    }.orEmpty()
                    else -> job.chatJid
                }
                if (participant.isNotBlank()) {
                    ctxBuilder.setParticipant(participant)
                }
                ctxBuilder.setQuotedMessage(
                    E2EMessage.newBuilder().setConversation(quotedRow.body).build()
                )
            }
            E2EMessage.newBuilder()
                .setExtendedTextMessage(
                    ExtendedTextMessage.newBuilder()
                        .setText(job.text)
                        .setContextInfo(ctxBuilder.build())
                        .build()
                )
                .build()
        } else {
            E2EMessage.newBuilder()
                .setConversation(job.text)
                .build()
        }

        val res = NeonizeBridge.sendMessage(sessionUuid, job.chatJid, msg)
        res.onSuccess { sendResp ->
            val serverId = sendResp.id
            val ts = MessagePayloadExtractor.normalizeTimestampSec(sendResp.timestamp)
            db.messageDao().replaceOptimisticMessage(job.localMsgId, serverId, ts)
            db.chatDao().upsertChat(
                jidRaw = job.chatJid,
                lastMsgId = serverId.ifBlank { job.localMsgId },
                lastPreview = job.text,
                lastTs = if (ts > 0) ts else System.currentTimeMillis() / 1000L,
            )
        }.onFailure { err ->
            onLog("SendMessage failed (${job.chatJid}): ${err.message}")
            db.messageDao().getById(job.localMsgId)?.let { cur ->
                db.messageDao().insertOrReplace(cur.copy(receiptStatus = "failed"))
            }
        }
    }

    suspend fun sendReaction(chatJidRaw: String, messageId: String, senderJidRaw: String, emoji: String) {
        val chatJid = normalizeJid(chatJidRaw)
        if (chatJid.isBlank() || messageId.isBlank()) return
        val meJid = NeonizeBridge.getMe(sessionUuid)?.let {
            if (it.hasJID()) NeonizeBridge.jidToString(it.jid) else ""
        }.orEmpty()
        val effectiveSender = normalizeJid(senderJidRaw).ifBlank { chatJid }
        val built = NeonizeBridge.buildReaction(
            uuid = sessionUuid,
            chatJid = chatJid,
            senderJid = effectiveSender,
            messageId = messageId,
            reaction = emoji,
        )
        built.onSuccess { reactionMsg ->
            NeonizeBridge.sendMessage(sessionUuid, chatJid, reactionMsg).onSuccess {
                db.messageDao().addReaction(messageId, meJid.ifBlank { "me" }, emoji)
            }.onFailure { err ->
                onLog("Send reaction failed: ${err.message}")
            }
        }.onFailure { err ->
            onLog("BuildReaction failed: ${err.message}")
        }
    }

    suspend fun sendMediaAttachment(
        chatJidRaw: String,
        uri: Uri,
        mimeType: String,
        fileName: String,
        caption: String = "",
        hdQuality: Boolean = false,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (mimeType.lowercase().startsWith("image/")) {
            val prepared = MediaAttachmentHelper.prepareImageBytes(appContext, uri, hdQuality)
                ?: return@withContext Result.failure(IllegalStateException("Failed to prepare image"))
            return@withContext sendMediaBytes(
                chatJidRaw = chatJidRaw,
                bytes = prepared.bytes,
                mimeType = prepared.mimeType,
                fileName = fileName,
                caption = caption,
                width = prepared.width,
                height = prepared.height,
            )
        }
        val bytes = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext Result.failure(IllegalStateException("Failed to read file"))
        sendMediaBytes(chatJidRaw, bytes, mimeType, fileName, caption)
    }

    suspend fun sendVoiceNote(
        chatJidRaw: String,
        file: File,
        mimeType: String,
        durationSec: Int,
        waveform: ByteArray,
        quotedId: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        val bytes = runCatching { file.readBytes() }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Missing voice recording"))
        val res = sendMediaBytes(
            chatJidRaw = chatJidRaw,
            bytes = bytes,
            mimeType = mimeType,
            fileName = file.name,
            caption = "Voice Note (${durationSec}s)",
            isPtt = true,
            durationSec = durationSec,
            waveform = waveform,
            quotedId = quotedId,
        )
        runCatching { file.delete() }
        res
    }

    suspend fun sendContactCard(
        chatJidRaw: String,
        contactName: String,
        phoneOrJid: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        val chatJid = normalizeJid(chatJidRaw)
        if (chatJid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Invalid chat"))
        if (!syncMachine.awaitReady(5000L) || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val cleanName = contactName.trim().ifBlank { "Contact" }
        val vcard = MediaAttachmentHelper.buildVCard(cleanName, phoneOrJid)
        val e2eMsg = E2EMessage.newBuilder()
            .setContactMessage(
                ContactMessage.newBuilder()
                    .setDisplayName(cleanName)
                    .setVcard(vcard)
                    .build()
            )
            .build()
        val resp = NeonizeBridge.sendMessage(sessionUuid, chatJid, e2eMsg).getOrElse {
            return@withContext Result.failure(it)
        }
        val msgId = resp.id.ifBlank { "contact_${System.currentTimeMillis()}" }
        val ts = MessagePayloadExtractor.normalizeTimestampSec(resp.timestamp)
            .takeIf { it > 0 } ?: (System.currentTimeMillis() / 1000L)
        val formattedPhone = WaDisplayFormatter.formatPhoneDisplay(phoneOrJid)
        db.messageDao().upsertMessage(
            MessageEntity(
                id = msgId,
                chatId = chatJid,
                fromMe = true,
                ts = ts,
                msgType = "contact",
                body = if (formattedPhone.isNotBlank()) "$cleanName\n$formattedPhone" else cleanName,
                mediaMime = "text/x-vcard",
                receiptStatus = "sent",
                senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
            )
        )
        db.chatDao().upsertChat(
            jidRaw = chatJid,
            isGroup = chatJid.endsWith("@g.us"),
            lastMsgId = msgId,
            lastPreview = "Contact: $cleanName",
            lastTs = ts,
            unreadDelta = 0,
        )
        Result.success(msgId)
    }

    suspend fun sendMediaBytes(
        chatJidRaw: String,
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
        caption: String = "",
        isForwarded: Boolean = false,
        isPtt: Boolean = false,
        durationSec: Int = 0,
        waveform: ByteArray = ByteArray(0),
        width: Int = 0,
        height: Int = 0,
        quotedId: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        val chatJid = normalizeJid(chatJidRaw)
        if (chatJid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Invalid chat"))
        if (!syncMachine.awaitReady(5000L) || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }

        val lowerMime = mimeType.lowercase()
        val (msgType, mediaInt, defaultPreview) = when {
            lowerMime.startsWith("image/") -> Triple("image", 0, "Photo")
            lowerMime.startsWith("video/") -> Triple("video", 1, "Video")
            lowerMime.startsWith("audio/") -> Triple("audio", 2, if (isPtt) "Voice Note" else "Audio")
            else -> Triple("document", 3, fileName.ifBlank { "Document" })
        }

        val upload = NeonizeBridge.upload(sessionUuid, bytes, mediaInt).getOrElse {
            return@withContext Result.failure(it)
        }

        val ctx = if (isForwarded || quotedId.isNotBlank()) {
            ContextInfo.newBuilder().apply {
                if (isForwarded) {
                    setIsForwarded(true)
                    setForwardingScore(1)
                }
                if (quotedId.isNotBlank()) {
                    setStanzaID(quotedId)
                    setRemoteJID(chatJid)
                }
            }.build()
        } else {
            null
        }
        val msgBuilder = E2EMessage.newBuilder()
        when (msgType) {
            "image" -> msgBuilder.setImageMessage(
                ImageMessage.newBuilder()
                    .setURL(upload.url)
                    .setDirectPath(upload.directPath)
                    .setMediaKey(upload.mediaKey)
                    .setFileEncSHA256(upload.fileEncSHA256)
                    .setFileSHA256(upload.fileSHA256)
                    .setFileLength(upload.fileLength.toLong())
                    .setMimetype(mimeType.ifBlank { "image/jpeg" })
                    .setCaption(caption)
                    .apply {
                        if (width > 0 && height > 0) {
                            setWidth(width)
                            setHeight(height)
                        }
                        if (ctx != null) setContextInfo(ctx)
                    }
                    .build()
            )
            "video" -> msgBuilder.setVideoMessage(
                VideoMessage.newBuilder()
                    .setURL(upload.url)
                    .setDirectPath(upload.directPath)
                    .setMediaKey(upload.mediaKey)
                    .setFileEncSHA256(upload.fileEncSHA256)
                    .setFileSHA256(upload.fileSHA256)
                    .setFileLength(upload.fileLength.toLong())
                    .setMimetype(mimeType.ifBlank { "video/mp4" })
                    .setCaption(caption)
                    .apply { if (ctx != null) setContextInfo(ctx) }
                    .build()
            )
            "audio" -> msgBuilder.setAudioMessage(
                AudioMessage.newBuilder()
                    .setURL(upload.url)
                    .setDirectPath(upload.directPath)
                    .setMediaKey(upload.mediaKey)
                    .setFileEncSHA256(upload.fileEncSHA256)
                    .setFileSHA256(upload.fileSHA256)
                    .setFileLength(upload.fileLength.toLong())
                    .setMimetype(mimeType.ifBlank { "audio/ogg" })
                    .setPTT(isPtt)
                    .apply {
                        if (durationSec > 0) setSeconds(durationSec)
                        if (waveform.isNotEmpty()) setWaveform(ByteString.copyFrom(waveform))
                        if (ctx != null) setContextInfo(ctx)
                    }
                    .build()
            )
            else -> msgBuilder.setDocumentMessage(
                DocumentMessage.newBuilder()
                    .setURL(upload.url)
                    .setDirectPath(upload.directPath)
                    .setMediaKey(upload.mediaKey)
                    .setFileEncSHA256(upload.fileEncSHA256)
                    .setFileSHA256(upload.fileSHA256)
                    .setFileLength(upload.fileLength.toLong())
                    .setMimetype(mimeType.ifBlank { "application/octet-stream" })
                    .setFileName(fileName.ifBlank { "file" })
                    .setTitle(fileName.ifBlank { "file" })
                    .setCaption(caption)
                    .apply { if (ctx != null) setContextInfo(ctx) }
                    .build()
            )
        }

        val e2eMsg = msgBuilder.build()
        val resp = NeonizeBridge.sendMessage(sessionUuid, chatJid, e2eMsg).getOrElse {
            return@withContext Result.failure(it)
        }

        val msgId = resp.id.ifBlank { "local_${UUID.randomUUID().toString().take(8)}" }
        val ts = MessagePayloadExtractor.normalizeTimestampSec(resp.timestamp)
            .takeIf { it > 0 } ?: (System.currentTimeMillis() / 1000L)

        val localFile = runCatching {
            val dir = File(appContext.filesDir, "media_cache").apply { mkdirs() }
            val ext = MessagePayloadExtractor.extForMedia(msgType, mimeType, fileName)
            val safeId = msgId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(64)
            val out = File(dir, "sent_$safeId$ext")
            out.writeBytes(bytes)
            out.absolutePath
        }.getOrDefault("")

        val body = caption.ifBlank { defaultPreview }
        db.messageDao().upsertMessage(
            MessageEntity(
                id = msgId,
                chatId = chatJid,
                fromMe = true,
                ts = ts,
                msgType = msgType,
                body = body,
                mediaPath = localFile,
                mediaMime = mimeType,
                receiptStatus = "sent",
                rawJson = serializeMediaRaw(e2eMsg),
                senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
                isForwarded = isForwarded,
            )
        )
        db.chatDao().upsertChat(
            jidRaw = chatJid,
            isGroup = chatJid.endsWith("@g.us"),
            lastMsgId = msgId,
            lastPreview = if (caption.isNotBlank()) "$defaultPreview: $caption" else defaultPreview,
            lastTs = ts,
            unreadDelta = 0,
        )
        Result.success(msgId)
    }

    suspend fun downloadMessageMedia(msgId: String): Result<String> =
        downloadMediaToDir(msgId = msgId, subdir = "media_cache", prefix = "dl_")

    suspend fun downloadStatusMedia(msgId: String): Result<String> =
        downloadMediaToDir(msgId = msgId, subdir = "status_vault", prefix = "st_")

    private suspend fun downloadMediaToDir(
        msgId: String,
        subdir: String,
        prefix: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        val row = db.messageDao().getById(msgId)
            ?: return@withContext Result.failure(IllegalStateException("Message not found"))
        if (row.mediaPath.isNotBlank() && File(row.mediaPath).exists()) {
            return@withContext Result.success(row.mediaPath)
        }
        val b64 = runCatching { JSONObject(row.rawJson).optString("pb_b64", "") }.getOrDefault("")
        if (b64.isBlank()) {
            return@withContext Result.failure(IllegalStateException("No downloadable media metadata"))
        }
        val proto = runCatching { E2EMessage.parseFrom(Base64.decode(b64, Base64.DEFAULT)) }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Corrupt media payload"))
        val bytes = NeonizeBridge.downloadAny(sessionUuid, proto).getOrElse {
            return@withContext Result.failure(it)
        }
        if (bytes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Downloaded empty bytes"))
        }
        val dir = File(appContext.filesDir, subdir).apply { mkdirs() }
        val ext = MessagePayloadExtractor.extForMedia(row.msgType, row.mediaMime)
        val safeId = msgId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(64)
        val out = File(dir, "$prefix$safeId$ext")
        out.writeBytes(bytes)
        db.messageDao().updateMediaPath(msgId, out.absolutePath, row.mediaMime)
        Result.success(out.absolutePath)
    }

    suspend fun setChatPinned(chatJidRaw: String, pinned: Boolean) {
        val jid = normalizeJid(chatJidRaw)
        onTogglePinLocal(jid, pinned)
        db.chatDao().setPinned(jid, pinned)
        if (NeonizeBridge.isConnected(sessionUuid)) {
            runCatching { NeonizeBridge.putPinned(sessionUuid, jid, pinned) }
        }
    }

    suspend fun openOrCreateQuickChat(phoneOrJid: String): String {
        val jid = WaDisplayFormatter.phoneToChatJid(phoneOrJid)
        if (jid.isBlank()) return ""
        if (db.chatDao().getByJid(jid) == null) {
            db.chatDao().upsertChat(
                jidRaw = jid,
                isGroup = jid.endsWith("@g.us"),
                lastTs = System.currentTimeMillis() / 1000L,
            )
        }
        return jid
    }

    suspend fun setChatArchived(chatJidRaw: String, archived: Boolean) {
        val jid = normalizeJid(chatJidRaw)
        db.chatDao().setArchived(jid, archived)
        if (NeonizeBridge.isConnected(sessionUuid)) {
            NeonizeBridge.putArchived(sessionUuid, jid, archived)
        }
    }

    suspend fun setChatMuted(chatJidRaw: String, muted: Boolean) {
        setChatMutedFor(chatJidRaw, if (muted) 8L * 3600L else 0L)
    }

    suspend fun setChatMutedFor(chatJidRaw: String, durationSeconds: Long) {
        val jid = normalizeJid(chatJidRaw)
        if (jid.isBlank()) return
        val untilSec = if (durationSeconds > 0L) (System.currentTimeMillis() / 1000L) + durationSeconds else 0L
        db.chatDao().setMutedUntil(jid, untilSec)
        if (NeonizeBridge.isConnected(sessionUuid)) {
            runCatching {
                val secsArg = if (durationSeconds >= 5L * 365L * 86400L) -1f else durationSeconds.coerceAtLeast(0L).toFloat()
                NeonizeBridge.putMutedUntil(sessionUuid, jid, secsArg)
            }
        }
    }

    fun fetchProfileAvatarIfNeeded(jidRaw: String) {
        val jid = normalizeJid(jidRaw)
        if (jid.isBlank() || !avatarLookupAttempted.add(jid)) return
        scope.launch {
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                avatarLookupAttempted.remove(jid)
                return@launch
            }
            NeonizeBridge.getProfilePictureUrl(sessionUuid, jid, preview = true).onSuccess { url ->
                if (url.isNotBlank()) {
                    val existingUrl = db.contactDao().getByJid(jid)?.avatarPath.orEmpty()
                    if (existingUrl != url) {
                        db.profileHistoryDao().insert(
                            ProfileHistoryEntity(
                                jid = jid,
                                fieldType = "dp",
                                oldValue = existingUrl,
                                newValue = url,
                                changedAt = System.currentTimeMillis() / 1000L,
                            )
                        )
                    }
                    db.contactDao().updateAvatarPath(jid, url)
                    db.chatDao().updateAvatarPath(jid, url)
                }
            }
        }
    }

    fun subscribeChatPresence(jidRaw: String) {
        val jid = normalizeJid(jidRaw)
        if (jid.isBlank() || jid.endsWith("@g.us")) return
        scope.launch {
            if (NeonizeBridge.isConnected(sessionUuid)) {
                NeonizeBridge.subscribePresence(sessionUuid, jid)
            }
        }
    }

    suspend fun checkOnWhatsApp(phoneInput: String): WhatsAppCheckResult = withContext(Dispatchers.IO) {
        val clean = NeonizeBridge.sanitizePhoneDigits(phoneInput)
        if (clean.length < 5) {
            return@withContext WhatsAppCheckResult(ok = false, registered = false, phone = clean, error = "Enter valid phone digits")
        }
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext WhatsAppCheckResult(ok = false, registered = false, phone = clean, error = "WhatsApp not connected")
        }
        val res = NeonizeBridge.isOnWhatsApp(sessionUuid, listOf(clean)).getOrElse {
            return@withContext WhatsAppCheckResult(ok = false, registered = false, phone = clean, error = it.message ?: "Check failed")
        }
        val first = res.firstOrNull()
        val isIn = first?.isIn == true
        val jid = first?.let { NeonizeBridge.jidToString(it.jid) }.orEmpty().ifBlank {
            if (isIn) "$clean@s.whatsapp.net" else ""
        }
        if (isIn && jid.isNotBlank()) {
            db.contactDao().upsertContact(jidRaw = jid, phone = clean)
        }
        WhatsAppCheckResult(ok = true, registered = isIn, jid = jid, phone = clean)
    }

    suspend fun placeCall(targetJid: String, isVideo: Boolean): Result<String> = withContext(Dispatchers.IO) {
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val raw = NeonizeBridge.callPlace(sessionUuid, targetJid, isVideo)
        val obj = runCatching { JSONObject(raw) }.getOrNull()
        if (obj?.optBoolean("ok") == true) {
            val cid = obj.optString("call_id", "")
            onLog("Placed ${if (isVideo) "video" else "voice"} call to $targetJid ($cid)")
            Result.success(cid)
        } else {
            val err = obj?.optString("error", "Call failed") ?: "Call failed"
            onLog("CallPlace failed: $err")
            Result.failure(IllegalStateException(err))
        }
    }

    suspend fun resyncContacts(): Int {
        if (!NeonizeBridge.isConnected(sessionUuid)) return 0
        var count = 0
        NeonizeBridge.getAllContacts(sessionUuid).onSuccess { list ->
            for (ct in list) {
                val jid = NeonizeBridge.jidToString(ct.jid)
                if (jid.isBlank()) continue
                val info = ct.info
                val full = info.fullName.ifBlank { info.firstName }.trim()
                val phone = if ('@' in jid && !jid.endsWith("@g.us")) {
                    jid.substringBefore('@')
                } else {
                    info.redactedPhone
                }
                db.contactDao().upsertContact(
                    jidRaw = jid,
                    phone = phone,
                    pushName = info.pushName.trim(),
                    fullName = full,
                    businessName = info.businessName.trim(),
                )
                count++
            }
        }

        NeonizeBridge.getJoinedGroups(sessionUuid).onSuccess { groups ->
            for (grp in groups) {
                val gJid = NeonizeBridge.jidToString(grp.jid)
                if (gJid.isBlank()) continue
                val gName = grp.groupName.name.trim()
                val isParent = grp.hasGroupParent() && grp.groupParent.isParent
                val linkedParent = if (grp.hasGroupLinkedParent()) {
                    NeonizeBridge.jidToString(grp.groupLinkedParent.linkedParentJID)
                } else {
                    ""
                }
                val ephSec = if (grp.hasGroupEphemeral() && grp.groupEphemeral.isEphemeral) {
                    grp.groupEphemeral.disappearingTimer.toLong()
                } else {
                    0L
                }
                db.contactDao().upsertContact(jidRaw = gJid, fullName = gName)
                db.chatDao().upsertChat(
                    jidRaw = gJid,
                    name = gName.ifBlank { null },
                    isGroup = true,
                    ephemeralDurationSec = ephSec,
                    isParentCommunity = isParent,
                    linkedParentJid = linkedParent,
                )
                count++
            }
        }

        syncNewsletters()
        refreshPrivacyAndBlocklist()

        onLog("Resynced $count contacts/groups")
        return count
    }

    fun updateGhost(transform: (GhostConfig) -> GhostConfig) {
        scope.launch {
            ghostPolicy.update(transform)
        }
    }

    private suspend fun handleHistorySync(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.HistorySync.parseFrom(payload) }.getOrNull() ?: return
        val data = ev.data
        for (pn in data.pushnamesList) {
            val jid = normalizeJid(pn.id)
            val name = pn.pushname.trim()
            if (jid.isNotBlank() && name.isNotBlank()) {
                db.contactDao().upsertContact(jidRaw = jid, pushName = name)
            }
        }

        var msgCount = 0
        for (conv in data.conversationsList) {
            val chatJid = normalizeJid(conv.id)
            if (chatJid.isBlank() || chatJid == "status@broadcast") continue

            val convName = conv.name.ifBlank { conv.displayName }.trim()
            val convLastTs = MessagePayloadExtractor.normalizeTimestampSec(
                if (conv.lastMsgTimestamp > 0) conv.lastMsgTimestamp else conv.conversationTimestamp
            )
            var lastTs = 0L
            var lastMid = ""
            var lastPrev = ""

            for (hsm in conv.messagesList) {
                val wmi = if (hsm.hasMessage()) hsm.message else continue
                val key = wmi.key
                val msgId = key.id
                if (msgId.isBlank()) continue

                val fromMe = key.fromMe
                val remoteJid = normalizeJid(key.remoteJID.ifBlank { chatJid }).ifBlank { chatJid }
                val participant = normalizeJid(key.participant.ifBlank { wmi.participant })
                val senderId = participant.ifBlank { if (fromMe) "" else remoteJid }
                val tsVal = MessagePayloadExtractor.normalizeTimestampSec(wmi.messageTimestamp)
                    .takeIf { it > 0 } ?: convLastTs
                val push = wmi.pushName.trim()

                if (push.isNotBlank() && senderId.isNotBlank() && !fromMe) {
                    db.contactDao().upsertContact(jidRaw = senderId, pushName = push)
                }
                if (!wmi.hasMessage()) continue
                val m = wmi.message

                if (m.hasProtocolMessage()) {
                    val proto = m.protocolMessage
                    val targetId = proto.key.id
                    if (targetId.isNotBlank()) {
                        when (proto.type) {
                            ProtocolMessage.Type.REVOKE -> db.messageDao().markMessageDeleted(targetId, remoteJid)
                            ProtocolMessage.Type.MESSAGE_EDIT -> {
                                val edited = MessagePayloadExtractor.extractText(proto.editedMessage)
                                if (edited.isNotBlank()) {
                                    db.messageDao().markMessageEdited(targetId, edited, remoteJid)
                                }
                            }
                            else -> Unit
                        }
                    }
                    continue
                }

                if (m.hasReactionMessage()) {
                    val rx = m.reactionMessage
                    val targetId = rx.key.id
                    if (targetId.isNotBlank()) {
                        db.messageDao().addReaction(targetId, senderId.ifBlank { remoteJid }, rx.text)
                    }
                    continue
                }

                val extracted = MessagePayloadExtractor.extractPayload(m) ?: continue
                val rawJson = serializeMediaRaw(extracted.mediaProto)
                db.messageDao().upsertMessage(
                    MessageEntity(
                        id = msgId,
                        chatId = remoteJid,
                        senderId = senderId,
                        fromMe = fromMe,
                        ts = tsVal,
                        msgType = extracted.msgType,
                        body = extracted.body,
                        mediaMime = extracted.mediaMime,
                        quotedId = extracted.quotedId,
                        receiptStatus = if (fromMe) "sent" else "delivered",
                        isViewOnce = extracted.isViewOnce,
                        rawJson = rawJson,
                        senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
                        isForwarded = extracted.isForwarded,
                    )
                )
                msgCount++
                if (tsVal >= lastTs) {
                    lastTs = tsVal
                    lastMid = msgId
                    lastPrev = extracted.preview
                }
            }

            val existingChat = db.chatDao().getByJid(chatJid)
            val pinnedFinal = (existingChat?.pinned == true) ||
                (chatJid in powerState.value.pinnedChatJids) ||
                (conv.pinned > 0)
            db.chatDao().upsertChat(
                jidRaw = chatJid,
                name = convName.ifBlank { null },
                isGroup = chatJid.endsWith("@g.us"),
                lastMsgId = lastMid.ifBlank { null },
                lastPreview = lastPrev.ifBlank { null },
                lastTs = maxOf(lastTs, convLastTs),
                unreadCount = conv.unreadCount,
                mutedUntil = MessagePayloadExtractor.normalizeTimestampSec(conv.muteEndTime),
                pinned = pinnedFinal,
                archived = conv.archived,
            )
        }
        onLog("HistorySync ingested ${data.conversationsCount} chats, $msgCount msgs")
    }

    private suspend fun handleContactSyncEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ContactSync.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isBlank()) return
        val act = if (ev.hasAction()) ev.action else null
        val fullName = act?.fullName.orEmpty().trim()
        val firstName = act?.firstName.orEmpty().trim()
        val pnJid = normalizeJid(act?.pnJID)
        val bestName = fullName.ifBlank { firstName }
        val phone = when {
            '@' in pnJid -> pnJid.substringBefore('@')
            '@' in jid && !jid.endsWith("@g.us") -> jid.substringBefore('@')
            else -> ""
        }
        db.contactDao().upsertContact(jidRaw = jid, phone = phone, fullName = bestName)
        if (pnJid.isNotBlank() && pnJid != jid) {
            db.contactDao().upsertContact(jidRaw = pnJid, phone = phone, fullName = bestName)
        }
        if (bestName.isNotBlank()) {
            db.chatDao().getByJid(jid)?.let { existingChat ->
                if (existingChat.name.isBlank()) {
                    db.chatDao().upsertChat(jidRaw = jid, name = bestName)
                }
            }
        }
    }

    private suspend fun handlePushNameEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.PushName.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        val newName = ev.newPushName.trim()
        if (jid.isNotBlank() && newName.isNotBlank()) {
            db.contactDao().upsertContact(jidRaw = jid, pushName = newName)
        }
    }

    private suspend fun handleMessageEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.Message.parseFrom(payload) }.getOrNull() ?: return
        if (!ev.hasMessage()) return
        val info = ev.info
        val src = info.messageSource
        val chatId = NeonizeBridge.jidToString(src.chat)
        val senderId = NeonizeBridge.jidToString(src.sender)
        val senderAltJid = if (src.hasSenderAlt()) NeonizeBridge.jidToString(src.senderAlt) else ""
        val recipientAltJid = if (src.hasRecipientAlt()) NeonizeBridge.jidToString(src.recipientAlt) else ""
        val fromMe = src.isFromMe
        val isGroup = src.isGroup
        val msgId = info.id
        val tsVal = MessagePayloadExtractor.normalizeTimestampSec(info.timestamp)
            .takeIf { it > 0 } ?: (System.currentTimeMillis() / 1000L)
        val pushName = info.pushname.trim()

        linkAltJidIfNeeded(chatId, if (fromMe) recipientAltJid else senderAltJid)
        linkAltJidIfNeeded(senderId, senderAltJid)

        if (pushName.isNotBlank() && !fromMe) {
            if (senderId.isNotBlank()) {
                db.contactDao().upsertContact(jidRaw = senderId, pushName = pushName)
            }
            if (!isGroup && !WaDisplayFormatter.isStatusBroadcast(chatId) && chatId.isNotBlank() && chatId != senderId) {
                db.contactDao().upsertContact(jidRaw = chatId, pushName = pushName)
            }
        }

        val m = ev.message
        if (m.hasProtocolMessage()) {
            val proto = m.protocolMessage
            val targetId = proto.key.id
            if (targetId.isNotBlank()) {
                val antiCfg = powerState.value.anti
                when (proto.type) {
                    ProtocolMessage.Type.REVOKE -> {
                        if (antiCfg.antiDeleteEnabled) {
                            antiDeleteHandler.onRevoke(targetId, chatId, antiCfg)
                        }
                    }
                    ProtocolMessage.Type.MESSAGE_EDIT -> {
                        val edited = MessagePayloadExtractor.extractText(proto.editedMessage)
                        if (edited.isNotBlank() && antiCfg.antiDeleteEnabled) {
                            antiDeleteHandler.onEdit(targetId, edited, chatId, antiCfg)
                        }
                    }
                    else -> Unit
                }
            }
            return
        }

        if (m.hasReactionMessage()) {
            val rx = m.reactionMessage
            val targetId = rx.key.id
            if (targetId.isNotBlank()) {
                db.messageDao().addReaction(targetId, senderId.ifBlank { chatId }, rx.text)
            }
            return
        }

        val extracted = MessagePayloadExtractor.extractPayload(m) ?: return
        if (msgId.isBlank() || chatId.isBlank()) return

        // Route status@broadcast exclusively into Status Auto-Vault (passive local download, never markRead)
        if (WaDisplayFormatter.isStatusBroadcast(chatId)) {
            val posterJid = if (senderId.endsWith("@lid") && senderAltJid.endsWith("@s.whatsapp.net")) {
                senderAltJid
            } else {
                senderId.ifBlank { chatId }
            }
            if (pushName.isNotBlank() && posterJid.isNotBlank()) {
                db.contactDao().upsertContact(jidRaw = posterJid, pushName = pushName)
            }
            val savedStatusPath = saveStatusMediaPassive(msgId, extracted)
            db.messageDao().upsertMessage(
                MessageEntity(
                    id = msgId,
                    chatId = "status@broadcast",
                    senderId = posterJid,
                    fromMe = fromMe,
                    ts = tsVal,
                    msgType = extracted.msgType,
                    body = extracted.body,
                    mediaPath = savedStatusPath,
                    mediaMime = extracted.mediaMime,
                    quotedId = extracted.quotedId,
                    receiptStatus = "ghost_saved",
                    isViewOnce = extracted.isViewOnce,
                    rawJson = serializeMediaRaw(extracted.mediaProto),
                )
            )
            onLog("Status Auto-Vault saved ${extracted.msgType} from ${WaDisplayFormatter.resolveDisplayName(pushName, posterJid)}")
            return
        }

        var mediaPath = ""
        if (extracted.isViewOnce && extracted.mediaProto != null) {
            // Anti-ViewOnce / Ghost View-Once: decrypt directly via DownloadAny without sending played receipt
            mediaPath = antiViewOnceHandler.saveInlineIfAllowed(
                msgId = msgId,
                payload = extracted,
                antiEnabled = powerState.value.anti.antiViewOnceEnabled,
                ghostInlineEnabled = ghostConfig.value.ghostViewOnceInline,
            )
        }

        db.messageDao().upsertMessage(
            MessageEntity(
                id = msgId,
                chatId = chatId,
                senderId = senderId,
                fromMe = fromMe,
                ts = tsVal,
                msgType = extracted.msgType,
                body = extracted.body,
                mediaPath = mediaPath,
                mediaMime = extracted.mediaMime,
                quotedId = extracted.quotedId,
                receiptStatus = if (fromMe) "sent" else "delivered",
                isViewOnce = extracted.isViewOnce,
                rawJson = serializeMediaRaw(extracted.mediaProto),
                senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
                isForwarded = extracted.isForwarded,
            )
        )
        db.chatDao().upsertChat(
            jidRaw = chatId,
            name = if (!isGroup && !fromMe && pushName.isNotBlank()) pushName else null,
            isGroup = isGroup,
            lastMsgId = msgId,
            lastPreview = extracted.preview,
            lastTs = tsVal,
            unreadDelta = if (fromMe) 0 else 1,
        )

        if (!fromMe && (!appInForeground || normalizeJid(activeViewingChatJid) != chatId)) {
            val ps = powerState.value
            val isHiddenVault = chatId in ps.hiddenChatJids
            val chatEntity = db.chatDao().getByJid(chatId)
            val senderContact = db.contactDao().getByJid(senderId.ifBlank { chatId })
            val chatContact = db.contactDao().getByJid(chatId)
            val resolvedSender = WaDisplayFormatter.resolveDisplayName(
                rawName = pushName,
                jid = senderId.ifBlank { chatId },
                contactFullName = senderContact?.fullName,
                contactPushName = senderContact?.pushName,
                contactPhone = senderContact?.phone,
            )
            val resolvedChatTitle = WaDisplayFormatter.resolveDisplayName(
                rawName = chatEntity?.name.orEmpty(),
                jid = chatId,
                contactFullName = chatContact?.fullName,
                contactPushName = chatContact?.pushName ?: pushName,
                contactPhone = chatContact?.phone,
            )
            val avatarPath = (chatEntity?.avatarPath.orEmpty().ifBlank { chatContact?.avatarPath.orEmpty() })
                .ifBlank { senderContact?.avatarPath.orEmpty() }
            WaNotificationHelper.postIncomingMessageNotification(
                context = appContext,
                chatJid = chatId,
                chatTitle = resolvedChatTitle,
                senderName = resolvedSender,
                messageText = extracted.preview,
                timestampSec = tsVal,
                isGroup = isGroup,
                isHiddenVault = isHiddenVault,
                avatarPath = avatarPath,
            )
        }

        if (extracted.msgType == "text" && extracted.body.isNotBlank()) {
            dispatchAutomationsAsync(chatId, msgId, extracted.body, fromMe, tsVal)
        }
    }

    private suspend fun handleReceiptEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.Receipt.parseFrom(payload) }.getOrNull() ?: return
        val chatJid = NeonizeBridge.jidToString(ev.messageSource.chat)
        val msgIds = ev.messageIDsList.filter { it.isNotBlank() }
        if (chatJid.isBlank() || msgIds.isEmpty()) return

        val status = when (ev.type) {
            NeonizeProtos.Receipt.ReceiptType.DELIVERED -> "delivered"
            NeonizeProtos.Receipt.ReceiptType.READ,
            NeonizeProtos.Receipt.ReceiptType.READ_SELF -> "read"
            NeonizeProtos.Receipt.ReceiptType.PLAYED,
            NeonizeProtos.Receipt.ReceiptType.PLAYED_SELF -> "played"
            else -> return
        }
        val receiptTs = MessagePayloadExtractor.normalizeTimestampSec(ev.timestamp)
        db.messageDao().updateReceipt(chatJid, msgIds, status, receiptTs)
        if (ev.type == NeonizeProtos.Receipt.ReceiptType.READ_SELF) {
            db.messageDao().markIncomingReadLocal(chatJid)
            db.chatDao().clearUnread(chatJid)
        }
    }

    private suspend fun handlePresenceEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.Presence.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.from)
        if (jid.isBlank()) return
        val lastSeen = MessagePayloadExtractor.normalizeTimestampSec(ev.lastSeen)
        db.contactDao().setPresence(
            jidRaw = jid,
            isOnline = !ev.unavailable,
            lastSeenTs = lastSeen.takeIf { it > 0 },
        )
    }

    private suspend fun handleChatPresenceEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ChatPresence.parseFrom(payload) }.getOrNull() ?: return
        val chatJid = NeonizeBridge.jidToString(ev.messageSource.chat)
        if (chatJid.isBlank()) return
        val isTyping = ev.state == NeonizeProtos.ChatPresence.ChatPresenceState.COMPOSING
        val media = if (ev.media == NeonizeProtos.ChatPresence.ChatPresenceMedia.AUDIO) "audio" else "text"
        db.contactDao().setTyping(chatJid, isTyping, media)
    }

    private suspend fun handleDeleteForMeEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.MessageDeleteForMe.parseFrom(payload) }.getOrNull() ?: return
        val chatJid = NeonizeBridge.jidToString(ev.chatJID)
        if (ev.messageID.isNotBlank()) {
            val antiCfg = powerState.value.anti
            if (antiCfg.antiDeleteEnabled) {
                antiDeleteHandler.onRevoke(ev.messageID, chatJid, antiCfg)
            }
        }
    }

    private fun dispatchAutomationsAsync(
        chatId: String,
        msgId: String,
        text: String,
        fromMe: Boolean,
        tsSec: Long,
    ) {
        // Skip historical/stale offline messages older than 120s so reconnect bursts never spam
        val ageSec = (System.currentTimeMillis() / 1000L) - tsSec
        if (ageSec > 120L) return
        if (sentBotReplyTexts.remove(text.trim())) return
        if (!processedCmdIds.add(msgId)) return
        if (processedCmdIds.size > 500) processedCmdIds.clear()

        scope.launch {
            val pState = powerState.value
            val cmd = CommandRouter.parseCommand(text)
            if (cmd != null && pState.responder.commandsEnabled) {
                val allowed = fromMe ||
                    (cmd is ParsedCommand.AiAsk && pState.ai.allowFromOthers) ||
                    pState.responder.allowCommandsFromOthers
                if (allowed) {
                    val reply = executeCommand(chatId, cmd, pState)
                    if (!reply.isNullOrBlank()) {
                        sendBotReply(chatId, reply, msgId)
                    }
                    return@launch
                }
            }

            val perChatAi = chatId in pState.ai.autoReplyChats
            if (!fromMe && pState.ai.enabled && (perChatAi || (pState.ai.autoReplyDms && !chatId.endsWith("@g.us")))) {
                aiAssistant.ask(chatId, text, pState.ai, recordHistory = true)
                    .onSuccess { aiText -> sendBotReply(chatId, aiText, msgId) }
                    .onFailure { err -> onLog("AI DM error ($chatId): ${err.message}") }
                return@launch
            }

            val arReply = autoResponder.matchReply(chatId, text, fromMe, pState.responder)
            if (!arReply.isNullOrBlank()) {
                sendBotReply(chatId, arReply, msgId)
            }
        }
    }

    private suspend fun executeCommand(
        chatId: String,
        cmd: ParsedCommand,
        pState: PowerToolsState,
    ): String? {
        return when (cmd) {
        ParsedCommand.Ping -> "Pong! WA power native engine online (${syncState.value.name})"
        ParsedCommand.Stats -> {
            val active = callControllerProvider()?.deckState?.value?.activeCalls?.size ?: 0
            "WA power stats: sync=${syncState.value.name} | activeCalls=$active | antiDel=${antiDeleteHandler.interceptedCount.value} | viewOnce=${antiViewOnceHandler.savedCount.value}"
        }
        ParsedCommand.Help ->
            "WA power commands:\n!ping | !stats | !echo <text> | !remind <10s|5m|1h> <task>\n!ai <prompt> | !ai reset | !ai on/off\n!yt <song|dial num song|vcall num song|playcall song>\n!call <dial num|pause|resume|stop|skip|hangup>"
        is ParsedCommand.Echo -> cmd.text
        is ParsedCommand.Remind -> {
            val sec = ReminderFeature.parseDurationSec(cmd.durationToken)
            if (sec == null) {
                "Invalid duration '${cmd.durationToken}'. Use e.g. 30s, 5m, 1h."
            } else {
                reminderFeature.schedule(chatId, sec, cmd.task)
                "Reminder set for ${cmd.durationToken}: ${cmd.task}"
            }
        }
        ParsedCommand.AiReset -> {
            aiAssistant.clearMemory(chatId)
            "AI memory cleared for this chat."
        }
        is ParsedCommand.AiChatToggle -> {
            onToggleAiChat(chatId, cmd.enabled)
            "AI auto-reply ${if (cmd.enabled) "enabled" else "disabled"} for this chat."
        }
        is ParsedCommand.AiAsk -> {
            if (!pState.ai.enabled && pState.ai.apiKey.isBlank()) {
                "Configure AI Base URL & API Key in Tools first."
            } else {
                aiAssistant.ask(chatId, cmd.prompt, pState.ai, recordHistory = true)
                    .getOrElse { err -> "AI error: ${err.message}" }
            }
        }
        is ParsedCommand.YtDial -> {
            val cc = callControllerProvider() ?: return "Call engine unavailable."
            val target = if (cmd.target.equals("here", true) || cmd.target.equals("me", true)) chatId else cmd.target
            cc.placeCall(target, isVideo = cmd.isVideo, autoPlayQuery = cmd.query, autoPlayVideo = cmd.isVideo)
            "Dialing $target with live YT ${if (cmd.isVideo) "video" else "audio"}: ${cmd.query}"
        }
        is ParsedCommand.YtAction -> {
            val cc = callControllerProvider() ?: return "No active call for !yt stream."
            val cid = cc.deckState.value.selectedCallId
                ?: cc.deckState.value.activeCalls.firstOrNull()?.callId
            if (cid.isNullOrBlank()) {
                "No active call for !yt stream."
            } else {
                cc.streamYouTubeAudio(cid, cmd.arg)
                "Starting live YT audio: ${cmd.arg}"
            }
        }
        is ParsedCommand.CallAction -> {
            val cc = callControllerProvider() ?: return@executeCommand "No active call."
            if (cmd.action == "dial" && cmd.arg.isNotBlank()) {
                val target = if (cmd.arg.equals("here", true) || cmd.arg.equals("me", true)) chatId else cmd.arg
                cc.placeCall(target, isVideo = false)
                "Calling $target..."
            } else {
                val cid = cc.deckState.value.selectedCallId
                    ?: cc.deckState.value.activeCalls.firstOrNull()?.callId
                if (cid.isNullOrBlank()) {
                    "No active call."
                } else {
                    when (cmd.action.lowercase()) {
                        "pause" -> { cc.pauseAudio(cid); "Call audio paused." }
                        "resume" -> { cc.resumeAudio(cid); "Call audio resumed." }
                        "stop" -> { cc.stopMedia(cid); "Call media stopped." }
                        "skip" -> { cc.skipNext(cid); "Skipped to next track." }
                        "hangup", "end" -> { cc.hangupCall(cid); "Hanging up call." }
                        else -> "Unknown !call action '${cmd.action}'."
                    }
                }
            }
        }
        }
    }

    private suspend fun sendBotReply(chatId: String, reply: String, quotedId: String) {
        val clean = reply.trim().take(2000)
        if (clean.isEmpty()) return
        if (sentBotReplyTexts.size > 200) sentBotReplyTexts.clear()
        sentBotReplyTexts.add(clean)
        sendTextMessage(chatId, clean, quotedId = quotedId)
    }

    private suspend fun linkAltJidIfNeeded(primaryJidRaw: String, altJidRaw: String) {
        val primary = normalizeJid(primaryJidRaw)
        val alt = normalizeJid(altJidRaw)
        if (!primary.endsWith("@lid") || !alt.endsWith("@s.whatsapp.net")) return
        val phone = alt.substringBefore('@').filter { it.isDigit() }
        if (phone.length < 7) return
        val altContact = db.contactDao().getByJid(alt)
        val resolvedName = altContact?.fullName?.ifBlank { altContact.pushName }.orEmpty()
        db.contactDao().upsertContact(
            jidRaw = primary,
            phone = phone,
            fullName = altContact?.fullName.orEmpty(),
            pushName = altContact?.pushName.orEmpty(),
            avatarPath = altContact?.avatarPath.orEmpty(),
        )
        if (resolvedName.isNotBlank()) {
            db.chatDao().getByJid(primary)?.let { ch ->
                if (ch.name.isBlank()) {
                    db.chatDao().upsertChat(jidRaw = primary, name = resolvedName)
                }
            }
        }
    }

    private fun saveStatusMediaPassive(msgId: String, payload: ExtractedMessagePayload): String {
        val proto = payload.mediaProto ?: return ""
        val bytes = NeonizeBridge.downloadAny(sessionUuid, proto).getOrNull() ?: return ""
        if (bytes.isEmpty()) return ""
        return runCatching {
            val dir = File(appContext.filesDir, "status_vault").apply { mkdirs() }
            val ext = MessagePayloadExtractor.extForMedia(payload.msgType, payload.mediaMime, payload.fileName)
            val safeId = msgId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                .take(64)
                .ifBlank { UUID.randomUUID().toString().take(12) }
            val out = File(dir, "st_$safeId$ext")
            out.writeBytes(bytes)
            out.absolutePath
        }.getOrDefault("")
    }

    private fun serializeMediaRaw(mediaProto: E2EMessage?): String {
        if (mediaProto == null) return ""
        return runCatching {
            val b64 = Base64.encodeToString(mediaProto.toByteArray(), Base64.NO_WRAP)
            JSONObject().put("pb_b64", b64).toString()
        }.getOrDefault("")
    }

    // ---- Step 2 Protocol Sync, History, Stealth & Newsletter Handlers ----

    suspend fun toggleStarMessage(msgId: String, starred: Boolean) {
        db.messageDao().setStarred(msgId, starred)
    }

    suspend fun deleteMessagesForMe(messageIds: List<String>) {
        for (id in messageIds) {
            db.messageDao().deleteById(id)
        }
    }

    suspend fun forwardMessages(
        targetChatJids: List<String>,
        messages: List<MessageEntity>,
        hideForwardedTag: Boolean,
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!syncMachine.awaitReady(4000L) || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val cleanTargets = targetChatJids.map { normalizeJid(it) }.filter { it.isNotBlank() }.distinct()
        if (cleanTargets.isEmpty() || messages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Select destination chat and messages"))
        }
        val ordered = messages.sortedBy { it.ts }
        var sentCount = 0
        for (target in cleanTargets) {
            for (msg in ordered) {
                val localFile = msg.mediaPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                if (localFile != null && msg.msgType in setOf("image", "video", "audio", "document")) {
                    val mime = msg.mediaMime.ifBlank { "application/octet-stream" }
                    val res = sendMediaBytes(
                        chatJidRaw = target,
                        bytes = localFile.readBytes(),
                        mimeType = mime,
                        fileName = localFile.name,
                        caption = msg.body.takeUnless { it in setOf("Photo", "Video", "Audio", "Voice Note") }.orEmpty(),
                        isForwarded = !hideForwardedTag,
                    )
                    if (res.isSuccess) sentCount++
                    continue
                }
                val textBody = msg.originalBody.ifBlank { msg.body }.trim()
                if (textBody.isEmpty()) continue
                val built = if (hideForwardedTag) {
                    E2EMessage.newBuilder().setConversation(textBody).build()
                } else {
                    E2EMessage.newBuilder()
                        .setExtendedTextMessage(
                            ExtendedTextMessage.newBuilder()
                                .setText(textBody)
                                .setContextInfo(
                                    ContextInfo.newBuilder()
                                        .setIsForwarded(true)
                                        .setForwardingScore(1)
                                        .build()
                                )
                                .build()
                        )
                        .build()
                }
                NeonizeBridge.sendMessage(sessionUuid, target, built).onSuccess { resp ->
                    val newId = resp.id.ifBlank { "fwd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" }
                    val ts = MessagePayloadExtractor.normalizeTimestampSec(resp.timestamp)
                        .takeIf { it > 0 } ?: (System.currentTimeMillis() / 1000L)
                    db.messageDao().upsertMessage(
                        MessageEntity(
                            id = newId,
                            chatId = target,
                            fromMe = true,
                            ts = ts,
                            msgType = "text",
                            body = textBody,
                            receiptStatus = "sent",
                            senderPlatform = WaDisplayFormatter.inferSenderPlatform(newId),
                            isForwarded = !hideForwardedTag,
                        )
                    )
                    db.chatDao().upsertChat(
                        jidRaw = target,
                        isGroup = target.endsWith("@g.us"),
                        lastMsgId = newId,
                        lastPreview = textBody,
                        lastTs = ts,
                        unreadDelta = 0,
                    )
                    sentCount++
                }
            }
        }
        if (sentCount > 0) Result.success(sentCount)
        else Result.failure(IllegalStateException("Failed forwarding messages"))
    }

    suspend fun markChatUnread(chatJidRaw: String) {
        val jid = normalizeJid(chatJidRaw)
        if (jid.isNotBlank()) db.chatDao().markUnread(jid)
    }

    suspend fun deleteChatLocal(chatJidRaw: String) {
        val jid = normalizeJid(chatJidRaw)
        if (jid.isBlank()) return
        db.messageDao().deleteAllForChat(jid)
        db.chatDao().deleteChatByJid(jid)
    }

    suspend fun editOutgoingMessage(chatJidRaw: String, messageId: String, newText: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val chatJid = normalizeJid(chatJidRaw)
            val clean = newText.trim()
            if (chatJid.isBlank() || messageId.isBlank() || clean.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid edit parameters"))
            }
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val editContent = E2EMessage.newBuilder().setConversation(clean).build()
            val built = NeonizeBridge.buildEdit(sessionUuid, chatJid, messageId, editContent).getOrElse {
                return@withContext Result.failure(it)
            }
            NeonizeBridge.sendMessage(sessionUuid, chatJid, built).getOrElse {
                return@withContext Result.failure(it)
            }
            db.messageDao().markMessageEdited(messageId, clean, chatJid)
            Result.success(Unit)
        }

    suspend fun revokeMessageForEveryone(chatJidRaw: String, senderJidRaw: String, messageId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val chatJid = normalizeJid(chatJidRaw)
            val senderJid = normalizeJid(senderJidRaw).ifBlank { chatJid }
            if (chatJid.isBlank() || messageId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid revoke parameters"))
            }
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val built = NeonizeBridge.buildRevoke(sessionUuid, chatJid, senderJid, messageId).getOrElse {
                return@withContext Result.failure(it)
            }
            NeonizeBridge.sendMessage(sessionUuid, chatJid, built).getOrElse {
                return@withContext Result.failure(it)
            }
            db.messageDao().markMessageDeleted(messageId, chatJid)
            Result.success(Unit)
        }

    suspend fun scheduleSilentMessage(chatJidRaw: String, body: String, quotedId: String = "", sendAtSec: Long): String {
        val chatJid = normalizeJid(chatJidRaw)
        val id = "sched_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        db.scheduledMessageDao().upsert(
            ScheduledMessageEntity(
                id = id,
                chatId = chatJid,
                body = body.trim(),
                quotedId = quotedId,
                sendAtSec = sendAtSec,
                status = "pending",
                createdAt = System.currentTimeMillis() / 1000L,
            )
        )
        return id
    }

    suspend fun cancelScheduledMessage(id: String) {
        db.scheduledMessageDao().updateStatus(id, "cancelled")
    }

    private suspend fun dispatchDueScheduledMessages() {
        if (!syncMachine.awaitReady(500L) || !NeonizeBridge.isConnected(sessionUuid)) return
        val nowSec = System.currentTimeMillis() / 1000L
        val due = db.scheduledMessageDao().getDueMessages(nowSec)
        for (item in due) {
            val sent = sendTextMessage(item.chatId, item.body, item.quotedId)
            db.scheduledMessageDao().updateStatus(item.id, if (sent) "sent" else "failed")
        }
    }

    suspend fun syncNewsletters(): Int = withContext(Dispatchers.IO) {
        if (!NeonizeBridge.isConnected(sessionUuid)) return@withContext 0
        val list = NeonizeBridge.getSubscribedNewsletters(sessionUuid).getOrElse { return@withContext 0 }
        val entities = list.mapNotNull { ProtocolEventMappers.newsletterEntityFromMetadata(it) }
        if (entities.isNotEmpty()) {
            db.newsletterDao().upsertAll(entities)
        }
        entities.size
    }

    suspend fun sendTextStatus(
        text: String,
        bgArgb: Int,
        fontValue: Int = 0,
    ): Result<String> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Status text cannot be empty"))
        if (!syncMachine.awaitReady(5000L) || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val font = ExtendedTextMessage.FontType.forNumber(fontValue) ?: ExtendedTextMessage.FontType.SYSTEM
        val e2eMsg = E2EMessage.newBuilder()
            .setExtendedTextMessage(
                ExtendedTextMessage.newBuilder()
                    .setText(clean)
                    .setTextArgb(0xFFFFFFFF.toInt())
                    .setBackgroundArgb(bgArgb)
                    .setFont(font)
                    .build()
            )
            .build()
        val resp = NeonizeBridge.sendMessage(sessionUuid, "status@broadcast", e2eMsg).getOrElse {
            return@withContext Result.failure(it)
        }
        val msgId = resp.id.ifBlank { "st_txt_${System.currentTimeMillis()}" }
        val ts = MessagePayloadExtractor.normalizeTimestampSec(resp.timestamp)
            .takeIf { it > 0L } ?: (System.currentTimeMillis() / 1000L)
        db.messageDao().upsertMessage(
            MessageEntity(
                id = msgId,
                chatId = "status@broadcast",
                senderId = "me",
                fromMe = true,
                ts = ts,
                msgType = "text",
                body = clean,
                receiptStatus = "sent",
                senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
            )
        )
        Result.success(msgId)
    }

    suspend fun sendMediaStatus(
        uri: Uri,
        mimeType: String,
        fileName: String,
        caption: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!syncMachine.awaitReady(5000L) || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val lowerMime = mimeType.lowercase()
        val isVideo = lowerMime.startsWith("video/")
        val (bytes, finalMime, width, height) = if (!isVideo) {
            val prepared = MediaAttachmentHelper.prepareImageBytes(appContext, uri, hdQuality = false)
                ?: return@withContext Result.failure(IllegalStateException("Failed to prepare status photo"))
            QuadStatusPayload(prepared.bytes, prepared.mimeType, prepared.width, prepared.height)
        } else {
            val raw = runCatching { appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                .getOrNull() ?: return@withContext Result.failure(IllegalStateException("Failed reading video"))
            QuadStatusPayload(raw, mimeType.ifBlank { "video/mp4" }, 0, 0)
        }

        val mediaInt = if (isVideo) 1 else 0
        val upload = NeonizeBridge.upload(sessionUuid, bytes, mediaInt).getOrElse {
            return@withContext Result.failure(it)
        }
        val msgBuilder = E2EMessage.newBuilder()
        if (isVideo) {
            msgBuilder.setVideoMessage(
                VideoMessage.newBuilder()
                    .setURL(upload.url)
                    .setDirectPath(upload.directPath)
                    .setMediaKey(upload.mediaKey)
                    .setFileEncSHA256(upload.fileEncSHA256)
                    .setFileSHA256(upload.fileSHA256)
                    .setFileLength(upload.fileLength.toLong())
                    .setMimetype(finalMime)
                    .setCaption(caption.trim())
                    .build()
            )
        } else {
            msgBuilder.setImageMessage(
                ImageMessage.newBuilder()
                    .setURL(upload.url)
                    .setDirectPath(upload.directPath)
                    .setMediaKey(upload.mediaKey)
                    .setFileEncSHA256(upload.fileEncSHA256)
                    .setFileSHA256(upload.fileSHA256)
                    .setFileLength(upload.fileLength.toLong())
                    .setMimetype(finalMime)
                    .setCaption(caption.trim())
                    .apply {
                        if (width > 0 && height > 0) {
                            setWidth(width)
                            setHeight(height)
                        }
                    }
                    .build()
            )
        }
        val e2eMsg = msgBuilder.build()
        val resp = NeonizeBridge.sendMessage(sessionUuid, "status@broadcast", e2eMsg).getOrElse {
            return@withContext Result.failure(it)
        }
        val msgId = resp.id.ifBlank { "st_media_${System.currentTimeMillis()}" }
        val ts = MessagePayloadExtractor.normalizeTimestampSec(resp.timestamp)
            .takeIf { it > 0L } ?: (System.currentTimeMillis() / 1000L)
        val msgType = if (isVideo) "video" else "image"
        val localPath = runCatching {
            val dir = File(appContext.filesDir, "status_vault").apply { mkdirs() }
            val ext = MessagePayloadExtractor.extForMedia(msgType, finalMime, fileName)
            val safeId = msgId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(64)
            val out = File(dir, "st_$safeId$ext")
            out.writeBytes(bytes)
            out.absolutePath
        }.getOrDefault("")

        db.messageDao().upsertMessage(
            MessageEntity(
                id = msgId,
                chatId = "status@broadcast",
                senderId = "me",
                fromMe = true,
                ts = ts,
                msgType = msgType,
                body = caption.trim().ifBlank { if (isVideo) "Video" else "Photo" },
                mediaPath = localPath,
                mediaMime = finalMime,
                receiptStatus = "sent",
                rawJson = serializeMediaRaw(e2eMsg),
                senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
            )
        )
        Result.success(msgId)
    }

    suspend fun fetchChannelMessages(newsletterJidRaw: String, count: Int = 40): Result<Int> =
        withContext(Dispatchers.IO) {
            val jid = normalizeJid(newsletterJidRaw)
            if (jid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Invalid channel"))
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            runCatching { NeonizeBridge.newsletterSubscribeLiveUpdates(sessionUuid, jid) }
            NeonizeBridge.getNewsletterMessages(sessionUuid, jid, count = count).map { list ->
                val entities = list.map { ProtocolEventMappers.newsletterMessageFromProto(jid, it) }
                if (entities.isNotEmpty()) {
                    db.newsletterDao().upsertMessages(entities)
                }
                entities.size
            }
        }

    suspend fun followChannelByInviteOrJid(rawInput: String): Result<NewsletterEntity> =
        withContext(Dispatchers.IO) {
            val clean = rawInput.trim()
            if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter channel invite link or JID"))
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val code = UpdatesAndProfileHelper.extractChannelInviteCode(clean)
            val meta = if (code.isNotEmpty()) {
                NeonizeBridge.getNewsletterInfoWithInvite(sessionUuid, code)
            } else {
                NeonizeBridge.getNewsletterInfo(sessionUuid, normalizeJid(clean))
            }.getOrElse { return@withContext Result.failure(it) }

            val jid = NeonizeBridge.jidToString(meta.id)
            if (jid.isBlank()) return@withContext Result.failure(IllegalStateException("Channel not found"))
            val followErr = NeonizeBridge.followNewsletter(sessionUuid, jid)
            if (!followErr.isNullOrBlank()) return@withContext Result.failure(IllegalStateException(followErr))
            val entity = ProtocolEventMappers.newsletterEntityFromMetadata(meta)
                ?: return@withContext Result.failure(IllegalStateException("Invalid channel metadata"))
            db.newsletterDao().upsert(entity)
            Result.success(entity)
        }

    suspend fun createChannel(name: String, description: String): Result<NewsletterEntity> =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim()
            if (cleanName.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Channel name required"))
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            NeonizeBridge.createNewsletter(sessionUuid, cleanName, description.trim()).map { meta ->
                val entity = ProtocolEventMappers.newsletterEntityFromMetadata(meta)
                    ?: error("Channel creation metadata missing")
                db.newsletterDao().upsert(entity)
                entity
            }
        }

    suspend fun toggleChannelMute(newsletterJidRaw: String, mute: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val jid = normalizeJid(newsletterJidRaw)
            if (!NeonizeBridge.isConnected(sessionUuid) || jid.isBlank()) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val err = NeonizeBridge.newsletterToggleMute(sessionUuid, jid, mute)
            if (!err.isNullOrBlank()) return@withContext Result.failure(IllegalStateException(err))
            db.newsletterDao().setMuted(jid, mute)
            Result.success(Unit)
        }

    suspend fun unfollowChannel(newsletterJidRaw: String): Result<Unit> = withContext(Dispatchers.IO) {
        val jid = normalizeJid(newsletterJidRaw)
        if (!NeonizeBridge.isConnected(sessionUuid) || jid.isBlank()) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val err = NeonizeBridge.unfollowNewsletter(sessionUuid, jid)
        if (!err.isNullOrBlank()) return@withContext Result.failure(IllegalStateException(err))
        db.newsletterDao().deleteMessagesForNewsletter(jid)
        db.newsletterDao().deleteByJid(jid)
        Result.success(Unit)
    }

    suspend fun reactToChannelPost(
        newsletterJidRaw: String,
        serverId: Int,
        emoji: String,
        msgId: String = "",
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val jid = normalizeJid(newsletterJidRaw)
        if (!NeonizeBridge.isConnected(sessionUuid) || jid.isBlank()) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val err = NeonizeBridge.newsletterSendReaction(sessionUuid, jid, serverId, emoji, msgId)
        if (!err.isNullOrBlank()) Result.failure(IllegalStateException(err)) else Result.success(Unit)
    }

    suspend fun refreshCommunitySubGroups(communityJidRaw: String): Result<Int> = withContext(Dispatchers.IO) {
        val parent = normalizeJid(communityJidRaw)
        if (parent.isBlank() || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        NeonizeBridge.getSubGroups(sessionUuid, parent).map { list ->
            for (target in list) {
                val subJid = NeonizeBridge.jidToString(target.jid)
                if (subJid.isBlank()) continue
                val subName = target.groupName.name.trim()
                db.contactDao().upsertContact(jidRaw = subJid, fullName = subName)
                db.chatDao().upsertChat(
                    jidRaw = subJid,
                    name = subName.ifBlank { null },
                    isGroup = true,
                    isParentCommunity = false,
                    linkedParentJid = parent,
                )
            }
            list.size
        }
    }

    suspend fun fetchMyProfileInfo(selfJidRaw: String): Result<String> {
        val clean = normalizeJid(selfJidRaw)
        if (clean.isBlank()) return Result.success("")
        return fetchContactInfoAndRefresh(clean)
    }

    suspend fun updateMyPushName(newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Display name cannot be empty"))
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val err = NeonizeBridge.setPushName(sessionUuid, clean)
        if (!err.isNullOrBlank()) return@withContext Result.failure(IllegalStateException(err))
        WaClientManager.updatePushNameLocal(clean)
        Result.success(Unit)
    }

    suspend fun updateMyAboutBio(selfJidRaw: String, newAbout: String): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = newAbout.trim()
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val err = NeonizeBridge.setStatusMessage(sessionUuid, clean)
        if (!err.isNullOrBlank()) {
            val friendly = if ("404" in err || "not-found" in err.lowercase() || "graphql" in err.lowercase()) {
                "WhatsApp Web companion links cannot update About bio on server — change About from your primary phone."
            } else {
                err
            }
            return@withContext Result.failure(IllegalStateException(friendly))
        }
        val self = normalizeJid(selfJidRaw)
        if (self.isNotBlank()) {
            db.contactDao().upsertContact(jidRaw = self, about = clean)
        }
        Result.success(Unit)
    }

    suspend fun updateMyProfilePhoto(selfJidRaw: String, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val jpegBytes = MediaAttachmentHelper.prepareAvatarJpeg(appContext, uri, sizePx = 640)
            ?: return@withContext Result.failure(IllegalStateException("Could not decode image file"))
        NeonizeBridge.setProfilePhoto(sessionUuid, jpegBytes).also { res ->
            if (res.isSuccess && selfJidRaw.isNotBlank()) {
                fetchContactInfoAndRefresh(selfJidRaw)
            }
        }
    }

    suspend fun fetchMyContactQrLink(revoke: Boolean = false, selfJidRaw: String = ""): Result<String> =
        withContext(Dispatchers.IO) {
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val serverRes = NeonizeBridge.getContactQrLink(sessionUuid, revoke)
            if (serverRes.isSuccess) return@withContext serverRes
            val digits = selfJidRaw.substringBefore('@').substringBefore(':').filter { it.isDigit() }
            if (!revoke && digits.length >= 7) {
                Result.success("https://wa.me/$digits")
            } else {
                serverRes
            }
        }

    suspend fun createNewGroup(name: String, participantJids: List<String>): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim()
            val cleanMembers = participantJids.map { normalizeJid(it) }.filter { it.isNotBlank() }.distinct()
            if (cleanName.isEmpty() || cleanMembers.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Enter group name and select members"))
            }
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            NeonizeBridge.createGroup(sessionUuid, cleanName, cleanMembers).map { grp ->
                val gJid = NeonizeBridge.jidToString(grp.jid)
                if (gJid.isNotBlank()) {
                    db.contactDao().upsertContact(jidRaw = gJid, fullName = cleanName)
                    db.chatDao().upsertChat(jidRaw = gJid, name = cleanName, isGroup = true)
                }
                gJid
            }
        }

    suspend fun refreshPrivacyAndBlocklist() = withContext(Dispatchers.IO) {
        if (!NeonizeBridge.isConnected(sessionUuid)) return@withContext
        NeonizeBridge.getPrivacySettings(sessionUuid, forceRefresh = true).onSuccess { ps ->
            _officialPrivacy.value = ProtocolEventMappers.privacySnapshotFromProto(ps)
        }
        NeonizeBridge.getBlocklist(sessionUuid).onSuccess { bl ->
            val jids = bl.jiDsList.map { NeonizeBridge.jidToString(it) }.filter { it.isNotBlank() }
            db.blockedContactDao().replaceAll(jids)
        }
    }

    suspend fun updateOfficialPrivacy(settingType: String, value: String): Result<OfficialPrivacySnapshot> =
        withContext(Dispatchers.IO) {
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            NeonizeBridge.setPrivacySetting(sessionUuid, settingType, value).map { ps ->
                ProtocolEventMappers.privacySnapshotFromProto(ps).also { _officialPrivacy.value = it }
            }
        }

    suspend fun setUserBlocked(jidRaw: String, block: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        val jid = normalizeJid(jidRaw)
        if (!NeonizeBridge.isConnected(sessionUuid) || jid.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Cannot update blocklist"))
        }
        NeonizeBridge.updateBlocklist(sessionUuid, jid, block).map { bl ->
            val jids = bl.jiDsList.map { NeonizeBridge.jidToString(it) }.filter { it.isNotBlank() }
            db.blockedContactDao().replaceAll(jids)
            jids.size
        }
    }

    suspend fun searchMessagesGlobal(query: String): List<MessageEntity> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        db.messageDao().searchMessagesGlobal(clean)
    }

    suspend fun fetchContactInfoAndRefresh(jidRaw: String): Result<String> = withContext(Dispatchers.IO) {
        val jid = normalizeJid(jidRaw)
        if (jid.isBlank() || jid.endsWith("@g.us")) {
            return@withContext Result.failure(IllegalArgumentException("Invalid contact JID"))
        }
        val existingContact = db.contactDao().getByJid(jid)
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.success(existingContact?.about.orEmpty())
        }
        var latestAbout = existingContact?.about.orEmpty()
        NeonizeBridge.getUserInfo(sessionUuid, listOf(jid)).onSuccess { list ->
            val info = list.firstOrNull()
            if (info != null && info.hasUserInfo()) {
                val status = info.userInfo.status.trim()
                if (status != latestAbout && status.isNotBlank()) {
                    db.profileHistoryDao().insert(
                        ProfileHistoryEntity(
                            jid = jid,
                            fieldType = "bio",
                            oldValue = latestAbout,
                            newValue = status,
                            changedAt = System.currentTimeMillis() / 1000L,
                        )
                    )
                    latestAbout = status
                    db.contactDao().upsertContact(jidRaw = jid, about = status)
                }
            }
        }
        NeonizeBridge.getProfilePictureUrl(sessionUuid, jid, preview = false).onSuccess { url ->
            if (url.isNotBlank()) {
                val prevDp = existingContact?.avatarPath.orEmpty()
                if (prevDp != url) {
                    db.profileHistoryDao().insert(
                        ProfileHistoryEntity(
                            jid = jid,
                            fieldType = "dp",
                            oldValue = prevDp,
                            newValue = url,
                            changedAt = System.currentTimeMillis() / 1000L,
                        )
                    )
                }
                db.contactDao().updateAvatarPath(jid, url)
                db.chatDao().updateAvatarPath(jid, url)
            }
        }
        Result.success(latestAbout)
    }

    suspend fun setChatDisappearingTimer(chatJidRaw: String, durationSec: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            val jid = normalizeJid(chatJidRaw)
            if (jid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Invalid chat"))
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val err = NeonizeBridge.setDisappearingTimer(sessionUuid, jid, durationSec)
            if (!err.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException(err))
            }
            db.chatDao().setEphemeralDuration(jid, durationSec)
            Result.success(Unit)
        }

    suspend fun fetchGroupInfoDetails(
        groupJidRaw: String,
        selfJidRaw: String = "",
        fetchInviteLink: Boolean = false,
    ): Result<GroupInfoUi> = withContext(Dispatchers.IO) {
        val gJid = normalizeJid(groupJidRaw)
        if (!gJid.endsWith("@g.us")) {
            return@withContext Result.failure(IllegalArgumentException("Not a group chat"))
        }
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val info = NeonizeBridge.getGroupInfo(sessionUuid, gJid).getOrElse {
            return@withContext Result.failure(it)
        }
        val selfDigits = selfJidRaw.substringBefore('@').substringBefore(':').filter { it.isDigit() }
        val participants = ArrayList<GroupParticipantUi>(info.participantsCount)
        var iAmAdmin = false
        for (p in info.participantsList) {
            val pJid = normalizeJid(if (p.hasJID()) NeonizeBridge.jidToString(p.jid) else "")
            val pLid = normalizeJid(if (p.hasLID()) NeonizeBridge.jidToString(p.lid) else "")
            val pnJid = normalizeJid(if (p.hasPhoneNumber()) NeonizeBridge.jidToString(p.phoneNumber) else "")
            val primaryJid = pJid.ifBlank { pnJid.ifBlank { pLid } }
            val ct = db.contactDao().getByJid(primaryJid)
                ?: pLid.takeIf { it.isNotBlank() }?.let { db.contactDao().getByJid(it) }
            val phoneRaw = pnJid.substringBefore('@').ifBlank { primaryJid.substringBefore('@') }
            val name = WaDisplayFormatter.resolveDisplayName(
                rawName = p.displayName,
                jid = primaryJid.ifBlank { pLid },
                contactFullName = ct?.fullName,
                contactPushName = ct?.pushName,
                contactPhone = ct?.phone ?: phoneRaw,
            )
            val matchesSelf = selfDigits.isNotBlank() && (
                primaryJid.substringBefore('@').substringBefore(':') == selfDigits ||
                    phoneRaw.filter { it.isDigit() } == selfDigits ||
                    pLid.substringBefore('@').substringBefore(':') == selfDigits
                )
            if (matchesSelf && (p.isAdmin || p.isSuperAdmin)) {
                iAmAdmin = true
            }
            participants.add(
                GroupParticipantUi(
                    jid = primaryJid,
                    lid = pLid,
                    phone = WaDisplayFormatter.formatPhoneDisplay(phoneRaw),
                    displayName = if (matchesSelf) "$name (You)" else name,
                    isAdmin = p.isAdmin,
                    isSuperAdmin = p.isSuperAdmin,
                )
            )
        }
        val sortedParticipants = participants.sortedWith(
            compareByDescending<GroupParticipantUi> { it.isSuperAdmin }
                .thenByDescending { it.isAdmin }
                .thenBy { it.displayName.lowercase() }
        )
        val inviteLink = if (fetchInviteLink && iAmAdmin) {
            NeonizeBridge.getGroupInviteLink(sessionUuid, gJid, revoke = false).getOrDefault("")
        } else {
            ""
        }
        val name = info.groupName.name.trim()
        val ephSec = if (info.hasGroupEphemeral() && info.groupEphemeral.isEphemeral) {
            info.groupEphemeral.disappearingTimer.toLong()
        } else {
            0L
        }
        if (name.isNotBlank()) {
            db.chatDao().upsertChat(
                jidRaw = gJid,
                name = name,
                isGroup = true,
                ephemeralDurationSec = ephSec,
            )
        } else {
            db.chatDao().setEphemeralDuration(gJid, ephSec)
        }
        Result.success(
            GroupInfoUi(
                jid = gJid,
                name = name,
                topic = if (info.hasGroupTopic() && !info.groupTopic.topicDeleted) info.groupTopic.topic else "",
                topicId = if (info.hasGroupTopic()) info.groupTopic.topicID else "",
                isAnnounce = info.hasGroupAnnounce() && info.groupAnnounce.isAnnounce,
                isLocked = info.hasGroupLocked() && info.groupLocked.isLocked,
                ephemeralSec = ephSec,
                inviteLink = inviteLink,
                participants = sortedParticipants,
                iAmAdmin = iAmAdmin,
            )
        )
    }

    suspend fun updateGroupParticipants(
        groupJidRaw: String,
        participantJids: List<String>,
        action: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val gJid = normalizeJid(groupJidRaw)
        val cleanTargets = participantJids.map { normalizeJid(it) }.filter { it.isNotBlank() }
        if (!gJid.endsWith("@g.us") || cleanTargets.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid group or participants"))
        }
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        NeonizeBridge.updateGroupParticipants(sessionUuid, gJid, cleanTargets, action).map { Unit }
    }

    suspend fun setGroupSubject(groupJidRaw: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        val gJid = normalizeJid(groupJidRaw)
        val clean = name.trim()
        if (!gJid.endsWith("@g.us") || clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Group name cannot be empty"))
        }
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val err = NeonizeBridge.setGroupName(sessionUuid, gJid, clean)
        if (!err.isNullOrBlank()) return@withContext Result.failure(IllegalStateException(err))
        db.chatDao().upsertChat(jidRaw = gJid, name = clean, isGroup = true)
        Result.success(Unit)
    }

    suspend fun setGroupDescription(
        groupJidRaw: String,
        previousTopicId: String,
        description: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val gJid = normalizeJid(groupJidRaw)
        if (!gJid.endsWith("@g.us")) return@withContext Result.failure(IllegalArgumentException("Not a group"))
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val err = NeonizeBridge.setGroupTopic(
            uuid = sessionUuid,
            groupJid = gJid,
            previousTopicId = previousTopicId,
            topic = description.trim(),
        )
        if (!err.isNullOrBlank()) Result.failure(IllegalStateException(err)) else Result.success(Unit)
    }

    suspend fun setGroupAnnounceOnly(groupJidRaw: String, announceOnly: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val gJid = normalizeJid(groupJidRaw)
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val err = NeonizeBridge.setGroupAnnounce(sessionUuid, gJid, announceOnly)
            if (!err.isNullOrBlank()) Result.failure(IllegalStateException(err)) else Result.success(Unit)
        }

    suspend fun setGroupEditLocked(groupJidRaw: String, locked: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val gJid = normalizeJid(groupJidRaw)
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val err = NeonizeBridge.setGroupLocked(sessionUuid, gJid, locked)
            if (!err.isNullOrBlank()) Result.failure(IllegalStateException(err)) else Result.success(Unit)
        }

    suspend fun leaveGroupAndCleanup(groupJidRaw: String): Result<Unit> = withContext(Dispatchers.IO) {
        val gJid = normalizeJid(groupJidRaw)
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val err = NeonizeBridge.leaveGroup(sessionUuid, gJid)
        if (!err.isNullOrBlank()) return@withContext Result.failure(IllegalStateException(err))
        Result.success(Unit)
    }

    suspend fun updateGroupPhoto(groupJidRaw: String, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val gJid = normalizeJid(groupJidRaw)
        if (!gJid.endsWith("@g.us")) return@withContext Result.failure(IllegalArgumentException("Not a group"))
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val jpegBytes = MediaAttachmentHelper.prepareAvatarJpeg(appContext, uri, sizePx = 640)
            ?: return@withContext Result.failure(IllegalStateException("Could not decode image file"))
        NeonizeBridge.setGroupPhoto(sessionUuid, gJid, jpegBytes)
    }

    suspend fun setGroupJoinApproval(groupJidRaw: String, requireApproval: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val gJid = normalizeJid(groupJidRaw)
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val err = NeonizeBridge.setGroupJoinApprovalMode(sessionUuid, gJid, requireApproval)
            if (!err.isNullOrBlank()) Result.failure(IllegalStateException(err)) else Result.success(Unit)
        }

    suspend fun setGroupMemberAddMode(groupJidRaw: String, adminOnly: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val gJid = normalizeJid(groupJidRaw)
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val wire = if (adminOnly) "admin_add" else "all_member_add"
            val err = NeonizeBridge.setGroupMemberAddMode(sessionUuid, gJid, wire)
            if (!err.isNullOrBlank()) Result.failure(IllegalStateException(err)) else Result.success(Unit)
        }

    suspend fun setDefaultDisappearingTimer(durationSec: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val err = NeonizeBridge.setDefaultDisappearingTimer(sessionUuid, durationSec)
            if (!err.isNullOrBlank()) Result.failure(IllegalStateException(err)) else Result.success(Unit)
        }

    suspend fun resolveAndOpenQrContact(rawInput: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (!NeonizeBridge.isConnected(sessionUuid)) {
                return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
            }
            val code = rawInput.trim()
                .substringAfter("wa.me/qr/", rawInput.trim())
                .substringBefore('?')
                .trim()
            if (code.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a WhatsApp QR code"))
            val target = NeonizeBridge.resolveContactQrLink(sessionUuid, code).getOrElse {
                return@withContext Result.failure(it)
            }
            val jid = normalizeJid(if (target.hasJID()) NeonizeBridge.jidToString(target.jid) else "")
            if (jid.isBlank()) return@withContext Result.failure(IllegalStateException("No contact found for QR code"))
            val push = target.pushName.trim()
            db.contactDao().upsertContact(jidRaw = jid, pushName = push)
            db.chatDao().upsertChat(jidRaw = jid, name = push.ifBlank { null }, isGroup = jid.endsWith("@g.us"))
            Result.success(jid)
        }

    suspend fun pinChatMessage(
        chatJidRaw: String,
        senderIdRaw: String,
        messageId: String,
        durationSeconds: Int,
        preview: String,
        senderLabel: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val chatJid = normalizeJid(chatJidRaw)
        if (!NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        NeonizeBridge.pinMessage(sessionUuid, chatJid, normalizeJid(senderIdRaw), messageId, durationSeconds)
            .getOrElse { return@withContext Result.failure(it) }
        WaPinnedMessageStore.pin(chatJid, messageId, preview, senderLabel, durationSeconds)
        Result.success(Unit)
    }

    suspend fun sendPollMessage(
        chatJidRaw: String,
        question: String,
        options: List<String>,
        allowMultiple: Boolean,
    ): Result<String> = withContext(Dispatchers.IO) {
        val chatJid = normalizeJid(chatJidRaw)
        val cleanQ = question.trim()
        val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
        if (cleanQ.isBlank() || cleanOpts.size < 2) {
            return@withContext Result.failure(IllegalArgumentException("Enter a question and at least 2 options"))
        }
        if (!syncMachine.awaitReady(5000L) || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val keyBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val pollBuilder = PollCreationMessage.newBuilder()
            .setEncKey(ByteString.copyFrom(keyBytes))
            .setName(cleanQ)
            .setSelectableOptionsCount(if (allowMultiple) cleanOpts.size else 1)
        cleanOpts.forEach { opt ->
            pollBuilder.addOptions(PollCreationMessage.Option.newBuilder().setOptionName(opt).build())
        }
        val e2eMsg = E2EMessage.newBuilder()
            .setPollCreationMessageV3(pollBuilder.build())
            .build()
        val resp = NeonizeBridge.sendMessage(sessionUuid, chatJid, e2eMsg).getOrElse {
            return@withContext Result.failure(it)
        }
        val msgId = resp.id.ifBlank { "poll_${System.currentTimeMillis()}" }
        val ts = MessagePayloadExtractor.normalizeTimestampSec(resp.timestamp)
            .takeIf { it > 0L } ?: (System.currentTimeMillis() / 1000L)
        val encodedBody = WaPollHelper.encode(cleanQ, cleanOpts, allowMultiple)
        db.messageDao().upsertMessage(
            MessageEntity(
                id = msgId,
                chatId = chatJid,
                senderId = "me",
                fromMe = true,
                ts = ts,
                msgType = "poll",
                body = encodedBody,
                mediaMime = "application/vnd.wapower.poll",
                receiptStatus = "sent",
                senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
            )
        )
        db.chatDao().upsertChat(jidRaw = chatJid, lastMsgId = msgId, lastPreview = "Poll: $cleanQ", lastTs = ts)
        Result.success(msgId)
    }

    suspend fun sendLocationMessage(
        chatJidRaw: String,
        latitude: Double,
        longitude: Double,
        name: String,
        address: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        val chatJid = normalizeJid(chatJidRaw)
        if (!syncMachine.awaitReady(5000L) || !NeonizeBridge.isConnected(sessionUuid)) {
            return@withContext Result.failure(IllegalStateException("WhatsApp not connected"))
        }
        val cleanName = name.trim().ifBlank { "Pinned Location" }
        val cleanAddr = address.trim()
        val locBuilder = LocationMessage.newBuilder()
            .setDegreesLatitude(latitude)
            .setDegreesLongitude(longitude)
            .setName(cleanName)
        if (cleanAddr.isNotBlank()) locBuilder.setAddress(cleanAddr)
        val e2eMsg = E2EMessage.newBuilder()
            .setLocationMessage(locBuilder.build())
            .build()
        val resp = NeonizeBridge.sendMessage(sessionUuid, chatJid, e2eMsg).getOrElse {
            return@withContext Result.failure(it)
        }
        val msgId = resp.id.ifBlank { "loc_${System.currentTimeMillis()}" }
        val ts = MessagePayloadExtractor.normalizeTimestampSec(resp.timestamp)
            .takeIf { it > 0L } ?: (System.currentTimeMillis() / 1000L)
        val encodedBody = WaLocationHelper.encode(latitude, longitude, cleanName, cleanAddr)
        db.messageDao().upsertMessage(
            MessageEntity(
                id = msgId,
                chatId = chatJid,
                senderId = "me",
                fromMe = true,
                ts = ts,
                msgType = "location",
                body = encodedBody,
                mediaMime = "application/vnd.wapower.location",
                receiptStatus = "sent",
                senderPlatform = WaDisplayFormatter.inferSenderPlatform(msgId),
            )
        )
        db.chatDao().upsertChat(jidRaw = chatJid, lastMsgId = msgId, lastPreview = "Location: $cleanName", lastTs = ts)
        Result.success(msgId)
    }

    suspend fun exportChatTranscript(chatJidRaw: String, chatTitle: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jid = normalizeJid(chatJidRaw)
                val msgs = db.messageDao().getMessagesForChat(jid)
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                val sb = StringBuilder()
                sb.append("WA power Chat Export: ").append(chatTitle.ifBlank { jid }).append('\n')
                sb.append("Messages: ").append(msgs.size).append("\n\n")
                for (m in msgs) {
                    val whenStr = if (m.ts > 0L) sdf.format(Date(m.ts * 1000L)) else "-"
                    val who = if (m.fromMe) "You" else m.senderId.substringBefore('@')
                    val txt = when (m.msgType) {
                        "poll" -> WaPollHelper.decode(m.body)?.let { "Poll: ${it.question} [${it.options.joinToString(" | ")}]" } ?: m.body
                        "location" -> WaLocationHelper.decode(m.body)?.let { "Location: ${it.name} (${it.latitude}, ${it.longitude})" } ?: m.body
                        else -> m.body
                    }
                    sb.append('[').append(whenStr).append("] ").append(who).append(": ").append(txt).append('\n')
                }
                val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
                val safe = jid.substringBefore('@').replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "chat" }
                val out = File(dir, "wa_export_$safe.txt")
                out.writeText(sb.toString())
                out
            }
        }

    suspend fun computeStorageUsageByChat(): List<ChatStorageUsage> = withContext(Dispatchers.IO) {
        val mediaMsgs = db.messageDao().getMessagesWithMedia()
        val grouped = HashMap<String, MutableList<MessageEntity>>()
        for (m in mediaMsgs) {
            grouped.getOrPut(m.chatId) { mutableListOf() }.add(m)
        }
        val rows = mutableListOf<ChatStorageUsage>()
        for ((jid, list) in grouped) {
            var totalBytes = 0L
            var count = 0
            for (m in list) {
                val f = File(m.mediaPath)
                if (f.exists()) {
                    totalBytes += f.length()
                    count++
                }
            }
            if (totalBytes > 0L) {
                val chat = db.chatDao().getByJid(jid)
                val ct = db.contactDao().getByJid(jid)
                val name = WaDisplayFormatter.resolveDisplayName(
                    chat?.name.orEmpty(),
                    jid,
                    contactFullName = ct?.fullName,
                    contactPushName = ct?.pushName,
                    contactPhone = ct?.phone,
                )
                rows += ChatStorageUsage(jid, name, totalBytes, count)
            }
        }
        rows.sortedByDescending { it.mediaBytes }
    }

    suspend fun clearChatMediaLocal(chatJidRaw: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val jid = normalizeJid(chatJidRaw)
            val msgs = db.messageDao().getMessagesForChat(jid)
            var freed = 0L
            for (m in msgs) {
                if (m.mediaPath.isNotBlank()) {
                    val f = File(m.mediaPath)
                    if (f.exists()) {
                        freed += f.length()
                        runCatching { f.delete() }
                    }
                    db.messageDao().updateMediaPath(m.id, "", m.mediaMime)
                }
            }
            freed
        }
    }

    private suspend fun handleJoinedGroupEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.JoinedGroup.parseFrom(payload) }.getOrNull() ?: return
        val grp = ev.groupInfo
        val gJid = NeonizeBridge.jidToString(grp.jid)
        if (gJid.isBlank()) return
        val gName = grp.groupName.name.trim()
        val isParent = grp.hasGroupParent() && grp.groupParent.isParent
        val linkedParent = if (grp.hasGroupLinkedParent()) {
            NeonizeBridge.jidToString(grp.groupLinkedParent.linkedParentJID)
        } else {
            ""
        }
        db.contactDao().upsertContact(jidRaw = gJid, fullName = gName)
        db.chatDao().upsertChat(
            jidRaw = gJid,
            name = gName.ifBlank { null },
            isGroup = true,
            isParentCommunity = isParent,
            linkedParentJid = linkedParent,
        )
    }

    private suspend fun handleGroupInfoEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.GroupInfoEvent.parseFrom(payload) }.getOrNull() ?: return
        val gJid = NeonizeBridge.jidToString(ev.jid)
        if (gJid.isBlank()) return
        if (ev.hasName() && ev.name.name.isNotBlank()) {
            db.chatDao().upsertChat(jidRaw = gJid, name = ev.name.name.trim(), isGroup = true)
            db.contactDao().upsertContact(jidRaw = gJid, fullName = ev.name.name.trim())
        }
        if (ev.hasEphemeral()) {
            val dur = if (ev.ephemeral.isEphemeral) ev.ephemeral.disappearingTimer.toLong() else 0L
            db.chatDao().setEphemeralDuration(gJid, dur)
        }
        if (ev.hasLink()) {
            val parent = NeonizeBridge.jidToString(ev.link.group.jid)
            if (parent.isNotBlank()) {
                val cur = db.chatDao().getByJid(gJid)
                db.chatDao().setCommunityLinks(gJid, cur?.isParentCommunity ?: false, parent)
            }
        }
        if (ev.hasUnlink()) {
            val cur = db.chatDao().getByJid(gJid)
            db.chatDao().setCommunityLinks(gJid, cur?.isParentCommunity ?: false, "")
        }
    }

    private suspend fun handlePictureEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.Picture.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isBlank()) return
        if (ev.remove) {
            val oldUrl = db.contactDao().getByJid(jid)?.avatarPath.orEmpty()
            if (oldUrl.isNotBlank()) {
                db.profileHistoryDao().insert(
                    ProfileHistoryEntity(
                        jid = jid,
                        fieldType = "dp",
                        oldValue = oldUrl,
                        newValue = "",
                        changedAt = MessagePayloadExtractor.normalizeTimestampSec(ev.timestamp),
                    )
                )
            }
            db.contactDao().updateAvatarPath(jid, "")
            db.chatDao().updateAvatarPath(jid, "")
        } else {
            avatarLookupAttempted.remove(jid)
            fetchProfileAvatarIfNeeded(jid)
        }
    }

    private suspend fun handlePrivacySettingsEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.privacySettingsEvent.parseFrom(payload) }.getOrNull() ?: return
        _officialPrivacy.value = ProtocolEventMappers.privacySnapshotFromProto(ev.newSettings)
    }

    private suspend fun handleBlocklistEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.BlocklistEvent.parseFrom(payload) }.getOrNull() ?: return
        val blocked = ev.changesList
            .filter { it.blockAction == NeonizeProtos.BlocklistChange.Action.BLOCK }
            .mapNotNull { NeonizeBridge.jidToString(it.jid).takeIf { j -> j.isNotBlank() } }
        if (blocked.isNotEmpty() || ev.changesCount == 0) {
            refreshPrivacyAndBlocklist()
        }
    }

    private suspend fun handleBlocklistChangeEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.BlocklistChange.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isNotBlank()) refreshPrivacyAndBlocklist()
    }

    private suspend fun handleNewsletterJoinEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.NewsletterJoin.parseFrom(payload) }.getOrNull() ?: return
        ProtocolEventMappers.newsletterEntityFromMetadata(ev.newsletterMetadata)?.let {
            db.newsletterDao().upsert(it)
        }
    }

    private suspend fun handleNewsletterLeaveEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.NewsletterLeave.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.id)
        if (jid.isNotBlank()) db.newsletterDao().deleteByJid(jid)
    }

    private suspend fun handleNewsletterMuteChangeEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.NewsletterMuteChange.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.id)
        if (jid.isNotBlank()) {
            db.newsletterDao().setMuted(jid, ev.mute == NeonizeProtos.NewsletterMuteState.ON)
        }
    }

    private suspend fun handleNewsletterLiveUpdateEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.NewsletterLiveUpdate.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isBlank()) return
        val tsSec = MessagePayloadExtractor.normalizeTimestampSec(ev.time)
        val entities = ev.messagesList.map { ProtocolEventMappers.newsletterMessageFromProto(jid, it, tsSec) }
        if (entities.isNotEmpty()) {
            db.newsletterDao().upsertMessages(entities)
        }
    }

    private suspend fun handleArchiveEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ChatArchive.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isNotBlank() && ev.hasAction()) {
            db.chatDao().setArchived(jid, ev.action.archived)
        }
    }

    private suspend fun handlePinEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ChatPin.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isNotBlank() && ev.hasAction()) {
            val keepLocalPin = ev.action.pinned || (jid in powerState.value.pinnedChatJids)
            db.chatDao().setPinned(jid, keepLocalPin)
        }
    }

    private suspend fun handleMuteEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ChatMute.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isNotBlank() && ev.hasAction()) {
            val until = if (ev.action.muted) MessagePayloadExtractor.normalizeTimestampSec(ev.action.muteEndTimestamp) else 0L
            db.chatDao().setMutedUntil(jid, until)
        }
    }

    private suspend fun handleMarkChatReadEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ChatMarkAsRead.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isNotBlank() && ev.hasAction()) {
            if (ev.action.read) db.chatDao().clearUnread(jid) else db.chatDao().markUnread(jid)
        }
    }

    private suspend fun handleDeleteChatEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ChatDelete.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isNotBlank()) deleteChatLocal(jid)
    }

    private suspend fun handleStarEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.MessageStar.parseFrom(payload) }.getOrNull() ?: return
        if (ev.messageID.isNotBlank() && ev.hasAction()) {
            db.messageDao().setStarred(ev.messageID, ev.action.starred)
        }
    }

    private suspend fun handleClearChatEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.ChatClear.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isNotBlank()) db.messageDao().deleteAllForChat(jid)
    }

    private suspend fun handleUserAboutEvent(payload: ByteArray) {
        val ev = runCatching { NeonizeProtos.UserAbout.parseFrom(payload) }.getOrNull() ?: return
        val jid = NeonizeBridge.jidToString(ev.jid)
        if (jid.isBlank()) return
        val newAbout = ev.status.trim()
        val existing = db.contactDao().getByJid(jid)
        val oldAbout = existing?.about.orEmpty()
        if (oldAbout != newAbout) {
            db.profileHistoryDao().insert(
                ProfileHistoryEntity(
                    jid = jid,
                    fieldType = "bio",
                    oldValue = oldAbout,
                    newValue = newAbout,
                    changedAt = MessagePayloadExtractor.normalizeTimestampSec(ev.timestamp),
                )
            )
            if (existing != null) {
                db.contactDao().insertOrReplace(existing.copy(about = newAbout, updatedAt = System.currentTimeMillis() / 1000L))
            } else {
                db.contactDao().upsertContact(jidRaw = jid, about = newAbout)
            }
        }
    }
}
