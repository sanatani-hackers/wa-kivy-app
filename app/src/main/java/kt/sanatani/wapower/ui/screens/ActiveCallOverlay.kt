package kt.sanatani.wapower.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.delay
import kt.sanatani.wapower.calls.ActiveCallInfo
import kt.sanatani.wapower.calls.CallAudioMixMode
import kt.sanatani.wapower.calls.CallDeckState
import kt.sanatani.wapower.ui.components.WaAmbientBackdrop
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaGlassCard
import kt.sanatani.wapower.ui.components.WaGlassStyle
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.waGlass
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaShapes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveCallOverlay(
    call: ActiveCallInfo,
    deck: CallDeckState,
    resolvedName: String,
    resolvedAvatar: String,
    onMinimize: () -> Unit,
    onAnswer: () -> Unit,
    onAnswerWithMusic: () -> Unit,
    onDecline: () -> Unit,
    onHangup: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onSetMixMode: (CallAudioMixMode) -> Unit,
    onSetMicGain: (Int) -> Unit,
    onSetMediaGain: (Int) -> Unit,
    onStopMedia: () -> Unit,
    onAttachRemoteSurface: (Surface) -> Unit,
    onDetachRemoteSurface: () -> Unit,
    onAttachCameraPreview: (Surface?) -> Unit,
) {
    val context = LocalContext.current
    val isIncomingRinging = call.direction == "in" && call.phase !in setOf("active", "ended")
    var showMixerDrawer by remember { mutableStateOf(false) }

    val camPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleCamera()
    }
    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* CallHardwareEngine checks permission dynamically */ }

    LaunchedEffect(call.phase) {
        if (call.phase == "active") {
            val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (!hasMic) micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    var nowEpoch by remember(call.callId) { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(call.callId, call.phase) {
        while (true) {
            nowEpoch = System.currentTimeMillis() / 1000L
            delay(1000L)
        }
    }
    val elapsedSec = (nowEpoch - call.startedAtSec).coerceAtLeast(0L)
    val timerLabel = "%02d:%02d".format(elapsedSec / 60L, elapsedSec % 60L)

    WaAmbientBackdrop(warmAlpha = 0.14f, coolAlpha = 0.08f) {
        if (resolvedAvatar.isNotBlank() && (isIncomingRinging || deck.remoteVideoPort <= 0)) {
            val bgData: Any = if (resolvedAvatar.startsWith("http", ignoreCase = true)) {
                resolvedAvatar
            } else {
                File(resolvedAvatar)
            }
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(46.dp)
            } else {
                Modifier
            }
            AsyncImage(
                model = bgData,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurMod)
                    .alpha(0.24f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x8A07080B),
                                Color(0xBA040507),
                                Color(0xE8000000),
                            )
                        )
                    ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
        if (!isIncomingRinging && (deck.remoteVideoPort > 0 || call.isVideo || call.videoActive)) {
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(h: SurfaceHolder) {
                                onAttachRemoteSurface(h.surface)
                            }

                            override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) {}

                            override fun surfaceDestroyed(h: SurfaceHolder) {
                                onDetachRemoteSurface()
                            }
                        })
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Local Camera PiP preview (explicitly stays hidden/locked if videoMediaActive)
        if (!isIncomingRinging && call.cameraActive && !call.videoMediaActive) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 74.dp, end = 16.dp)
                    .size(width = 104.dp, height = 148.dp),
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            setZOrderMediaOverlay(true)
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(h: SurfaceHolder) {
                                    onAttachCameraPreview(h.surface)
                                }

                                override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, h2: Int) {}

                                override fun surfaceDestroyed(h: SurfaceHolder) {
                                    onAttachCameraPreview(null)
                                }
                            })
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Top Bar (Minimize + E2E Encryption Label)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (!isIncomingRinging) {
                IconButton(onClick = onMinimize, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize call", tint = WaColors.TextPrimary)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .waGlass(
                        shape = RoundedCornerShape(WaShapes.PillRadius),
                        style = WaGlassStyle.CHROME,
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(12.dp))
                    Text("End-to-end encrypted", style = MaterialTheme.typography.labelSmall, color = WaColors.TextSecondary)
                }
                if (deck.statusNote.isNotBlank()) {
                    Text(
                        text = deck.statusNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = WaColors.PrimaryLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!isIncomingRinging && call.cameraActive && !call.videoMediaActive) {
                IconButton(onClick = onFlipCamera, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip camera", tint = WaColors.TextPrimary)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }

        // Centered Peer Identity
        if (isIncomingRinging || deck.remoteVideoPort <= 0) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 120.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WaAvatar(
                    name = resolvedName,
                    avatarPath = resolvedAvatar,
                    size = 116.dp,
                )
                Text(
                    text = resolvedName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = WaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        isIncomingRinging -> if (call.isVideo) "WhatsApp video call" else "WhatsApp voice call"
                        call.phase == "active" -> timerLabel
                        else -> "${call.phase.replaceFirstChar { it.uppercase() }}..."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (call.phase == "active") WaColors.Primary else WaColors.TextSecondary,
                )
                if (call.videoMediaActive) {
                    Box(
                        modifier = Modifier.waGlass(
                            shape = RoundedCornerShape(WaShapes.PillRadius),
                            style = WaGlassStyle.GOLD,
                            accentGlow = true,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(14.dp))
                            Text("Video playback active • Camera locked", style = MaterialTheme.typography.labelSmall, color = WaColors.PrimaryLight)
                        }
                    }
                }
                if (call.nowPlaying.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(15.dp))
                        Text(call.nowPlaying, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Bottom Deck
        if (isIncomingRinging) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                WaSecondaryButton(
                    text = "Answer + Music",
                    icon = Icons.Rounded.MusicNote,
                    textColor = WaColors.Primary,
                    onClick = onAnswerWithMusic,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CallCircleAction(
                        label = "Decline",
                        icon = Icons.Rounded.CallEnd,
                        container = WaColors.Danger,
                        tint = Color.White,
                        sizeDp = 64,
                        onClick = onDecline,
                    )
                    CallCircleAction(
                        label = "Answer",
                        icon = Icons.Rounded.Call,
                        container = WaColors.Success,
                        tint = Color.Black,
                        sizeDp = 64,
                        onClick = onAnswer,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnimatedVisibility(visible = showMixerDrawer) {
                    WaGlassCard(
                        style = WaGlassStyle.ELEVATED,
                        accentGlow = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Call Audio Mixer", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                                if (call.audioState != "idle" || call.videoMediaActive) {
                                    TextButton(onClick = onStopMedia) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = WaColors.Danger, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (call.videoMediaActive) "Stop Video & Audio" else "Stop Media",
                                            color = WaColors.Danger,
                                        )
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CallAudioMixMode.entries.forEach { mode ->
                                    WaFilterChip(
                                        label = mode.label,
                                        selected = deck.audioMixMode == mode,
                                        onClick = { onSetMixMode(mode) },
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Mic level: ${deck.micGainPct}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.TextSecondary,
                                )
                                Slider(
                                    value = deck.micGainPct.toFloat(),
                                    onValueChange = { onSetMicGain(it.toInt()) },
                                    valueRange = 0f..150f,
                                    enabled = !deck.micMuted && deck.audioMixMode != CallAudioMixMode.MEDIA_ONLY,
                                    colors = SliderDefaults.colors(
                                        thumbColor = WaColors.Primary,
                                        activeTrackColor = WaColors.Primary,
                                    ),
                                )
                            }
                            Column {
                                Text(
                                    text = "Media level: ${deck.mediaGainPct}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.TextSecondary,
                                )
                                Slider(
                                    value = deck.mediaGainPct.toFloat(),
                                    onValueChange = { onSetMediaGain(it.toInt()) },
                                    valueRange = 0f..150f,
                                    enabled = deck.audioMixMode != CallAudioMixMode.MIC_ONLY,
                                    colors = SliderDefaults.colors(
                                        thumbColor = WaColors.Primary,
                                        activeTrackColor = WaColors.Primary,
                                    ),
                                )
                            }
                        }
                    }
                }

                WaGlassCard(
                    style = WaGlassStyle.CHROME,
                    accentGlow = true,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallCircleAction(
                            label = if (deck.speakerOn) "Speaker" else "Earpiece",
                            icon = if (deck.speakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Hearing,
                            container = if (deck.speakerOn) WaColors.Primary else WaColors.SurfaceElevated,
                            tint = if (deck.speakerOn) WaColors.ButtonText else WaColors.TextPrimary,
                            sizeDp = 50,
                            onClick = onToggleSpeaker,
                        )
                        CallCircleAction(
                            label = when {
                                call.videoMediaActive -> "Locked"
                                call.cameraActive -> "Cam On"
                                else -> "Camera"
                            },
                            icon = when {
                                call.videoMediaActive -> Icons.Rounded.Lock
                                call.cameraActive -> Icons.Rounded.Videocam
                                else -> Icons.Rounded.VideocamOff
                            },
                            container = when {
                                call.videoMediaActive -> WaColors.SurfaceElevated
                                call.cameraActive -> WaColors.Primary
                                else -> WaColors.SurfaceElevated
                            },
                            tint = when {
                                call.videoMediaActive -> WaColors.TextMuted
                                call.cameraActive -> WaColors.ButtonText
                                else -> WaColors.TextPrimary
                            },
                            sizeDp = 50,
                            onClick = {
                                if (call.videoMediaActive) {
                                    onToggleCamera() // triggers clean locked notice
                                } else {
                                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                        PackageManager.PERMISSION_GRANTED
                                    if (hasCam) onToggleCamera() else camPermLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                        )
                        CallCircleAction(
                            label = "Mixer",
                            icon = Icons.Rounded.Tune,
                            container = if (showMixerDrawer || deck.audioMixMode != CallAudioMixMode.MIC_ONLY) {
                                WaColors.Primary.copy(alpha = 0.22f)
                            } else {
                                WaColors.SurfaceElevated
                            },
                            tint = if (showMixerDrawer || deck.audioMixMode != CallAudioMixMode.MIC_ONLY) {
                                WaColors.Primary
                            } else {
                                WaColors.TextPrimary
                            },
                            sizeDp = 50,
                            onClick = { showMixerDrawer = !showMixerDrawer },
                        )
                        CallCircleAction(
                            label = if (deck.micMuted) "Muted" else "Mute",
                            icon = if (deck.micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            container = if (deck.micMuted) Color.White else WaColors.SurfaceElevated,
                            tint = if (deck.micMuted) Color.Black else WaColors.TextPrimary,
                            sizeDp = 50,
                            onClick = onToggleMute,
                        )
                        CallCircleAction(
                            label = "End",
                            icon = Icons.Rounded.CallEnd,
                            container = WaColors.Danger,
                            tint = Color.White,
                            sizeDp = 52,
                            onClick = onHangup,
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CallCircleAction(
    label: String,
    icon: ImageVector,
    container: Color,
    tint: Color,
    sizeDp: Int,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Surface(
            color = container,
            shape = CircleShape,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = WaColors.TextSecondary,
            maxLines = 1,
        )
    }
}
