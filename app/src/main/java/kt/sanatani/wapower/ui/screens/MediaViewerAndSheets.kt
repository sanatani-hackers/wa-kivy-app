package kt.sanatani.wapower.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kt.sanatani.wapower.core.MediaAttachmentHelper
import kt.sanatani.wapower.core.VoiceNoteWaveformHelper
import kt.sanatani.wapower.core.VoicePlaybackState
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.formatFullDateTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File

internal data class StagedAttachment(
    val uri: Uri,
    val mimeType: String,
    val fileName: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AttachmentPickerSheet(
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onPickAudio: () -> Unit,
    onPickContact: () -> Unit,
    onPickPoll: () -> Unit = {},
    onPickLocation: () -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = WaColors.GlassSheet,
        contentColor = WaColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Share Attachment",
                style = MaterialTheme.typography.titleMedium,
                color = WaColors.TextPrimary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AttachmentOptionTile("Gallery", Icons.Rounded.PhotoLibrary, WaColors.Primary, onPickGallery)
                AttachmentOptionTile("Camera", Icons.Rounded.CameraAlt, WaColors.PrimaryLight, onTakePhoto)
                AttachmentOptionTile("Document", Icons.Rounded.Description, WaColors.Info, onPickDocument)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AttachmentOptionTile("Audio", Icons.Rounded.AudioFile, WaColors.Success, onPickAudio)
                AttachmentOptionTile("Contact", Icons.Rounded.Person, WaColors.Secondary, onPickContact)
                AttachmentOptionTile("Poll", Icons.Rounded.Poll, WaColors.Primary, onPickPoll)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AttachmentOptionTile("Location", Icons.Rounded.LocationOn, WaColors.Danger, onPickLocation)
                Spacer(Modifier.width(76.dp))
                Spacer(Modifier.width(76.dp))
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun AttachmentOptionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            color = WaColors.SurfaceElevated,
            shape = CircleShape,
            modifier = Modifier.size(54.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = WaColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
internal fun MediaCaptionPreviewDialog(
    staged: StagedAttachment,
    initialCaption: String,
    uploading: Boolean,
    onDismiss: () -> Unit,
    onSend: (caption: String, hdQuality: Boolean) -> Unit,
) {
    var caption by remember(staged.uri) { mutableStateOf(initialCaption) }
    var hdQuality by remember { mutableStateOf(false) }
    val isImage = staged.mimeType.lowercase().startsWith("image/")
    val isVideo = staged.mimeType.lowercase().startsWith("video/")

    Dialog(
        onDismissRequest = { if (!uploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(WaColors.Background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onDismiss,
                    enabled = !uploading,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = WaColors.TextPrimary)
                }
                if (isImage) {
                    Surface(
                        color = if (hdQuality) WaColors.Primary else WaColors.SurfaceElevated,
                        shape = RoundedCornerShape(WaShapes.PillRadius),
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(WaShapes.PillRadius))
                            .clickable { hdQuality = !hdQuality },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HighQuality,
                                contentDescription = null,
                                tint = if (hdQuality) WaColors.ButtonText else WaColors.Primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (hdQuality) "HD Quality" else "Standard",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hdQuality) WaColors.ButtonText else WaColors.TextPrimary,
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (isVideo) "Video Preview" else "Attachment",
                        style = MaterialTheme.typography.titleMedium,
                        color = WaColors.TextPrimary,
                    )
                }
                Spacer(Modifier.size(48.dp))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isImage -> {
                        AsyncImage(
                            model = staged.uri,
                            contentDescription = staged.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(WaShapes.CardRadius)),
                        )
                    }
                    else -> {
                        Surface(
                            color = WaColors.Surface,
                            shape = RoundedCornerShape(WaShapes.CardRadius),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (isVideo) Icons.Rounded.PlayArrow else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = WaColors.Primary,
                                    modifier = Modifier.size(48.dp),
                                )
                                Text(
                                    text = staged.fileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WaColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = staged.mimeType,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WaColors.BackgroundSecondary)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = { Text("Add a caption...", color = WaColors.TextMuted) },
                    maxLines = 3,
                    shape = RoundedCornerShape(WaShapes.PillRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = WaColors.InputBackground,
                        unfocusedContainerColor = WaColors.InputBackground,
                        focusedBorderColor = WaColors.Primary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = WaColors.TextPrimary,
                        unfocusedTextColor = WaColors.TextPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = WaColors.ButtonBackground,
                    shape = CircleShape,
                    modifier = Modifier.size(WaDimens.ButtonHeight),
                ) {
                    IconButton(
                        onClick = { onSend(caption.trim(), hdQuality) },
                        enabled = !uploading,
                    ) {
                        if (uploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = WaColors.ButtonText,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send attachment",
                                tint = WaColors.ButtonText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContactSharePickerSheet(
    contacts: List<ContactEntity>,
    onDismiss: () -> Unit,
    onSelectContact: (displayName: String, phoneOrJid: String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val people = remember(contacts, query) {
        val q = query.trim().lowercase()
        contacts.filter { c ->
            !c.jid.endsWith("@g.us") && !WaDisplayFormatter.isStatusBroadcast(c.jid) && (
                q.isEmpty() ||
                    c.fullName.lowercase().contains(q) ||
                    c.pushName.lowercase().contains(q) ||
                    c.phone.lowercase().contains(q) ||
                    c.jid.lowercase().contains(q)
                )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = WaColors.GlassSheet,
        contentColor = WaColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WaDimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Send Contact Card", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
            WaSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search contacts",
                shape = RoundedCornerShape(WaShapes.PillRadius),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 340.dp),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(people, key = { it.jid }) { c ->
                    val name = WaDisplayFormatter.resolveDisplayName(c.fullName, c.jid, c.fullName, c.pushName, c.phone)
                    val phoneDisplay = WaDisplayFormatter.formatPhoneDisplay(c.phone.ifBlank { c.jid })
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(WaShapes.InputRadius))
                            .clickable { onSelectContact(name, c.phone.ifBlank { c.jid }) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WaAvatar(name = name, avatarPath = c.avatarPath, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.titleSmall,
                                color = WaColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = phoneDisplay,
                                style = MaterialTheme.typography.labelMedium,
                                color = WaColors.TextMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
internal fun VoiceNoteBubblePlayer(
    msg: MessageEntity,
    playback: VoicePlaybackState,
    onTogglePlay: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
) {
    val isThisMsg = playback.msgId == msg.id
    val isPlaying = isThisMsg && playback.isPlaying
    val bars = remember(msg.id, msg.rawJson) { VoiceNoteWaveformHelper.extractBubbleBars(msg, 28) }
    val progressFraction = if (isThisMsg && playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val timeLabel = when {
        isThisMsg && playback.positionMs > 0L -> VoiceNoteWaveformHelper.formatDurationMs(playback.positionMs)
        isThisMsg && playback.durationMs > 0L -> VoiceNoteWaveformHelper.formatDurationMs(playback.durationMs)
        else -> msg.body.substringAfter('(').substringBefore(')').ifBlank { "Audio" }
    }

    Column(
        modifier = Modifier
            .width(236.dp)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = WaColors.Primary,
                shape = CircleShape,
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onTogglePlay),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = WaColors.ButtonText,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .pointerInput(msg.id, isThisMsg) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    },
            ) {
                val count = bars.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * 0.56f).coerceAtLeast(2.dp.toPx())
                val centerY = size.height / 2f
                for (i in 0 until count) {
                    val norm = bars[i]
                    val h = (size.height * norm).coerceAtLeast(4.dp.toPx())
                    val barFrac = i.toFloat() / count.toFloat()
                    val color = if (barFrac <= progressFraction && isThisMsg) {
                        WaColors.Primary
                    } else {
                        WaColors.TextMuted.copy(alpha = 0.72f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(i * slotWidth, centerY - h / 2f),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = WaColors.TextSecondary,
            )
            Surface(
                color = Color.Black.copy(alpha = 0.28f),
                shape = RoundedCornerShape(WaShapes.PillRadius),
                modifier = Modifier.clickable(onClick = onCycleSpeed),
            ) {
                val speedText = when {
                    playback.speed >= 1.9f -> "2x"
                    playback.speed >= 1.4f -> "1.5x"
                    else -> "1x"
                }
                Text(
                    text = speedText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = WaColors.Primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun ContactCardBubbleBlock(
    msg: MessageEntity,
    onCopyPhone: (String) -> Unit,
) {
    val lines = msg.body.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val name = lines.firstOrNull() ?: "Shared Contact"
    val phone = lines.getOrNull(1).orEmpty()

    Surface(
        color = Color.Black.copy(alpha = 0.28f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.width(232.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WaAvatar(name = name, avatarPath = "", size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = WaColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (phone.isNotBlank()) {
                        Text(
                            text = phone,
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (phone.isNotBlank()) {
                HorizontalDivider(color = WaColors.Divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCopyPhone(phone) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy phone", style = MaterialTheme.typography.labelMedium, color = WaColors.Primary)
                }
            }
        }
    }
}

@Composable
internal fun FullscreenMediaViewerDialog(
    mediaMessages: List<MessageEntity>,
    initialMsgId: String,
    resolveSender: (MessageEntity) -> String,
    onNotice: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val initialIndex = remember(mediaMessages, initialMsgId) {
        mediaMessages.indexOfFirst { it.id == initialMsgId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { mediaMessages.size })
    var currentScale by remember { mutableFloatStateOf(1f) }
    val currentMsg = mediaMessages.getOrNull(pagerState.currentPage)

    LaunchedEffect(pagerState.currentPage) {
        currentScale = 1f
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WaColors.Background),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = currentScale <= 1.05f,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val item = mediaMessages[page]
                val file = File(item.mediaPath)
                if (item.msgType == "video") {
                    val isCurrent = pagerState.currentPage == page
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (isCurrent && file.exists()) {
                            val player = remember(item.mediaPath) {
                                ExoPlayer.Builder(context).build().apply {
                                    setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                                    prepare()
                                    playWhenReady = true
                                }
                            }
                            DisposableEffect(player) {
                                onDispose { player.release() }
                            }
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        this.player = player
                                        useController = true
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                } else {
                    var scale by remember(item.id) { mutableFloatStateOf(1f) }
                    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
                    var offsetY by remember(item.id) { mutableFloatStateOf(0f) }

                    LaunchedEffect(scale) {
                        if (pagerState.currentPage == page) {
                            currentScale = scale
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(item.id) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            scale = 2.5f
                                        }
                                    }
                                )
                            }
                            .pointerInput(item.id) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = nextScale
                                    if (nextScale > 1.05f) {
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = file,
                            contentDescription = item.body,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX
                                    translationY = offsetY
                                },
                        )
                    }
                }
            }

            // Floating translucent top bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = WaColors.TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentMsg?.let(resolveSender).orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        color = WaColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = currentMsg?.let { formatFullDateTime(it.ts) }.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = WaColors.TextSecondary,
                    )
                }
                if (currentMsg != null) {
                    IconButton(
                        onClick = {
                            val res = MediaAttachmentHelper.saveMediaFileToGallery(
                                context = context,
                                file = File(currentMsg.mediaPath),
                                mimeType = currentMsg.mediaMime,
                            )
                            onNotice(res.getOrElse { it.message ?: "Save failed" })
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Save to Gallery", tint = WaColors.Primary)
                    }
                    IconButton(
                        onClick = {
                            MediaAttachmentHelper.shareLocalMedia(
                                context = context,
                                file = File(currentMsg.mediaPath),
                                mimeType = currentMsg.mediaMime,
                            ).onFailure { err ->
                                onNotice(err.message ?: "Share failed")
                            }
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = WaColors.TextPrimary)
                    }
                }
            }

            // Floating bottom page + caption strip
            if (currentMsg != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val cap = currentMsg.body
                    if (cap.isNotBlank() && cap !in setOf("Photo", "Video", "View-Once Photo", "View-Once Video", "[Sticker]")) {
                        Text(
                            text = cap,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WaColors.TextPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (mediaMessages.size > 1) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${mediaMessages.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WaColors.Primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PollComposerDialog(
    onDismiss: () -> Unit,
    onSendPoll: (question: String, options: List<String>, allowMultiple: Boolean) -> Unit,
) {
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    var opt4 by remember { mutableStateOf("") }
    var allowMultiple by remember { mutableStateOf(true) }

    val cleanOpts = listOf(opt1, opt2, opt3, opt4).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val valid = question.trim().isNotEmpty() && cleanOpts.size >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WaColors.SurfaceElevated,
        titleContentColor = WaColors.TextPrimary,
        title = { Text("Create Poll") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Question") },
                    singleLine = true,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                )
                OutlinedTextField(
                    value = opt1,
                    onValueChange = { opt1 = it },
                    label = { Text("Option 1") },
                    singleLine = true,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                )
                OutlinedTextField(
                    value = opt2,
                    onValueChange = { opt2 = it },
                    label = { Text("Option 2") },
                    singleLine = true,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                )
                OutlinedTextField(
                    value = opt3,
                    onValueChange = { opt3 = it },
                    label = { Text("Option 3 (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                )
                OutlinedTextField(
                    value = opt4,
                    onValueChange = { opt4 = it },
                    label = { Text("Option 4 (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Allow multiple answers", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextPrimary)
                    Switch(
                        checked = allowMultiple,
                        onCheckedChange = { allowMultiple = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = WaColors.ButtonText, checkedTrackColor = WaColors.Primary),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSendPoll(question.trim(), cleanOpts, allowMultiple) },
            ) { Text("Send Poll", color = WaColors.Primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = WaColors.TextSecondary) }
        },
    )
}

@Composable
internal fun LocationComposerDialog(
    onDismiss: () -> Unit,
    onSendLocation: (lat: Double, lng: Double, name: String, address: String) -> Unit,
) {
    var placeName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("28.6139") }
    var lngText by remember { mutableStateOf("77.2090") }
    val lat = latText.trim().toDoubleOrNull()
    val lng = lngText.trim().toDoubleOrNull()
    val valid = lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WaColors.SurfaceElevated,
        titleContentColor = WaColors.TextPrimary,
        title = { Text("Share Location") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text("Place name") },
                    singleLine = true,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address / note") },
                    singleLine = true,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Longitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSendLocation(lat!!, lng!!, placeName.trim(), address.trim()) },
            ) { Text("Send Location", color = WaColors.Primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = WaColors.TextSecondary) }
        },
    )
}
