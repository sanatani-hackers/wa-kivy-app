package kt.sanatani.wapower.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kt.sanatani.wapower.BuildConfig
import kt.sanatani.wapower.core.GhostConfig
import kt.sanatani.wapower.core.OfficialPrivacySnapshot
import kt.sanatani.wapower.core.PrivacyOptionSpec
import kt.sanatani.wapower.core.UpdatesAndProfileHelper
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WaUiState
import kt.sanatani.wapower.db.BlockedContactEntity
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.WaAmbientBackdrop
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

private enum class SettingsSheetKind {
    ACCOUNT_SESSION,
    OFFICIAL_PRIVACY,
    GHOST_CONTROLS,
    PERMISSIONS_NOTIF,
    STORAGE_DIAG,
    STARRED_GLOBAL,
    UPDATES_ABOUT,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAndSettingsScreen(
    state: WaUiState,
    selfContact: ContactEntity?,
    officialPrivacy: OfficialPrivacySnapshot?,
    blockedContacts: List<BlockedContactEntity>,
    allContacts: List<ContactEntity>,
    starredMessages: List<MessageEntity> = emptyList(),
    onBack: () -> Unit,
    onRefreshProfileAndPrivacy: suspend () -> Unit,
    onFetchMyBio: suspend () -> Result<String>,
    onUpdatePushName: suspend (String) -> Result<Unit>,
    onUpdateAboutBio: suspend (String) -> Result<Unit>,
    onUpdateProfilePhoto: suspend (Uri) -> Result<String>,
    onFetchQrLink: suspend (Boolean) -> Result<String>,
    onUpdateOfficialPrivacy: suspend (String, String) -> Result<OfficialPrivacySnapshot>,
    onUpdateDefaultDisappearing: suspend (Long) -> Result<Unit> = { Result.failure(IllegalStateException("Unavailable")) },
    onUnblockContact: suspend (String) -> Result<Int>,
    onUpdateGhost: ((GhostConfig) -> GhostConfig) -> Unit,
    onResyncContacts: () -> Unit,
    onOpenConnectionView: () -> Unit,
    onLogoutReset: () -> Unit,
    onOpenFileManager: () -> Unit = {},
    onOpenStarredChatMsg: (String, String) -> Unit = { _, _ -> },
    onCheckUpdates: suspend () -> String,
    onExportLogs: suspend (Uri) -> Result<String>,
    onClearMediaCache: suspend () -> Result<String>,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val selfName = state.pushName?.takeIf { it.isNotBlank() }
        ?: (state.selfJid?.let { WaDisplayFormatter.formatPhoneDisplay(it) } ?: "My Profile")
    val formattedPhone = state.selfJid?.let { WaDisplayFormatter.formatPhoneDisplay(it) } ?: "Not paired"
    var myBio by remember(selfContact?.about) { mutableStateOf(selfContact?.about.orEmpty()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }

    var activeSheet by remember { mutableStateOf<SettingsSheetKind?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var showEditBioDialog by remember { mutableStateOf(false) }
    var bioDraft by remember { mutableStateOf("") }
    var qrLink by remember { mutableStateOf<String?>(null) }
    var loadingQr by remember { mutableStateOf(false) }

    var editingPrivacySpec by remember { mutableStateOf<PrivacyOptionSpec?>(null) }
    var showBlockedSheet by remember { mutableStateOf(false) }
    var showConfirmUnlink by remember { mutableStateOf(false) }
    var otaStatus by remember { mutableStateOf("") }
    var otaBusy by remember { mutableStateOf(false) }
    var maintNote by remember { mutableStateOf("") }

    val contactsByJid = remember(allContacts) { allContacts.associateBy { normalizeJid(it.jid) } }

    LaunchedEffect(state.selfJid) {
        onFetchMyBio().onSuccess { bio ->
            if (bio.isNotBlank()) myBio = bio
        }
        onRefreshProfileAndPrivacy()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onUpdateProfilePhoto(uri)
                    .onSuccess { notice = "Profile photo updated" }
                    .onFailure { notice = it.message ?: "Photo update failed" }
            }
        }
    }

    val exportLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                maintNote = onExportLogs(uri).getOrElse { "Export failed: ${it.message}" }
            }
        }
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = WaColors.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = !loadingQr,
                            onClick = {
                                loadingQr = true
                                scope.launch {
                                    onFetchQrLink(false)
                                        .onSuccess { qrLink = it }
                                        .onFailure { notice = it.message ?: "QR unavailable" }
                                    loadingQr = false
                                }
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = "My QR Code", tint = WaColors.TextPrimary)
                        }
                        IconButton(
                            enabled = !refreshing,
                            onClick = {
                                refreshing = true
                                scope.launch {
                                    onFetchMyBio().onSuccess { b -> if (b.isNotBlank()) myBio = b }
                                    onRefreshProfileAndPrivacy()
                                    refreshing = false
                                    notice = "Profile synced"
                                }
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            if (refreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = WaColors.Primary)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = WaColors.TextPrimary)
                            }
                        }
                        IconButton(
                            onClick = {
                                nameDraft = state.pushName.orEmpty()
                                showEditNameDialog = true
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit display name", tint = WaColors.TextPrimary)
                        }
                    }
                }
                notice?.let { note ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WaColors.Surface)
                            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(note, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight, modifier = Modifier.weight(1f))
                        TextButton(onClick = { notice = null }) {
                            Text("OK", color = WaColors.Primary)
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            // Hero Profile Banner (Exact WhatsApp You/Settings style)
            item(key = "wa_you_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(WaColors.BackgroundSecondary, WaColors.Background)
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Speech-bubble About pill above avatar
                    Surface(
                        color = WaColors.SurfaceElevated,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                bioDraft = myBio
                                showEditBioDialog = true
                            },
                    ) {
                        Text(
                            text = myBio.ifBlank { "Tap to set About bio" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (myBio.isBlank()) WaColors.TextSecondary else WaColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    // 88dp Avatar with clean unclipped Gold camera badge
                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                        ) {
                            WaAvatar(
                                name = selfName,
                                avatarPath = selfContact?.avatarPath.orEmpty(),
                                size = 88.dp,
                            )
                        }
                        Surface(
                            color = WaColors.Primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .border(2.dp, WaColors.Background, CircleShape)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = "Change photo", tint = WaColors.ButtonText, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                nameDraft = state.pushName.orEmpty()
                                showEditNameDialog = true
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = selfName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = WaColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Edit name", tint = WaColors.TextSecondary, modifier = Modifier.size(20.dp))
                    }

                    Text(
                        text = formattedPhone,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextSecondary,
                    )
                }
                HorizontalDivider(color = WaColors.Divider)
            }

            // Flat WhatsApp Settings Rows (No boxy nested cards!)
            item(key = "row_account") {
                WhatsAppSettingRow(
                    icon = Icons.Rounded.Key,
                    title = "Account & Session",
                    subtitle = "${state.chatCount} chats • ${state.messageCount} msgs • ${state.syncState.name.lowercase()}",
                    onClick = { activeSheet = SettingsSheetKind.ACCOUNT_SESSION },
                )
            }
            item(key = "row_privacy") {
                val blockedCount = blockedContacts.size
                WhatsAppSettingRow(
                    icon = Icons.Rounded.Lock,
                    title = "Privacy",
                    subtitle = "Last seen, profile photo, about, blocked ($blockedCount)",
                    onClick = { activeSheet = SettingsSheetKind.OFFICIAL_PRIVACY },
                )
            }
            item(key = "row_ghost") {
                val enabledCount = listOf(
                    state.ghostConfig.ghostRead,
                    state.ghostConfig.ghostPresence,
                    state.ghostConfig.ghostTyping,
                    state.ghostConfig.ghostViewOnceInline,
                ).count { it }
                WhatsAppSettingRow(
                    icon = Icons.Rounded.Shield,
                    title = "Stealth & Ghost Controls",
                    subtitle = "$enabledCount of 4 passive shields active",
                    onClick = { activeSheet = SettingsSheetKind.GHOST_CONTROLS },
                )
            }
            item(key = "row_notif") {
                WhatsAppSettingRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notifications & Battery",
                    subtitle = "App notification channels, background service",
                    onClick = { activeSheet = SettingsSheetKind.PERMISSIONS_NOTIF },
                )
            }
            item(key = "row_storage") {
                WhatsAppSettingRow(
                    icon = Icons.Rounded.Storage,
                    title = "Storage, File Manager & Logs",
                    subtitle = "Per-contact saved files, category filter, cache & logs",
                    onClick = { activeSheet = SettingsSheetKind.STORAGE_DIAG },
                )
            }
            item(key = "row_starred") {
                WhatsAppSettingRow(
                    icon = Icons.Rounded.Star,
                    title = "Starred messages",
                    subtitle = if (starredMessages.isEmpty()) "No starred messages yet" else "${starredMessages.size} starred across chats",
                    onClick = { activeSheet = SettingsSheetKind.STARRED_GLOBAL },
                )
            }
            item(key = "row_about") {
                WhatsAppSettingRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "App updates & About",
                    subtitle = "WA power v${BuildConfig.VERSION_NAME} • Neonize ${state.nativeVersion.ifBlank { "-" }}",
                    onClick = { activeSheet = SettingsSheetKind.UPDATES_ABOUT },
                )
            }
        }
    }

    // ---- Focused Bottom Sheets for each WhatsApp Settings Row ----
    activeSheet?.let { kind ->
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (kind) {
                    SettingsSheetKind.ACCOUNT_SESSION -> {
                        Text("Account & Session", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WaSecondaryButton(
                                text = "Connection",
                                icon = Icons.Rounded.SettingsEthernet,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    activeSheet = null
                                    onOpenConnectionView()
                                },
                            )
                            WaSecondaryButton(
                                text = "Resync",
                                icon = Icons.Rounded.Sync,
                                iconTint = WaColors.TextSecondary,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    activeSheet = null
                                    onResyncContacts()
                                    notice = "Syncing contacts & groups..."
                                },
                            )
                        }
                        WaSecondaryButton(
                            text = "Unlink session",
                            icon = Icons.Rounded.LinkOff,
                            iconTint = WaColors.Danger,
                            textColor = WaColors.Danger,
                            borderColor = WaColors.Danger.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                activeSheet = null
                                showConfirmUnlink = true
                            },
                        )
                    }

                    SettingsSheetKind.OFFICIAL_PRIVACY -> {
                        val snap = officialPrivacy ?: OfficialPrivacySnapshot()
                        Text("Official Account Privacy", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        UpdatesAndProfileHelper.OFFICIAL_PRIVACY_ROWS.forEach { spec ->
                            val curWire = when (spec.settingKey) {
                                "last" -> snap.lastSeen
                                "online" -> snap.online
                                "profile" -> snap.profilePhoto
                                "status" -> snap.aboutStatus
                                "groupadd" -> snap.groupAdd
                                "calladd" -> snap.callAdd
                                else -> "contacts"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(WaShapes.InputRadius))
                                    .clickable { editingPrivacySpec = spec }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(spec.label, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary, modifier = Modifier.weight(1f))
                                Text(UpdatesAndProfileHelper.privacyValueLabel(curWire), style = MaterialTheme.typography.labelLarge, color = WaColors.Primary)
                            }
                        }
                        HorizontalDivider(color = WaColors.Divider)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Default message timer (new chats)", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Off" to 0L, "24h" to 86_400L, "7d" to 604_800L, "90d" to 7_776_000L).forEach { (lbl, sec) ->
                                    WaFilterChip(
                                        label = lbl,
                                        selected = false,
                                        onClick = {
                                            scope.launch {
                                                onUpdateDefaultDisappearing(sec)
                                                    .onSuccess { notice = "Default timer set to $lbl" }
                                                    .onFailure { notice = it.message ?: "Update failed" }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = WaColors.Divider)
                        WaSwitchRow(
                            title = "Official read receipts",
                            subtitle = "Server-side blue ticks setting",
                            checked = snap.readReceipts != "none",
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    onUpdateOfficialPrivacy("readreceipts", if (enabled) "all" else "none")
                                        .onFailure { notice = it.message ?: "Privacy update failed" }
                                }
                            },
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(WaShapes.InputRadius))
                                .clickable {
                                    activeSheet = null
                                    showBlockedSheet = true
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = WaColors.Danger, modifier = Modifier.size(18.dp))
                                Text("Blocked contacts", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                            }
                            Text("${blockedContacts.size} blocked", style = MaterialTheme.typography.labelLarge, color = WaColors.Primary)
                        }
                    }

                    SettingsSheetKind.GHOST_CONTROLS -> {
                        Text("Stealth & Ghost Controls", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        WaSwitchRow("Ghost read", "Hide blue read receipts locally", state.ghostConfig.ghostRead) { v ->
                            onUpdateGhost { it.copy(ghostRead = v) }
                        }
                        WaSwitchRow("Ghost presence", "Appear offline while active", state.ghostConfig.ghostPresence) { v ->
                            onUpdateGhost { it.copy(ghostPresence = v) }
                        }
                        WaSwitchRow("Ghost typing", "Hide typing and recording status", state.ghostConfig.ghostTyping) { v ->
                            onUpdateGhost { it.copy(ghostTyping = v) }
                        }
                        WaSwitchRow("Ghost view-once", "Save view-once media locally", state.ghostConfig.ghostViewOnceInline) { v ->
                            onUpdateGhost { it.copy(ghostViewOnceInline = v) }
                        }
                    }

                    SettingsSheetKind.PERMISSIONS_NOTIF -> {
                        Text("Notifications & Battery", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        WaSecondaryButton(
                            text = "Notification settings",
                            icon = Icons.Rounded.Notifications,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                    )
                                }
                            },
                        )
                        WaSecondaryButton(
                            text = "Battery & app permissions",
                            icon = Icons.Rounded.BatteryChargingFull,
                            iconTint = WaColors.TextSecondary,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                }
                            },
                        )
                    }

                    SettingsSheetKind.STORAGE_DIAG -> {
                        Text("Storage, File Manager & Logs", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        WaPrimaryButton(
                            text = "Open In-App File Manager",
                            icon = Icons.Rounded.Folder,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                activeSheet = null
                                onOpenFileManager()
                            },
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WaSecondaryButton(
                                text = "Export logs",
                                modifier = Modifier.weight(1f),
                                onClick = { exportLogLauncher.launch("wa-power-logs.txt") },
                            )
                            WaSecondaryButton(
                                text = "Clear cache",
                                textColor = WaColors.TextSecondary,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        maintNote = onClearMediaCache().getOrElse { "Clear failed: ${it.message}" }
                                    }
                                },
                            )
                        }
                        if (maintNote.isNotBlank()) {
                            Text(maintNote, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                        }
                    }

                    SettingsSheetKind.STARRED_GLOBAL -> {
                        Text("Global Starred Messages", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        if (starredMessages.isEmpty()) {
                            Text("No starred messages across chats yet.", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted)
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(starredMessages, key = { "gst_${it.id}" }) { m ->
                                    val chatTitle = contactsByJid[normalizeJid(m.chatId)]?.let { c ->
                                        WaDisplayFormatter.resolveDisplayName(c.fullName, m.chatId, c.fullName, c.pushName, c.phone)
                                    } ?: WaDisplayFormatter.resolveDisplayName("", m.chatId)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(WaShapes.InputRadius))
                                            .background(WaColors.SurfaceElevated)
                                            .clickable {
                                                activeSheet = null
                                                onOpenStarredChatMsg(m.chatId, m.id)
                                            }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(chatTitle, style = MaterialTheme.typography.labelMedium, color = WaColors.Primary)
                                            Text(
                                                text = m.body,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = WaColors.TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = formatShortTime(m.ts),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WaColors.TextMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SettingsSheetKind.UPDATES_ABOUT -> {
                        Text("App updates & About", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        Text(
                            text = "WA power v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})\nNative core: ${state.nativeVersion.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WaColors.TextSecondary,
                        )
                        WaSecondaryButton(
                            text = if (otaBusy) "Checking..." else "Check release",
                            icon = Icons.Rounded.SystemUpdate,
                            loading = otaBusy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                otaBusy = true
                                scope.launch {
                                    otaStatus = onCheckUpdates()
                                    otaBusy = false
                                }
                            },
                        )
                        if (otaStatus.isNotBlank()) {
                            Text(otaStatus, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Edit Display Name Dialog
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            title = { Text("Enter your name") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { if (it.length <= 25) nameDraft = it },
                        singleLine = true,
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WaColors.Primary,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = WaColors.InputBackground,
                            unfocusedContainerColor = WaColors.InputBackground,
                            focusedTextColor = WaColors.TextPrimary,
                            unfocusedTextColor = WaColors.TextPrimary,
                        ),
                    )
                    Text(
                        text = "${25 - nameDraft.length} characters left (${nameDraft.length}/25)",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaColors.TextMuted,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nameDraft.isNotBlank(),
                    onClick = {
                        val next = nameDraft.trim()
                        showEditNameDialog = false
                        scope.launch {
                            onUpdatePushName(next)
                                .onSuccess { notice = "Display name updated" }
                                .onFailure { notice = it.message ?: "Update failed" }
                        }
                    },
                ) { Text("Save", color = WaColors.Primary) }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel", color = WaColors.TextSecondary) }
            },
        )
    }

    // Edit About Bio Dialog
    if (showEditBioDialog) {
        val aboutPresets = remember {
            listOf("Available", "Busy", "At work", "In a meeting", "At the gym", "Sleeping", "Urgent calls only")
        }
        AlertDialog(
            onDismissRequest = { showEditBioDialog = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            title = { Text("About") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { if (it.length <= 139) bioDraft = it },
                        maxLines = 4,
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WaColors.Primary,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = WaColors.InputBackground,
                            unfocusedContainerColor = WaColors.InputBackground,
                            focusedTextColor = WaColors.TextPrimary,
                            unfocusedTextColor = WaColors.TextPrimary,
                        ),
                    )
                    Text(
                        text = "${bioDraft.length}/139",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaColors.TextMuted,
                    )
                    Text(
                        text = "Select About",
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.TextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        aboutPresets.forEach { preset ->
                            WaFilterChip(
                                label = preset,
                                selected = bioDraft.trim() == preset,
                                onClick = { bioDraft = preset },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val next = bioDraft.trim()
                        showEditBioDialog = false
                        scope.launch {
                            onUpdateAboutBio(next)
                                .onSuccess {
                                    myBio = next
                                    notice = "About bio updated"
                                }
                                .onFailure { notice = it.message ?: "Bio update failed" }
                        }
                    },
                ) { Text("Save", color = WaColors.Primary) }
            },
            dismissButton = {
                TextButton(onClick = { showEditBioDialog = false }) { Text("Cancel", color = WaColors.TextSecondary) }
            },
        )
    }

    // Personal Contact QR Dialog
    qrLink?.let { link ->
        val qrBitmap by produceState<Bitmap?>(initialValue = null, link) {
            value = withContext(Dispatchers.Default) {
                UpdatesAndProfileHelper.generateQrBitmap(link, 540)
            }
        }
        Dialog(onDismissRequest = { qrLink = null }) {
            Surface(
                color = WaColors.Surface,
                shape = RoundedCornerShape(WaShapes.CardRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(selfName, style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                    Text("Scan to chat on WhatsApp", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = "Contact QR Code",
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            CircularProgressIndicator(color = WaColors.Primary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WaSecondaryButton(
                            text = "Copy link",
                            icon = Icons.Rounded.ContentCopy,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                clipboard.setText(AnnotatedString(link))
                                notice = "Link copied"
                            },
                        )
                        WaSecondaryButton(
                            text = "Share",
                            icon = Icons.Rounded.Share,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, link)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share WhatsApp link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    onFetchQrLink(true)
                                        .onSuccess { fresh -> qrLink = fresh; notice = "QR code reset" }
                                        .onFailure { notice = it.message ?: "Reset requires primary phone" }
                                }
                            },
                        ) { Text("Reset QR", color = WaColors.Danger) }
                        TextButton(onClick = { qrLink = null }) {
                            Text("Done", color = WaColors.Primary)
                        }
                    }
                }
            }
        }
    }

    // Privacy Setting Selector Bottom Sheet
    editingPrivacySpec?.let { spec ->
        ModalBottomSheet(
            onDismissRequest = { editingPrivacySpec = null },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(spec.label, style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary, modifier = Modifier.padding(8.dp))
                spec.allowedValues.forEach { wire ->
                    SheetActionItem(UpdatesAndProfileHelper.privacyValueLabel(wire)) {
                        editingPrivacySpec = null
                        scope.launch {
                            onUpdateOfficialPrivacy(spec.settingKey, wire)
                                .onFailure { notice = it.message ?: "Update failed" }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Blocked Contacts Sheet
    if (showBlockedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBlockedSheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Blocked Contacts (${blockedContacts.size})", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                if (blockedContacts.isEmpty()) {
                    Text("No blocked contacts.", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                        items(blockedContacts, key = { it.jid }) { blk ->
                            val ct = contactsByJid[normalizeJid(blk.jid)]
                            val title = WaDisplayFormatter.resolveDisplayName(
                                rawName = "",
                                jid = blk.jid,
                                contactFullName = ct?.fullName,
                                contactPushName = ct?.pushName,
                                contactPhone = ct?.phone,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                WaAvatar(name = title, avatarPath = ct?.avatarPath.orEmpty(), size = 38.dp)
                                Text(title, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            onUnblockContact(blk.jid)
                                                .onSuccess { notice = "Unblocked $title" }
                                                .onFailure { notice = it.message ?: "Unblock failed" }
                                        }
                                    },
                                ) { Text("Unblock", color = WaColors.Primary) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showConfirmUnlink) {
        AlertDialog(
            onDismissRequest = { showConfirmUnlink = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            textContentColor = WaColors.TextSecondary,
            title = { Text("Unlink this session?") },
            text = { Text("This logs out of WhatsApp Web on this device. Export a ZIP backup in Tools first if you want to restore later.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmUnlink = false
                        onLogoutReset()
                    },
                ) { Text("Unlink", color = WaColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmUnlink = false }) { Text("Cancel", color = WaColors.TextSecondary) }
            },
        )
    }
    }
}

@Composable
private fun WhatsAppSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = WaColors.TextSecondary,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = WaColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = WaColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
