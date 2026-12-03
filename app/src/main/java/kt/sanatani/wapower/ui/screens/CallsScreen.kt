package kt.sanatani.wapower.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kt.sanatani.wapower.calls.ActiveCallInfo
import kt.sanatani.wapower.calls.BufferProfile
import kt.sanatani.wapower.calls.CallAudioMixMode
import kt.sanatani.wapower.calls.CallDeckState
import kt.sanatani.wapower.calls.VideoQuality
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.db.CallLogEntity
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaPulseDot
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSectionCard
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    deck: CallDeckState,
    callHistory: List<CallLogEntity>,
    contacts: List<ContactEntity> = emptyList(),
    selfName: String = "",
    selfAvatar: String = "",
    onOpenProfileSettings: () -> Unit = {},
    onOpenActiveCallOverlay: (String) -> Unit = {},
    onPlaceCall: (target: String, isVideo: Boolean) -> Unit,
    onAnswerCall: (callId: String) -> Unit,
    onAnswerWithMusic: (callId: String) -> Unit = {},
    onDeclineCall: (callId: String) -> Unit,
    onHangupCall: (callId: String) -> Unit,
    onPauseAudio: (callId: String) -> Unit,
    onResumeAudio: (callId: String) -> Unit,
    onStopMedia: (callId: String) -> Unit,
    onSkipNext: (callId: String) -> Unit,
    onSearchYouTube: (query: String) -> Unit,
    onStreamYtAudio: (callId: String, queryOrUrl: String) -> Unit,
    onStreamYtVideo: (callId: String, queryOrUrl: String) -> Unit,
    onEnqueueYt: (queryOrUrl: String, title: String, asVideo: Boolean) -> Unit,
    onRemoveQueued: (uid: String) -> Unit,
    onPlayLocalMedia: (callId: String, uri: Uri, mimeType: String, displayName: String) -> Unit,
    onSetBufferProfile: (BufferProfile) -> Unit,
    onSetVideoQuality: (VideoQuality) -> Unit,
    onSetLoopTrack: (Boolean) -> Unit,
    onToggleRecordAudio: (callId: String) -> Unit = {},
    onToggleRecordVideo: (callId: String) -> Unit = {},
    onSendCallReaction: (callId: String, emoji: String) -> Unit = { _, _ -> },
    onToggleVideoInCall: (callId: String) -> Unit = {},
    onSetMixMode: (String, CallAudioMixMode) -> Unit = { _, _ -> },
    onSetMicGain: (String, Int) -> Unit = { _, _ -> },
    onSetMediaGain: (String, Int) -> Unit = { _, _ -> },
    onToggleMute: (String) -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onFlipCamera: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var dialTarget by rememberSaveable { mutableStateOf("") }
    var ytInput by rememberSaveable { mutableStateOf("") }
    var callFilter by rememberSaveable { mutableStateOf("All") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showNewCallSheet by remember { mutableStateOf(false) }
    var showStreamSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = searchOpen || searchQuery.isNotBlank() || callFilter != "All") {
        when {
            searchOpen || searchQuery.isNotBlank() -> {
                searchOpen = false
                searchQuery = ""
            }
            callFilter != "All" -> callFilter = "All"
        }
    }

    val selectedCall = deck.activeCalls.firstOrNull { it.callId == deck.selectedCallId }
        ?: deck.activeCalls.firstOrNull()
    val contactByNormJid = remember(contacts) {
        contacts.associateBy { normalizeJid(it.jid) }
    }
    val cleanContacts = remember(contacts) {
        contacts.filter { c ->
            !c.jid.endsWith("@g.us") &&
                !WaDisplayFormatter.isStatusBroadcast(c.jid) &&
                !WaDisplayFormatter.isNamelessRawLid(c.jid, c.fullName, c.pushName, c.phone)
        }
    }
    val filteredHistory = remember(callHistory, callFilter, searchQuery, contactByNormJid) {
        val byTab = when (callFilter) {
            "Missed" -> callHistory.filter {
                it.status.lowercase() in setOf("missed", "rejected", "declined", "timeout", "failed", "busy")
            }
            "Incoming" -> callHistory.filter { it.direction == "in" }
            "Outgoing" -> callHistory.filter { it.direction == "out" }
            else -> callHistory
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            byTab
        } else {
            byTab.filter { log ->
                val ct = contactByNormJid[normalizeJid(log.peerJid)]
                val lbl = WaDisplayFormatter.resolveDisplayName(
                    (ct?.fullName?.takeIf { it.isNotBlank() } ?: ct?.pushName).orEmpty(),
                    log.peerJid,
                )
                lbl.lowercase().contains(q) || log.peerJid.lowercase().contains(q)
            }
        }
    }
    val latestCallId by rememberUpdatedState(selectedCall?.callId.orEmpty())

    val localTrackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cid = latestCallId.ifBlank { return@rememberLauncherForActivityResult }
        if (uri != null) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: "audio/*"
            val name = resolveTrackName(context, uri)
            onPlayLocalMedia(cid, uri, mime, name)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // WhatsApp Calls Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = WaDimens.HeaderHeight)
                    .padding(start = WaDimens.ScreenHorizontal, end = 6.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Calls",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WaColors.TextPrimary,
                    )
                    Text(
                        text = if (deck.activeCalls.isNotEmpty()) {
                            "${deck.activeCalls.size} live call • tap YouTube icon for stream"
                        } else {
                            "${callHistory.size} recent calls"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (deck.activeCalls.isNotEmpty()) WaColors.Primary else WaColors.TextSecondary,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showStreamSheet = true },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = "YouTube stream deck",
                            tint = if (deck.queue.isNotEmpty() || selectedCall?.audioState == "playing") WaColors.Primary else WaColors.TextPrimary,
                        )
                    }
                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search calls",
                            tint = WaColors.TextPrimary,
                        )
                    }
                    WaProfileHeaderAction(
                        displayName = selfName,
                        avatarPath = selfAvatar,
                        onClick = onOpenProfileSettings,
                    )
                }
            }

            WaAnimatedSection(visible = searchOpen) {
                WaSearchBar(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search call logs...",
                    height = 44.dp,
                    shape = RoundedCornerShape(WaShapes.PillRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 4.dp),
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(listOf("All", "Missed", "Incoming", "Outgoing"), key = { it }) { tab ->
                    WaFilterChip(
                        label = tab,
                        selected = callFilter == tab,
                        onClick = { callFilter = tab },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                if (deck.statusNote.isNotBlank()) {
                    item(key = "status_note") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                            color = WaColors.SurfaceElevated,
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                        ) {
                            Text(
                                text = deck.statusNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.PrimaryLight,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                // Active Calls Deck (only shown when calls are active!)
                items(deck.activeCalls, key = { "active_${it.callId}" }) { call ->
                    Box(modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp)) {
                        ActiveCallCard(
                            call = call,
                            deck = deck,
                            onOpenFullScreen = { onOpenActiveCallOverlay(call.callId) },
                            onOpenStreamSheet = { showStreamSheet = true },
                            onAnswer = { onAnswerCall(call.callId) },
                            onAnswerWithMusic = { onAnswerWithMusic(call.callId) },
                            onDecline = { onDeclineCall(call.callId) },
                            onHangup = { onHangupCall(call.callId) },
                            onPause = { onPauseAudio(call.callId) },
                            onResume = { onResumeAudio(call.callId) },
                            onStop = { onStopMedia(call.callId) },
                            onSkip = { onSkipNext(call.callId) },
                            onToggleRecAudio = { onToggleRecordAudio(call.callId) },
                            onToggleRecVideo = { onToggleRecordVideo(call.callId) },
                            onReact = { emoji -> onSendCallReaction(call.callId, emoji) },
                            onToggleVideo = { onToggleVideoInCall(call.callId) },
                            onSetMixMode = { mode -> onSetMixMode(call.callId, mode) },
                            onSetMicGain = { pct -> onSetMicGain(call.callId, pct) },
                            onSetMediaGain = { pct -> onSetMediaGain(call.callId, pct) },
                            onToggleMute = { onToggleMute(call.callId) },
                            onToggleSpeaker = onToggleSpeaker,
                            onFlipCamera = { onFlipCamera(call.callId) },
                        )
                    }
                }

                if (filteredHistory.isEmpty()) {
                    item(key = "calls_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(40.dp))
                            Text(
                                text = if (callFilter == "All") "No recent calls yet" else "No $callFilter calls",
                                style = MaterialTheme.typography.titleMedium,
                                color = WaColors.TextPrimary,
                            )
                            Text(
                                text = "Tap the call button below to dial any number or contact.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextMuted,
                            )
                        }
                    }
                } else {
                    item(key = "hdr_recent") {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.labelLarge,
                            color = WaColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                        )
                    }
                    items(
                        items = filteredHistory,
                        key = { "hist_${it.callId}" },
                        contentType = { "call_row" },
                    ) { log ->
                        val normPeer = normalizeJid(log.peerJid)
                        val contact = contactByNormJid[normPeer]
                        val peerLabel = remember(log.peerJid, contact?.fullName, contact?.pushName) {
                            WaDisplayFormatter.resolveDisplayName(
                                (contact?.fullName?.takeIf { it.isNotBlank() } ?: contact?.pushName).orEmpty(),
                                log.peerJid,
                            )
                        }
                        val isMissed = log.status.lowercase() in setOf(
                            "missed", "rejected", "declined", "timeout", "failed", "busy"
                        )
                        val arrowIcon = when {
                            isMissed -> Icons.AutoMirrored.Rounded.CallMissed
                            log.direction == "in" -> Icons.AutoMirrored.Rounded.CallReceived
                            else -> Icons.AutoMirrored.Rounded.CallMade
                        }
                        val arrowTint = if (isMissed) WaColors.Danger else WaColors.Success
                        val dirArrowText = if (log.direction == "in") "↙" else "↗"
                        val timeText = remember(log.startedAt) { formatShortTime(log.startedAt) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp)
                                .clickable { onPlaceCall(log.peerJid, log.isVideo) }
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            WaAvatar(
                                name = peerLabel,
                                avatarPath = contact?.avatarPath.orEmpty(),
                                size = 48.dp,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = peerLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isMissed) WaColors.Danger else WaColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = arrowIcon,
                                        contentDescription = null,
                                        tint = arrowTint,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "$dirArrowText ${if (isMissed) "Missed" else if (log.direction == "in") "Incoming" else "Outgoing"} • $timeText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WaColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onPlaceCall(log.peerJid, log.isVideo) },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = if (log.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = if (log.isVideo) "Video call back" else "Voice call back",
                                    tint = WaColors.Primary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Frosted-accent Squircle Call FAB matching WhatsApp
        FloatingActionButton(
            onClick = { showNewCallSheet = true },
            containerColor = WaColors.Primary,
            contentColor = WaColors.ButtonText,
            shape = RoundedCornerShape(16.dp),
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(56.dp),
        ) {
            Icon(Icons.Rounded.AddIcCall, contentDescription = "New call", modifier = Modifier.size(24.dp))
        }
    }

    // New Call / Quick Dial Bottom Sheet
    if (showNewCallSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewCallSheet = false },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("New call", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                WaSearchBar(
                    value = dialTarget,
                    onValueChange = { dialTarget = it },
                    placeholder = "Enter number (e.g. 919876543210) or filter",
                    leadingIcon = Icons.Rounded.Call,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                ) {
                    WaPrimaryButton(
                        text = "Voice call",
                        icon = Icons.Rounded.Call,
                        enabled = dialTarget.isNotBlank(),
                        onClick = {
                            showNewCallSheet = false
                            onPlaceCall(dialTarget, false)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    WaSecondaryButton(
                        text = "Video call",
                        icon = Icons.Rounded.Videocam,
                        enabled = dialTarget.isNotBlank(),
                        onClick = {
                            showNewCallSheet = false
                            onPlaceCall(dialTarget, true)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                val matching = remember(cleanContacts, dialTarget) {
                    val q = dialTarget.trim().lowercase()
                    if (q.isEmpty()) cleanContacts.take(20)
                    else cleanContacts.filter {
                        WaDisplayFormatter.resolveDisplayName(it.fullName, it.jid, it.fullName, it.pushName, it.phone).lowercase().contains(q) ||
                            it.phone.lowercase().contains(q)
                    }.take(20)
                }
                if (matching.isNotEmpty()) {
                    HorizontalDivider(color = WaColors.Divider)
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(matching, key = { "ncall_${it.jid}" }) { ct ->
                            val lbl = WaDisplayFormatter.resolveDisplayName(ct.fullName, ct.jid, ct.fullName, ct.pushName, ct.phone)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                WaAvatar(name = lbl, avatarPath = ct.avatarPath, size = 40.dp)
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WaColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        showNewCallSheet = false
                                        onPlaceCall(ct.jid, false)
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Voice", tint = WaColors.Primary, modifier = Modifier.size(19.dp))
                                }
                                IconButton(
                                    onClick = {
                                        showNewCallSheet = false
                                        onPlaceCall(ct.jid, true)
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = "Video", tint = WaColors.TextSecondary, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // YouTube Live Streamer & Queue Deck Bottom Sheet
    if (showStreamSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStreamSheet = false },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
                    .padding(horizontal = WaDimens.ScreenHorizontal),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "yt_hdr") {
                    Text("YouTube & Local Stream Deck", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                }
                if (selectedCall != null) {
                    item(key = "yt_local") {
                        WaSecondaryButton(
                            text = "Pick local audio or video",
                            icon = Icons.Rounded.AudioFile,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                runCatching { localTrackPicker.launch(arrayOf("audio/*", "video/*")) }
                                    .onFailure {
                                        runCatching { localTrackPicker.launch(arrayOf("*/*")) }
                                    }
                            },
                        )
                    }
                }
                item(key = "yt_search") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WaSearchBar(
                                value = ytInput,
                                onValueChange = { ytInput = it },
                                placeholder = "Search song or YouTube URL",
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSearchYouTube(ytInput) }),
                                modifier = Modifier.weight(1f),
                            )
                            WaSecondaryButton(
                                text = "Find",
                                icon = Icons.Rounded.Search,
                                loading = deck.searching,
                                enabled = !deck.searching,
                                onClick = { onSearchYouTube(ytInput) },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                        ) {
                            WaPrimaryButton(
                                text = "Stream audio",
                                icon = Icons.Rounded.MusicNote,
                                enabled = selectedCall != null && ytInput.isNotBlank() && !deck.streamingBusy,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val cid = selectedCall?.callId ?: return@WaPrimaryButton
                                    onStreamYtAudio(cid, ytInput)
                                },
                            )
                            WaSecondaryButton(
                                text = "Stream video",
                                icon = Icons.Rounded.Videocam,
                                enabled = selectedCall != null && ytInput.isNotBlank() && !deck.streamingBusy,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val cid = selectedCall?.callId ?: return@WaSecondaryButton
                                    onStreamYtVideo(cid, ytInput)
                                },
                            )
                        }
                        Text("Video quality", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VideoQuality.entries.forEach { q ->
                                WaFilterChip(label = q.label, selected = deck.videoQuality == q, onClick = { onSetVideoQuality(q) })
                            }
                        }
                        Text("Buffer profile", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BufferProfile.entries.forEach { bp ->
                                WaFilterChip(label = bp.label, selected = deck.bufferProfile == bp, onClick = { onSetBufferProfile(bp) })
                            }
                        }
                        WaSwitchRow(
                            title = "Loop local track",
                            subtitle = "Repeat local audio or video continuously",
                            checked = deck.loopTrack,
                            onCheckedChange = onSetLoopTrack,
                        )
                    }
                }
                if (deck.searchResults.isNotEmpty()) {
                    item(key = "yt_hits_hdr") {
                        Text("Search results", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                    }
                    items(deck.searchResults, key = { "yt_${it.id}" }) { hit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(WaColors.SurfaceElevated, RoundedCornerShape(WaShapes.InputRadius))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(hit.title, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${hit.author.ifBlank { "YouTube" }} • ${hit.durationText}", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (selectedCall != null) {
                                IconButton(onClick = { onStreamYtAudio(selectedCall.callId, hit.url) }) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = "Stream audio", tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onStreamYtVideo(selectedCall.callId, hit.url) }) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = "Stream video", tint = WaColors.TextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onEnqueueYt(hit.url, hit.title, false) }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Queue", tint = WaColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (deck.queue.isNotEmpty()) {
                    item(key = "queue_hdr") {
                        Text("Up next (${deck.queue.size})", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                    }
                    items(deck.queue, key = { "queue_${it.uid}" }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(WaColors.SurfaceElevated, RoundedCornerShape(WaShapes.InputRadius))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, color = WaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemoveQueued(item.uid) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = WaColors.TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveCallCard(
    call: ActiveCallInfo,
    deck: CallDeckState,
    modifier: Modifier = Modifier,
    onOpenFullScreen: () -> Unit,
    onOpenStreamSheet: () -> Unit,
    onAnswer: () -> Unit,
    onAnswerWithMusic: () -> Unit,
    onDecline: () -> Unit,
    onHangup: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onSkip: () -> Unit,
    onToggleRecAudio: () -> Unit,
    onToggleRecVideo: () -> Unit,
    onReact: (String) -> Unit,
    onToggleVideo: () -> Unit,
    onSetMixMode: (CallAudioMixMode) -> Unit,
    onSetMicGain: (Int) -> Unit,
    onSetMediaGain: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onFlipCamera: () -> Unit,
) {
    Surface(
        color = WaColors.SurfaceElevated.copy(alpha = 0.94f),
        shape = RoundedCornerShape(WaShapes.CardRadius),
        border = BorderStroke(0.8.dp, WaColors.Primary.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = call.peerDisplay.ifBlank { call.peer },
                        style = MaterialTheme.typography.titleMedium,
                        color = WaColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${call.direction} ${if (call.isVideo) "video" else "voice"} • ${call.phase}",
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.Primary,
                    )
                }
                TextButton(onClick = onOpenStreamSheet) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = WaColors.PrimaryLight, modifier = Modifier.size(16.dp))
                    Text(" Media", color = WaColors.PrimaryLight, style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onOpenFullScreen) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                    Text(" Expand", color = WaColors.Primary, style = MaterialTheme.typography.labelMedium)
                }
                WaPulseDot(active = call.phase != "ended")
            }

            if (call.nowPlaying.isNotBlank()) {
                Text(
                    text = "Streaming: ${call.nowPlaying} (${call.audioState})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WaColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (call.direction == "in" && call.phase !in setOf("active", "ended")) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap)) {
                    WaPrimaryButton(text = "Answer", onClick = onAnswer, modifier = Modifier.weight(1f))
                    WaSecondaryButton(text = "+Music", textColor = WaColors.Primary, onClick = onAnswerWithMusic, modifier = Modifier.weight(1f))
                    WaSecondaryButton(text = "Decline", textColor = WaColors.Danger, onClick = onDecline, modifier = Modifier.weight(1f))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (call.audioState == "playing") {
                        Button(
                            onClick = onPause,
                            modifier = Modifier.size(WaDimens.ButtonHeight),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WaColors.Surface, contentColor = WaColors.TextPrimary),
                            shape = RoundedCornerShape(WaShapes.ButtonRadius),
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", modifier = Modifier.size(18.dp))
                        }
                    } else if (call.audioState == "paused") {
                        Button(
                            onClick = onResume,
                            modifier = Modifier.size(WaDimens.ButtonHeight),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WaColors.Surface, contentColor = WaColors.Primary),
                            shape = RoundedCornerShape(WaShapes.ButtonRadius),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (call.audioState != "idle") {
                        Button(
                            onClick = onStop,
                            modifier = Modifier.size(WaDimens.ButtonHeight),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WaColors.Surface, contentColor = WaColors.TextSecondary),
                            shape = RoundedCornerShape(WaShapes.ButtonRadius),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop media", modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = onSkip,
                            modifier = Modifier.size(WaDimens.ButtonHeight),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WaColors.Surface, contentColor = WaColors.TextSecondary),
                            shape = RoundedCornerShape(WaShapes.ButtonRadius),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Skip", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    WaPrimaryButton(text = "End", icon = Icons.Rounded.CallEnd, danger = true, onClick = onHangup)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WaSecondaryButton(
                        text = if (call.recordingAudio) "Stop Rec" else "Rec Audio",
                        textColor = if (call.recordingAudio) WaColors.Danger else WaColors.TextSecondary,
                        onClick = onToggleRecAudio,
                        modifier = Modifier.weight(1f),
                    )
                    if (call.isVideo) {
                        WaSecondaryButton(
                            text = if (call.recordingVideo) "Stop VRec" else "Rec Video",
                            textColor = if (call.recordingVideo) WaColors.Danger else WaColors.TextSecondary,
                            onClick = onToggleRecVideo,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    WaSecondaryButton(
                        text = when {
                            call.videoMediaActive -> "Locked"
                            call.cameraActive -> "Cam Off"
                            else -> "Cam On"
                        },
                        icon = if (call.videoMediaActive) Icons.Rounded.Lock else null,
                        textColor = if (call.cameraActive || call.videoMediaActive) WaColors.Primary else WaColors.TextSecondary,
                        onClick = onToggleVideo,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WaSecondaryButton(
                        text = if (deck.micMuted) "Unmute" else "Mute",
                        icon = if (deck.micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        iconTint = if (deck.micMuted) WaColors.Danger else WaColors.TextPrimary,
                        textColor = if (deck.micMuted) WaColors.Danger else WaColors.TextSecondary,
                        onClick = onToggleMute,
                        modifier = Modifier.weight(1f),
                    )
                    WaSecondaryButton(
                        text = if (deck.speakerOn) "Speaker" else "Earpiece",
                        icon = if (deck.speakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Hearing,
                        iconTint = if (deck.speakerOn) WaColors.Primary else WaColors.TextSecondary,
                        textColor = if (deck.speakerOn) WaColors.Primary else WaColors.TextSecondary,
                        onClick = onToggleSpeaker,
                        modifier = Modifier.weight(1f),
                    )
                    if (call.cameraActive && !call.videoMediaActive) {
                        WaSecondaryButton(
                            text = "Flip",
                            icon = Icons.Rounded.FlipCameraAndroid,
                            onClick = onFlipCamera,
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CallAudioMixMode.entries.forEach { mode ->
                        WaFilterChip(
                            label = mode.label,
                            selected = deck.audioMixMode == mode,
                            onClick = { onSetMixMode(mode) },
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Mic gain: ${deck.micGainPct}% • Media gain: ${deck.mediaGainPct}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaColors.TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Slider(
                            value = deck.micGainPct.toFloat(),
                            onValueChange = { onSetMicGain(it.roundToInt()) },
                            valueRange = 0f..150f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = WaColors.Primary, activeTrackColor = WaColors.Primary),
                        )
                        Slider(
                            value = deck.mediaGainPct.toFloat(),
                            onValueChange = { onSetMediaGain(it.roundToInt()) },
                            valueRange = 0f..150f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = WaColors.PrimaryLight, activeTrackColor = WaColors.PrimaryLight),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                ) {
                    listOf("👍", "❤️", "😂", "🔥").forEach { emoji ->
                        Button(
                            onClick = { onReact(emoji) },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WaColors.Surface, contentColor = WaColors.TextPrimary),
                            shape = RoundedCornerShape(WaShapes.ButtonRadius),
                        ) {
                            Text(emoji)
                        }
                    }
                }
            }
        }
    }
}

private fun resolveTrackName(context: android.content.Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val v = c.getString(idx).orEmpty().trim()
                    if (v.isNotEmpty()) return v
                }
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "track"
}
