package kt.sanatani.wapower.ui.screens

import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AirplanemodeInactive
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.SyncState
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaLabeledInput
import kt.sanatani.wapower.ui.components.WaMarkdown
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaPulseDot
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File

enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    GROUPS("Groups"),
    ARCHIVED("Archived"),
    STATUS_VAULT("Status Vault"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    activeChats: List<ChatListRow>,
    archivedChats: List<ChatListRow>,
    statusMessages: List<MessageEntity> = emptyList(),
    contacts: List<ContactEntity> = emptyList(),
    syncState: SyncState,
    appDndEnabled: Boolean = false,
    hiddenChatJids: Set<String> = emptySet(),
    vaultPinHash: String = "",
    onToggleAppDnd: (Boolean) -> Unit = {},
    onToggleHideChat: (String, Boolean) -> Unit = { _, _ -> },
    onSetVaultPin: (String) -> Unit = {},
    onOpenChat: (String) -> Unit,
    onOpenQuickChat: (String) -> Unit = {},
    onQuickDialCall: (String, Boolean) -> Unit = { _, _ -> },
    onDownloadStatusMedia: suspend (String) -> Result<String> = { Result.failure(IllegalStateException("Unavailable")) },
    onTogglePin: (String, Boolean) -> Unit,
    onToggleArchive: (String, Boolean) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
    onMarkRead: (String) -> Unit,
    onRequestAvatar: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf(ChatFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var sheetChat by remember { mutableStateOf<ChatListRow?>(null) }

    // Hidden Vault states
    var showPinPrompt by remember { mutableStateOf(false) }
    var pendingHideJid by remember { mutableStateOf<String?>(null) }
    var showHiddenVault by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    // Quick Chat / Call dialog
    var showQuickSheet by remember { mutableStateOf(false) }
    var quickTarget by rememberSaveable { mutableStateOf("") }

    // Status Vault viewer & download state
    var viewingStatus by remember { mutableStateOf<Pair<MessageEntity, String>?>(null) }
    var downloadingStatusIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val contactsByJid = remember(contacts) { contacts.associateBy { it.jid } }

    val visibleActive = remember(activeChats, hiddenChatJids) {
        activeChats.filter { !WaDisplayFormatter.isStatusBroadcast(it.chat.jid) && it.chat.jid !in hiddenChatJids }
    }
    val visibleArchived = remember(archivedChats, hiddenChatJids) {
        archivedChats.filter { !WaDisplayFormatter.isStatusBroadcast(it.chat.jid) && it.chat.jid !in hiddenChatJids }
    }
    val hiddenChats = remember(activeChats, archivedChats, hiddenChatJids) {
        (activeChats + archivedChats).filter { it.chat.jid in hiddenChatJids }
    }

    val filteredChats = remember(visibleActive, visibleArchived, filter, query) {
        val base = when (filter) {
            ChatFilter.ALL -> visibleActive
            ChatFilter.UNREAD -> visibleActive.filter { it.chat.unreadCount > 0 }
            ChatFilter.GROUPS -> visibleActive.filter { it.chat.isGroup }
            ChatFilter.ARCHIVED -> visibleArchived
            ChatFilter.STATUS_VAULT -> emptyList()
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            base
        } else {
            base.filter {
                it.displayName.lowercase().contains(q) ||
                    it.chat.jid.lowercase().contains(q) ||
                    it.chat.lastPreview.lowercase().contains(q)
            }
        }
    }

    val filteredStatuses = remember(statusMessages, contactsByJid, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            statusMessages
        } else {
            statusMessages.filter { msg ->
                val ct = contactsByJid[msg.senderId]
                val posterName = WaDisplayFormatter.resolveDisplayName(
                    rawName = "",
                    jid = msg.senderId,
                    contactFullName = ct?.fullName,
                    contactPushName = ct?.pushName,
                    contactPhone = ct?.phone,
                )
                posterName.lowercase().contains(q) || msg.body.lowercase().contains(q)
            }
        }
    }

    val totalUnread = remember(visibleActive) { visibleActive.sumOf { it.chat.unreadCount } }

    fun openSecretVaultGate() {
        pinInput = ""
        pinError = ""
        pendingHideJid = null
        showPinPrompt = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: Secret long-press on "Chats" opens Hidden Vault; trailing has App-Only DND toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = WaDimens.HeaderHeight)
                    .padding(start = WaDimens.ScreenHorizontal, end = 8.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(WaShapes.InputRadius))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { openSecretVaultGate() },
                        )
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Chats",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WaColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            appDndEnabled -> "App DND active • Offline"
                            totalUnread > 0 -> "$totalUnread unread"
                            syncState == SyncState.READY -> "${visibleActive.size} conversations"
                            else -> "Syncing ${syncState.name.lowercase().replace('_', ' ')}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (appDndEnabled) WaColors.Primary else WaColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = { onToggleAppDnd(!appDndEnabled) },
                    ) {
                        Icon(
                            imageVector = if (appDndEnabled) Icons.Rounded.AirplanemodeActive else Icons.Rounded.AirplanemodeInactive,
                            contentDescription = if (appDndEnabled) "Disable App-Only DND" else "Enable App-Only DND",
                            tint = if (appDndEnabled) WaColors.Primary else WaColors.TextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Box(
                        modifier = Modifier.size(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        WaPulseDot(
                            active = !appDndEnabled && syncState != SyncState.STOPPED,
                            activeColor = when {
                                appDndEnabled -> WaColors.Danger
                                syncState == SyncState.READY -> WaColors.Primary
                                else -> WaColors.Warning
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            WaSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = if (filter == ChatFilter.STATUS_VAULT) "Search saved statuses" else "Search chats",
                height = WaDimens.ButtonHeight,
                shape = RoundedCornerShape(WaShapes.PillRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
            ) {
                items(ChatFilter.entries, key = { it.name }) { item ->
                    val chipText = if (item == ChatFilter.STATUS_VAULT && statusMessages.isNotEmpty()) {
                        "Status Vault (${statusMessages.size})"
                    } else {
                        item.label
                    }
                    WaFilterChip(
                        label = chipText,
                        selected = filter == item,
                        onClick = { filter = item },
                    )
                }
            }

            if (filter == ChatFilter.STATUS_VAULT) {
                if (filteredStatuses.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No statuses captured yet.\nIncoming statuses save here silently with zero seen receipts.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = WaColors.TextMuted,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp),
                    ) {
                        item(key = "vault_banner") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = WaColors.Primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Ghost Auto-Vault • Seen receipts never sent",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.PrimaryLight,
                                )
                            }
                        }
                        items(
                            items = filteredStatuses,
                            key = { "st_${it.id}" },
                        ) { msg ->
                            val ct = contactsByJid[msg.senderId]
                            val posterName = WaDisplayFormatter.resolveDisplayName(
                                rawName = "",
                                jid = msg.senderId,
                                contactFullName = ct?.fullName,
                                contactPushName = ct?.pushName,
                                contactPhone = ct?.phone,
                            )
                            val posterAvatar = ct?.avatarPath.orEmpty()
                            StatusVaultRow(
                                msg = msg,
                                posterName = posterName,
                                posterAvatar = posterAvatar,
                                isDownloading = msg.id in downloadingStatusIds,
                                onOpen = { viewingStatus = msg to posterName },
                                onDownload = {
                                    scope.launch {
                                        downloadingStatusIds = downloadingStatusIds + msg.id
                                        onDownloadStatusMedia(msg.id)
                                        downloadingStatusIds = downloadingStatusIds - msg.id
                                    }
                                },
                            )
                        }
                    }
                }
            } else {
                if (filteredChats.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (query.isNotBlank()) "No matching chats" else "No conversations synced yet",
                            style = MaterialTheme.typography.bodyLarge,
                            color = WaColors.TextMuted,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp),
                    ) {
                        items(
                            items = filteredChats,
                            key = { it.chat.jid },
                        ) { row ->
                            if (row.resolvedAvatar.isBlank()) {
                                LaunchedEffect(row.chat.jid) {
                                    onRequestAvatar(row.chat.jid)
                                }
                            }
                            ChatListItemRow(
                                row = row,
                                onClick = { onOpenChat(row.chat.jid) },
                                onLongClick = { sheetChat = row },
                            )
                        }
                    }
                }
            }
        }

        // One-handed thumb-zone Quick Chat / Call FAB
        FloatingActionButton(
            onClick = { showQuickSheet = true },
            containerColor = WaColors.Primary,
            contentColor = WaColors.ButtonText,
            shape = CircleShape,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AddComment,
                contentDescription = "Quick chat or call",
            )
        }
    }

    // Long-press chat actions sheet (includes Unlimited Pin & Hide in Vault)
    sheetChat?.let { target ->
        val isMuted = target.chat.mutedUntil > (System.currentTimeMillis() / 1000L)
        val isHidden = target.chat.jid in hiddenChatJids
        ModalBottomSheet(
            onDismissRequest = { sheetChat = null },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = target.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = WaColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )

                SheetActionRow(
                    icon = Icons.Rounded.PushPin,
                    label = if (target.chat.pinned) "Unpin chat" else "Pin chat (unlimited)",
                    onClick = {
                        onTogglePin(target.chat.jid, !target.chat.pinned)
                        sheetChat = null
                    },
                )
                SheetActionRow(
                    icon = if (target.chat.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                    label = if (target.chat.archived) "Unarchive chat" else "Archive chat",
                    onClick = {
                        onToggleArchive(target.chat.jid, !target.chat.archived)
                        sheetChat = null
                    },
                )
                SheetActionRow(
                    icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (isMuted) "Unmute notifications" else "Mute for 8 hours",
                    onClick = {
                        onToggleMute(target.chat.jid, !isMuted)
                        sheetChat = null
                    },
                )
                if (target.chat.unreadCount > 0) {
                    SheetActionRow(
                        icon = Icons.Rounded.DoneAll,
                        label = "Mark read",
                        onClick = {
                            onMarkRead(target.chat.jid)
                            sheetChat = null
                        },
                    )
                }
                SheetActionRow(
                    icon = if (isHidden) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    label = if (isHidden) "Unhide chat" else "Hide in secret vault",
                    onClick = {
                        sheetChat = null
                        if (isHidden) {
                            onToggleHideChat(target.chat.jid, false)
                        } else if (vaultPinHash.isBlank()) {
                            pendingHideJid = target.chat.jid
                            pinInput = ""
                            pinError = ""
                            showPinPrompt = true
                        } else {
                            onToggleHideChat(target.chat.jid, true)
                        }
                    },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Secret Vault PIN / Biometric Gate
    if (showPinPrompt) {
        val isCreatingPin = vaultPinHash.isBlank()
        AlertDialog(
            onDismissRequest = {
                showPinPrompt = false
                pendingHideJid = null
            },
            containerColor = WaColors.Surface,
            titleContentColor = WaColors.TextPrimary,
            textContentColor = WaColors.TextSecondary,
            title = {
                Text(
                    text = if (isCreatingPin) "Set Vault PIN" else "Unlock Hidden Chats",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isCreatingPin) {
                            "Choose a 4+ digit PIN. Long-press 'Chats' anytime to open your secret inbox."
                        } else {
                            "Enter your Vault PIN or unlock with device biometrics."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextSecondary,
                    )
                    WaLabeledInput(
                        value = pinInput,
                        onValueChange = { next ->
                            pinInput = next.filter { it.isDigit() }.take(8)
                            pinError = ""
                        },
                        label = "Vault PIN",
                        placeholder = "4-digit PIN",
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    if (pinError.isNotBlank()) {
                        Text(pinError, style = MaterialTheme.typography.bodyMedium, color = WaColors.Danger)
                    }
                    if (!isCreatingPin && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        WaSecondaryButton(
                            text = "Use device biometric",
                            icon = Icons.Rounded.Fingerprint,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                launchPlatformBiometricPrompt(
                                    context = context,
                                    onSuccess = {
                                        showPinPrompt = false
                                        showHiddenVault = true
                                    },
                                    onError = { msg -> pinError = msg },
                                )
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isCreatingPin) {
                            if (pinInput.length < 4) {
                                pinError = "Enter at least 4 digits"
                            } else {
                                onSetVaultPin(pinInput)
                                val toHide = pendingHideJid
                                pendingHideJid = null
                                showPinPrompt = false
                                if (toHide != null) {
                                    onToggleHideChat(toHide, true)
                                } else {
                                    showHiddenVault = true
                                }
                            }
                        } else {
                            if (WaDisplayFormatter.hashVaultPin(pinInput) == vaultPinHash) {
                                showPinPrompt = false
                                showHiddenVault = true
                            } else {
                                pinError = "Incorrect PIN"
                            }
                        }
                    },
                ) {
                    Text(if (isCreatingPin) "Save PIN" else "Unlock", color = WaColors.Primary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPinPrompt = false
                        pendingHideJid = null
                    },
                ) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }

    // Secret Hidden Chats Inbox Sheet
    if (showHiddenVault) {
        ModalBottomSheet(
            onDismissRequest = { showHiddenVault = false },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Hidden Chats", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        Text(
                            text = "${hiddenChats.size} locked conversations",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.Primary,
                        )
                    }
                    TextButton(
                        onClick = {
                            showHiddenVault = false
                            pinInput = ""
                            pinError = ""
                            onSetVaultPin("")
                        },
                    ) {
                        Text("Reset PIN", color = WaColors.TextSecondary)
                    }
                }

                if (hiddenChats.isEmpty()) {
                    Text(
                        text = "No hidden chats yet. Long-press any chat row and tap 'Hide in secret vault'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextMuted,
                        modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 20.dp),
                    )
                } else {
                    hiddenChats.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 72.dp)
                                .combinedClickable(
                                    onClick = {
                                        showHiddenVault = false
                                        onOpenChat(row.chat.jid)
                                    },
                                    onLongClick = { onToggleHideChat(row.chat.jid, false) },
                                )
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            WaAvatar(
                                name = row.displayName,
                                avatarPath = row.resolvedAvatar,
                                isOnline = row.isOnline,
                                size = 52.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = row.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WaColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = WaMarkdown.format(row.chat.lastPreview.ifBlank { row.chat.jid }),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WaColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onToggleHideChat(row.chat.jid, false) }) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = "Unhide chat",
                                    tint = WaColors.Primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Chat / Call Without Saving Number
    if (showQuickSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickSheet = false },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Quick chat or call",
                        style = MaterialTheme.typography.titleLarge,
                        color = WaColors.TextPrimary,
                    )
                    Text(
                        text = "Message or call any WhatsApp number without saving a contact.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextSecondary,
                    )
                }

                WaLabeledInput(
                    value = quickTarget,
                    onValueChange = { quickTarget = it },
                    label = "Phone number (with country code)",
                    placeholder = "919876543210",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )

                val resolvedJid = WaDisplayFormatter.phoneToChatJid(quickTarget)
                WaPrimaryButton(
                    text = "Open Chat",
                    icon = Icons.Rounded.AddComment,
                    enabled = resolvedJid.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        showQuickSheet = false
                        onOpenQuickChat(resolvedJid)
                        quickTarget = ""
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                ) {
                    WaSecondaryButton(
                        text = "Voice Call",
                        icon = Icons.Rounded.Call,
                        enabled = resolvedJid.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showQuickSheet = false
                            onQuickDialCall(resolvedJid, false)
                            quickTarget = ""
                        },
                    )
                    WaSecondaryButton(
                        text = "Video Call",
                        icon = Icons.Rounded.Videocam,
                        enabled = resolvedJid.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showQuickSheet = false
                            onQuickDialCall(resolvedJid, true)
                            quickTarget = ""
                        },
                    )
                }
            }
        }
    }

    // Status Auto-Vault Media Preview Dialog
    viewingStatus?.let { (msg, posterName) ->
        Dialog(onDismissRequest = { viewingStatus = null }) {
            Surface(
                color = WaColors.Surface,
                shape = RoundedCornerShape(WaShapes.CardRadius),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(posterName, style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                            Text(
                                text = "Saved silently • ${formatShortTime(msg.ts)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WaColors.Primary,
                            )
                        }
                        IconButton(onClick = { viewingStatus = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = WaColors.TextSecondary)
                        }
                    }

                    val hasLocalFile = msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists()
                    if (hasLocalFile && msg.msgType == "image") {
                        AsyncImage(
                            model = File(msg.mediaPath),
                            contentDescription = "Status image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .clip(RoundedCornerShape(WaShapes.InputRadius)),
                        )
                    } else if (hasLocalFile) {
                        Surface(
                            color = WaColors.InputBackground,
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Saved locally (${msg.msgType}): ${File(msg.mediaPath).name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.PrimaryLight,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (msg.body.isNotBlank()) {
                        Text(
                            text = WaMarkdown.format(msg.body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = WaColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListItemRow(
    row: ChatListRow,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val isMuted = row.chat.mutedUntil > (System.currentTimeMillis() / 1000L)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WaAvatar(
            name = row.displayName,
            avatarPath = row.resolvedAvatar,
            isOnline = row.isOnline,
            size = 52.dp,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = row.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = WaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = formatShortTime(row.chat.lastTs),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (row.chat.unreadCount > 0) WaColors.Primary else WaColors.TextMuted,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val previewAnnotated = if (row.isTyping) {
                    WaMarkdown.format("_Typing..._")
                } else {
                    WaMarkdown.format(row.chat.lastPreview.ifBlank { row.displayName })
                }
                Text(
                    text = previewAnnotated,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (row.isTyping) WaColors.Primary else WaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isMuted) {
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Muted",
                            tint = WaColors.TextMuted,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (row.chat.pinned) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = WaColors.Primary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (row.chat.unreadCount > 0) {
                        Surface(
                            color = WaColors.Primary,
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 22.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = row.chat.unreadCount.toString(),
                                    style = TextStyle(
                                        fontFamily = FontFamily.SansSerif,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = WaColors.ButtonText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatusVaultRow(
    msg: MessageEntity,
    posterName: String,
    posterAvatar: String,
    isDownloading: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
) {
    val hasLocalFile = msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .combinedClickable(onClick = onOpen, onLongClick = onOpen)
            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WaAvatar(
            name = posterName,
            avatarPath = posterAvatar,
            size = 52.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = posterName,
                    style = MaterialTheme.typography.titleMedium,
                    color = WaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = formatShortTime(msg.ts),
                    style = MaterialTheme.typography.labelMedium,
                    color = WaColors.TextMuted,
                )
            }
            Text(
                text = WaMarkdown.format(msg.body.ifBlank { "[${msg.msgType}]" }),
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasLocalFile) WaColors.PrimaryLight else WaColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (msg.msgType != "text" && !hasLocalFile) {
            IconButton(onClick = onDownload, enabled = !isDownloading) {
                if (isDownloading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = WaColors.Primary)
                } else {
                    Icon(Icons.Rounded.Download, contentDescription = "Save status media", tint = WaColors.Primary)
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = WaDimens.MinTouchTarget),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = WaColors.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = WaColors.TextPrimary,
            )
        }
    }
}

private fun launchPlatformBiometricPrompt(
    context: Context,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        onError("Biometrics unavailable on this Android version; use PIN.")
        return
    }
    runCatching {
        val executor = context.mainExecutor
        val prompt = BiometricPrompt.Builder(context)
            .setTitle("Unlock Hidden Chats")
            .setSubtitle("Verify your identity")
            .setNegativeButton("Use PIN", executor) { _, _ -> }
            .build()
        prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        onError(errString?.toString().orEmpty().ifBlank { "Use Vault PIN" })
                    }
                }
            },
        )
    }.onFailure { err ->
        onError(err.message ?: "Biometrics unavailable; use Vault PIN")
    }
}
