package kt.sanatani.wapower.ui.screens

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kt.sanatani.wapower.core.ConnectionPhase
import kt.sanatani.wapower.core.GhostConfig
import kt.sanatani.wapower.core.SyncState
import kt.sanatani.wapower.core.WaUiState
import kt.sanatani.wapower.ui.components.WaAmbientBackdrop
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaFlatMenuRow
import kt.sanatani.wapower.ui.components.WaGlassCard
import kt.sanatani.wapower.ui.components.WaGlassStyle
import kt.sanatani.wapower.ui.components.WaLabeledInput
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaPulseDot
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.waGlass
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectScreen(
    state: WaUiState,
    onStartConnect: (forceNew: Boolean) -> Unit,
    onStopConnect: () -> Unit,
    onRequestPairCode: (String) -> Unit,
    onLogoutReset: () -> Unit,
    onUpdateGhost: ((GhostConfig) -> GhostConfig) -> Unit,
    onResyncContacts: () -> Unit,
    onImportBackup: (suspend (Uri) -> Result<String>)? = null,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var restoreBusy by remember { mutableStateOf(false) }
    var restoreNote by remember { mutableStateOf("") }
    var showLogsSheet by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && onImportBackup != null) {
            restoreBusy = true
            restoreNote = "Restoring session backup..."
            scope.launch {
                val res = onImportBackup(uri)
                restoreBusy = false
                restoreNote = res.getOrElse { "Restore failed: ${it.message}" }
            }
        }
    }

    val isRunning = state.phase != ConnectionPhase.STOPPED &&
        state.phase != ConnectionPhase.LOGGED_OUT &&
        state.phase != ConnectionPhase.ERROR

    WaAmbientBackdrop {
        Scaffold(
            containerColor = ComposeColor.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Hero Centered WhatsApp Linked Companion Identity
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .waGlass(shape = CircleShape, style = WaGlassStyle.GOLD, accentGlow = true),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(30.dp))
                    }
                    Text("WA power", style = MaterialTheme.typography.headlineMedium, color = WaColors.TextPrimary)
                    StatusSignalPill(phase = state.phase, nativeVersion = state.nativeVersion)
                }

                // Clean Session Status Glass Surface
                WaGlassCard(
                    style = WaGlassStyle.ELEVATED,
                    accentGlow = state.phase == ConnectionPhase.READY || state.phase == ConnectionPhase.CONNECTED,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    state.selfJid != null -> state.pushName?.takeIf { it.isNotBlank() } ?: state.selfJid
                                    state.storedDevices.isNotEmpty() -> "Linked Companion Session"
                                    else -> "Ready to link your WhatsApp"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = WaColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subline = state.selfJid ?: state.storedDevices.firstOrNull()?.jid ?: "Uses official multi-device companion bridge"
                            Text(subline, style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (state.phase == ConnectionPhase.CONNECTED || state.phase == ConnectionPhase.READY) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(22.dp))
                        }
                    }

                    if (!state.lastError.isNullOrBlank()) {
                        Text(state.lastError, style = MaterialTheme.typography.bodyMedium, color = WaColors.Danger)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap)) {
                        if (!isRunning) {
                            WaPrimaryButton(
                                text = if (state.storedDevices.isNotEmpty()) "Connect" else "Start Link",
                                icon = Icons.Rounded.PlayArrow,
                                enabled = !restoreBusy,
                                modifier = Modifier.weight(1f),
                                onClick = { onStartConnect(false) },
                            )
                        } else {
                            WaSecondaryButton(
                                text = "Stop",
                                icon = Icons.Rounded.Stop,
                                iconTint = WaColors.TextSecondary,
                                modifier = Modifier.weight(1f),
                                onClick = onStopConnect,
                            )
                        }

                        if (state.storedDevices.isNotEmpty() || state.selfJid != null) {
                            WaSecondaryButton(
                                text = "Unlink",
                                icon = Icons.Rounded.LinkOff,
                                iconTint = WaColors.Danger,
                                textColor = WaColors.Danger,
                                borderColor = WaColors.Danger.copy(alpha = 0.45f),
                                enabled = !restoreBusy,
                                modifier = Modifier.weight(1f),
                                onClick = onLogoutReset,
                            )
                        }
                    }

                    if (onImportBackup != null && !isRunning) {
                        WaSecondaryButton(
                            text = "Restore session ZIP backup",
                            icon = Icons.Rounded.Restore,
                            loading = restoreBusy,
                            enabled = !restoreBusy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                runCatching {
                                    restoreLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                                }.onFailure {
                                    runCatching { restoreLauncher.launch(arrayOf("*/*")) }
                                }
                            },
                        )
                    }

                    WaAnimatedSection(visible = restoreNote.isNotBlank()) {
                        val isError = restoreNote.startsWith("Restore failed:") || restoreNote.contains("No paired device", ignoreCase = true)
                        Text(restoreNote, style = MaterialTheme.typography.bodyMedium, color = if (isError) WaColors.Danger else WaColors.PrimaryLight)
                    }
                }
            }

            // Sleek Pairing Glass Card (Only when unpaired/connecting)
            if (state.phase != ConnectionPhase.CONNECTED && state.phase != ConnectionPhase.READY) {
                WaGlassCard(
                    style = WaGlassStyle.CARD,
                    accentGlow = true,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WaFilterChip(label = "8-Digit Code", selected = selectedTab == 0, onClick = { selectedTab = 0 })
                            WaFilterChip(label = "QR Code", selected = selectedTab == 1, onClick = { selectedTab = 1 })
                        }

                        if (selectedTab == 0) {
                            Text(
                                text = "Enter phone with country code (no '+')",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextSecondary,
                            )
                            WaLabeledInput(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = "WhatsApp number",
                                placeholder = "919876543210",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            )
                            WaPrimaryButton(
                                text = if (state.pairingBusy) "Requesting..." else "Get pairing code",
                                icon = Icons.Rounded.PhoneAndroid,
                                loading = state.pairingBusy,
                                enabled = !state.pairingBusy,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onRequestPairCode(phoneInput) },
                            )
                            if (!state.pairingError.isNullOrBlank()) {
                                Text(state.pairingError, style = MaterialTheme.typography.bodyMedium, color = WaColors.Danger)
                            }
                            if (!state.pairingCode.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .waGlass(
                                            shape = RoundedCornerShape(WaShapes.InputRadius),
                                            style = WaGlassStyle.GOLD,
                                            accentGlow = true,
                                        ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text("WhatsApp -> Linked devices", style = MaterialTheme.typography.labelSmall, color = WaColors.TextSecondary)
                                            Text(
                                                text = state.pairingCode,
                                                style = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, letterSpacing = 2.sp),
                                                color = WaColors.PrimaryLight,
                                            )
                                        }
                                        IconButton(onClick = { clipboard.setText(AnnotatedString(state.pairingCode)) }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy pairing code", tint = WaColors.Primary)
                                        }
                                    }
                                }
                            }
                        } else {
                            val qrBitmap by produceState<Bitmap?>(initialValue = null, state.qrCode) {
                                value = state.qrCode?.let { generateQrBitmap(it) }
                            }
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (qrBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(220.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(androidx.compose.ui.graphics.Color.White)
                                            .padding(12.dp),
                                    ) {
                                        Image(bitmap = qrBitmap!!.asImageBitmap(), contentDescription = "WhatsApp QR code", modifier = Modifier.fillMaxSize())
                                    }
                                } else {
                                    Surface(
                                        color = WaColors.InputBackground,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.size(220.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = WaColors.TextMuted, modifier = Modifier.size(36.dp))
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = if (state.phase == ConnectionPhase.CONNECTING) "Generating QR..." else "Tap Start Link to pair",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = WaColors.TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact Telemetry Counters (Glass Panel)
            WaGlassCard(
                style = WaGlassStyle.CARD,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TelemetryCell(label = "Chats", value = state.chatCount, highlight = true, modifier = Modifier.weight(1f))
                    VerticalDivider(modifier = Modifier.fillMaxHeight(), color = WaColors.Divider)
                    TelemetryCell(label = "Messages", value = state.messageCount, highlight = false, modifier = Modifier.weight(1f))
                    VerticalDivider(modifier = Modifier.fillMaxHeight(), color = WaColors.Divider)
                    TelemetryCell(label = "Contacts", value = state.contactCount, highlight = false, modifier = Modifier.weight(1f))
                }
            }

            // Flat Action Rows for Sync & Diagnostics Sheet
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state.syncState == SyncState.READY) {
                    WaFlatMenuRow(
                        icon = Icons.Rounded.Sync,
                        title = "Resync contacts & chats",
                        subtitle = "Sync status: Synchronized",
                        onClick = onResyncContacts,
                    )
                }
                WaFlatMenuRow(
                    icon = Icons.Rounded.Terminal,
                    title = "Engine diagnostics log",
                    subtitle = if (state.logs.isEmpty()) "No events recorded yet" else state.logs.last(),
                    badgeText = state.logs.size.toString(),
                    iconTint = WaColors.TextSecondary,
                    onClick = { showLogsSheet = true },
                )
            }
        }
    }
    }

    if (showLogsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLogsSheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Engine Log", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                HorizontalDivider(color = WaColors.Divider)
                if (state.logs.isEmpty()) {
                    Text("No events recorded yet", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 380.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(
                            items = state.logs.asReversed(),
                            key = { idx, _ -> "log_$idx" },
                        ) { _, line ->
                            Text(line, style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusSignalPill(phase: ConnectionPhase, nativeVersion: String) {
    val (label, color) = when (phase) {
        ConnectionPhase.STOPPED -> "Stopped" to WaColors.TextMuted
        ConnectionPhase.CONNECTING -> "Connecting" to WaColors.Warning
        ConnectionPhase.AWAITING_PAIRING -> "Waiting for link" to WaColors.Info
        ConnectionPhase.CONNECTED -> "Connected" to WaColors.Success
        ConnectionPhase.READY -> "Ready" to WaColors.Primary
        ConnectionPhase.LOGGED_OUT -> "Logged out" to WaColors.Danger
        ConnectionPhase.ERROR -> "Error" to WaColors.Danger
    }
    Box(
        modifier = Modifier
            .waGlass(
                shape = RoundedCornerShape(WaShapes.PillRadius),
                style = WaGlassStyle.CARD,
                accentGlow = phase == ConnectionPhase.READY || phase == ConnectionPhase.CONNECTED,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WaPulseDot(
                active = phase == ConnectionPhase.READY ||
                    phase == ConnectionPhase.CONNECTED ||
                    phase == ConnectionPhase.CONNECTING ||
                    phase == ConnectionPhase.AWAITING_PAIRING,
                activeColor = color,
                inactiveColor = color,
                size = 7.dp,
            )
            Text(
                text = if (nativeVersion.isNotBlank()) "$label • Core $nativeVersion" else label,
                style = MaterialTheme.typography.labelMedium,
                color = WaColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: Int,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value.toString(),
            style = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 18.sp),
            color = if (highlight) WaColors.Primary else WaColors.TextPrimary,
        )
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
    }
}

private suspend fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? =
    withContext(Dispatchers.Default) {
        runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (y in 0 until sizePx) {
                for (x in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }
