package kt.sanatani.wapower

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.ConnectionPhase
import kt.sanatani.wapower.core.SavedFileCategory
import kt.sanatani.wapower.core.WaClientManager
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WaFileManager
import kt.sanatani.wapower.core.WaNotificationHelper
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.service.WaForegroundService
import kt.sanatani.wapower.ui.components.LocalBottomOverlayPadding
import kt.sanatani.wapower.ui.components.MainTab
import kt.sanatani.wapower.ui.components.WaAmbientBackdrop
import kt.sanatani.wapower.ui.components.WaBottomBar
import kt.sanatani.wapower.ui.components.WaGlassCard
import kt.sanatani.wapower.ui.components.WaGlassStyle
import kt.sanatani.wapower.ui.screens.ActiveCallOverlay
import kt.sanatani.wapower.ui.screens.CallsScreen
import kt.sanatani.wapower.ui.screens.ChatDetailScreen
import kt.sanatani.wapower.ui.screens.ChatsScreen
import kt.sanatani.wapower.ui.screens.ConnectScreen
import kt.sanatani.wapower.ui.screens.ContactAndGroupInfoScreen
import kt.sanatani.wapower.ui.screens.ContactsScreen
import kt.sanatani.wapower.ui.screens.InAppFileManagerDialog
import kt.sanatani.wapower.ui.screens.ProfileAndSettingsScreen
import kt.sanatani.wapower.ui.screens.ToolsScreen
import kt.sanatani.wapower.ui.screens.UpdatesScreen
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaPowerTheme
import kt.sanatani.wapower.ui.theme.WaShapes

class MainActivity : ComponentActivity() {

    private var pendingNotifChatJid by mutableStateOf<String?>(null)

    private val requestNotifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Best-effort for foreground notification visibility */ }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotifChatJid = intent.getStringExtra(WaNotificationHelper.EXTRA_OPEN_CHAT_JID)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        ensureNotificationPermission()
        pendingNotifChatJid = intent?.getStringExtra(WaNotificationHelper.EXTRA_OPEN_CHAT_JID)

        setContent {
            WaPowerTheme {
                val state by WaClientManager.state.collectAsStateWithLifecycle()
                val repo = WaClientManager.repository
                val callController = WaClientManager.callController
                val activeChats by repo.activeChats.collectAsStateWithLifecycle(initialValue = emptyList())
                val archivedChats by repo.archivedChats.collectAsStateWithLifecycle(initialValue = emptyList())
                val contacts by repo.contacts.collectAsStateWithLifecycle(initialValue = emptyList())
                val callDeck by callController.deckState.collectAsStateWithLifecycle()

                val normSelfJid = remember(state.selfJid) { normalizeJid(state.selfJid.orEmpty()) }
                val selfContact = remember(contacts, normSelfJid) {
                    if (normSelfJid.isBlank()) null else contacts.firstOrNull { normalizeJid(it.jid) == normSelfJid }
                }
                val selfDisplayName = remember(state.pushName, selfContact, state.selfJid) {
                    state.pushName?.takeIf { it.isNotBlank() }
                        ?: selfContact?.fullName?.takeIf { it.isNotBlank() }
                        ?: state.selfJid?.let { WaDisplayFormatter.formatPhoneDisplay(it) }
                        ?: ""
                }
                val selfAvatarPath = selfContact?.avatarPath.orEmpty()

                val scope = rememberCoroutineScope()
                var currentTab by rememberSaveable { mutableStateOf(MainTab.CHATS) }
                var activeChatJid by rememberSaveable { mutableStateOf<String?>(null) }
                var activeChatHighlightMsgId by rememberSaveable { mutableStateOf<String?>(null) }
                var activeChatOpenSearch by rememberSaveable { mutableStateOf(false) }
                var showChatInfoForJid by rememberSaveable { mutableStateOf<String?>(null) }
                var showProfileSettings by rememberSaveable { mutableStateOf(false) }
                var showConnectionPage by rememberSaveable { mutableStateOf(false) }
                var callMinimized by rememberSaveable { mutableStateOf(false) }
                var showFileManager by rememberSaveable { mutableStateOf(false) }
                var fileManagerContactJid by rememberSaveable { mutableStateOf<String?>(null) }

                LaunchedEffect(pendingNotifChatJid) {
                    val target = pendingNotifChatJid
                    if (!target.isNullOrBlank()) {
                        activeChatJid = target
                        activeChatHighlightMsgId = null
                        activeChatOpenSearch = false
                        currentTab = MainTab.CHATS
                        pendingNotifChatJid = null
                    }
                }
                LaunchedEffect(activeChatJid) {
                    repo.activeViewingChatJid = activeChatJid
                }

                // Auto-start foreground engine if a saved session already exists and App DND / manual Stop are OFF
                LaunchedEffect(state.storedDevices.size, state.appDndEnabled) {
                    if (state.storedDevices.isNotEmpty() &&
                        state.phase == ConnectionPhase.STOPPED &&
                        !state.appDndEnabled &&
                        !state.manuallyStopped
                    ) {
                        WaForegroundService.start(this@MainActivity, forceNewDevice = false)
                    }
                }

                val isPairedOrHasSession = state.storedDevices.isNotEmpty() ||
                    state.selfJid != null ||
                    state.phase == ConnectionPhase.CONNECTED ||
                    state.phase == ConnectionPhase.READY

                LaunchedEffect(currentTab) {
                    if (currentTab == MainTab.CALLS) {
                        callController.reconcileActiveCalls()
                    }
                }

                val incomingCall = callDeck.activeCalls.firstOrNull {
                    it.direction == "in" && it.phase !in setOf("active", "ended")
                }
                val selectedActiveCall = callDeck.activeCalls.firstOrNull {
                    it.callId == callDeck.selectedCallId
                } ?: callDeck.activeCalls.firstOrNull()
                LaunchedEffect(selectedActiveCall?.callId) {
                    callMinimized = false
                }
                val overlayCall = incomingCall ?: selectedActiveCall?.takeIf { !callMinimized }

                BackHandler(
                    enabled = (overlayCall != null && incomingCall == null) ||
                        showProfileSettings ||
                        showChatInfoForJid != null ||
                        activeChatJid != null ||
                        (showConnectionPage && isPairedOrHasSession) ||
                        currentTab != MainTab.CHATS
                ) {
                    when {
                        overlayCall != null && incomingCall == null -> callMinimized = true
                        showProfileSettings -> showProfileSettings = false
                        showChatInfoForJid != null -> showChatInfoForJid = null
                        activeChatJid != null -> {
                            activeChatJid = null
                            activeChatHighlightMsgId = null
                            activeChatOpenSearch = false
                        }
                        showConnectionPage && isPairedOrHasSession -> showConnectionPage = false
                        currentTab != MainTab.CHATS -> currentTab = MainTab.CHATS
                    }
                }

                val rootKey = when {
                    !isPairedOrHasSession || showConnectionPage -> "connect"
                    showProfileSettings -> "profile_settings"
                    showChatInfoForJid != null -> "info:${showChatInfoForJid}"
                    activeChatJid != null -> "chat:${activeChatJid}"
                    else -> "home"
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = rootKey,
                        transitionSpec = {
                            val dur = 175
                            val isDetailTarget = targetState.startsWith("chat:") || targetState.startsWith("info:") || targetState == "profile_settings"
                            val isDetailInitial = initialState.startsWith("chat:") || initialState.startsWith("info:") || initialState == "profile_settings"
                            when {
                                isDetailTarget -> {
                                    slideInHorizontally(tween(dur, easing = FastOutSlowInEasing)) { it }
                                        .togetherWith(slideOutHorizontally(tween(dur, easing = FastOutSlowInEasing)) { -it / 5 } + fadeOut(tween(dur)))
                                }
                                isDetailInitial -> {
                                    (slideInHorizontally(tween(dur, easing = FastOutSlowInEasing)) { -it / 5 } + fadeIn(tween(dur)))
                                        .togetherWith(slideOutHorizontally(tween(dur, easing = FastOutSlowInEasing)) { it })
                                }
                                else -> {
                                    fadeIn(tween(130)).togetherWith(fadeOut(tween(110)))
                                }
                            }
                        },
                        label = "rootNavigation",
                    ) { targetKey ->
                        when {
                            targetKey == "profile_settings" -> {
                                val officialPrivacy by repo.officialPrivacy.collectAsStateWithLifecycle()
                                val blockedContacts by repo.blockedContacts.collectAsStateWithLifecycle(initialValue = emptyList())
                                val allStarredMessages by repo.starredMessages.collectAsStateWithLifecycle(initialValue = emptyList())
                                ProfileAndSettingsScreen(
                                    state = state,
                                    selfContact = selfContact,
                                    officialPrivacy = officialPrivacy,
                                    blockedContacts = blockedContacts,
                                    allContacts = contacts,
                                    starredMessages = allStarredMessages,
                                    onBack = { showProfileSettings = false },
                                    onRefreshProfileAndPrivacy = { repo.refreshPrivacyAndBlocklist() },
                                    onFetchMyBio = { repo.fetchMyProfileInfo(normSelfJid) },
                                    onUpdatePushName = { name -> repo.updateMyPushName(name) },
                                    onUpdateAboutBio = { bio -> repo.updateMyAboutBio(normSelfJid, bio) },
                                    onUpdateProfilePhoto = { uri -> repo.updateMyProfilePhoto(normSelfJid, uri) },
                                    onFetchQrLink = { revoke -> repo.fetchMyContactQrLink(revoke, normSelfJid) },
                                    onUpdateOfficialPrivacy = { key, value -> repo.updateOfficialPrivacy(key, value) },
                                    onUpdateDefaultDisappearing = { secs -> repo.setDefaultDisappearingTimer(secs) },
                                    onUnblockContact = { jid -> repo.setUserBlocked(jid, false) },
                                    onUpdateGhost = { transform -> WaClientManager.updateGhost(transform) },
                                    onResyncContacts = { WaClientManager.resyncContacts() },
                                    onOpenConnectionView = {
                                        showProfileSettings = false
                                        showConnectionPage = true
                                    },
                                    onLogoutReset = {
                                        showProfileSettings = false
                                        activeChatJid = null
                                        showConnectionPage = false
                                        WaClientManager.logoutAndReset()
                                    },
                                    onOpenFileManager = {
                                        fileManagerContactJid = null
                                        showFileManager = true
                                    },
                                    onOpenStarredChatMsg = { chatJid, msgId ->
                                        showProfileSettings = false
                                        activeChatOpenSearch = false
                                        activeChatHighlightMsgId = msgId
                                        activeChatJid = chatJid
                                    },
                                    onCheckUpdates = { WaClientManager.checkLatestRelease() },
                                    onExportLogs = { uri -> WaClientManager.exportDiagnosticsLog(uri) },
                                    onClearMediaCache = { WaClientManager.clearMediaCache() },
                                )
                            }

                            targetKey == "connect" -> {
                                ConnectScreen(
                                    state = state,
                                    onStartConnect = { forceNew ->
                                        WaForegroundService.start(this@MainActivity, forceNewDevice = forceNew)
                                    },
                                    onStopConnect = {
                                        WaClientManager.stopEngine()
                                        WaForegroundService.stop(this@MainActivity)
                                    },
                                    onRequestPairCode = { phone ->
                                        WaForegroundService.start(this@MainActivity, forceNewDevice = false)
                                        WaClientManager.requestPairingCode(phone)
                                    },
                                    onLogoutReset = {
                                        activeChatJid = null
                                        WaClientManager.logoutAndReset()
                                    },
                                    onUpdateGhost = { transform ->
                                        WaClientManager.updateGhost(transform)
                                    },
                                    onResyncContacts = {
                                        WaClientManager.resyncContacts()
                                    },
                                    onImportBackup = { uri ->
                                        WaClientManager.importSessionBackup(uri)
                                    },
                                )
                            }

                            targetKey.startsWith("info:") -> {
                                val jid = targetKey.removePrefix("info:")
                                val chatRow by repo.observeChat(jid).collectAsStateWithLifecycle(initialValue = null)
                                val messages by repo.observeMessages(jid).collectAsStateWithLifecycle(initialValue = emptyList())
                                val starredMsgs by repo.observeChatStarredMessages(jid).collectAsStateWithLifecycle(initialValue = emptyList())
                                val profileHist by repo.observeProfileHistory(jid).collectAsStateWithLifecycle(initialValue = emptyList())
                                val blockedContacts by repo.blockedContacts.collectAsStateWithLifecycle(initialValue = emptyList())
                                val blockedSet = remember(blockedContacts) { blockedContacts.map { it.jid }.toSet() }

                                ContactAndGroupInfoScreen(
                                    chatJid = jid,
                                    selfJid = state.selfJid.orEmpty(),
                                    chatRow = chatRow,
                                    messages = messages,
                                    starredMessages = starredMsgs,
                                    profileHistory = profileHist,
                                    blockedJids = blockedSet,
                                    allContacts = contacts,
                                    onBack = { showChatInfoForJid = null },
                                    onOpenSearchInChat = {
                                        showChatInfoForJid = null
                                        activeChatHighlightMsgId = null
                                        activeChatOpenSearch = true
                                        activeChatJid = jid
                                    },
                                    onPlaceVoiceCall = {
                                        showChatInfoForJid = null
                                        activeChatJid = null
                                        callController.placeCall(jid, isVideo = false)
                                        currentTab = MainTab.CALLS
                                    },
                                    onPlaceVideoCall = {
                                        showChatInfoForJid = null
                                        activeChatJid = null
                                        callController.placeCall(jid, isVideo = true)
                                        currentTab = MainTab.CALLS
                                    },
                                    onMuteChatFor = { secs -> repo.setChatMutedFor(jid, secs) },
                                    onSetDisappearingTimer = { secs -> repo.setChatDisappearingTimer(jid, secs) },
                                    onToggleBlock = { block -> repo.setUserBlocked(jid, block) },
                                    onFetchUserAbout = { repo.fetchContactInfoAndRefresh(jid) },
                                    onFetchGroupInfo = {
                                        repo.fetchGroupInfoDetails(jid, state.selfJid.orEmpty(), fetchInviteLink = true)
                                    },
                                    onUpdateGroupParticipants = { members, action ->
                                        repo.updateGroupParticipants(jid, members, action)
                                    },
                                    onSetGroupName = { name -> repo.setGroupSubject(jid, name) },
                                    onSetGroupTopic = { prevId, topic -> repo.setGroupDescription(jid, prevId, topic) },
                                    onSetGroupAnnounce = { announceOnly -> repo.setGroupAnnounceOnly(jid, announceOnly) },
                                    onSetGroupLocked = { locked -> repo.setGroupEditLocked(jid, locked) },
                                    onSetGroupPhoto = { uri -> repo.updateGroupPhoto(jid, uri) },
                                    onSetGroupJoinApproval = { req -> repo.setGroupJoinApproval(jid, req) },
                                    onSetGroupMemberAddAdminOnly = { adminOnly -> repo.setGroupMemberAddMode(jid, adminOnly) },
                                    onExportChat = {
                                        val title = chatRow?.displayName ?: WaDisplayFormatter.resolveDisplayName("", jid)
                                        repo.exportChatTranscript(jid, title)
                                    },
                                    onOpenFileManager = { contactJid ->
                                        fileManagerContactJid = contactJid
                                        showFileManager = true
                                    },
                                    onLeaveGroup = {
                                        val res = repo.leaveGroupAndCleanup(jid)
                                        if (res.isSuccess) {
                                            activeChatJid = null
                                        }
                                        res
                                    },
                                    onOpenPrivateChat = { memberJid ->
                                        showChatInfoForJid = null
                                        activeChatHighlightMsgId = null
                                        activeChatOpenSearch = false
                                        scope.launch {
                                            val resolved = repo.openOrCreateQuickChat(memberJid)
                                            if (resolved.isNotBlank()) activeChatJid = resolved
                                        }
                                    },
                                    onJumpToMessage = { msgId ->
                                        showChatInfoForJid = null
                                        activeChatOpenSearch = false
                                        activeChatHighlightMsgId = msgId
                                        activeChatJid = jid
                                    },
                                )
                            }

                            targetKey.startsWith("chat:") -> {
                                val jid = targetKey.removePrefix("chat:")
                                val chatRow by repo.observeChat(jid).collectAsStateWithLifecycle(initialValue = null)
                                val messages by repo.observeMessages(jid).collectAsStateWithLifecycle(initialValue = emptyList())
                                val scheduledMsgs by repo.observeScheduledMessages(jid).collectAsStateWithLifecycle(initialValue = emptyList())
                                val powerState by WaClientManager.powerState.collectAsStateWithLifecycle()
                                val combinedChats = remember(activeChats, archivedChats) { activeChats + archivedChats }

                                ChatDetailScreen(
                                    chatJid = jid,
                                    chatRow = chatRow,
                                    messages = messages,
                                    allChats = combinedChats,
                                    contacts = contacts,
                                    scheduledMessages = scheduledMsgs,
                                    ghostConfig = state.ghostConfig,
                                    blueTickAfterReply = jid in powerState.blueTickAfterReplyJids,
                                    chatGhostReadAlways = jid in powerState.chatGhostReadAlwaysJids,
                                    initialHighlightMsgId = activeChatHighlightMsgId,
                                    initialSearchOpen = activeChatOpenSearch,
                                    onClearHighlight = {
                                        activeChatHighlightMsgId = null
                                        activeChatOpenSearch = false
                                    },
                                    onOpenInfo = { showChatInfoForJid = jid },
                                    onBack = {
                                        activeChatJid = null
                                        activeChatHighlightMsgId = null
                                        activeChatOpenSearch = false
                                    },
                                    onSendText = { text, quotedId ->
                                        repo.sendTextMessage(jid, text, quotedId)
                                    },
                                    onEditMessage = { msgId, newText ->
                                        repo.editOutgoingMessage(jid, msgId, newText)
                                    },
                                    onDeleteForMe = { ids ->
                                        repo.deleteMessagesForMe(ids)
                                    },
                                    onDeleteForEveryone = { msgId, senderJid ->
                                        repo.revokeMessageForEveryone(jid, senderJid, msgId)
                                    },
                                    onForwardMessages = { targets, msgs, hideTag ->
                                        repo.forwardMessages(targets, msgs, hideTag)
                                    },
                                    onToggleStar = { msgId, starred ->
                                        repo.toggleStarMessage(msgId, starred)
                                    },
                                    onScheduleMessage = { body, quotedId, sendAtSec ->
                                        repo.scheduleSilentMessage(jid, body, quotedId, sendAtSec)
                                    },
                                    onCancelSchedule = { schedId ->
                                        repo.cancelScheduledMessage(schedId)
                                    },
                                    onToggleBlueTickAfterReply = { enabled ->
                                        WaClientManager.setBlueTickAfterReply(jid, enabled)
                                    },
                                    onToggleChatGhostAlways = { enabled ->
                                        WaClientManager.setChatGhostReadAlways(jid, enabled)
                                    },
                                    onSendMedia = { uri, mime, name, caption, hdQuality ->
                                        repo.sendMediaAttachment(jid, uri, mime, name, caption, hdQuality)
                                    },
                                    onSendVoiceNote = { file, mime, durationSec, waveform, quotedId ->
                                        repo.sendVoiceNote(jid, file, mime, durationSec, waveform, quotedId)
                                    },
                                    onSendContact = { contactName, phoneOrJid ->
                                        repo.sendContactCard(jid, contactName, phoneOrJid)
                                    },
                                    onSendPoll = { q, opts, multi ->
                                        repo.sendPollMessage(jid, q, opts, multi)
                                    },
                                    onSendLocation = { lat, lng, name, addr ->
                                        repo.sendLocationMessage(jid, lat, lng, name, addr)
                                    },
                                    onPinMessage = { msgId, senderId, secs, preview, senderLabel ->
                                        repo.pinChatMessage(jid, senderId, msgId, secs, preview, senderLabel)
                                    },
                                    onDownloadMedia = { msgId ->
                                        repo.downloadMessageMedia(msgId)
                                    },
                                    onSendReaction = { msgId, senderJid, emoji ->
                                        repo.sendReaction(jid, msgId, senderJid, emoji)
                                    },
                                    onMarkReadManual = {
                                        scope.launch { repo.markChatRead(jid, force = true) }
                                    },
                                    onMarkReadAuto = {
                                        scope.launch { repo.markChatRead(jid, force = false) }
                                    },
                                    onSubscribePresence = {
                                        repo.subscribeChatPresence(jid)
                                    },
                                    onTypingChanged = { composing ->
                                        repo.sendTypingIfAllowed(jid, composing)
                                    },
                                    onPlaceVoiceCall = {
                                        callController.placeCall(jid, isVideo = false)
                                        activeChatJid = null
                                        currentTab = MainTab.CALLS
                                    },
                                    onPlaceVideoCall = {
                                        callController.placeCall(jid, isVideo = true)
                                        activeChatJid = null
                                        currentTab = MainTab.CALLS
                                    },
                                    onQuickYtCall = { query ->
                                        callController.placeCall(jid, isVideo = false, autoPlayQuery = query, autoPlayVideo = false)
                                        activeChatJid = null
                                        currentTab = MainTab.CALLS
                                    },
                                )
                            }

                            else -> {
                                val tabStateHolder = rememberSaveableStateHolder()
                                val layoutDir = LocalLayoutDirection.current

                                WaAmbientBackdrop {
                                    Scaffold(
                                        containerColor = Color.Transparent,
                                        contentWindowInsets = WindowInsets.safeDrawing,
                                        bottomBar = {
                                            WaBottomBar(
                                                currentTab = currentTab,
                                                onSelectTab = { currentTab = it },
                                            )
                                        },
                                    ) { innerPadding ->
                                        CompositionLocalProvider(
                                            LocalBottomOverlayPadding provides innerPadding.calculateBottomPadding()
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(
                                                        top = innerPadding.calculateTopPadding(),
                                                        start = innerPadding.calculateStartPadding(layoutDir),
                                                        end = innerPadding.calculateEndPadding(layoutDir),
                                                    )
                                                    .imePadding(),
                                            ) {
                                                tabStateHolder.SaveableStateProvider(currentTab) {
                                            when (currentTab) {
                                                MainTab.CHATS -> {
                                                    val statusMessages by repo.statusMessages.collectAsStateWithLifecycle(initialValue = emptyList())
                                                    val powerState by WaClientManager.powerState.collectAsStateWithLifecycle()
                                                    ChatsScreen(
                                                        activeChats = activeChats,
                                                        archivedChats = archivedChats,
                                                        statusMessages = statusMessages,
                                                    contacts = contacts,
                                                    syncState = state.syncState,
                                                    appDndEnabled = state.appDndEnabled,
                                                    selfJid = normSelfJid,
                                                    selfName = selfDisplayName,
                                                    selfAvatar = selfAvatarPath,
                                                    hiddenChatJids = powerState.hiddenChatJids,
                                                    vaultPinHash = powerState.vaultPinHash,
                                                    onOpenProfileSettings = { showProfileSettings = true },
                                                    onOpenFileManager = {
                                                        fileManagerContactJid = null
                                                        showFileManager = true
                                                    },
                                                    onResolveQrLink = { code -> repo.resolveAndOpenQrContact(code) },
                                                    onToggleAppDnd = { enabled -> WaClientManager.setAppDnd(enabled) },
                                                    onToggleHideChat = { jid, hidden -> WaClientManager.setChatHidden(jid, hidden) },
                                                    onSetVaultPin = { pin -> WaClientManager.setVaultPin(pin) },
                                                    onOpenChat = { jid ->
                                                        activeChatHighlightMsgId = null
                                                        activeChatOpenSearch = false
                                                        activeChatJid = jid
                                                    },
                                                    onOpenChatAtMessage = { jid, msgId ->
                                                        activeChatOpenSearch = false
                                                        activeChatHighlightMsgId = msgId
                                                        activeChatJid = jid
                                                    },
                                                    onSearchMessagesGlobal = { q -> repo.searchMessagesGlobal(q) },
                                                    onOpenQuickChat = { target ->
                                                        scope.launch {
                                                            val jid = repo.openOrCreateQuickChat(target)
                                                            if (jid.isNotBlank()) {
                                                                activeChatHighlightMsgId = null
                                                                activeChatOpenSearch = false
                                                                activeChatJid = jid
                                                            }
                                                        }
                                                    },
                                                    onQuickDialCall = { target, isVideo ->
                                                        callController.placeCall(target, isVideo)
                                                        currentTab = MainTab.CALLS
                                                    },
                                                    onCreateGroup = { grpName, memberJids ->
                                                        repo.createNewGroup(grpName, memberJids)
                                                    },
                                                    onDownloadStatusMedia = { msgId -> repo.downloadStatusMedia(msgId) },
                                                    onTogglePin = { jid, pin ->
                                                        scope.launch { repo.setChatPinned(jid, pin) }
                                                    },
                                                    onToggleArchive = { jid, arch ->
                                                        scope.launch { repo.setChatArchived(jid, arch) }
                                                    },
                                                    onToggleMute = { jid, mute ->
                                                        scope.launch { repo.setChatMuted(jid, mute) }
                                                    },
                                                    onMuteChatFor = { jid, secs ->
                                                        scope.launch { repo.setChatMutedFor(jid, secs) }
                                                    },
                                                    onMarkRead = { jid ->
                                                        scope.launch { repo.markChatRead(jid, force = true) }
                                                    },
                                                    onMarkUnread = { jid ->
                                                        scope.launch { repo.markChatUnread(jid) }
                                                    },
                                                    onDeleteChat = { jid ->
                                                        scope.launch { repo.deleteChatLocal(jid) }
                                                    },
                                                        onRequestAvatar = { jid ->
                                                            repo.fetchProfileAvatarIfNeeded(jid)
                                                        },
                                                    )
                                                }

                                                MainTab.UPDATES -> {
                                                    val statusMessages by repo.statusMessages.collectAsStateWithLifecycle(initialValue = emptyList())
                                                    val newsletters by repo.newsletters.collectAsStateWithLifecycle(initialValue = emptyList())
                                                    val communities by repo.communities.collectAsStateWithLifecycle(initialValue = emptyList())
                                                    UpdatesScreen(
                                                    selfJid = normSelfJid,
                                                    selfName = selfDisplayName,
                                                    selfAvatar = selfAvatarPath,
                                                    statusMessages = statusMessages,
                                                    contacts = contacts,
                                                    newsletters = newsletters,
                                                    communities = communities,
                                                    observeChannelMessages = { jid -> repo.observeNewsletterMessages(jid) },
                                                    observeCommunitySubGroups = { jid -> repo.observeSubGroups(jid) },
                                                    onOpenProfileSettings = { showProfileSettings = true },
                                                    onPostTextStatus = { text, bg, font -> repo.sendTextStatus(text, bg, font) },
                                                    onPostMediaStatus = { uri, mime, name, cap -> repo.sendMediaStatus(uri, mime, name, cap) },
                                                    onDownloadStatusMedia = { msgId -> repo.downloadStatusMedia(msgId) },
                                                    onSyncChannels = { repo.syncNewsletters() },
                                                    onFetchChannelMessages = { jid -> repo.fetchChannelMessages(jid) },
                                                    onFollowChannel = { inp -> repo.followChannelByInviteOrJid(inp) },
                                                    onCreateChannel = { name, desc -> repo.createChannel(name, desc) },
                                                    onToggleChannelMute = { jid, mute -> repo.toggleChannelMute(jid, mute) },
                                                    onUnfollowChannel = { jid -> repo.unfollowChannel(jid) },
                                                    onReactChannelPost = { jid, sid, emoji, mid -> repo.reactToChannelPost(jid, sid, emoji, mid) },
                                                    onRefreshCommunitySubGroups = { cid -> repo.refreshCommunitySubGroups(cid) },
                                                    onOpenGroupChat = { gid ->
                                                        activeChatHighlightMsgId = null
                                                        activeChatOpenSearch = false
                                                        activeChatJid = gid
                                                    },
                                                )
                                                }

                                                MainTab.CONTACTS -> ContactsScreen(
                                                    contacts = contacts,
                                                    selfName = selfDisplayName,
                                                    selfAvatar = selfAvatarPath,
                                                    onOpenProfileSettings = { showProfileSettings = true },
                                                    onResync = { WaClientManager.resyncContacts() },
                                                    onCheckOnWhatsApp = { phone -> repo.checkOnWhatsApp(phone) },
                                                    onOpenChat = { jid -> activeChatJid = jid },
                                                    onPlaceCall = { jid, isVideo ->
                                                        callController.placeCall(jid, isVideo)
                                                        currentTab = MainTab.CALLS
                                                    },
                                                )

                                                MainTab.CALLS -> {
                                                    val callHistory by callController.callHistory.collectAsStateWithLifecycle(initialValue = emptyList())
                                                    CallsScreen(
                                                    deck = callDeck,
                                                    callHistory = callHistory,
                                                    contacts = contacts,
                                                    selfName = selfDisplayName,
                                                    selfAvatar = selfAvatarPath,
                                                    onOpenProfileSettings = { showProfileSettings = true },
                                                    onOpenActiveCallOverlay = { callMinimized = false },
                                                    onPlaceCall = { target, isVideo -> callController.placeCall(target, isVideo) },
                                                    onAnswerCall = { cid -> callController.answerCall(cid) },
                                                    onAnswerWithMusic = { cid ->
                                                        val q = callDeck.queue.firstOrNull()?.queryOrUrl ?: "lofi hip hop beats"
                                                        callController.answerCall(cid, withAutoMusicQuery = q)
                                                    },
                                                    onDeclineCall = { cid -> callController.declineCall(cid) },
                                                    onHangupCall = { cid -> callController.hangupCall(cid) },
                                                    onPauseAudio = { cid -> callController.pauseAudio(cid) },
                                                    onResumeAudio = { cid -> callController.resumeAudio(cid) },
                                                    onStopMedia = { cid -> callController.stopMedia(cid) },
                                                    onSkipNext = { cid -> callController.skipNext(cid) },
                                                    onSearchYouTube = { q -> callController.searchYouTube(q) },
                                                    onStreamYtAudio = { cid, q -> callController.streamYouTubeAudio(cid, q) },
                                                    onStreamYtVideo = { cid, q -> callController.streamYouTubeVideo(cid, q) },
                                                    onEnqueueYt = { url, title, asVid -> callController.enqueueTrack(url, title, asVid) },
                                                    onRemoveQueued = { uid -> callController.removeQueuedTrack(uid) },
                                                    onPlayLocalMedia = { cid, uri, mime, name -> callController.playLocalMediaFile(cid, uri, mime, name) },
                                                    onSetBufferProfile = { callController.setBufferProfile(it) },
                                                    onSetVideoQuality = { callController.setVideoQuality(it) },
                                                    onSetLoopTrack = { callController.setLoopTrack(it) },
                                                    onToggleRecordAudio = { cid -> callController.toggleRecordAudio(cid) },
                                                    onToggleRecordVideo = { cid -> callController.toggleRecordVideo(cid) },
                                                    onSendCallReaction = { cid, emoji -> callController.sendCallReaction(cid, emoji) },
                                                    onToggleVideoInCall = { cid -> callController.toggleVideoInCall(cid) },
                                                    onSetMixMode = { cid, m -> callController.setAudioMixMode(cid, m) },
                                                    onSetMicGain = { cid, pct -> callController.setMicGain(cid, pct) },
                                                    onSetMediaGain = { cid, pct -> callController.setMediaGain(cid, pct) },
                                                    onToggleMute = { cid -> callController.toggleMicMute(cid) },
                                                    onToggleSpeaker = { callController.toggleSpeakerphone() },
                                                    onFlipCamera = { cid -> callController.flipCamera(cid) },
                                                )
                                                }

                                                MainTab.TOOLS -> {
                                                    val powerState by WaClientManager.powerState.collectAsStateWithLifecycle()
                                                    val antiDeleteCount by repo.antiDeleteHandler.interceptedCount.collectAsStateWithLifecycle()
                                                    val antiViewOnceCount by repo.antiViewOnceHandler.savedCount.collectAsStateWithLifecycle()
                                                    val reminders by repo.reminderFeature.reminders.collectAsStateWithLifecycle()
                                                    ToolsScreen(
                                                    powerState = powerState,
                                                    antiDeleteCount = antiDeleteCount,
                                                    antiViewOnceCount = antiViewOnceCount,
                                                    reminders = reminders,
                                                    selfName = selfDisplayName,
                                                    selfAvatar = selfAvatarPath,
                                                    onOpenProfileSettings = { showProfileSettings = true },
                                                    onOpenFileManager = {
                                                        fileManagerContactJid = null
                                                        showFileManager = true
                                                    },
                                                    onCancelReminder = { id -> repo.reminderFeature.cancel(id) },
                                                    onUpdateAnti = { WaClientManager.updateAnti(it) },
                                                    onUpdateAi = { WaClientManager.updateAi(it) },
                                                    onUpdateCallGuard = { WaClientManager.updateCallGuard(it) },
                                                    onUpdateResponder = { WaClientManager.updateResponder(it) },
                                                    onTestAi = { prompt -> WaClientManager.testAiPrompt(prompt) },
                                                    onExportBackup = { uri -> WaClientManager.exportSessionBackup(uri) },
                                                    onImportBackup = { uri -> WaClientManager.importSessionBackup(uri) },
                                                )
                                                }
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        }
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedActiveCall != null && callMinimized && incomingCall == null,
                        enter = slideInVertically(tween(220)) { -it } + fadeIn(tween(200)),
                        exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(160)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                    ) {
                        selectedActiveCall?.let { call ->
                            WaGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { callMinimized = false },
                                style = WaGlassStyle.GOLD,
                                accentGlow = true,
                                shape = RoundedCornerShape(WaShapes.ButtonRadius),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = if (call.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                            contentDescription = null,
                                            tint = WaColors.Primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Tap to return to call • ${call.peerDisplay.ifBlank { call.peer }}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = WaColors.PrimaryLight,
                                            maxLines = 1,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInFull,
                                        contentDescription = "Expand call",
                                        tint = WaColors.Primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = overlayCall != null,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 6 },
                        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 6 },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        overlayCall?.let { call ->
                            val peerContact = remember(contacts, call.peer) {
                                val norm = normalizeJid(call.peer)
                                contacts.firstOrNull { normalizeJid(it.jid) == norm }
                            }
                            val resolvedPeerName = WaDisplayFormatter.resolveDisplayName(
                                peerContact?.fullName ?: peerContact?.pushName ?: call.peerDisplay,
                                call.peer,
                            )
                            ActiveCallOverlay(
                                call = call,
                                deck = callDeck,
                                resolvedName = resolvedPeerName,
                                resolvedAvatar = peerContact?.avatarPath.orEmpty(),
                                onMinimize = { callMinimized = true },
                                onAnswer = { callController.answerCall(call.callId) },
                                onAnswerWithMusic = {
                                    val q = callDeck.queue.firstOrNull()?.queryOrUrl ?: "lofi hip hop beats"
                                    callController.answerCall(call.callId, withAutoMusicQuery = q)
                                },
                                onDecline = { callController.declineCall(call.callId) },
                                onHangup = { callController.hangupCall(call.callId) },
                                onToggleMute = { callController.toggleMicMute(call.callId) },
                                onToggleSpeaker = { callController.toggleSpeakerphone() },
                                onToggleCamera = { callController.toggleCameraInCall(call.callId) },
                                onFlipCamera = { callController.flipCamera(call.callId) },
                                onSetMixMode = { mode -> callController.setAudioMixMode(call.callId, mode) },
                                onSetMicGain = { pct -> callController.setMicGain(call.callId, pct) },
                                onSetMediaGain = { pct -> callController.setMediaGain(call.callId, pct) },
                                onStopMedia = { callController.stopMedia(call.callId) },
                                onAttachRemoteSurface = { surface -> callController.attachRemoteVideoSurface(surface) },
                                onDetachRemoteSurface = { callController.detachRemoteVideoSurface() },
                                onAttachCameraPreview = { surface -> callController.attachCameraPreviewSurface(surface) },
                            )
                        }
                    }

                    if (showFileManager) {
                        InAppFileManagerDialog(
                            initialCategory = SavedFileCategory.ALL,
                            initialContactJid = fileManagerContactJid,
                            onLoadFiles = {
                                WaFileManager.scanAllSavedFiles(
                                    context = this@MainActivity,
                                    db = repo.db,
                                    contacts = contacts,
                                    chats = activeChats + archivedChats,
                                )
                            },
                            onDeleteFile = { entry ->
                                WaFileManager.deleteFileEntry(repo.db, entry)
                            },
                            onDismiss = { showFileManager = false },
                        )
                    }
                }
            }
        }
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
