package kt.sanatani.wapower.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.ChatSearchHelper
import kt.sanatani.wapower.core.GhostConfig
import kt.sanatani.wapower.core.LinkPreviewData
import kt.sanatani.wapower.core.LinkPreviewFetcher
import kt.sanatani.wapower.core.MediaAttachmentHelper
import kt.sanatani.wapower.core.VoiceNotePlayerController
import kt.sanatani.wapower.core.VoiceNoteRecorder
import kt.sanatani.wapower.core.VoiceNoteWaveformHelper
import kt.sanatani.wapower.core.VoicePlaybackState
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WaDraftStore
import kt.sanatani.wapower.core.WaLocationHelper
import kt.sanatani.wapower.core.WaPinnedMessageStore
import kt.sanatani.wapower.core.WaPollHelper
import kt.sanatani.wapower.core.WaUxPolishHelper
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.ScheduledMessageEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.WaAmbientBackdrop
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaGlassStyle
import kt.sanatani.wapower.ui.components.WaMarkdown
import kt.sanatani.wapower.ui.components.dayBucketKey
import kt.sanatani.wapower.ui.components.formatDateDividerLabel
import kt.sanatani.wapower.ui.components.formatMessageTime
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.components.waGlass
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

private val COMPOSER_QUICK_EMOJIS = listOf("😀", "😂", "❤️", "👍", "🔥", "🙏", "🥳", "😍", "🤝", "⚡")

private enum class RecordingUiState {
    IDLE,
    HOLDING,
    LOCKED,
}

@Composable
fun ChatDetailScreen(
    chatJid: String,
    chatRow: ChatListRow?,
    messages: List<MessageEntity>,
    allChats: List<ChatListRow> = emptyList(),
    contacts: List<ContactEntity> = emptyList(),
    scheduledMessages: List<ScheduledMessageEntity> = emptyList(),
    ghostConfig: GhostConfig,
    blueTickAfterReply: Boolean = false,
    chatGhostReadAlways: Boolean = false,
    initialHighlightMsgId: String? = null,
    initialSearchOpen: Boolean = false,
    onClearHighlight: () -> Unit = {},
    onOpenInfo: () -> Unit = {},
    onBack: () -> Unit,
    onSendText: suspend (String, String) -> Unit,
    onEditMessage: suspend (String, String) -> Result<Unit> = { _, _ -> Result.failure(IllegalStateException("Unavailable")) },
    onDeleteForMe: suspend (List<String>) -> Unit = {},
    onDeleteForEveryone: suspend (String, String) -> Result<Unit> = { _, _ -> Result.failure(IllegalStateException("Unavailable")) },
    onForwardMessages: suspend (List<String>, List<MessageEntity>, Boolean) -> Result<Int> = { _, _, _ -> Result.failure(IllegalStateException("Unavailable")) },
    onToggleStar: suspend (String, Boolean) -> Unit = { _, _ -> },
    onScheduleMessage: suspend (String, String, Long) -> String = { _, _, _ -> "" },
    onCancelSchedule: suspend (String) -> Unit = {},
    onToggleBlueTickAfterReply: (Boolean) -> Unit = {},
    onToggleChatGhostAlways: (Boolean) -> Unit = {},
    onSendMedia: suspend (Uri, String, String, String, Boolean) -> Result<String>,
    onSendVoiceNote: suspend (File, String, Int, ByteArray, String) -> Result<String> = { _, _, _, _, _ ->
        Result.failure(IllegalStateException("Voice notes unavailable"))
    },
    onSendContact: suspend (String, String) -> Result<String> = { _, _ ->
        Result.failure(IllegalStateException("Contact share unavailable"))
    },
    onSendPoll: suspend (String, List<String>, Boolean) -> Result<String> = { _, _, _ ->
        Result.failure(IllegalStateException("Polls unavailable"))
    },
    onSendLocation: suspend (Double, Double, String, String) -> Result<String> = { _, _, _, _ ->
        Result.failure(IllegalStateException("Location unavailable"))
    },
    onPinMessage: suspend (String, String, Int, String, String) -> Result<Unit> = { _, _, _, _, _ ->
        Result.failure(IllegalStateException("Pin unavailable"))
    },
    onDownloadMedia: suspend (String) -> Result<String>,
    onSendReaction: suspend (String, String, String) -> Unit,
    onMarkReadManual: () -> Unit,
    onMarkReadAuto: () -> Unit,
    onSubscribePresence: () -> Unit,
    onTypingChanged: (Boolean) -> Unit,
    onPlaceVoiceCall: () -> Unit = {},
    onPlaceVideoCall: () -> Unit = {},
    onQuickYtCall: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputText by remember(chatJid) { mutableStateOf(WaDraftStore.getDraft(chatJid)) }
    var flashHighlightId by remember(chatJid) { mutableStateOf<String?>(null) }
    var replyTo by remember { mutableStateOf<MessageEntity?>(null) }
    var editingMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var selectedMsgIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedMsgForSheet by remember { mutableStateOf<MessageEntity?>(null) }
    var capturedHistoryMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var inspectorMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var pendingForwardMsgs by remember { mutableStateOf<List<MessageEntity>>(emptyList()) }
    var pendingDeleteMsgs by remember { mutableStateOf<List<MessageEntity>>(emptyList()) }
    var mediaViewerMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var showStealthSheet by remember { mutableStateOf(false) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var showYtCallDialog by remember { mutableStateOf(false) }
    var ytCallQuery by remember { mutableStateOf("") }
    var downloadingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var uploadingMedia by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showContactShareSheet by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var stagedAttachment by remember { mutableStateOf<StagedAttachment?>(null) }
    val pinnedMap by WaPinnedMessageStore.pinned.collectAsState()
    val pinnedInfo = pinnedMap[normalizeJid(chatJid)]?.takeIf {
        it.expiresAtSec > (System.currentTimeMillis() / 1000L)
    }
    var pendingCameraOutput by remember { mutableStateOf<Pair<Uri, File>?>(null) }

    var inChatSearchOpen by rememberSaveable(chatJid) { mutableStateOf(initialSearchOpen) }
    var inChatSearchQuery by rememberSaveable(chatJid) { mutableStateOf("") }
    var searchMatchPos by remember { mutableIntStateOf(0) }
    var showHeaderMenu by remember { mutableStateOf(false) }

    LaunchedEffect(initialSearchOpen) {
        if (initialSearchOpen) inChatSearchOpen = true
    }

    var recordingState by remember { mutableStateOf(RecordingUiState.IDLE) }
    var recordDragX by remember { mutableFloatStateOf(0f) }
    var recordDragY by remember { mutableFloatStateOf(0f) }

    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember(context) { VoiceNotePlayerController(context) }
    val voiceElapsedSec by voiceRecorder.elapsedSec.collectAsState()
    val voicePaused by voiceRecorder.isPaused.collectAsState()
    val voiceLiveAmp by voiceRecorder.liveAmplitude.collectAsState()
    val voicePlayback by voicePlayer.state.collectAsState()

    DisposableEffect(chatJid) {
        onDispose {
            voiceRecorder.cancel()
            voicePlayer.release()
        }
    }

    val contactsByJid = remember(contacts) { contacts.associateBy { normalizeJid(it.jid) } }
    val messagesById = remember(messages) { messages.associateBy { it.id } }
    val reversedMessages = remember(messages) { messages.asReversed() }
    val matchedSearchIds = remember(messages, inChatSearchQuery) {
        ChatSearchHelper.findMatchingMessageIds(messages, inChatSearchQuery)
    }
    LaunchedEffect(matchedSearchIds) {
        searchMatchPos = 0
    }
    val activeHighlightId = when {
        flashHighlightId != null -> flashHighlightId
        inChatSearchOpen && matchedSearchIds.isNotEmpty() -> {
            matchedSearchIds[searchMatchPos.coerceIn(0, matchedSearchIds.lastIndex)]
        }
        else -> initialHighlightMsgId
    }
    LaunchedEffect(flashHighlightId) {
        if (flashHighlightId != null) {
            delay(1600L)
            flashHighlightId = null
        }
    }
    LaunchedEffect(activeHighlightId, reversedMessages) {
        val targetId = activeHighlightId ?: return@LaunchedEffect
        val idx = reversedMessages.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            listState.animateScrollToItem(idx)
        }
    }
    BackHandler(
        enabled = selectedMsgIds.isNotEmpty() || inChatSearchOpen || showEmojiBar || replyTo != null || editingMsg != null
    ) {
        when {
            selectedMsgIds.isNotEmpty() -> selectedMsgIds = emptySet()
            inChatSearchOpen -> {
                inChatSearchOpen = false
                inChatSearchQuery = ""
                onClearHighlight()
            }
            showEmojiBar -> showEmojiBar = false
            replyTo != null -> replyTo = null
            editingMsg != null -> {
                editingMsg = null
                inputText = WaDraftStore.getDraft(chatJid)
            }
        }
    }
    val galleryMessages = remember(messages) {
        messages.filter { m ->
            (m.msgType == "image" || m.msgType == "video" || m.msgType == "sticker") &&
                m.mediaPath.isNotBlank() &&
                File(m.mediaPath).exists()
        }
    }
    val pendingScheduled = remember(scheduledMessages) { scheduledMessages.filter { it.status == "pending" } }
    val showScrollDownFab by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }

    LaunchedEffect(chatJid) {
        onSubscribePresence()
        if (!ghostConfig.ghostRead && !blueTickAfterReply && !chatGhostReadAlways) {
            onMarkReadAuto()
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val fileName = resolveFileName(context, uri)
            stagedAttachment = StagedAttachment(uri, mime, fileName)
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val fileName = resolveFileName(context, uri)
            stagedAttachment = StagedAttachment(uri, mime, fileName)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "audio/mpeg"
            val fileName = resolveFileName(context, uri)
            stagedAttachment = StagedAttachment(uri, mime, fileName)
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val captured = pendingCameraOutput
        pendingCameraOutput = null
        if (ok && captured != null && captured.second.exists() && captured.second.length() > 0L) {
            stagedAttachment = StagedAttachment(captured.first, "image/jpeg", captured.second.name)
        } else {
            captured?.second?.delete()
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val pair = MediaAttachmentHelper.createTempCameraUri(context)
            pendingCameraOutput = pair
            cameraCaptureLauncher.launch(pair.first)
        } else {
            statusNotice = "Camera permission required to take photos"
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            statusNotice = "Microphone ready — hold mic button to record"
        } else {
            statusNotice = "Microphone permission required for voice notes"
        }
    }

    fun finishAndSendVoiceNote() {
        recordingState = RecordingUiState.IDLE
        recordDragX = 0f
        recordDragY = 0f
        voiceRecorder.stopAndBuild().onSuccess { note ->
            val qid = replyTo?.id.orEmpty()
            replyTo = null
            scope.launch {
                uploadingMedia = true
                statusNotice = null
                onSendVoiceNote(note.file, note.mimeType, note.durationSec, note.waveform, qid)
                    .onFailure { err -> statusNotice = err.message ?: "Voice note failed" }
                uploadingMedia = false
            }
        }.onFailure { err ->
            statusNotice = if (err.message?.contains("short", ignoreCase = true) == true) {
                "Hold mic longer to record voice note"
            } else {
                err.message ?: "Voice note failed"
            }
        }
    }

    val title = chatRow?.displayName ?: WaDisplayFormatter.resolveDisplayName("", chatJid)
    val unreadCount = chatRow?.chat?.unreadCount ?: 0

    fun resolvePersonName(senderJidRaw: String, fallback: String = title): String {
        val clean = normalizeJid(senderJidRaw)
        if (clean.isBlank()) return fallback
        val ct = contactsByJid[clean]
        return WaDisplayFormatter.resolveDisplayName(
            rawName = "",
            jid = clean,
            contactFullName = ct?.fullName,
            contactPushName = ct?.pushName,
            contactPhone = ct?.phone,
        )
    }

    val groupMembersLabel = remember(chatJid, messages, contactsByJid) {
        if (!chatJid.endsWith("@g.us")) {
            ""
        } else {
            WaUxPolishHelper.groupMembersSubtitle(messages, { resolvePersonName(it, "") })
        }
    }
    val subtitle = when {
        chatRow?.isRecordingAudio == true -> "Recording audio..."
        chatRow?.isTyping == true -> "Typing..."
        chatRow?.isOnline == true -> "Online"
        (chatRow?.lastSeenTs ?: 0L) > 0L -> "Last seen ${formatShortTime(chatRow!!.lastSeenTs)}"
        chatJid.endsWith("@g.us") -> groupMembersLabel
        else -> WaDisplayFormatter.formatPhoneDisplay(chatJid)
    }

    WaAmbientBackdrop(warmAlpha = 0.08f, coolAlpha = 0.05f) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(WaColors.GlassChromeTop, WaColors.GlassChromeBottom.copy(alpha = 0.88f)))
                    )
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    ),
            ) {
                if (selectedMsgIds.isNotEmpty()) {
                    val chosenMsgs = remember(selectedMsgIds, messagesById) {
                        selectedMsgIds.mapNotNull { messagesById[it] }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(
                                onClick = { selectedMsgIds = emptySet() },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = WaColors.TextPrimary)
                            }
                            Text(
                                text = "${selectedMsgIds.size} selected",
                                style = MaterialTheme.typography.titleMedium,
                                color = WaColors.Primary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        val allStarred = chosenMsgs.all { it.isStarred }
                                        chosenMsgs.forEach { onToggleStar(it.id, !allStarred) }
                                        selectedMsgIds = emptySet()
                                    }
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = "Star selected", tint = WaColors.Primary)
                            }
                            IconButton(
                                onClick = {
                                    val joined = chosenMsgs.sortedBy { it.ts }
                                        .joinToString("\n") { it.originalBody.ifBlank { it.body } }
                                    clipboard.setText(AnnotatedString(joined))
                                    selectedMsgIds = emptySet()
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy selected", tint = WaColors.TextPrimary)
                            }
                            IconButton(
                                onClick = {
                                    pendingForwardMsgs = chosenMsgs
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Forward, contentDescription = "Forward selected", tint = WaColors.TextPrimary)
                            }
                            IconButton(
                                onClick = {
                                    pendingDeleteMsgs = chosenMsgs
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected", tint = WaColors.Danger)
                            }
                        }
                    }
                } else if (inChatSearchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = {
                                inChatSearchOpen = false
                                inChatSearchQuery = ""
                                onClearHighlight()
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search", tint = WaColors.TextPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(WaColors.InputBackground, RoundedCornerShape(WaShapes.PillRadius))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (inChatSearchQuery.isEmpty()) {
                                Text("Search in chat...", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted)
                            }
                            BasicTextField(
                                value = inChatSearchQuery,
                                onValueChange = { inChatSearchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = WaColors.TextPrimary),
                                cursorBrush = SolidColor(WaColors.Primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        val countLabel = if (inChatSearchQuery.isNotBlank()) {
                            if (matchedSearchIds.isEmpty()) "0/0" else "${searchMatchPos + 1}/${matchedSearchIds.size}"
                        } else {
                            ""
                        }
                        if (countLabel.isNotEmpty()) {
                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (matchedSearchIds.isEmpty()) WaColors.TextMuted else WaColors.Primary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                        IconButton(
                            enabled = matchedSearchIds.size > 1,
                            onClick = {
                                searchMatchPos = if (searchMatchPos < matchedSearchIds.lastIndex) searchMatchPos + 1 else 0
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Older match",
                                tint = if (matchedSearchIds.size > 1) WaColors.TextPrimary else WaColors.TextMuted,
                            )
                        }
                        IconButton(
                            enabled = matchedSearchIds.size > 1,
                            onClick = {
                                searchMatchPos = if (searchMatchPos > 0) searchMatchPos - 1 else matchedSearchIds.lastIndex
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Newer match",
                                tint = if (matchedSearchIds.size > 1) WaColors.TextPrimary else WaColors.TextMuted,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = WaColors.TextPrimary,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenInfo)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WaAvatar(
                                name = title,
                                avatarPath = chatRow?.resolvedAvatar.orEmpty(),
                                isOnline = chatRow?.isOnline == true,
                                size = 40.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WaColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (chatRow?.isTyping == true || chatRow?.isOnline == true) {
                                        WaColors.Primary
                                    } else {
                                        WaColors.TextSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (!chatJid.endsWith("@g.us")) {
                            IconButton(onClick = onPlaceVoiceCall, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Rounded.Call, contentDescription = "Voice call", tint = WaColors.Primary, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onPlaceVideoCall, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = WaColors.TextSecondary, modifier = Modifier.size(20.dp))
                            }
                        }

                        IconButton(onClick = { showStealthSheet = true }, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = "Stealth and Schedule",
                                tint = if (blueTickAfterReply || chatGhostReadAlways || pendingScheduled.isNotEmpty()) {
                                    WaColors.Primary
                                } else {
                                    WaColors.TextSecondary
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box {
                            IconButton(onClick = { showHeaderMenu = true }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Chat menu", tint = WaColors.TextPrimary, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(
                                expanded = showHeaderMenu,
                                onDismissRequest = { showHeaderMenu = false },
                                containerColor = WaColors.SurfaceElevated,
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (chatJid.endsWith("@g.us")) "Group info" else "Contact info",
                                            color = WaColors.TextPrimary,
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = WaColors.Primary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        onOpenInfo()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Search in chat", color = WaColors.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = WaColors.TextSecondary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        inChatSearchOpen = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Media, links and docs", color = WaColors.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = WaColors.TextSecondary) },
                                    onClick = {
                                        showHeaderMenu = false
                                        onOpenInfo()
                                    },
                                )
                                if (!chatJid.endsWith("@g.us")) {
                                    DropdownMenuItem(
                                        text = { Text("YouTube call stream", color = WaColors.TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = WaColors.PrimaryLight) },
                                        onClick = {
                                            showHeaderMenu = false
                                            showYtCallDialog = true
                                        },
                                    )
                                }
                            }
                        }

                        if ((ghostConfig.ghostRead || blueTickAfterReply || chatGhostReadAlways) && unreadCount > 0) {
                            OutlinedButton(
                                onClick = onMarkReadManual,
                                modifier = Modifier.height(34.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                border = BorderStroke(WaShapes.BorderWidth, WaColors.Primary.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(WaShapes.PillRadius),
                            ) {
                                Icon(
                                    Icons.Rounded.DoneAll,
                                    contentDescription = null,
                                    tint = WaColors.Primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Read", fontSize = 12.sp, color = WaColors.Primary)
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(
                            Brush.horizontalGradient(listOf(Color.Transparent, WaColors.GlassHighlightEdge, Color.Transparent))
                        ),
                )
                WaAnimatedSection(visible = pinnedInfo != null) {
                    pinnedInfo?.let { pin ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .waGlass(shape = androidx.compose.ui.graphics.RectangleShape, style = WaGlassStyle.CARD, accentGlow = true)
                                .clickable { flashHighlightId = pin.msgId }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = WaColors.Primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pinned • ${pin.senderLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WaColors.Primary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = pin.preview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WaColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        onPinMessage(pin.msgId, "", 0, "", "")
                                    }
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Unpin", tint = WaColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, WaColors.GlassChromeBottom))
                    )
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    )
                    .imePadding(),
            ) {
                WaAnimatedSection(visible = statusNotice != null) {
                    statusNotice?.let { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(WaColors.Surface)
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelMedium,
                                color = WaColors.PrimaryLight,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { statusNotice = null }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss notice", tint = WaColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                WaAnimatedSection(visible = replyTo != null || editingMsg != null) {
                    val bannerTitle = if (editingMsg != null) {
                        "Editing message"
                    } else {
                        val q = replyTo
                        if (q?.fromMe == true) "You" else resolvePersonName(q?.senderId.orEmpty(), title)
                    }
                    val bannerBody = editingMsg?.body ?: replyTo?.body.orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WaColors.Surface)
                            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .background(WaColors.Primary, RoundedCornerShape(2.dp)),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = bannerTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.Primary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = bannerBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WaColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (editingMsg != null) {
                                    editingMsg = null
                                    inputText = ""
                                }
                                replyTo = null
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = WaColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                WaAnimatedSection(visible = pendingScheduled.isNotEmpty()) {
                    Surface(
                        color = WaColors.SurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStealthSheet = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(15.dp))
                            Text(
                                text = "${pendingScheduled.size} silent scheduled message${if (pendingScheduled.size == 1) "" else "s"} pending",
                                style = MaterialTheme.typography.labelMedium,
                                color = WaColors.PrimaryLight,
                            )
                        }
                    }
                }

                WaAnimatedSection(visible = showEmojiBar) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WaColors.Surface)
                            .padding(vertical = 8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = COMPOSER_QUICK_EMOJIS,
                            key = { it },
                        ) { emoji ->
                            Surface(
                                color = WaColors.SurfaceElevated,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clickable {
                                        val next = inputText + emoji
                                        inputText = next
                                        if (editingMsg == null) WaDraftStore.setDraft(chatJid, next)
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(emoji, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }

                // Group @mention autocomplete suggestions
                val mentionSuggestions = remember(chatJid, inputText, messages, contactsByJid) {
                    if (!chatJid.endsWith("@g.us")) {
                        emptyList()
                    } else {
                        val atIdx = inputText.lastIndexOf('@')
                        if (atIdx < 0) {
                            emptyList()
                        } else {
                            val token = inputText.substring(atIdx + 1)
                            if (token.contains(' ') || token.contains('\n')) {
                                emptyList()
                            } else {
                                val q = token.lowercase()
                                messages.asReversed()
                                    .asSequence()
                                    .filter { !it.fromMe && it.senderId.isNotBlank() }
                                    .map { normalizeJid(it.senderId) }
                                    .distinct()
                                    .map { j -> j to resolvePersonName(j, "") }
                                    .filter { (_, name) ->
                                        name.isNotBlank() && (q.isEmpty() || name.lowercase().contains(q))
                                    }
                                    .take(6)
                                    .toList()
                            }
                        }
                    }
                }
                WaAnimatedSection(visible = mentionSuggestions.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WaColors.Surface)
                            .padding(vertical = 6.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(mentionSuggestions, key = { "mnt_${it.first}" }) { (_, name) ->
                            WaFilterChip(
                                label = "@$name",
                                selected = false,
                                onClick = {
                                    val atIdx = inputText.lastIndexOf('@')
                                    if (atIdx >= 0) {
                                        val next = inputText.substring(0, atIdx) + "@$name "
                                        inputText = next
                                        WaDraftStore.setDraft(chatJid, next)
                                    }
                                },
                            )
                        }
                    }
                }

                WaAnimatedSection(visible = recordingState == RecordingUiState.HOLDING) {
                    val nearLock = recordDragY < -45f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Surface(
                            color = if (nearLock) WaColors.Primary else WaColors.SurfaceElevated,
                            shape = RoundedCornerShape(WaShapes.PillRadius),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Slide up to lock",
                                    tint = if (nearLock) WaColors.ButtonText else WaColors.Primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (nearLock) "Release gesture — locked!" else "Slide up to lock",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (nearLock) WaColors.ButtonText else WaColors.TextPrimary,
                                )
                            }
                        }
                    }
                }

                var composerFocused by remember { mutableStateOf(false) }
                if (recordingState == RecordingUiState.LOCKED) {
                    Surface(
                        color = WaColors.Surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                color = WaColors.SurfaceElevated,
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        voiceRecorder.cancel()
                                        recordingState = RecordingUiState.IDLE
                                        statusNotice = "Voice note discarded"
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Discard voice note",
                                        tint = WaColors.Danger,
                                    )
                                }
                            }

                            Surface(
                                color = WaColors.InputBackground,
                                shape = RoundedCornerShape(WaShapes.PillRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(WaDimens.ButtonHeight),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (voicePaused) WaColors.TextMuted else WaColors.Danger),
                                    )
                                    Text(
                                        text = VoiceNoteWaveformHelper.formatDurationMs(voiceElapsedSec * 1000L),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WaColors.TextPrimary,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(WaColors.SurfaceElevated),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(if (voicePaused) 0.15f else voiceLiveAmp.coerceIn(0.08f, 1f))
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(WaColors.Primary),
                                        )
                                    }
                                    IconButton(
                                        onClick = { voiceRecorder.togglePause() },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (voicePaused) Icons.Rounded.Mic else Icons.Rounded.Pause,
                                            contentDescription = if (voicePaused) "Resume" else "Pause",
                                            tint = WaColors.Primary,
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = WaColors.ButtonBackground,
                                shape = CircleShape,
                                modifier = Modifier.size(WaDimens.ButtonHeight),
                            ) {
                                IconButton(
                                    onClick = { finishAndSendVoiceNote() },
                                    enabled = !uploadingMedia,
                                ) {
                                    if (uploadingMedia) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = WaColors.ButtonText,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Send voice note",
                                            tint = WaColors.ButtonText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = WaDimens.ButtonHeight, max = 128.dp)
                                .waGlass(
                                    shape = RoundedCornerShape(WaShapes.PillRadius),
                                    style = WaGlassStyle.ELEVATED,
                                    accentGlow = inputText.isNotEmpty() || editingMsg != null,
                                ),
                        ) {
                            if (recordingState == RecordingUiState.HOLDING) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(WaDimens.ButtonHeight)
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(WaColors.Danger),
                                    )
                                    Text(
                                        text = VoiceNoteWaveformHelper.formatDurationMs(voiceElapsedSec * 1000L),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WaColors.TextPrimary,
                                    )
                                    val nearCancel = recordDragX < -55f
                                    Text(
                                        text = if (nearCancel) "Release to cancel" else "< Slide left to cancel",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (nearCancel) WaColors.Danger else WaColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(40.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(WaColors.SurfaceElevated),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(voiceLiveAmp.coerceIn(0.1f, 1f))
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(WaColors.Primary),
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    IconButton(
                                        onClick = { showEmojiBar = !showEmojiBar },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                                            contentDescription = "Quick emojis",
                                            tint = if (showEmojiBar) WaColors.Primary else WaColors.TextSecondary,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(vertical = 9.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        if (inputText.isEmpty()) {
                                            Text(
                                                text = if (editingMsg != null) "Edit message" else "Message",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = WaColors.TextMuted,
                                            )
                                        }
                                        BasicTextField(
                                            value = inputText,
                                            onValueChange = { next ->
                                                val wasBlank = inputText.isBlank()
                                                inputText = next
                                                if (editingMsg == null) {
                                                    WaDraftStore.setDraft(chatJid, next)
                                                }
                                                val nowBlank = next.isBlank()
                                                if (editingMsg == null && wasBlank != nowBlank) {
                                                    onTypingChanged(!nowBlank)
                                                }
                                            },
                                            maxLines = 4,
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = WaColors.TextPrimary),
                                            cursorBrush = SolidColor(WaColors.Primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { composerFocused = it.isFocused },
                                        )
                                    }

                                    IconButton(
                                        onClick = { showStealthSheet = true },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = "Schedule message",
                                            tint = if (pendingScheduled.isNotEmpty()) WaColors.Primary else WaColors.TextSecondary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = { showAttachSheet = true },
                                        enabled = !uploadingMedia,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        if (uploadingMedia) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = WaColors.Primary,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.AttachFile,
                                                contentDescription = "Attach",
                                                tint = if (composerFocused) WaColors.Primary else WaColors.TextSecondary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }

                                    if (inputText.isEmpty() && editingMsg == null) {
                                        IconButton(
                                            onClick = {
                                                val hasCamPerm = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.CAMERA,
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (hasCamPerm) {
                                                    val pair = MediaAttachmentHelper.createTempCameraUri(context)
                                                    pendingCameraOutput = pair
                                                    cameraCaptureLauncher.launch(pair.first)
                                                } else {
                                                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                                }
                                            },
                                            enabled = !uploadingMedia,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CameraAlt,
                                                contentDescription = "Camera",
                                                tint = WaColors.TextSecondary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val hasText = inputText.isNotBlank()
                        if (hasText || editingMsg != null) {
                            Surface(
                                color = WaColors.ButtonBackground,
                                shape = CircleShape,
                                modifier = Modifier.size(WaDimens.ButtonHeight),
                            ) {
                                IconButton(
                                    onClick = {
                                        val text = inputText.trim()
                                        val targetEdit = editingMsg
                                        when {
                                            targetEdit != null && text.isNotEmpty() -> {
                                                inputText = ""
                                                editingMsg = null
                                                scope.launch {
                                                    onEditMessage(targetEdit.id, text).onFailure { err ->
                                                        statusNotice = err.message ?: "Edit failed"
                                                    }
                                                }
                                            }
                                            text.isNotEmpty() -> {
                                                val qid = replyTo?.id.orEmpty()
                                                inputText = ""
                                                WaDraftStore.setDraft(chatJid, "")
                                                replyTo = null
                                                showEmojiBar = false
                                                onTypingChanged(false)
                                                scope.launch {
                                                    onSendText(text, qid)
                                                    listState.scrollToItem(0)
                                                }
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (editingMsg != null) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = if (editingMsg != null) "Save edit" else "Send",
                                        tint = WaColors.ButtonText,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        } else {
                            val isHolding = recordingState == RecordingUiState.HOLDING
                            val holdScale = if (isHolding) 1.18f else 1f
                            Surface(
                                color = WaColors.Primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(WaDimens.ButtonHeight)
                                    .graphicsLayer {
                                        scaleX = holdScale
                                        scaleY = holdScale
                                        translationX = if (isHolding) recordDragX.coerceIn(-120f, 0f) else 0f
                                        translationY = if (isHolding) recordDragY.coerceIn(-90f, 0f) else 0f
                                    }
                                    .pointerInput(chatJid, editingMsg) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val hasMicPerm = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO,
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (!hasMicPerm) {
                                                waitForUpOrCancellation()
                                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                return@awaitEachGesture
                                            }

                                            val started = voiceRecorder.start()
                                            if (started.isFailure) {
                                                waitForUpOrCancellation()
                                                statusNotice = started.exceptionOrNull()?.message ?: "Microphone busy"
                                                return@awaitEachGesture
                                            }

                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            recordingState = RecordingUiState.HOLDING
                                            recordDragX = 0f
                                            recordDragY = 0f
                                            val pressStartMs = System.currentTimeMillis()
                                            var dx = 0f
                                            var dy = 0f
                                            var lockedOrCancelled = false
                                            var handledUp = false

                                            try {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                        ?: event.changes.firstOrNull()
                                                    if (change == null || !change.pressed) {
                                                        break
                                                    }
                                                    val delta = change.position - change.previousPosition
                                                    dx += delta.x
                                                    dy += delta.y
                                                    change.consume()
                                                    recordDragX = dx.coerceIn(-160f, 16f)
                                                    recordDragY = dy.coerceIn(-140f, 16f)

                                                    if (dx < -110f) {
                                                        lockedOrCancelled = true
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        voiceRecorder.cancel()
                                                        recordingState = RecordingUiState.IDLE
                                                        recordDragX = 0f
                                                        recordDragY = 0f
                                                        statusNotice = "Voice note discarded"
                                                        break
                                                    }
                                                    if (dy < -90f) {
                                                        lockedOrCancelled = true
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        recordDragX = 0f
                                                        recordDragY = 0f
                                                        recordingState = RecordingUiState.LOCKED
                                                        break
                                                    }
                                                }

                                                if (!lockedOrCancelled) {
                                                    handledUp = true
                                                    val heldMs = System.currentTimeMillis() - pressStartMs
                                                    if (heldMs < 350L) {
                                                        voiceRecorder.cancel()
                                                        recordingState = RecordingUiState.IDLE
                                                        recordDragX = 0f
                                                        recordDragY = 0f
                                                        statusNotice = "Hold mic to record voice note — release to send"
                                                    } else {
                                                        finishAndSendVoiceNote()
                                                    }
                                                }
                                            } finally {
                                                if (!lockedOrCancelled && !handledUp && recordingState == RecordingUiState.HOLDING) {
                                                    voiceRecorder.cancel()
                                                    recordingState = RecordingUiState.IDLE
                                                    recordDragX = 0f
                                                    recordDragY = 0f
                                                }
                                            }
                                        }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Hold to record voice note",
                                        tint = WaColors.ButtonText,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val chatLayoutDir = LocalLayoutDirection.current
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                reverseLayout = true,
                contentPadding = PaddingValues(
                    start = 10.dp + innerPadding.calculateStartPadding(chatLayoutDir),
                    end = 10.dp + innerPadding.calculateEndPadding(chatLayoutDir),
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(
                    items = reversedMessages,
                    key = { _, it -> it.id },
                    contentType = { _, it -> it.msgType },
                ) { index, msg ->
                    val prevVisual = reversedMessages.getOrNull(index + 1)
                    val sameSenderAsAbove = prevVisual != null &&
                        prevVisual.fromMe == msg.fromMe &&
                        normalizeJid(prevVisual.senderId) == normalizeJid(msg.senderId)
                    val isDayBoundaryTop = prevVisual == null ||
                        dayBucketKey(prevVisual.ts) != dayBucketKey(msg.ts)

                    val quotedMsg = msg.quotedId.takeIf { it.isNotBlank() }?.let { messagesById[it] }
                    val quotedAuthor = when {
                        quotedMsg == null -> ""
                        quotedMsg.fromMe -> "You"
                        else -> resolvePersonName(quotedMsg.senderId, title)
                    }
                    val senderHeader = if (!msg.fromMe && msg.chatId.endsWith("@g.us") && !sameSenderAsAbove) {
                        resolvePersonName(msg.senderId, "Member")
                    } else {
                        null
                    }
                    val isSelected = msg.id in selectedMsgIds
                    val inMultiSelect = selectedMsgIds.isNotEmpty()

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (isDayBoundaryTop && msg.ts > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier.waGlass(
                                        shape = RoundedCornerShape(WaShapes.PillRadius),
                                        style = WaGlassStyle.CHROME,
                                    ),
                                ) {
                                    Text(
                                        text = formatDateDividerLabel(msg.ts),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WaColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        } else if (!sameSenderAsAbove) {
                            Spacer(Modifier.height(6.dp))
                        }

                        MessageBubbleRow(
                            msg = msg,
                            senderHeader = senderHeader,
                            quotedMsg = quotedMsg,
                            quotedAuthor = quotedAuthor,
                            isFirstInGroup = !sameSenderAsAbove || isDayBoundaryTop,
                            isSelected = isSelected,
                            isHighlighted = activeHighlightId != null && msg.id == activeHighlightId,
                            isDownloading = msg.id in downloadingIds,
                            voicePlayback = voicePlayback,
                            onSwipeReply = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                editingMsg = null
                                replyTo = msg
                            },
                            onTap = {
                                when {
                                    inMultiSelect -> {
                                        selectedMsgIds = if (isSelected) selectedMsgIds - msg.id else selectedMsgIds + msg.id
                                    }
                                    msg.msgType == "audio" && msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists() -> {
                                        voicePlayer.togglePlay(msg.id, msg.mediaPath)
                                    }
                                    msg.msgType == "document" && msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists() -> {
                                        MediaAttachmentHelper.shareLocalMedia(context, File(msg.mediaPath), msg.mediaMime)
                                            .onFailure { err -> statusNotice = err.message ?: "Open failed" }
                                    }
                                    msg.msgType in setOf("image", "video", "sticker") && msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists() -> {
                                        mediaViewerMsg = msg
                                    }
                                }
                            },
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (inMultiSelect) {
                                    selectedMsgIds = if (isSelected) selectedMsgIds - msg.id else selectedMsgIds + msg.id
                                } else {
                                    selectedMsgForSheet = msg
                                }
                            },
                            onOpenCaptureSheet = { capturedHistoryMsg = msg },
                            onDownloadClick = {
                                scope.launch {
                                    downloadingIds = downloadingIds + msg.id
                                    onDownloadMedia(msg.id)
                                    downloadingIds = downloadingIds - msg.id
                                }
                            },
                            onOpenMedia = {
                                when {
                                    msg.msgType == "audio" && msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists() -> {
                                        voicePlayer.togglePlay(msg.id, msg.mediaPath)
                                    }
                                    msg.msgType == "document" && msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists() -> {
                                        MediaAttachmentHelper.shareLocalMedia(context, File(msg.mediaPath), msg.mediaMime)
                                            .onFailure { err -> statusNotice = err.message ?: "Open failed" }
                                    }
                                    else -> mediaViewerMsg = msg
                                }
                            },
                            onSeekVoice = { id, fraction -> voicePlayer.seekToFraction(id, fraction) },
                            onCycleVoiceSpeed = { voicePlayer.cycleSpeed() },
                            onCopyContactPhone = { phone ->
                                clipboard.setText(AnnotatedString(phone))
                                statusNotice = "Copied $phone"
                            },
                            onQuotedClick = { targetId ->
                                flashHighlightId = targetId
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showScrollDownFab,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = innerPadding.calculateBottomPadding() + 14.dp),
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .waGlass(shape = CircleShape, style = WaGlassStyle.ELEVATED, accentGlow = unreadCount > 0)
                            .clickable {
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Scroll to bottom",
                            tint = WaColors.TextPrimary,
                        )
                    }
                    if (unreadCount > 0) {
                        Surface(
                            color = WaColors.Primary,
                            shape = CircleShape,
                            modifier = Modifier.padding(top = 0.dp, end = 0.dp),
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = WaColors.ButtonText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMsgForSheet?.let { msg ->
        val msgAuthor = if (msg.fromMe) "You" else resolvePersonName(msg.senderId, title)
        val isPinned = pinnedInfo?.msgId == msg.id
        MessageActionsSheet(
            msg = msg,
            isPinned = isPinned,
            onDismiss = { selectedMsgForSheet = null },
            onReact = { emoji ->
                scope.launch { onSendReaction(msg.id, msg.senderId.ifBlank { chatJid }, emoji) }
                selectedMsgForSheet = null
            },
            onReply = {
                editingMsg = null
                replyTo = msg
                selectedMsgForSheet = null
            },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.originalBody.ifBlank { msg.body }))
                selectedMsgForSheet = null
            },
            onToggleStar = {
                scope.launch { onToggleStar(msg.id, !msg.isStarred) }
                selectedMsgForSheet = null
            },
            onPinDuration = { secs ->
                selectedMsgForSheet = null
                scope.launch {
                    onPinMessage(msg.id, msg.senderId.ifBlank { chatJid }, secs, msg.body, msgAuthor)
                        .onSuccess {
                            statusNotice = if (secs <= 0) "Message unpinned" else "Message pinned"
                        }
                        .onFailure { statusNotice = it.message ?: "Pin failed" }
                }
            },
            onForward = {
                pendingForwardMsgs = listOf(msg)
                selectedMsgForSheet = null
            },
            onEnterMultiSelect = {
                selectedMsgIds = setOf(msg.id)
                selectedMsgForSheet = null
            },
            onEdit = {
                replyTo = null
                editingMsg = msg
                inputText = msg.body
                selectedMsgForSheet = null
            },
            onInspectProtocol = {
                inspectorMsg = msg
                selectedMsgForSheet = null
            },
            onRequestDelete = {
                pendingDeleteMsgs = listOf(msg)
                selectedMsgForSheet = null
            },
        )
    }

    capturedHistoryMsg?.let { msg ->
        CapturedHistorySheet(
            msg = msg,
            onDismiss = { capturedHistoryMsg = null },
            onCopyText = { text ->
                clipboard.setText(AnnotatedString(text))
                capturedHistoryMsg = null
            },
            onOpenSavedMedia = {
                mediaViewerMsg = msg
                capturedHistoryMsg = null
            },
        )
    }

    inspectorMsg?.let { msg ->
        ProtocolInspectorSheet(
            msg = msg,
            senderDisplayName = if (msg.fromMe) "You" else resolvePersonName(msg.senderId, title),
            onCopyId = { id ->
                clipboard.setText(AnnotatedString(id))
            },
            onDismiss = { inspectorMsg = null },
        )
    }

    if (pendingForwardMsgs.isNotEmpty()) {
        ForwardPickerSheet(
            allChats = allChats,
            contacts = contacts,
            messageCount = pendingForwardMsgs.size,
            onDismiss = { pendingForwardMsgs = emptyList() },
            onConfirmForward = { targets, hideTag ->
                val msgs = pendingForwardMsgs
                pendingForwardMsgs = emptyList()
                selectedMsgIds = emptySet()
                scope.launch {
                    onForwardMessages(targets, msgs, hideTag)
                        .onSuccess { count -> statusNotice = "Forwarded $count item(s)" }
                        .onFailure { err -> statusNotice = err.message ?: "Forward failed" }
                }
            },
        )
    }

    if (pendingDeleteMsgs.isNotEmpty()) {
        val list = pendingDeleteMsgs
        val canRevoke = list.size == 1 && list.first().fromMe && !list.first().isDeleted
        DeleteMessagesDialog(
            canDeleteForEveryone = canRevoke,
            count = list.size,
            onDismiss = { pendingDeleteMsgs = emptyList() },
            onDeleteForMe = {
                pendingDeleteMsgs = emptyList()
                selectedMsgIds = emptySet()
                scope.launch { onDeleteForMe(list.map { it.id }) }
            },
            onDeleteForEveryone = {
                val target = list.first()
                pendingDeleteMsgs = emptyList()
                selectedMsgIds = emptySet()
                scope.launch {
                    onDeleteForEveryone(target.id, target.senderId.ifBlank { chatJid })
                        .onFailure { err -> statusNotice = err.message ?: "Revoke failed" }
                }
            },
        )
    }

    if (showStealthSheet) {
        ChatStealthAndScheduleSheet(
            initialDraft = if (editingMsg == null) inputText.trim() else "",
            blueTickAfterReply = blueTickAfterReply,
            chatGhostReadAlways = chatGhostReadAlways,
            scheduledItems = scheduledMessages,
            onToggleBlueTickAfterReply = onToggleBlueTickAfterReply,
            onToggleChatGhostAlways = onToggleChatGhostAlways,
            onScheduleSend = { body, sendAtSec ->
                val qid = replyTo?.id.orEmpty()
                if (body == inputText.trim()) inputText = ""
                replyTo = null
                scope.launch {
                    onScheduleMessage(body, qid, sendAtSec)
                    statusNotice = "Scheduled silently"
                }
            },
            onCancelScheduled = { id ->
                scope.launch { onCancelSchedule(id) }
            },
            onDismiss = { showStealthSheet = false },
        )
    }

    mediaViewerMsg?.let { msg ->
        val itemsForViewer = remember(galleryMessages, msg.id) {
            if (galleryMessages.any { it.id == msg.id }) galleryMessages else listOf(msg)
        }
        FullscreenMediaViewerDialog(
            mediaMessages = itemsForViewer,
            initialMsgId = msg.id,
            resolveSender = { item ->
                if (item.fromMe) "You" else resolvePersonName(item.senderId, title)
            },
            onNotice = { notice -> statusNotice = notice },
            onDismiss = { mediaViewerMsg = null },
        )
    }

    if (showAttachSheet) {
        AttachmentPickerSheet(
            onDismiss = { showAttachSheet = false },
            onPickGallery = {
                showAttachSheet = false
                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onTakePhoto = {
                showAttachSheet = false
                val hasCamPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasCamPerm) {
                    val pair = MediaAttachmentHelper.createTempCameraUri(context)
                    pendingCameraOutput = pair
                    cameraCaptureLauncher.launch(pair.first)
                } else {
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onPickDocument = {
                showAttachSheet = false
                docPicker.launch(arrayOf("*/*"))
            },
            onPickAudio = {
                showAttachSheet = false
                audioPicker.launch(arrayOf("audio/*"))
            },
            onPickContact = {
                showAttachSheet = false
                showContactShareSheet = true
            },
            onPickPoll = {
                showAttachSheet = false
                showPollDialog = true
            },
            onPickLocation = {
                showAttachSheet = false
                showLocationDialog = true
            },
        )
    }

    if (showPollDialog) {
        PollComposerDialog(
            onDismiss = { showPollDialog = false },
            onSendPoll = { q, opts, multi ->
                showPollDialog = false
                scope.launch {
                    onSendPoll(q, opts, multi)
                        .onFailure { err -> statusNotice = err.message ?: "Poll failed" }
                }
            },
        )
    }

    if (showLocationDialog) {
        LocationComposerDialog(
            onDismiss = { showLocationDialog = false },
            onSendLocation = { lat, lng, name, addr ->
                showLocationDialog = false
                scope.launch {
                    onSendLocation(lat, lng, name, addr)
                        .onFailure { err -> statusNotice = err.message ?: "Location failed" }
                }
            },
        )
    }

    stagedAttachment?.let { staged ->
        MediaCaptionPreviewDialog(
            staged = staged,
            initialCaption = inputText.trim(),
            uploading = uploadingMedia,
            onDismiss = {
                if (!uploadingMedia) stagedAttachment = null
            },
            onSend = { caption, hdQuality ->
                scope.launch {
                    uploadingMedia = true
                    statusNotice = null
                    val res = onSendMedia(staged.uri, staged.mimeType, staged.fileName, caption, hdQuality)
                    uploadingMedia = false
                    if (res.isSuccess) {
                        inputText = ""
                        stagedAttachment = null
                    } else {
                        statusNotice = res.exceptionOrNull()?.message ?: "Upload failed"
                    }
                }
            },
        )
    }

    if (showContactShareSheet) {
        ContactSharePickerSheet(
            contacts = contacts,
            onDismiss = { showContactShareSheet = false },
            onSelectContact = { displayName, phoneOrJid ->
                showContactShareSheet = false
                scope.launch {
                    uploadingMedia = true
                    onSendContact(displayName, phoneOrJid)
                        .onFailure { err -> statusNotice = err.message ?: "Contact send failed" }
                    uploadingMedia = false
                }
            },
        )
    }

    if (showYtCallDialog) {
        AlertDialog(
            onDismissRequest = { showYtCallDialog = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            textContentColor = WaColors.TextSecondary,
            title = { Text("YouTube Call Stream") },
            text = {
                OutlinedTextField(
                    value = ytCallQuery,
                    onValueChange = { ytCallQuery = it },
                    singleLine = true,
                    placeholder = { Text("Song name or YouTube URL", color = WaColors.TextMuted) },
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = WaColors.InputBackground,
                        unfocusedContainerColor = WaColors.InputBackground,
                        focusedBorderColor = WaColors.Primary,
                        unfocusedBorderColor = WaColors.InputBorder,
                        focusedTextColor = WaColors.TextPrimary,
                        unfocusedTextColor = WaColors.TextPrimary,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val q = ytCallQuery.trim()
                        if (q.isNotEmpty()) {
                            onQuickYtCall(q)
                            ytCallQuery = ""
                            showYtCallDialog = false
                        }
                    },
                ) {
                    Text("Call & Stream", color = WaColors.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showYtCallDialog = false }) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    msg: MessageEntity,
    senderHeader: String?,
    quotedMsg: MessageEntity?,
    quotedAuthor: String,
    isFirstInGroup: Boolean,
    isSelected: Boolean,
    isHighlighted: Boolean = false,
    isDownloading: Boolean,
    voicePlayback: VoicePlaybackState,
    onSwipeReply: () -> Unit,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onOpenCaptureSheet: () -> Unit,
    onDownloadClick: () -> Unit,
    onOpenMedia: () -> Unit,
    onSeekVoice: (String, Float) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onCopyContactPhone: (String) -> Unit,
    onQuotedClick: (String) -> Unit = {},
) {
    val dragHaptics = LocalHapticFeedback.current
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var triggeredSwipeHaptic by remember { mutableStateOf(false) }
    val smoothOffset by animateFloatAsState(
        targetValue = dragOffset,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "swipeReplyOffset",
    )
    val reactions = remember(msg.reactionsJson) { parseReactions(msg.reactionsJson) }
    val bubbleShape = remember(msg.fromMe, isFirstInGroup) {
        when {
            msg.fromMe && isFirstInGroup -> RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
            !msg.fromMe && isFirstInGroup -> RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
            else -> RoundedCornerShape(16.dp)
        }
    }

    val uriHandler = LocalUriHandler.current
    val firstUrl = remember(msg.body, msg.originalBody) {
        val raw = if (msg.isDeleted && msg.originalBody.isNotBlank()) msg.originalBody else msg.body
        WaMarkdown.extractFirstUrl(raw)
    }
    var linkPreview by remember(firstUrl) { mutableStateOf<LinkPreviewData?>(null) }
    LaunchedEffect(firstUrl) {
        linkPreview = firstUrl?.let { LinkPreviewFetcher.fetchPreview(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    isSelected -> WaColors.Primary.copy(alpha = 0.18f)
                    isHighlighted -> WaColors.Primary.copy(alpha = 0.12f)
                    else -> Color.Transparent
                }
            )
            .pointerInput(msg.id) {
                detectHorizontalDragGestures(
                    onDragStart = { triggeredSwipeHaptic = false },
                    onDragEnd = {
                        if (dragOffset > 80f) {
                            onSwipeReply()
                        }
                        dragOffset = 0f
                        triggeredSwipeHaptic = false
                    },
                    onDragCancel = {
                        dragOffset = 0f
                        triggeredSwipeHaptic = false
                    },
                    onHorizontalDrag = { _, delta ->
                        dragOffset = (dragOffset + delta).coerceIn(0f, 124f)
                        if (dragOffset > 80f && !triggeredSwipeHaptic) {
                            triggeredSwipeHaptic = true
                            dragHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                )
            },
        contentAlignment = if (msg.fromMe) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        if (smoothOffset > 16f) {
            Surface(
                color = WaColors.SurfaceElevated,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = if (smoothOffset > 80f) WaColors.Primary else WaColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(smoothOffset.roundToInt(), 0) }
                .widthIn(max = 312.dp),
            horizontalAlignment = if (msg.fromMe) Alignment.End else Alignment.Start,
        ) {
            val isEmojiStandalone = remember(msg.id, msg.body, msg.msgType, msg.isDeleted, msg.isEdited, msg.isForwarded, quotedMsg, senderHeader) {
                msg.msgType == "text" &&
                    quotedMsg == null &&
                    senderHeader == null &&
                    !msg.isForwarded &&
                    !msg.isDeleted &&
                    !msg.isEdited &&
                    linkPreview == null &&
                    isPureEmojiBubble(msg.body)
            }

            if (isEmojiStandalone) {
                Column(
                    modifier = Modifier
                        .combinedClickable(onClick = onTap, onLongClick = onLongPress)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = if (msg.fromMe) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = msg.body.trim(),
                        fontSize = 38.sp,
                        lineHeight = 44.sp,
                    )
                    Surface(
                        color = WaColors.IncomingBubble.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (msg.isStarred) {
                                Icon(Icons.Rounded.Star, contentDescription = "Starred", tint = WaColors.Primary, modifier = Modifier.size(11.dp))
                            }
                            Text(
                                text = formatMessageTime(msg.ts),
                                style = MaterialTheme.typography.labelSmall,
                                color = WaColors.TextSecondary,
                            )
                            if (msg.fromMe) {
                                MessageReceiptIcon(status = msg.receiptStatus)
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = if (msg.fromMe) WaColors.OutgoingBubble.copy(alpha = 0.88f) else WaColors.IncomingBubble.copy(alpha = 0.88f),
                    shape = bubbleShape,
                    border = BorderStroke(
                        width = 0.65.dp,
                        color = if (msg.fromMe) WaColors.Primary.copy(alpha = 0.25f) else WaColors.GlassHighlightEdge.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier.combinedClickable(
                        onClick = onTap,
                        onLongClick = onLongPress,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                    if (senderHeader != null) {
                        Text(
                            text = senderHeader,
                            style = MaterialTheme.typography.labelMedium,
                            color = WaUxPolishHelper.senderColorForJid(msg.senderId),
                        )
                    }

                    if (msg.isForwarded) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Forward,
                                contentDescription = null,
                                tint = WaColors.TextMuted,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Forwarded",
                                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                color = WaColors.TextMuted,
                            )
                        }
                    }

                    if (msg.isDeleted || msg.isEdited || msg.isViewOnce) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.clickable(onClick = onOpenCaptureSheet),
                        ) {
                            if (msg.isDeleted) {
                                StatusPill("Deleted", WaColors.Danger)
                            }
                            if (msg.isEdited) {
                                StatusPill("Edited", WaColors.Warning)
                            }
                            if (msg.isViewOnce) {
                                StatusPill("Saved View-Once", WaColors.Primary)
                            }
                        }
                    }

                    if (quotedMsg != null) {
                        val quoteAccent = if (quotedMsg.fromMe) {
                            WaColors.Primary
                        } else {
                            WaUxPolishHelper.senderColorForJid(quotedMsg.senderId)
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onQuotedClick(quotedMsg.id) },
                        ) {
                            Row(modifier = Modifier.padding(end = 10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(40.dp)
                                        .background(quoteAccent),
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = quotedAuthor,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = quoteAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = quotedMsg.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = WaColors.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    linkPreview?.let { preview ->
                        Surface(
                            color = Color.Black.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { runCatching { uriHandler.openUri(preview.url) } },
                        ) {
                            Column {
                                if (preview.imageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = preview.imageUrl,
                                        contentDescription = preview.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(110.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.Link, contentDescription = null, tint = WaColors.Info, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = preview.domain,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WaColors.Info,
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = preview.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = WaColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (preview.description.isNotBlank()) {
                                        Text(
                                            text = preview.description,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WaColors.TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val hasAttachment = msg.msgType in setOf("image", "sticker", "video", "audio", "document", "contact", "poll", "location")
                    if (hasAttachment) {
                        MediaAttachmentBlock(
                            msg = msg,
                            isDownloading = isDownloading,
                            voicePlayback = voicePlayback,
                            onDownloadClick = onDownloadClick,
                            onOpenMedia = onOpenMedia,
                            onSeekVoice = { fraction -> onSeekVoice(msg.id, fraction) },
                            onCycleVoiceSpeed = onCycleVoiceSpeed,
                            onCopyContactPhone = onCopyContactPhone,
                        )
                    }

                    val displayText = if (msg.isDeleted && msg.originalBody.isNotBlank()) {
                        msg.originalBody
                    } else {
                        msg.body
                    }
                    val hideRedundantMediaCaption =
                        (msg.msgType == "contact" && !msg.isDeleted) ||
                            (msg.msgType in setOf("poll", "location") && !msg.isDeleted) ||
                            (msg.msgType == "audio" && (displayText.startsWith("Voice Note") || displayText == "Audio"))
                    val showInlineMeta = displayText.isNotBlank() &&
                        !hideRedundantMediaCaption &&
                        !hasAttachment &&
                        linkPreview == null &&
                        quotedMsg == null &&
                        !msg.isDeleted &&
                        displayText.length <= 24 &&
                        '\n' !in displayText

                    if (showInlineMeta) {
                        val richText = remember(displayText) { WaMarkdown.formatRich(displayText) }
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = richText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = WaColors.TextPrimary,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(bottom = 1.dp),
                            ) {
                                if (msg.isStarred) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Starred",
                                        tint = WaColors.Primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                                Text(
                                    text = formatMessageTime(msg.ts),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WaColors.TextMuted,
                                )
                                if (msg.fromMe) {
                                    MessageReceiptIcon(status = msg.receiptStatus)
                                }
                            }
                        }
                    } else {
                        if (displayText.isNotBlank() && !hideRedundantMediaCaption) {
                            var textExpanded by remember(msg.id) { mutableStateOf(false) }
                            val isLongText = displayText.length > 900
                            val shownText = if (isLongText && !textExpanded) {
                                displayText.take(900).trimEnd() + "..."
                            } else {
                                displayText
                            }
                            val richText = remember(shownText) { WaMarkdown.formatRich(shownText) }
                            Text(
                                text = richText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = WaColors.TextPrimary,
                            )
                            if (isLongText && !textExpanded) {
                                Text(
                                    text = "Read more",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WaColors.Primary,
                                    modifier = Modifier
                                        .clickable { textExpanded = true }
                                        .padding(top = 2.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (msg.isStarred) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Starred",
                                    tint = WaColors.Primary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                            Text(
                                text = formatMessageTime(msg.ts),
                                style = MaterialTheme.typography.labelSmall,
                                color = WaColors.TextMuted,
                            )
                            if (msg.fromMe) {
                                MessageReceiptIcon(status = msg.receiptStatus)
                            }
                        }
                    }
                }
                }
            }

            if (reactions.isNotEmpty()) {
                Surface(
                    color = WaColors.SurfaceElevated,
                    shape = CircleShape,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clickable(onClick = onLongPress),
                ) {
                    Text(
                        text = reactions.entries.joinToString(" ") { (emoji, count) ->
                            if (count > 1) "$emoji $count" else emoji
                        },
                        fontSize = 12.sp,
                        color = WaColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageReceiptIcon(status: String) {
    when (status) {
        "pending" -> Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = "Pending",
            tint = WaColors.TextMuted,
            modifier = Modifier.size(13.dp),
        )
        "failed" -> Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = "Failed",
            tint = WaColors.Danger,
            modifier = Modifier.size(13.dp),
        )
        "sent" -> Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = "Sent",
            tint = WaColors.TextMuted,
            modifier = Modifier.size(14.dp),
        )
        "delivered" -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Delivered",
            tint = WaColors.TextSecondary,
            modifier = Modifier.size(14.dp),
        )
        "read", "played" -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Read",
            tint = WaColors.Primary,
            modifier = Modifier.size(14.dp),
        )
        else -> Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = status,
            tint = WaColors.TextMuted,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(WaShapes.PillRadius),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MediaAttachmentBlock(
    msg: MessageEntity,
    isDownloading: Boolean,
    voicePlayback: VoicePlaybackState,
    onDownloadClick: () -> Unit,
    onOpenMedia: () -> Unit,
    onSeekVoice: (Float) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onCopyContactPhone: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val hasLocalFile = remember(msg.mediaPath) { msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists() }
    when {
        (msg.msgType == "image" || msg.msgType == "sticker") && hasLocalFile -> {
            val imageReq = remember(msg.mediaPath) {
                ImageRequest.Builder(ctx)
                    .data(File(msg.mediaPath))
                    .size(720, 720)
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = imageReq,
                contentDescription = msg.msgType,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 220.dp)
                    .clip(RoundedCornerShape(WaShapes.InputRadius))
                    .clickable(onClick = onOpenMedia),
            )
        }

        msg.msgType == "video" && hasLocalFile -> {
            Surface(
                color = Color.Black.copy(alpha = 0.28f),
                shape = RoundedCornerShape(WaShapes.InputRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMedia),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = WaColors.Primary,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = WaColors.ButtonText, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        text = "Play video",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextPrimary,
                    )
                }
            }
        }

        msg.msgType == "audio" && hasLocalFile -> {
            VoiceNoteBubblePlayer(
                msg = msg,
                playback = voicePlayback,
                onTogglePlay = onOpenMedia,
                onSeekFraction = onSeekVoice,
                onCycleSpeed = onCycleVoiceSpeed,
            )
        }

        msg.msgType == "contact" -> {
            ContactCardBubbleBlock(
                msg = msg,
                onCopyPhone = onCopyContactPhone,
            )
        }

        msg.msgType == "poll" -> {
            val poll = remember(msg.body) { WaPollHelper.decode(msg.body) }
            Surface(
                color = Color.Black.copy(alpha = 0.28f),
                shape = RoundedCornerShape(WaShapes.InputRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Poll, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = poll?.question ?: "Poll",
                            style = MaterialTheme.typography.titleSmall,
                            color = WaColors.TextPrimary,
                        )
                    }
                    Text(
                        text = if (poll?.allowMultiple == true) "Select one or more" else "Select one",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaColors.TextSecondary,
                    )
                    poll?.options?.forEach { opt ->
                        Surface(
                            color = WaColors.Surface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "• $opt",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        msg.msgType == "location" -> {
            val uriHandler = LocalUriHandler.current
            val loc = remember(msg.body) { WaLocationHelper.decode(msg.body) }
            Surface(
                color = Color.Black.copy(alpha = 0.28f),
                shape = RoundedCornerShape(WaShapes.InputRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = loc != null) {
                        if (loc != null) {
                            runCatching {
                                uriHandler.openUri(WaLocationHelper.buildMapsUri(loc.latitude, loc.longitude, loc.name))
                            }
                        }
                    },
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = "Location", tint = WaColors.Danger, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = loc?.name?.ifBlank { null } ?: "Pinned Location",
                            style = MaterialTheme.typography.titleSmall,
                            color = WaColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!loc?.address.isNullOrBlank()) {
                            Text(
                                text = loc?.address.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = WaColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (loc != null) {
                            Text(
                                text = "${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)} • Open Maps",
                                style = MaterialTheme.typography.labelSmall,
                                color = WaColors.Primary,
                            )
                        }
                    }
                }
            }
        }

        msg.msgType == "document" && hasLocalFile -> {
            Surface(
                color = Color.Black.copy(alpha = 0.28f),
                shape = RoundedCornerShape(WaShapes.InputRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMedia),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = File(msg.mediaPath).name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        msg.rawJson.isNotBlank() -> {
            OutlinedButton(
                onClick = onDownloadClick,
                enabled = !isDownloading,
                border = BorderStroke(1.dp, WaColors.Primary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(WaShapes.InputRadius),
            ) {
                if (isDownloading) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = WaColors.Primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Downloading", color = WaColors.TextSecondary)
                } else {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Load ${msg.msgType}", color = WaColors.TextPrimary)
                }
            }
        }
    }
}

private fun parseReactions(reactionsJson: String): Map<String, Int> {
    if (reactionsJson.isBlank() || reactionsJson == "{}") return emptyMap()
    return runCatching {
        val obj = JSONObject(reactionsJson)
        val counts = linkedMapOf<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val emoji = obj.optString(k, "").trim()
            if (emoji.isNotEmpty()) {
                counts[emoji] = (counts[emoji] ?: 0) + 1
            }
        }
        counts
    }.getOrDefault(emptyMap())
}

private fun isPureEmojiBubble(text: String): Boolean {
    val clean = text.trim()
    if (clean.isEmpty() || clean.length > 14) return false
    var emojiClusters = 0
    var i = 0
    while (i < clean.length) {
        val cp = clean.codePointAt(i)
        val count = Character.charCount(cp)
        val isJoinOrMod = cp == 0x200D || cp == 0xFE0F || cp in 0x1F3FB..0x1F3FF
        if (!isJoinOrMod) {
            val isEmojiCp = cp in 0x1F300..0x1FAFF ||
                cp in 0x2600..0x27BF ||
                cp in 0x2300..0x23FF
            if (!isEmojiCp) return false
            emojiClusters++
            if (emojiClusters > 3) return false
        }
        i += count
    }
    return emojiClusters in 1..3
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, null, null, null, null)
    cursor?.use {
        val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && it.moveToFirst()) {
            val name = it.getString(idx)
            if (!name.isNullOrBlank()) return name
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
}
