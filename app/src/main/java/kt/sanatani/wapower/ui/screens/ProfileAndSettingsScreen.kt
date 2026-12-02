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
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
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
import kt.sanatani.wapower.core.SyncState
import kt.sanatani.wapower.core.UpdatesAndProfileHelper
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WaUiState
import kt.sanatani.wapower.db.BlockedContactEntity
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaPulseDot
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSectionCard
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAndSettingsScreen(
    state: WaUiState,
    selfContact: ContactEntity?,
    officialPrivacy: OfficialPrivacySnapshot?,
    blockedContacts: List<BlockedContactEntity>,
    allContacts: List<ContactEntity>,
    onBack: () -> Unit,
    onRefreshProfileAndPrivacy: suspend () -> Unit,
    onFetchMyBio: suspend () -> Result<String>,
    onUpdatePushName: suspend (String) -> Result<Unit>,
    onUpdateAboutBio: suspend (String) -> Result<Unit>,
    onUpdateProfilePhoto: suspend (Uri) -> Result<String>,
    onFetchQrLink: suspend (Boolean) -> Result<String>,
    onUpdateOfficialPrivacy: suspend (String, String) -> Result<OfficialPrivacySnapshot>,
    onUnblockContact: suspend (String) -> Result<Int>,
    onUpdateGhost: ((GhostConfig) -> GhostConfig) -> Unit,
    onResyncContacts: () -> Unit,
    onOpenConnectionView: () -> Unit,
    onLogoutReset: () -> Unit,
    onCheckUpdates: suspend () -> String,
    onExportLogs: suspend (Uri) -> Result<String>,
    onClearMediaCache: suspend () -> Result<String>,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val selfName = state.pushName?.takeIf { it.isNotBlank() }
        ?: (state.selfJid?.let { WaDisplayFormatter.formatPhoneDisplay(it) } ?: "My Profile")
    var myBio by remember(selfContact?.about) { mutableStateOf(selfContact?.about.orEmpty()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }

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

    Scaffold(
        containerColor = WaColors.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WaColors.BackgroundSecondary)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = WaDimens.HeaderHeight)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = WaColors.TextPrimary)
                        }
                        Column {
                            Text("Profile & Settings", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                            Text(
                                text = state.selfJid?.let { WaDisplayFormatter.formatPhoneDisplay(it) } ?: "Session",
                                style = MaterialTheme.typography.labelSmall,
                                color = WaColors.TextSecondary,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                refreshing = true
                                scope.launch {
                                    onFetchMyBio().onSuccess { b -> if (b.isNotBlank()) myBio = b }
                                    onRefreshProfileAndPrivacy()
                                    refreshing = false
                                    notice = "Profile & privacy refreshed"
                                }
                            },
                            enabled = !refreshing,
                            modifier = Modifier.size(48.dp),
                        ) {
                            if (refreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = WaColors.Primary)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = WaColors.Primary)
                            }
                        }
                        Box(modifier = Modifier.padding(end = 10.dp)) {
                            WaPulseDot(active = state.syncState == SyncState.READY)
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
            contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(WaDimens.SectionGap),
        ) {
            // 1. My Profile Card
            item(key = "prof_card") {
                WaSectionCard(title = "My Profile", icon = Icons.Rounded.Person) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .clickable {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                        ) {
                            WaAvatar(
                                name = selfName,
                                avatarPath = selfContact?.avatarPath.orEmpty(),
                                size = 74.dp,
                            )
                            Surface(
                                color = WaColors.Primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(24.dp)
                                    .border(2.dp, WaColors.Surface, CircleShape),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Change photo", tint = WaColors.ButtonText, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        nameDraft = state.pushName.orEmpty()
                                        showEditNameDialog = true
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Display name", style = MaterialTheme.typography.labelSmall, color = WaColors.TextMuted)
                                    Text(selfName, style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit name", tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                            }

                            HorizontalDivider(color = WaColors.Divider)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        bioDraft = myBio
                                        showEditBioDialog = true
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("About", style = MaterialTheme.typography.labelSmall, color = WaColors.TextMuted)
                                    Text(
                                        text = myBio.ifBlank { "Tap to set About bio" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (myBio.isBlank()) WaColors.TextMuted else WaColors.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit bio", tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    WaSecondaryButton(
                        text = if (loadingQr) "Loading QR..." else "My Contact QR Code",
                        icon = Icons.Rounded.QrCode2,
                        loading = loadingQr,
                        enabled = !loadingQr,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            loadingQr = true
                            scope.launch {
                                onFetchQrLink(false)
                                    .onSuccess { link -> qrLink = link }
                                    .onFailure { notice = it.message ?: "QR load failed" }
                                loadingQr = false
                            }
                        },
                    )
                }
            }

            // 2. Official Account Privacy
            item(key = "official_privacy") {
                val snap = officialPrivacy ?: OfficialPrivacySnapshot()
                WaSectionCard(title = "Account privacy (WhatsApp)", icon = Icons.Rounded.VerifiedUser) {
                    UpdatesAndProfileHelper.OFFICIAL_PRIVACY_ROWS.forEachIndexed { idx, spec ->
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
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(WaShapes.InputRadius))
                                .clickable { editingPrivacySpec = spec }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(spec.label, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary, modifier = Modifier.weight(1f))
                            Text(
                                text = UpdatesAndProfileHelper.privacyValueLabel(curWire),
                                style = MaterialTheme.typography.labelLarge,
                                color = WaColors.Primary,
                            )
                        }
                        if (idx < UpdatesAndProfileHelper.OFFICIAL_PRIVACY_ROWS.lastIndex) {
                            HorizontalDivider(color = WaColors.Divider)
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

                    HorizontalDivider(color = WaColors.Divider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(WaShapes.InputRadius))
                            .clickable { showBlockedSheet = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = WaColors.Danger, modifier = Modifier.size(18.dp))
                            Text("Blocked contacts", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                        }
                        Text("${blockedContacts.size} blocked", style = MaterialTheme.typography.labelLarge, color = WaColors.TextSecondary)
                    }
                }
            }

            // 3. App Stealth & Ghost Privacy Controls (single canonical location)
            item(key = "set_ghost") {
                WaSectionCard(title = "Stealth & Ghost Controls", icon = Icons.Rounded.Shield) {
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
            }

            // 4. Session & Sync
            item(key = "set_session") {
                WaSectionCard(title = "Session & Sync", icon = Icons.Rounded.Settings) {
                    Text(
                        text = "${state.chatCount} chats  •  ${state.messageCount} msgs  •  ${state.contactCount} contacts",
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                    ) {
                        WaSecondaryButton(
                            text = "Connection",
                            onClick = onOpenConnectionView,
                            icon = Icons.Rounded.SettingsEthernet,
                            modifier = Modifier.weight(1f),
                        )
                        WaSecondaryButton(
                            text = "Resync",
                            onClick = onResyncContacts,
                            icon = Icons.Rounded.Sync,
                            iconTint = WaColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    WaSecondaryButton(
                        text = "Unlink session",
                        onClick = { showConfirmUnlink = true },
                        icon = Icons.Rounded.LinkOff,
                        iconTint = WaColors.Danger,
                        textColor = WaColors.Danger,
                        borderColor = WaColors.Danger.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 5. Permissions & Service
            item(key = "set_perms") {
                WaSectionCard(title = "Permissions & Service", icon = Icons.Rounded.Notifications) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                    ) {
                        WaSecondaryButton(
                            text = "Notifications",
                            onClick = {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            icon = Icons.Rounded.Notifications,
                            modifier = Modifier.weight(1f),
                        )
                        WaSecondaryButton(
                            text = "App / Battery",
                            onClick = {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            icon = Icons.Rounded.BatteryChargingFull,
                            iconTint = WaColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 6. About & Diagnostics
            item(key = "set_ota") {
                WaSectionCard(title = "About & Diagnostics", icon = Icons.Rounded.SystemUpdate) {
                    Text(
                        text = "WA power v${BuildConfig.VERSION_NAME} • Neonize ${state.nativeVersion.ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextSecondary,
                    )
                    WaSecondaryButton(
                        text = if (otaBusy) "Checking..." else "Check release",
                        loading = otaBusy,
                        onClick = {
                            otaBusy = true
                            scope.launch {
                                otaStatus = onCheckUpdates()
                                otaBusy = false
                            }
                        },
                        icon = Icons.Rounded.SystemUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    WaAnimatedSection(visible = otaStatus.isNotBlank()) {
                        Text(otaStatus, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                    ) {
                        WaSecondaryButton(
                            text = "Export logs",
                            onClick = { exportLogLauncher.launch("wa-power-logs.txt") },
                            modifier = Modifier.weight(1f),
                        )
                        WaSecondaryButton(
                            text = "Clear cache",
                            onClick = {
                                scope.launch {
                                    maintNote = onClearMediaCache().getOrElse { "Clear failed: ${it.message}" }
                                }
                            },
                            textColor = WaColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    WaAnimatedSection(visible = maintNote.isNotBlank()) {
                        Text(maintNote, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                    }
                }
            }
        }
    }

    // Edit Display Name Dialog
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            title = { Text("Edit Display Name") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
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
        AlertDialog(
            onDismissRequest = { showEditBioDialog = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            title = { Text("Edit About") },
            text = {
                OutlinedTextField(
                    value = bioDraft,
                    onValueChange = { bioDraft = it },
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
                    Text("Scan to add me on WhatsApp", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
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
                                notice = "QR link copied"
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
                                        .onFailure { notice = it.message ?: "Reset failed" }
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
            containerColor = WaColors.Surface,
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
            containerColor = WaColors.Surface,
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
