package kt.sanatani.wapower.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import kotlin.math.roundToInt
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaPulseDot
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSectionCard
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.WaTabHeader
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

@OptIn(ExperimentalLayoutApi::class)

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

    val selectedCall = deck.activeCalls.firstOrNull { it.callId == deck.selectedCallId }
        ?: deck.activeCalls.firstOrNull()
    val contactByNormJid = remember(contacts) {
        contacts.associateBy { normalizeJid(it.jid) }
    }
    val filteredHistory = remember(callHistory, callFilter) {
        when (callFilter) {
            "Missed" -> callHistory.filter {
                it.status.lowercase() in setOf("missed", "rejected", "declined", "timeout", "failed", "busy")
            }
            "Incoming" -> callHistory.filter { it.direction == "in" }
            "Outgoing" -> callHistory.filter { it.direction == "out" }
            else -> callHistory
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background),
    ) {
        WaTabHeader(
            title = "Calls & Stream",
            subtitle = if (deck.activeCalls.isNotEmpty()) {
                "${deck.activeCalls.size} active call"
            } else {
                "VoIP & YouTube live deck"
            },
            trailing = {
                WaPulseDot(active = deck.activeCalls.isNotEmpty())
                WaProfileHeaderAction(
                    displayName = selfName,
                    avatarPath = selfAvatar,
                    onClick = onOpenProfileSettings,
                )
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(WaDimens.SectionGap),
        ) {
            if (deck.statusNote.isNotBlank()) {
                item(key = "status_note") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(),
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

            // Active Calls Deck
            items(deck.activeCalls, key = { "active_${it.callId}" }) { call ->
                ActiveCallCard(
                    call = call,
                    deck = deck,
                    modifier = Modifier.animateItem(),
                    onOpenFullScreen = { onOpenActiveCallOverlay(call.callId) },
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

            // Dialer Card
            item(key = "dialer") {
                WaSectionCard(title = "Place call", icon = Icons.Rounded.Call) {
                    WaSearchBar(
                        value = dialTarget,
                        onValueChange = { dialTarget = it },
                        placeholder = "919876543210 or JID",
                        leadingIcon = Icons.Rounded.Call,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                    ) {
                        WaPrimaryButton(
                            text = "Voice",
                            icon = Icons.Rounded.Call,
                            onClick = { onPlaceCall(dialTarget, false) },
                            modifier = Modifier.weight(1f),
                        )
                        WaSecondaryButton(
                            text = "Video",
                            icon = Icons.Rounded.Videocam,
                            onClick = { onPlaceCall(dialTarget, true) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // YouTube Live Video / Voice Streamer Deck
            item(key = "yt_deck") {
                WaSectionCard(title = "YouTube live stream", icon = Icons.Rounded.MusicNote) {
                    if (selectedCall != null) {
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

                    HorizontalDivider(color = WaColors.Divider)

                    Text("Video quality", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                        verticalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    ) {
                        VideoQuality.entries.forEach { q ->
                            WaFilterChip(
                                label = q.label,
                                selected = deck.videoQuality == q,
                                onClick = { onSetVideoQuality(q) },
                            )
                        }
                    }

                    Text("Buffer profile", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                        verticalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    ) {
                        BufferProfile.entries.forEach { bp ->
                            WaFilterChip(
                                label = bp.label,
                                selected = deck.bufferProfile == bp,
                                onClick = { onSetBufferProfile(bp) },
                            )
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

        // YouTube Search Hits
        if (deck.searchResults.isNotEmpty()) {
            item(key = "yt_hits_hdr") {
                Text("Search results", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
            }
            items(deck.searchResults, key = { "yt_${it.id}" }) { hit ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(WaColors.CardBackground, RoundedCornerShape(WaShapes.CardRadius))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = hit.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = WaColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${hit.author.ifBlank { "YouTube" }}  •  ${hit.durationText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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

        // Queue
        if (deck.queue.isNotEmpty()) {
            item(key = "queue_hdr") {
                Text("DJ queue (${deck.queue.size})", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
            }
            items(deck.queue, key = { "queue_${it.uid}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(WaColors.CardBackground, RoundedCornerShape(WaShapes.InputRadius))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onRemoveQueued(item.uid) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = WaColors.TextMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Call History
        item(key = "history_card") {
            WaSectionCard(title = "Recent calls", icon = Icons.Rounded.Call) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("All", "Missed", "Incoming", "Outgoing").forEach { tab ->
                        WaFilterChip(
                            label = tab,
                            selected = callFilter == tab,
                            onClick = { callFilter = tab },
                        )
                    }
                }
                if (filteredHistory.isEmpty()) {
                    Text(
                        text = if (callFilter == "All") "No call logs yet" else "No $callFilter calls yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextMuted,
                    )
                } else {
                    filteredHistory.forEachIndexed { idx, log ->
                        val normPeer = normalizeJid(log.peerJid)
                        val contact = contactByNormJid[normPeer]
                        val peerLabel = WaDisplayFormatter.resolveDisplayName(
                            (contact?.fullName?.takeIf { it.isNotBlank() } ?: contact?.pushName).orEmpty(),
                            log.peerJid,
                        )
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            WaAvatar(
                                name = peerLabel,
                                avatarPath = contact?.avatarPath.orEmpty(),
                                size = 40.dp,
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
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = arrowIcon,
                                        contentDescription = null,
                                        tint = arrowTint,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "$dirArrowText ${if (isMissed) "Missed" else if (log.direction == "in") "Incoming" else "Outgoing"} • ${formatShortTime(log.startedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WaColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(onClick = { onPlaceCall(log.peerJid, log.isVideo) }) {
                                Icon(
                                    imageVector = if (log.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = if (log.isVideo) "Video call back" else "Voice call back",
                                    tint = WaColors.Primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (idx < filteredHistory.lastIndex) {
                            HorizontalDivider(color = WaColors.Divider, modifier = Modifier.padding(start = 52.dp))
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
    WaSectionCard(
        title = call.peerDisplay.ifBlank { call.peer },
        modifier = modifier,
        elevated = true,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${call.direction} ${if (call.isVideo) "video" else "voice"} • ${call.phase}",
                style = MaterialTheme.typography.labelMedium,
                color = WaColors.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenFullScreen) {
                Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                Text(" Call UI", color = WaColors.Primary, style = MaterialTheme.typography.labelMedium)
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
                WaPrimaryButton(
                    text = "Answer",
                    onClick = onAnswer,
                    modifier = Modifier.weight(1f),
                )
                WaSecondaryButton(
                    text = "+Music",
                    textColor = WaColors.Primary,
                    borderColor = WaColors.Primary.copy(alpha = 0.6f),
                    onClick = onAnswerWithMusic,
                    modifier = Modifier.weight(1f),
                )
                WaSecondaryButton(
                    text = "Decline",
                    textColor = WaColors.Danger,
                    borderColor = WaColors.Danger.copy(alpha = 0.5f),
                    onClick = onDecline,
                    modifier = Modifier.weight(1f),
                )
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
                WaPrimaryButton(
                    text = "Hang up",
                    icon = Icons.Rounded.CallEnd,
                    danger = true,
                    onClick = onHangup,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WaSecondaryButton(
                    text = if (call.recordingAudio) "Stop Rec" else "Rec Audio",
                    textColor = if (call.recordingAudio) WaColors.Danger else WaColors.TextSecondary,
                    borderColor = if (call.recordingAudio) WaColors.Danger else WaColors.CardBorder,
                    onClick = onToggleRecAudio,
                    modifier = Modifier.weight(1f),
                )
                if (call.isVideo) {
                    WaSecondaryButton(
                        text = if (call.recordingVideo) "Stop VRec" else "Rec Video",
                        textColor = if (call.recordingVideo) WaColors.Danger else WaColors.TextSecondary,
                        borderColor = if (call.recordingVideo) WaColors.Danger else WaColors.CardBorder,
                        onClick = onToggleRecVideo,
                        modifier = Modifier.weight(1f),
                    )
                }
                WaSecondaryButton(
                    text = when {
                        call.videoMediaActive -> "Cam Locked"
                        call.cameraActive -> "Cam Off"
                        else -> "Cam On"
                    },
                    icon = if (call.videoMediaActive) Icons.Rounded.Lock else null,
                    textColor = if (call.cameraActive || call.videoMediaActive) WaColors.Primary else WaColors.TextSecondary,
                    borderColor = if (call.cameraActive || call.videoMediaActive) WaColors.Primary else WaColors.CardBorder,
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("👍", "❤️", "😂", "🔥").forEach { emoji ->
                    Button(
                        onClick = { onReact(emoji) },
                        modifier = Modifier
                            .weight(1f)
                            .height(WaDimens.ButtonHeight),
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
