package kt.sanatani.wapower.jni

import com.google.protobuf.ByteString
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.proto.NeonizeProtos
import kt.sanatani.wapower.proto.waCompanionReg.WACompanionReg.DeviceProps
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID

sealed interface NativeEvent {
    data class QrCode(val uuid: String, val code: String) : NativeEvent
    data class LoginStatus(val uuid: String, val status: String) : NativeEvent
    data class ProtoEvent(val uuid: String, val code: Int, val payload: ByteArray) : NativeEvent
    data class LogLine(val level: String, val name: String, val message: String) : NativeEvent
}

data class StoredDeviceInfo(
    val jid: String,
    val pushName: String,
    val businessName: String,
    val initialized: Boolean,
)

object NeonizeBridge {
    private val _nativeEvents = MutableSharedFlow<NativeEvent>(extraBufferCapacity = 128)
    val nativeEvents: SharedFlow<NativeEvent> = _nativeEvents.asSharedFlow()

    @Volatile
    private var librariesLoaded = false

    @Volatile
    private var initialized = false

    @Synchronized
    fun ensureInitialized(): Boolean {
        if (initialized) return true
        if (!librariesLoaded) {
            System.loadLibrary("neonize")
            System.loadLibrary("wa_jni")
            librariesLoaded = true
        }
        initialized = nativeInit(this)
        return initialized
    }

    fun getVersion(): String =
        if (ensureInitialized()) nativeGetVersion().orEmpty() else ""

    fun startSession(
        dbPath: String,
        uuid: String,
        jid: NeonizeProtos.JID? = null,
        newDevice: Boolean = false,
        logLevel: String = "INFO",
        subscribedEventCodes: ByteArray = DEFAULT_SUBSCRIBED_EVENTS,
        deviceDisplayName: String = "WA power (Android)",
    ): String? {
        if (!ensureInitialized()) return "Failed to load native JNI libraries"
        val props = DeviceProps.newBuilder()
            .setOs(deviceDisplayName)
            .setPlatformType(DeviceProps.PlatformType.SAFARI)
            .build()
            .toByteArray()
        val jidBytes = jid?.toByteArray() ?: ByteArray(0)
        return nativeStartNeonize(
            dbPath = dbPath,
            uuid = uuid,
            jidBytes = jidBytes,
            newDevice = if (newDevice) 1 else 0,
            logLevel = logLevel,
            subscribers = subscribedEventCodes,
            devicePropsBytes = props,
            pairPhoneBytes = ByteArray(0),
        )
    }

    fun pairPhone(
        uuid: String,
        phoneDigits: String,
        showPushNotification: Boolean = true,
        clientDisplayName: String = "Safari (Linux)",
        clientType: Int = 6,
    ): Result<String> {
        if (!ensureInitialized()) {
            return Result.failure(IllegalStateException("Native bridge not initialized"))
        }
        val cleanPhone = sanitizePhoneDigits(phoneDigits)
        if (cleanPhone.length < 7) {
            return Result.failure(IllegalArgumentException("Enter full phone number with country code (digits only)"))
        }
        val params = NeonizeProtos.PairPhoneParams.newBuilder()
            .setPhone(cleanPhone)
            .setShowPushNotification(showPushNotification)
            .setClientType(clientType)
            .setClientDisplayName(clientDisplayName)
            .build()
            .toByteArray()

        val respBytes = nativePairPhone(uuid, params)
            ?: return Result.failure(IllegalStateException("Empty response from PairPhone"))
        return runCatching {
            val resp = NeonizeProtos.PairPhoneReturnFunction.parseFrom(respBytes)
            if (resp.hasError() && resp.error.isNotBlank()) {
                error(resp.error)
            }
            resp.code
        }
    }

    fun stop(uuid: String) {
        if (ensureInitialized()) nativeStop(uuid)
    }

    fun stopAll() {
        if (librariesLoaded) nativeStopAll()
    }

    fun disconnect(uuid: String) {
        if (ensureInitialized()) nativeDisconnect(uuid)
    }

    fun logout(uuid: String): String? =
        if (ensureInitialized()) nativeLogout(uuid) else "Bridge not initialized"

    fun isConnected(uuid: String): Boolean =
        ensureInitialized() && nativeIsConnected(uuid)

    fun isLoggedIn(uuid: String): Boolean =
        ensureInitialized() && nativeIsLoggedIn(uuid)

    fun getMe(uuid: String): NeonizeProtos.Device? {
        if (!ensureInitialized()) return null
        val bytes = nativeGetMe(uuid) ?: return null
        if (bytes.isEmpty()) return null
        return runCatching { NeonizeProtos.Device.parseFrom(bytes) }.getOrNull()
    }

    fun getAllDevices(dbPath: String): List<StoredDeviceInfo> {
        if (!ensureInitialized()) return emptyList()
        val raw = nativeGetAllDevices(dbPath).orEmpty()
        return parseAllDevicesString(raw)
    }

    fun sendPresence(uuid: String, available: Boolean): String? {
        if (!ensureInitialized()) return "Bridge not initialized"
        return nativeSendPresence(uuid, if (available) "available" else "unavailable")
    }

    fun setPassive(uuid: String, passive: Boolean): String? {
        if (!ensureInitialized()) return "Bridge not initialized"
        return nativeSetPassive(uuid, passive)
    }

    fun buildJid(jidRaw: String): NeonizeProtos.JID {
        val norm = normalizeJid(jidRaw)
        val user = if ('@' in norm) norm.substringBefore('@') else norm
        val server = if ('@' in norm) norm.substringAfter('@') else "s.whatsapp.net"
        return NeonizeProtos.JID.newBuilder()
            .setUser(user)
            .setRawAgent(0)
            .setDevice(0)
            .setIntegrator(0)
            .setServer(server)
            .setIsEmpty(user.isBlank() && server.isBlank())
            .build()
    }

    fun jidToString(jid: NeonizeProtos.JID?): String {
        if (jid == null || jid.isEmpty) return ""
        val u = jid.user
        val s = jid.server
        if (u.isBlank() && s.isBlank()) return ""
        return if (u.isNotBlank() && s.isNotBlank()) normalizeJid("$u@$s") else (u.ifBlank { s })
    }

    fun sendMessage(
        uuid: String,
        toJid: String,
        message: WAWebProtobufsE2E.Message,
    ): Result<NeonizeProtos.SendResponse> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val jidBytes = buildJid(toJid).toByteArray()
        val msgBytes = message.toByteArray()
        val respBytes = nativeSendMessage(uuid, jidBytes, msgBytes)
            ?: return Result.failure(IllegalStateException("Empty SendMessage response"))
        return runCatching {
            val ret = NeonizeProtos.SendMessageReturnFunction.parseFrom(respBytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.sendResponse
        }
    }

    fun markRead(
        uuid: String,
        messageIds: List<String>,
        chatJid: String,
        senderJid: String,
        receiptType: String = "read",
        timestampSec: Int = (System.currentTimeMillis() / 1000L).toInt(),
    ): String? {
        if (!ensureInitialized() || messageIds.isEmpty()) return null
        return nativeMarkRead(
            uuid = uuid,
            idsSpaceJoined = messageIds.joinToString(" "),
            timestampSec = timestampSec,
            chatJidBytes = buildJid(chatJid).toByteArray(),
            senderJidBytes = buildJid(senderJid).toByteArray(),
            receiptType = receiptType,
        )
    }

    fun sendChatPresence(
        uuid: String,
        chatJid: String,
        composing: Boolean,
        isAudio: Boolean = false,
    ): String? {
        if (!ensureInitialized()) return "Bridge not initialized"
        val state = if (composing) 0 else 1
        val media = if (isAudio) 1 else 0
        return nativeSendChatPresence(uuid, buildJid(chatJid).toByteArray(), state, media)
    }

    fun getAllContacts(uuid: String): Result<List<NeonizeProtos.Contact>> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val bytes = nativeGetAllContacts(uuid)
            ?: return Result.failure(IllegalStateException("Empty GetAllContacts response"))
        return runCatching {
            val ret = NeonizeProtos.ContactsGetAllContactsReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.contactList
        }
    }

    fun getJoinedGroups(uuid: String): Result<List<NeonizeProtos.GroupInfo>> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val bytes = nativeGetJoinedGroups(uuid)
            ?: return Result.failure(IllegalStateException("Empty GetJoinedGroups response"))
        return runCatching {
            val ret = NeonizeProtos.GetJoinedGroupsReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.groupList
        }
    }

    fun downloadAny(uuid: String, message: WAWebProtobufsE2E.Message): Result<ByteArray> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val bytes = nativeDownloadAny(uuid, message.toByteArray())
            ?: return Result.failure(IllegalStateException("Empty DownloadAny response"))
        return runCatching {
            val ret = NeonizeProtos.DownloadReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.binary.toByteArray()
        }
    }

    fun subscribePresence(uuid: String, jid: String): String? {
        if (!ensureInitialized()) return "Bridge not initialized"
        return nativeSubscribePresence(uuid, buildJid(jid).toByteArray())
    }

    fun putPinned(uuid: String, jid: String, pinned: Boolean): String? =
        if (ensureInitialized()) nativePutPinned(uuid, buildJid(jid).toByteArray(), pinned) else "Bridge not initialized"

    fun putArchived(uuid: String, jid: String, archived: Boolean): String? =
        if (ensureInitialized()) nativePutArchived(uuid, buildJid(jid).toByteArray(), archived) else "Bridge not initialized"

    fun putMutedUntil(uuid: String, jid: String, seconds: Float): String? =
        if (ensureInitialized()) nativePutMutedUntil(uuid, buildJid(jid).toByteArray(), seconds) else "Bridge not initialized"

    fun buildReaction(
        uuid: String,
        chatJid: String,
        senderJid: String,
        messageId: String,
        reaction: String,
    ): Result<WAWebProtobufsE2E.Message> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val bytes = nativeBuildReaction(
            uuid = uuid,
            chatJidBytes = buildJid(chatJid).toByteArray(),
            senderJidBytes = buildJid(senderJid).toByteArray(),
            messageId = messageId,
            reaction = reaction,
        ) ?: return Result.failure(IllegalStateException("Empty BuildReaction response"))
        return runCatching {
            val ret = NeonizeProtos.BuildMessageReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.message
        }
    }

    fun isOnWhatsApp(uuid: String, numbers: List<String>): Result<List<NeonizeProtos.IsOnWhatsAppResponse>> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val cleaned = numbers.map { sanitizePhoneDigits(it) }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return Result.success(emptyList())
        val bytes = nativeIsOnWhatsApp(uuid, cleaned.joinToString(" "))
            ?: return Result.failure(IllegalStateException("Empty IsOnWhatsApp response"))
        return runCatching {
            val ret = NeonizeProtos.IsOnWhatsAppReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.isOnWhatsAppResponseList
        }
    }

    fun getProfilePictureUrl(uuid: String, jid: String, preview: Boolean = true): Result<String> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val params = NeonizeProtos.GetProfilePictureParams.newBuilder()
            .setPreview(preview)
            .build()
            .toByteArray()
        val bytes = nativeGetProfilePicture(uuid, buildJid(jid).toByteArray(), params)
            ?: return Result.failure(IllegalStateException("Empty GetProfilePicture response"))
        return runCatching {
            val ret = NeonizeProtos.GetProfilePictureReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.picture.url
        }
    }

    fun upload(uuid: String, data: ByteArray, mediaType: Int): Result<NeonizeProtos.UploadResponse> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val bytes = nativeUpload(uuid, data, mediaType)
            ?: return Result.failure(IllegalStateException("Empty Upload response"))
        return runCatching {
            val ret = NeonizeProtos.UploadReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.uploadResponse
        }
    }

    private inline fun <T> protoResult(label: String, call: () -> ByteArray?, unpack: (ByteArray) -> T): Result<T> {
        if (!ensureInitialized()) return Result.failure(IllegalStateException("Bridge not initialized"))
        val bytes = call() ?: return Result.failure(IllegalStateException("Empty $label response"))
        return runCatching { unpack(bytes) }
    }

    private inline fun stringErrCall(call: () -> String?): String? =
        if (ensureInitialized()) call() else "Bridge not initialized"

    // ---- Messaging & Disappearing Controls ----

    fun buildEdit(
        uuid: String,
        chatJid: String,
        messageId: String,
        newContent: WAWebProtobufsE2E.Message,
    ): Result<WAWebProtobufsE2E.Message> = protoResult("BuildEdit", {
        nativeBuildEdit(uuid, buildJid(chatJid).toByteArray(), messageId, newContent.toByteArray())
    }) { bytes ->
        val ret = NeonizeProtos.BuildMessageReturnFunction.parseFrom(bytes)
        if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
        ret.message
    }

    fun buildRevoke(
        uuid: String,
        chatJid: String,
        senderJid: String,
        messageId: String,
    ): Result<WAWebProtobufsE2E.Message> = protoResult("BuildRevoke", {
        val effSender = senderJid.ifBlank { chatJid }
        nativeBuildRevoke(uuid, buildJid(chatJid).toByteArray(), buildJid(effSender).toByteArray(), messageId)
    }) { bytes ->
        val ret = NeonizeProtos.BuildMessageReturnFunction.parseFrom(bytes)
        if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
        if (!ret.hasMessage()) error("BuildRevoke unavailable")
        ret.message
    }

    fun pinMessage(
        uuid: String,
        chatJid: String,
        senderJid: String,
        messageId: String,
        durationSeconds: Int,
    ): Result<NeonizeProtos.SendResponse> = protoResult("PinMessage", {
        val effSender = senderJid.ifBlank { chatJid }
        nativePinMessage(uuid, buildJid(chatJid).toByteArray(), buildJid(effSender).toByteArray(), messageId, durationSeconds)
    }) { bytes ->
        val ret = NeonizeProtos.SendMessageReturnFunction.parseFrom(bytes)
        if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
        ret.sendResponse
    }

    fun setDefaultDisappearingTimer(uuid: String, durationSeconds: Long): String? =
        stringErrCall { nativeSetDefaultDisappearingTimer(uuid, durationSeconds * 1_000_000_000L) }

    fun setDisappearingTimer(
        uuid: String,
        chatJid: String,
        durationSeconds: Long,
        settingTsMillis: Long = System.currentTimeMillis(),
    ): String? = stringErrCall {
        nativeSetDisappearingTimer(uuid, buildJid(chatJid).toByteArray(), durationSeconds * 1_000_000_000L, settingTsMillis)
    }

    // ---- Profile, Contacts, Official Privacy & Blocklist ----

    fun getUserInfo(uuid: String, jids: List<String>): Result<List<NeonizeProtos.GetUserInfoSingleReturnFunction>> =
        protoResult("GetUserInfo", {
            val arr = NeonizeProtos.JIDArray.newBuilder()
                .addAllJIDS(jids.map { buildJid(it) })
                .build()
                .toByteArray()
            nativeGetUserInfo(uuid, arr)
        }) { bytes ->
            val ret = NeonizeProtos.GetUserInfoReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.usersInfoList
        }

    fun setProfilePhoto(uuid: String, imageBytes: ByteArray): Result<String> =
        protoResult("SetProfilePhoto", { nativeSetProfilePhoto(uuid, imageBytes) }) { bytes ->
            val ret = NeonizeProtos.SetGroupPhotoReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.pictureID
        }

    fun setPushName(uuid: String, name: String): String? =
        stringErrCall { nativeSetPushName(uuid, name) }

    fun setStatusMessage(uuid: String, msg: String, emoji: String = "", durationSeconds: Int = 0): String? =
        stringErrCall { nativeSetStatusMessage(uuid, msg, emoji, durationSeconds) }

    fun getContactQrLink(uuid: String, revoke: Boolean = false): Result<String> =
        protoResult("GetContactQRLink", { nativeGetContactQRLink(uuid, revoke) }) { bytes ->
            val ret = NeonizeProtos.GetContactQRLinkReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.link
        }

    fun resolveContactQrLink(uuid: String, code: String): Result<NeonizeProtos.ContactQRLinkTarget> =
        protoResult("ResolveContactQRLink", { nativeResolveContactQRLink(uuid, code) }) { bytes ->
            val ret = NeonizeProtos.ResolveContactQRLinkReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.contactQrLink
        }

    fun getPrivacySettings(uuid: String, forceRefresh: Boolean = true): Result<NeonizeProtos.PrivacySettings> =
        protoResult("PrivacySettings", {
            if (forceRefresh) nativeTryFetchPrivacySettings(uuid, true) else nativeGetPrivacySettings(uuid)
        }) { bytes ->
            if (forceRefresh) {
                val ret = NeonizeProtos.TryFetchPrivacySettingsReturnFunction.parseFrom(bytes)
                if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
                ret.settings
            } else {
                NeonizeProtos.PrivacySettings.parseFrom(bytes)
            }
        }

    fun setPrivacySetting(uuid: String, settingType: String, value: String): Result<NeonizeProtos.PrivacySettings> =
        protoResult("SetPrivacySetting", { nativeSetPrivacySetting(uuid, settingType, value) }) { bytes ->
            val ret = NeonizeProtos.SetPrivacySettingReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.settings
        }

    fun getStatusPrivacy(uuid: String): Result<List<NeonizeProtos.StatusPrivacy>> =
        protoResult("GetStatusPrivacy", { nativeGetStatusPrivacy(uuid) }) { bytes ->
            val ret = NeonizeProtos.GetStatusPrivacyReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.statusPrivacyList
        }

    fun getBlocklist(uuid: String, dhash: String = ""): Result<NeonizeProtos.Blocklist> =
        protoResult("GetBlocklist", { nativeGetBlocklist(uuid, dhash) }) { bytes ->
            val ret = NeonizeProtos.GetBlocklistReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.blocklist
        }

    fun updateBlocklist(uuid: String, jid: String, block: Boolean, dhash: String = ""): Result<NeonizeProtos.Blocklist> =
        protoResult("UpdateBlocklist", {
            nativeUpdateBlocklist(uuid, buildJid(jid).toByteArray(), if (block) "block" else "unblock", dhash)
        }) { bytes ->
            val ret = NeonizeProtos.GetBlocklistReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.blocklist
        }

    // ---- Groups & Communities ----

    fun getGroupInfo(uuid: String, groupJid: String): Result<NeonizeProtos.GroupInfo> =
        protoResult("GetGroupInfo", { nativeGetGroupInfo(uuid, buildJid(groupJid).toByteArray()) }) { bytes ->
            val ret = NeonizeProtos.GetGroupInfoReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.groupInfo
        }

    fun getGroupInfoFromLink(uuid: String, code: String): Result<NeonizeProtos.GroupInfo> =
        protoResult("GetGroupInfoFromLink", { nativeGetGroupInfoFromLink(uuid, code) }) { bytes ->
            val ret = NeonizeProtos.GetGroupInfoReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.groupInfo
        }

    fun createGroup(uuid: String, name: String, participants: List<String>): Result<NeonizeProtos.GroupInfo> =
        protoResult("CreateGroup", {
            val req = NeonizeProtos.ReqCreateGroup.newBuilder()
                .setName(name)
                .setCreateKey(UUID.randomUUID().toString())
                .addAllParticipants(participants.map { buildJid(it) })
                .build()
                .toByteArray()
            nativeCreateGroup(uuid, req)
        }) { bytes ->
            val ret = NeonizeProtos.GetGroupInfoReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.groupInfo
        }

    fun leaveGroup(uuid: String, groupJid: String): String? =
        stringErrCall { nativeLeaveGroup(uuid, buildJid(groupJid).toByteArray()) }

    fun getGroupInviteLink(uuid: String, groupJid: String, revoke: Boolean = false): Result<String> =
        protoResult("GetGroupInviteLink", {
            nativeGetGroupInviteLink(uuid, buildJid(groupJid).toByteArray(), revoke)
        }) { bytes ->
            val ret = NeonizeProtos.GetGroupInviteLinkReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.inviteLink
        }

    fun joinGroupWithLink(uuid: String, code: String): Result<String> =
        protoResult("JoinGroupWithLink", { nativeJoinGroupWithLink(uuid, code) }) { bytes ->
            val ret = NeonizeProtos.JoinGroupWithLinkReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            jidToString(ret.jid)
        }

    fun updateGroupParticipants(
        uuid: String,
        groupJid: String,
        participants: List<String>,
        action: String, // "add" | "remove" | "promote" | "demote"
    ): Result<List<NeonizeProtos.GroupParticipant>> = protoResult("UpdateGroupParticipants", {
        val arr = NeonizeProtos.JIDArray.newBuilder()
            .addAllJIDS(participants.map { buildJid(it) })
            .build()
            .toByteArray()
        nativeUpdateGroupParticipants(uuid, buildJid(groupJid).toByteArray(), arr, action)
    }) { bytes ->
        val ret = NeonizeProtos.UpdateGroupParticipantsReturnFunction.parseFrom(bytes)
        if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
        ret.participantsList
    }

    fun setGroupName(uuid: String, groupJid: String, name: String): String? =
        stringErrCall { nativeSetGroupName(uuid, buildJid(groupJid).toByteArray(), name) }

    fun setGroupPhoto(uuid: String, groupJid: String, imageBytes: ByteArray): Result<String> =
        protoResult("SetGroupPhoto", {
            nativeSetGroupPhoto(uuid, buildJid(groupJid).toByteArray(), imageBytes)
        }) { bytes ->
            val ret = NeonizeProtos.SetGroupPhotoReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.pictureID
        }

    fun setGroupTopic(
        uuid: String,
        groupJid: String,
        previousTopicId: String = "",
        newTopicId: String = "",
        topic: String,
    ): String? = stringErrCall {
        nativeSetGroupTopic(uuid, buildJid(groupJid).toByteArray(), previousTopicId, newTopicId, topic)
    }

    fun setGroupAnnounce(uuid: String, groupJid: String, announceOnly: Boolean): String? =
        stringErrCall { nativeSetGroupAnnounce(uuid, buildJid(groupJid).toByteArray(), announceOnly) }

    fun setGroupLocked(uuid: String, groupJid: String, locked: Boolean): String? =
        stringErrCall { nativeSetGroupLocked(uuid, buildJid(groupJid).toByteArray(), locked) }

    fun setGroupJoinApprovalMode(uuid: String, groupJid: String, requireApproval: Boolean): String? =
        stringErrCall { nativeSetGroupJoinApprovalMode(uuid, buildJid(groupJid).toByteArray(), requireApproval) }

    fun setGroupMemberAddMode(uuid: String, groupJid: String, mode: String): String? =
        stringErrCall { nativeSetGroupMemberAddMode(uuid, buildJid(groupJid).toByteArray(), mode) }

    fun getSubGroups(uuid: String, communityJid: String): Result<List<NeonizeProtos.GroupLinkTarget>> =
        protoResult("GetSubGroups", { nativeGetSubGroups(uuid, buildJid(communityJid).toByteArray()) }) { bytes ->
            val ret = NeonizeProtos.GetSubGroupsReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.groupLinkTargetList
        }

    fun getLinkedGroupsParticipants(uuid: String, communityJid: String): Result<List<String>> =
        protoResult("GetLinkedGroupsParticipants", {
            nativeGetLinkedGroupsParticipants(uuid, buildJid(communityJid).toByteArray())
        }) { bytes ->
            val ret = NeonizeProtos.ReturnFunctionWithError.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.getLinkedGroupsParticipants.jidsList.map { jidToString(it) }.filter { it.isNotBlank() }
        }

    fun linkGroup(uuid: String, parentCommunityJid: String, childGroupJid: String): String? =
        stringErrCall { nativeLinkGroup(uuid, buildJid(parentCommunityJid).toByteArray(), buildJid(childGroupJid).toByteArray()) }

    fun unlinkGroup(uuid: String, parentCommunityJid: String, childGroupJid: String): String? =
        stringErrCall { nativeUnlinkGroup(uuid, buildJid(parentCommunityJid).toByteArray(), buildJid(childGroupJid).toByteArray()) }

    // ---- Channels (Newsletters) ----

    fun getSubscribedNewsletters(uuid: String): Result<List<NeonizeProtos.NewsletterMetadata>> =
        protoResult("GetSubscribedNewsletters", { nativeGetSubscribedNewsletters(uuid) }) { bytes ->
            val ret = NeonizeProtos.GetSubscribedNewslettersReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.newsletterList
        }

    fun createNewsletter(uuid: String, name: String, description: String, pictureBytes: ByteArray = ByteArray(0)): Result<NeonizeProtos.NewsletterMetadata> =
        protoResult("CreateNewsletter", {
            val params = NeonizeProtos.CreateNewsletterParams.newBuilder()
                .setName(name)
                .setDescription(description)
                .setPicture(ByteString.copyFrom(pictureBytes))
                .build()
                .toByteArray()
            nativeCreateNewsletter(uuid, params)
        }) { bytes ->
            val ret = NeonizeProtos.CreateNewsLetterReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.newsletterMetadata
        }

    fun getNewsletterInfo(uuid: String, newsletterJid: String): Result<NeonizeProtos.NewsletterMetadata> =
        protoResult("GetNewsletterInfo", { nativeGetNewsletterInfo(uuid, buildJid(newsletterJid).toByteArray()) }) { bytes ->
            val ret = NeonizeProtos.CreateNewsLetterReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.newsletterMetadata
        }

    fun getNewsletterInfoWithInvite(uuid: String, inviteKey: String): Result<NeonizeProtos.NewsletterMetadata> =
        protoResult("GetNewsletterInfoWithInvite", { nativeGetNewsletterInfoWithInvite(uuid, inviteKey) }) { bytes ->
            val ret = NeonizeProtos.CreateNewsLetterReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.newsletterMetadata
        }

    fun getNewsletterMessages(uuid: String, newsletterJid: String, count: Int = 40, beforeServerId: Int = 0): Result<List<NeonizeProtos.NewsletterMessage>> =
        protoResult("GetNewsletterMessages", {
            nativeGetNewsletterMessages(uuid, buildJid(newsletterJid).toByteArray(), count, beforeServerId)
        }) { bytes ->
            val ret = NeonizeProtos.GetNewsletterMessageUpdateReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.newsletterMessageList
        }

    fun getNewsletterMessageUpdate(uuid: String, newsletterJid: String, count: Int = 30, sinceSec: Int = 0, afterServerId: Int = 0): Result<List<NeonizeProtos.NewsletterMessage>> =
        protoResult("GetNewsletterMessageUpdate", {
            nativeGetNewsletterMessageUpdate(uuid, buildJid(newsletterJid).toByteArray(), count, sinceSec, afterServerId)
        }) { bytes ->
            val ret = NeonizeProtos.GetNewsletterMessageUpdateReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.newsletterMessageList
        }

    fun followNewsletter(uuid: String, newsletterJid: String): String? =
        stringErrCall { nativeFollowNewsletter(uuid, buildJid(newsletterJid).toByteArray()) }

    fun unfollowNewsletter(uuid: String, newsletterJid: String): String? =
        stringErrCall { nativeUnfollowNewsletter(uuid, buildJid(newsletterJid).toByteArray()) }

    fun newsletterToggleMute(uuid: String, newsletterJid: String, mute: Boolean): String? =
        stringErrCall { nativeNewsletterToggleMute(uuid, buildJid(newsletterJid).toByteArray(), mute) }

    fun newsletterSubscribeLiveUpdates(uuid: String, newsletterJid: String): Result<Long> =
        protoResult("NewsletterSubscribeLiveUpdates", {
            nativeNewsletterSubscribeLiveUpdates(uuid, buildJid(newsletterJid).toByteArray())
        }) { bytes ->
            val ret = NeonizeProtos.NewsletterSubscribeLiveUpdatesReturnFunction.parseFrom(bytes)
            if (ret.hasError() && ret.error.isNotBlank()) error(ret.error)
            ret.duration
        }

    /**
     * Note: goneonize 0.12.4 converts each byte in [serverIdsByteArray] to int server IDs;
     * kept for API parity when marking recent IDs in 0..255.
     */
    fun newsletterMarkViewed(uuid: String, newsletterJid: String, serverIds: List<Int>): String? =
        stringErrCall {
            val byteIds = serverIds.filter { it in 0..255 }.map { it.toByte() }.toByteArray()
            nativeNewsletterMarkViewed(uuid, buildJid(newsletterJid).toByteArray(), byteIds)
        }

    fun newsletterSendReaction(
        uuid: String,
        newsletterJid: String,
        messageServerId: Int,
        reaction: String,
        messageId: String = "",
    ): String? = stringErrCall {
        nativeNewsletterSendReaction(uuid, buildJid(newsletterJid).toByteArray(), messageServerId, reaction, messageId)
    }

    fun rejectCall(uuid: String, callerJid: String, callId: String): String? =
        stringErrCall { nativeRejectCall(uuid, buildJid(callerJid).toByteArray(), callId) }

    fun callPlace(uuid: String, target: String, isVideo: Boolean): String =
        if (ensureInitialized()) nativeCallPlace(uuid, target, if (isVideo) 1 else 0).orEmpty() else "{\"ok\":false}"

    fun callAnswer(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallAnswer(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callDecline(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallDecline(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callHangup(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallHangup(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callPlayAudio(uuid: String, callId: String, path: String, loop: Boolean): String =
        if (ensureInitialized()) nativeCallPlayAudio(uuid, callId, path, if (loop) 1 else 0).orEmpty() else "{\"ok\":false}"

    fun callPlayPcmStream(uuid: String, callId: String, label: String, prebufFrames: Int): String =
        if (ensureInitialized()) nativeCallPlayPCMStream(uuid, callId, label, prebufFrames).orEmpty() else "{\"ok\":false}"

    fun callPauseAudio(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallPauseAudio(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callResumeAudio(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallResumeAudio(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callStopAudio(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStopAudio(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callPlayAv(uuid: String, callId: String, h264Path: String, audioPath: String, fps: Int, loop: Boolean): String =
        if (ensureInitialized()) nativeCallPlayAV(uuid, callId, h264Path, audioPath, fps, if (loop) 1 else 0).orEmpty() else "{\"ok\":false}"

    fun callPlayAvStream(uuid: String, callId: String, label: String, fps: Int, prebufFrames: Int): String =
        if (ensureInitialized()) nativeCallPlayAVStream(uuid, callId, label, fps, prebufFrames).orEmpty() else "{\"ok\":false}"

    fun callStopVideoStream(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStopVideoStream(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callStartVideo(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStartVideo(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callAcceptVideo(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallAcceptVideo(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callStopVideo(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStopVideo(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callRecordAudio(uuid: String, callId: String, path: String): String =
        if (ensureInitialized()) nativeCallRecordAudio(uuid, callId, path).orEmpty() else "{\"ok\":false}"

    fun callRecordVideo(uuid: String, callId: String, path: String): String =
        if (ensureInitialized()) nativeCallRecordVideo(uuid, callId, path).orEmpty() else "{\"ok\":false}"

    fun callSendReaction(uuid: String, callId: String, reaction: String): String =
        if (ensureInitialized()) nativeCallSendReaction(uuid, callId, reaction).orEmpty() else "{\"ok\":false}"

    fun listActiveCallsJson(uuid: String): String =
        if (ensureInitialized()) nativeCallListActive(uuid).orEmpty() else "{}"

    fun callStartMicStream(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStartMicStream(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callStopMicStream(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStopMicStream(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callSetAudioMix(
        uuid: String,
        callId: String,
        mode: String,
        micGainPct: Int,
        mediaGainPct: Int,
        micMuted: Boolean,
    ): String = if (ensureInitialized()) {
        nativeCallSetAudioMix(uuid, callId, mode, micGainPct, mediaGainPct, if (micMuted) 1 else 0).orEmpty()
    } else {
        "{\"ok\":false}"
    }

    fun callStartRemoteAudioStream(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStartRemoteAudioStream(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callStartRemoteVideoStream(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStartRemoteVideoStream(uuid, callId).orEmpty() else "{\"ok\":false}"

    fun callStartCameraVideoStream(uuid: String, callId: String, fps: Int = 20): String =
        if (ensureInitialized()) nativeCallStartCameraVideoStream(uuid, callId, fps).orEmpty() else "{\"ok\":false}"

    fun callStopCameraVideoStream(uuid: String, callId: String): String =
        if (ensureInitialized()) nativeCallStopCameraVideoStream(uuid, callId).orEmpty() else "{\"ok\":false}"

    // ---- Native JNI callbacks invoked by wa_jni.cpp (must keep exact signatures) ----

    @Suppress("unused")
    fun onNativeQr(uuid: String, qrCode: String) {
        _nativeEvents.tryEmit(NativeEvent.QrCode(uuid, qrCode))
    }

    @Suppress("unused")
    fun onNativeLoginStatus(uuid: String, status: String) {
        _nativeEvents.tryEmit(NativeEvent.LoginStatus(uuid, status))
    }

    @Suppress("unused")
    fun onNativeEvent(uuid: String, data: ByteArray, code: Int) {
        _nativeEvents.tryEmit(NativeEvent.ProtoEvent(uuid, code, data))
    }

    @Suppress("unused")
    fun onNativeLog(data: ByteArray) {
        if (data.isEmpty()) return
        val entry = runCatching { NeonizeProtos.LogEntry.parseFrom(data) }.getOrNull()
        if (entry != null) {
            _nativeEvents.tryEmit(
                NativeEvent.LogLine(
                    level = entry.level,
                    name = entry.name,
                    message = entry.message,
                )
            )
        } else {
            val raw = data.toString(Charsets.UTF_8).trim()
            if (raw.isNotEmpty()) {
                _nativeEvents.tryEmit(NativeEvent.LogLine("INFO", "Go", raw))
            }
        }
    }

    @Suppress("unused")
    fun onNativeCallEvent(uuid: String, json: String) {
        CallBridge.dispatchCallEvent(uuid, json)
    }

    // ---- Native declarations ----

    private external fun nativeInit(bridgeObj: Any): Boolean
    private external fun nativeGetVersion(): String?
    private external fun nativeStartNeonize(
        dbPath: String,
        uuid: String,
        jidBytes: ByteArray,
        newDevice: Int,
        logLevel: String,
        subscribers: ByteArray,
        devicePropsBytes: ByteArray,
        pairPhoneBytes: ByteArray,
    ): String?
    private external fun nativeStop(uuid: String)
    private external fun nativeStopAll()
    private external fun nativeDisconnect(uuid: String)
    private external fun nativeLogout(uuid: String): String?
    private external fun nativeIsConnected(uuid: String): Boolean
    private external fun nativeIsLoggedIn(uuid: String): Boolean
    private external fun nativePairPhone(uuid: String, pairPhoneParamsBytes: ByteArray): ByteArray?
    private external fun nativeGetAllDevices(dbPath: String): String?
    private external fun nativeGetMe(uuid: String): ByteArray?
    private external fun nativeSendPresence(uuid: String, presence: String): String?
    private external fun nativeSetPassive(uuid: String, passive: Boolean): String?
    private external fun nativeSendMessage(uuid: String, jidBytes: ByteArray, messageBytes: ByteArray): ByteArray?
    private external fun nativeMarkRead(
        uuid: String,
        idsSpaceJoined: String,
        timestampSec: Int,
        chatJidBytes: ByteArray,
        senderJidBytes: ByteArray,
        receiptType: String,
    ): String?
    private external fun nativeSendChatPresence(uuid: String, jidBytes: ByteArray, state: Int, media: Int): String?
    private external fun nativeGetAllContacts(uuid: String): ByteArray?
    private external fun nativeGetJoinedGroups(uuid: String): ByteArray?
    private external fun nativeDownloadAny(uuid: String, messageBytes: ByteArray): ByteArray?
    private external fun nativeSubscribePresence(uuid: String, jidBytes: ByteArray): String?
    private external fun nativePutPinned(uuid: String, jidBytes: ByteArray, pinned: Boolean): String?
    private external fun nativePutArchived(uuid: String, jidBytes: ByteArray, archived: Boolean): String?
    private external fun nativePutMutedUntil(uuid: String, jidBytes: ByteArray, untilSeconds: Float): String?
    private external fun nativeBuildReaction(
        uuid: String,
        chatJidBytes: ByteArray,
        senderJidBytes: ByteArray,
        messageId: String,
        reaction: String,
    ): ByteArray?
    private external fun nativeIsOnWhatsApp(uuid: String, numbersSpaceSeparated: String): ByteArray?
    private external fun nativeGetProfilePicture(uuid: String, jidBytes: ByteArray, paramsBytes: ByteArray): ByteArray?
    private external fun nativeUpload(uuid: String, mediaBytes: ByteArray, mediaType: Int): ByteArray?
    private external fun nativeCallPlace(uuid: String, target: String, isVideo: Int): String?
    private external fun nativeCallAnswer(uuid: String, callId: String): String?
    private external fun nativeCallDecline(uuid: String, callId: String): String?
    private external fun nativeCallHangup(uuid: String, callId: String): String?
    private external fun nativeCallPlayAudio(uuid: String, callId: String, path: String, loop: Int): String?
    private external fun nativeCallPlayPCMStream(uuid: String, callId: String, label: String, prebufFrames: Int): String?
    private external fun nativeCallPauseAudio(uuid: String, callId: String): String?
    private external fun nativeCallResumeAudio(uuid: String, callId: String): String?
    private external fun nativeCallStopAudio(uuid: String, callId: String): String?
    private external fun nativeCallPlayAV(uuid: String, callId: String, h264Path: String, audioPath: String, fps: Int, loop: Int): String?
    private external fun nativeCallPlayAVStream(uuid: String, callId: String, label: String, fps: Int, prebufFrames: Int): String?
    private external fun nativeCallStopVideoStream(uuid: String, callId: String): String?
    private external fun nativeCallStartVideo(uuid: String, callId: String): String?
    private external fun nativeCallAcceptVideo(uuid: String, callId: String): String?
    private external fun nativeCallStopVideo(uuid: String, callId: String): String?
    private external fun nativeCallRecordAudio(uuid: String, callId: String, path: String): String?
    private external fun nativeCallRecordVideo(uuid: String, callId: String, path: String): String?
    private external fun nativeCallSendReaction(uuid: String, callId: String, reaction: String): String?
    private external fun nativeCallListActive(uuid: String): String?
    private external fun nativeCallStartMicStream(uuid: String, callId: String): String?
    private external fun nativeCallStopMicStream(uuid: String, callId: String): String?
    private external fun nativeCallSetAudioMix(
        uuid: String,
        callId: String,
        mode: String,
        micGainPct: Int,
        mediaGainPct: Int,
        micMuted: Int,
    ): String?
    private external fun nativeCallStartRemoteAudioStream(uuid: String, callId: String): String?
    private external fun nativeCallStartRemoteVideoStream(uuid: String, callId: String): String?
    private external fun nativeCallStartCameraVideoStream(uuid: String, callId: String, fps: Int): String?
    private external fun nativeCallStopCameraVideoStream(uuid: String, callId: String): String?

    private external fun nativeBuildEdit(uuid: String, chatJidBytes: ByteArray, msgId: String, newContentBytes: ByteArray): ByteArray?
    private external fun nativeBuildRevoke(uuid: String, chatJidBytes: ByteArray, senderJidBytes: ByteArray, msgId: String): ByteArray?
    private external fun nativePinMessage(uuid: String, chatJidBytes: ByteArray, senderJidBytes: ByteArray, msgId: String, seconds: Int): ByteArray?
    private external fun nativeSetDefaultDisappearingTimer(uuid: String, timerNanos: Long): String?
    private external fun nativeSetDisappearingTimer(uuid: String, jidBytes: ByteArray, timerNanos: Long, settingTsMillis: Long): String?
    private external fun nativeGetUserInfo(uuid: String, jidArrayBytes: ByteArray): ByteArray?
    private external fun nativeSetProfilePhoto(uuid: String, photoBytes: ByteArray): ByteArray?
    private external fun nativeSetPushName(uuid: String, name: String): String?
    private external fun nativeSetStatusMessage(uuid: String, msg: String, emoji: String, seconds: Int): String?
    private external fun nativeGetContactQRLink(uuid: String, revoke: Boolean): ByteArray?
    private external fun nativeResolveContactQRLink(uuid: String, code: String): ByteArray?
    private external fun nativeGetPrivacySettings(uuid: String): ByteArray?
    private external fun nativeTryFetchPrivacySettings(uuid: String, ignoreCache: Boolean): ByteArray?
    private external fun nativeSetPrivacySetting(uuid: String, name: String, value: String): ByteArray?
    private external fun nativeGetStatusPrivacy(uuid: String): ByteArray?
    private external fun nativeGetBlocklist(uuid: String, dhash: String): ByteArray?
    private external fun nativeUpdateBlocklist(uuid: String, jidBytes: ByteArray, action: String, dhash: String): ByteArray?
    private external fun nativeGetGroupInfo(uuid: String, jidBytes: ByteArray): ByteArray?
    private external fun nativeGetGroupInfoFromLink(uuid: String, code: String): ByteArray?
    private external fun nativeCreateGroup(uuid: String, reqCreateGroupBytes: ByteArray): ByteArray?
    private external fun nativeLeaveGroup(uuid: String, jidBytes: ByteArray): String?
    private external fun nativeGetGroupInviteLink(uuid: String, jidBytes: ByteArray, revoke: Boolean): ByteArray?
    private external fun nativeJoinGroupWithLink(uuid: String, code: String): ByteArray?
    private external fun nativeUpdateGroupParticipants(uuid: String, jidBytes: ByteArray, participantsJidsBytes: ByteArray, action: String): ByteArray?
    private external fun nativeSetGroupName(uuid: String, jidBytes: ByteArray, name: String): String?
    private external fun nativeSetGroupPhoto(uuid: String, jidBytes: ByteArray, photoBytes: ByteArray): ByteArray?
    private external fun nativeSetGroupTopic(uuid: String, jidBytes: ByteArray, prevId: String, newId: String, topic: String): String?
    private external fun nativeSetGroupAnnounce(uuid: String, jidBytes: ByteArray, announce: Boolean): String?
    private external fun nativeSetGroupLocked(uuid: String, jidBytes: ByteArray, locked: Boolean): String?
    private external fun nativeSetGroupJoinApprovalMode(uuid: String, jidBytes: ByteArray, mode: Boolean): String?
    private external fun nativeSetGroupMemberAddMode(uuid: String, jidBytes: ByteArray, mode: String): String?
    private external fun nativeGetSubGroups(uuid: String, jidBytes: ByteArray): ByteArray?
    private external fun nativeGetLinkedGroupsParticipants(uuid: String, jidBytes: ByteArray): ByteArray?
    private external fun nativeLinkGroup(uuid: String, parentJidBytes: ByteArray, childJidBytes: ByteArray): String?
    private external fun nativeUnlinkGroup(uuid: String, parentJidBytes: ByteArray, childJidBytes: ByteArray): String?
    private external fun nativeGetSubscribedNewsletters(uuid: String): ByteArray?
    private external fun nativeCreateNewsletter(uuid: String, paramsBytes: ByteArray): ByteArray?
    private external fun nativeGetNewsletterInfo(uuid: String, jidBytes: ByteArray): ByteArray?
    private external fun nativeGetNewsletterInfoWithInvite(uuid: String, key: String): ByteArray?
    private external fun nativeGetNewsletterMessages(uuid: String, jidBytes: ByteArray, count: Int, before: Int): ByteArray?
    private external fun nativeGetNewsletterMessageUpdate(uuid: String, jidBytes: ByteArray, count: Int, since: Int, after: Int): ByteArray?
    private external fun nativeFollowNewsletter(uuid: String, jidBytes: ByteArray): String?
    private external fun nativeUnfollowNewsletter(uuid: String, jidBytes: ByteArray): String?
    private external fun nativeNewsletterToggleMute(uuid: String, jidBytes: ByteArray, mute: Boolean): String?
    private external fun nativeNewsletterSubscribeLiveUpdates(uuid: String, jidBytes: ByteArray): ByteArray?
    private external fun nativeNewsletterMarkViewed(uuid: String, jidBytes: ByteArray, serverIdsByteArray: ByteArray): String?
    private external fun nativeNewsletterSendReaction(uuid: String, jidBytes: ByteArray, serverId: Int, reaction: String, msgId: String): String?
    private external fun nativeUploadNewsletter(uuid: String, dataBytes: ByteArray, appInfo: Int): ByteArray?
    private external fun nativeRejectCall(uuid: String, jidBytes: ByteArray, callId: String): String?

    internal fun sanitizePhoneDigits(input: String): String =
        input.filter { it.isDigit() }

    internal fun parseAllDevicesString(raw: String): List<StoredDeviceInfo> {
        if (raw.isBlank() || raw.startsWith("error:")) return emptyList()
        return raw.split("|\u0001|")
            .mapNotNull { entry ->
                val parts = entry.split(",")
                if (parts.size < 4) return@mapNotNull null
                StoredDeviceInfo(
                    jid = parts[0],
                    pushName = parts[1],
                    businessName = parts[2],
                    initialized = parts[3].toBooleanStrictOrNull() ?: false,
                )
            }
    }

    val DEFAULT_SUBSCRIBED_EVENTS = byteArrayOf(
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12,
        13, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27,
        30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42,
        46, 47, 48, 49, 51, 52, 53, 54, 56, 58, 59, 60, 61, 62, 63, 68,
    )
}
