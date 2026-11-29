package kt.sanatani.wapower.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kt.sanatani.wapower.calls.ActiveCallInfo
import kt.sanatani.wapower.calls.BufferProfile
import kt.sanatani.wapower.calls.CallDeckState
import kt.sanatani.wapower.calls.VideoQuality
import kt.sanatani.wapower.db.CallLogEntity
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSectionCard
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.WaTabHeader
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.components.waTextFieldColors
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

@Composable
fun CallsScreen(
    deck: CallDeckState,
    callHistory: List<CallLogEntity>,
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
) {
    val context = LocalContext.current
    var dialTarget by rememberSaveable { mutableStateOf("") }
    var ytInput by rememberSaveable { mutableStateOf("") }

    val selectedCall = deck.activeCalls.firstOrNull { it.callId == deck.selectedCallId }
        ?: deck.activeCalls.firstOrNull()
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
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (deck.activeCalls.isNotEmpty()) WaColors.Primary else WaColors.TextMuted),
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
                    Text(
                        text = deck.statusNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.PrimaryLight,
                    )
                }
            }

            // Active Calls Deck
            items(deck.activeCalls, key = { "active_${it.callId}" }) { call ->
                ActiveCallCard(
                    call = call,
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
                )
            }

            // Dialer Card
            item(key = "dialer") {
                WaSectionCard(title = "Place call", icon = Icons.Rounded.Call) {
                    OutlinedTextField(
                        value = dialTarget,
                        onValueChange = { dialTarget = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("919876543210 or JID", color = WaColors.TextMuted) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                        colors = waTextFieldColors(),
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
                            compact = true,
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
                        OutlinedTextField(
                            value = ytInput,
                            onValueChange = { ytInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Search song or YouTube URL", color = WaColors.TextMuted) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearchYouTube(ytInput) }),
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            colors = waTextFieldColors(),
                        )
                        WaSecondaryButton(
                            text = "Find",
                            icon = Icons.Rounded.Search,
                            compact = true,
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
                            compact = true,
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
                            compact = true,
                            enabled = selectedCall != null && ytInput.isNotBlank() && !deck.streamingBusy,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val cid = selectedCall?.callId ?: return@WaSecondaryButton
                                onStreamYtVideo(cid, ytInput)
                            },
                        )
                    }

                    HorizontalDivider(color = WaColors.Divider)

                    Text("Stream settings", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap)) {
                        items(VideoQuality.entries, key = { it.name }) { q ->
                            val selected = deck.videoQuality == q
                            FilterChip(
                                selected = selected,
                                onClick = { onSetVideoQuality(q) },
                                label = { Text(q.label) },
                                shape = RoundedCornerShape(WaShapes.InputRadius),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WaColors.SurfaceElevated,
                                    selectedLabelColor = WaColors.Primary,
                                    containerColor = WaColors.Surface,
                                    labelColor = WaColors.TextSecondary,
                                ),
                            )
                        }
                        items(BufferProfile.entries, key = { it.name }) { bp ->
                            val selected = deck.bufferProfile == bp
                            FilterChip(
                                selected = selected,
                                onClick = { onSetBufferProfile(bp) },
                                label = { Text(bp.label) },
                                shape = RoundedCornerShape(WaShapes.InputRadius),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WaColors.SurfaceElevated,
                                    selectedLabelColor = WaColors.Primary,
                                    containerColor = WaColors.Surface,
                                    labelColor = WaColors.TextSecondary,
                                ),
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
                    IconButton(onClick = { onRemoveQueued(item.uid) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = WaColors.TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Call History
        item(key = "history_hdr") {
            Text("Recent calls", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
        }
        if (callHistory.isEmpty()) {
            item(key = "history_empty") {
                Text("No call logs yet", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted)
            }
        } else {
            items(callHistory, key = { "hist_${it.callId}" }) { log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = log.peerJid.substringBefore('@').substringBefore(':').ifBlank { log.peerJid },
                            style = MaterialTheme.typography.bodyLarge,
                            color = WaColors.TextPrimary,
                        )
                        Text(
                            text = "${log.direction} • ${if (log.isVideo) "video" else "voice"} • ${log.status}",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.TextSecondary,
                        )
                    }
                    Text(
                        text = formatShortTime(log.startedAt),
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.TextMuted,
                    )
                }
                HorizontalDivider(color = WaColors.Divider)
            }
        }
    }
    }
}

@Composable
private fun ActiveCallCard(
    call: ActiveCallInfo,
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
) {
    WaSectionCard(
        title = call.peerDisplay.ifBlank { call.peer },
        elevated = true,
        accentBorder = true,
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
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(WaColors.Primary),
            )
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
                    compact = true,
                    onClick = onAnswer,
                    modifier = Modifier.weight(1f),
                )
                WaSecondaryButton(
                    text = "+Music",
                    compact = true,
                    textColor = WaColors.Primary,
                    borderColor = WaColors.Primary.copy(alpha = 0.6f),
                    onClick = onAnswerWithMusic,
                    modifier = Modifier.weight(1f),
                )
                WaSecondaryButton(
                    text = "Decline",
                    compact = true,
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
                    OutlinedButton(
                        onClick = onPause,
                        modifier = Modifier.height(WaDimens.CompactButtonHeight),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = WaColors.TextPrimary, modifier = Modifier.size(16.dp))
                    }
                } else if (call.audioState == "paused") {
                    OutlinedButton(
                        onClick = onResume,
                        modifier = Modifier.height(WaDimens.CompactButtonHeight),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                    }
                }
                if (call.audioState != "idle") {
                    OutlinedButton(
                        onClick = onStop,
                        modifier = Modifier.height(WaDimens.CompactButtonHeight),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop media", tint = WaColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = onSkip,
                        modifier = Modifier.height(WaDimens.CompactButtonHeight),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Skip", tint = WaColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                WaPrimaryButton(
                    text = "Hang up",
                    icon = Icons.Rounded.CallEnd,
                    compact = true,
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
                    compact = true,
                    textColor = if (call.recordingAudio) WaColors.Danger else WaColors.TextSecondary,
                    borderColor = if (call.recordingAudio) WaColors.Danger else WaColors.CardBorder,
                    onClick = onToggleRecAudio,
                    modifier = Modifier.weight(1f),
                )
                if (call.isVideo) {
                    WaSecondaryButton(
                        text = if (call.recordingVideo) "Stop VRec" else "Rec Video",
                        compact = true,
                        textColor = if (call.recordingVideo) WaColors.Danger else WaColors.TextSecondary,
                        borderColor = if (call.recordingVideo) WaColors.Danger else WaColors.CardBorder,
                        onClick = onToggleRecVideo,
                        modifier = Modifier.weight(1f),
                    )
                }
                WaSecondaryButton(
                    text = if (call.videoActive) "Cam Off" else "Cam On",
                    compact = true,
                    textColor = if (call.videoActive) WaColors.Primary else WaColors.TextSecondary,
                    borderColor = if (call.videoActive) WaColors.Primary else WaColors.CardBorder,
                    onClick = onToggleVideo,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("👍", "❤️", "😂", "🔥").forEach { emoji ->
                    OutlinedButton(
                        onClick = { onReact(emoji) },
                        modifier = Modifier
                            .weight(1f)
                            .height(WaDimens.CompactButtonHeight),
                        contentPadding = PaddingValues(0.dp),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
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
