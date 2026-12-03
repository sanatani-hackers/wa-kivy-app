package kt.sanatani.wapower.ui.screens

import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.MuteDurationOption
import kt.sanatani.wapower.core.SyncState
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WaDraftStore
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.LocalBottomOverlayPadding
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaGlassStyle
import kt.sanatani.wapower.ui.components.WaLabeledInput
import kt.sanatani.wapower.ui.components.WaMarkdown
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaPulseDot
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.components.waGlass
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
    selfJid: String = "",
    selfName: String = "",
    selfAvatar: String = "",
    hiddenChatJids: Set<String> = emptySet(),
    vaultPinHash: String = "",
    onOpenProfileSettings: () -> Unit = {},
    onOpenFileManager: () -> Unit = {},
    onResolveQrLink: suspend (String) -> Result<String> = { Result.failure(IllegalStateException("Unavailable")) },
    onToggleAppDnd: (Boolean) -> Unit = {},
    onToggleHideChat: (String, Boolean) -> Unit = { _, _ -> },
    onSetVaultPin: (String) -> Unit = {},
    onOpenChat: (String) -> Unit,
    onOpenChatAtMessage: (String, String) -> Unit = { jid, _ -> onOpenChat(jid) },
    onSearchMessagesGlobal: suspend (String) -> List<MessageEntity> = { emptyList() },
    onOpenQuickChat: (String) -> Unit = {},
    onQuickDialCall: (String, Boolean) -> Unit = { _, _ -> },
    onCreateGroup: suspend (String, List<String>) -> Result<String> = { _, _ ->
        Result.failure(IllegalStateException("Unavailable"))
    },
    onDownloadStatusMedia: suspend (String) -> Result<String> = { Result.failure(IllegalStateException("Unavailable")) },
    onTogglePin: (String, Boolean) -> Unit,
    onToggleArchive: (String, Boolean) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
    onMuteChatFor: (String, Long) -> Unit = { jid, secs -> onToggleMute(jid, secs > 0L) },
    onMarkRead: (String) -> Unit,
    onMarkUnread: (String) -> Unit = {},
    onDeleteChat: (String) -> Unit = {},
    onRequestAvatar: (String) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf(ChatFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedChatJids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showSelectionMenu by remember { mutableStateOf(false) }
    var mutePickerJids by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingDeleteJids by remember { mutableStateOf<List<String>>(emptyList()) }

    var globalMessageHits by remember { mutableStateOf<List<MessageEntity>>(emptyList()) }
    var searchingMessages by remember { mutableStateOf(false) }

    // Hidden Vault states
    var showPinPrompt by remember { mutableStateOf(false) }
    var pendingHideJids by remember { mutableStateOf<List<String>>(emptyList()) }
    var showHiddenVault by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    // Quick Chat / Call dialog
    var showQuickSheet by remember { mutableStateOf(false) }
    var quickTarget by rememberSaveable { mutableStateOf("") }

    // Status Vault viewer & download state
    var viewingStatus by remember { mutableStateOf<Pair<MessageEntity, String>?>(null) }
    var downloadingStatusIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler(enabled = selectedChatJids.isNotEmpty() || query.isNotBlank() || filter != ChatFilter.ALL) {
        when {
            selectedChatJids.isNotEmpty() -> selectedChatJids = emptySet()
            query.isNotBlank() -> query = ""
            filter != ChatFilter.ALL -> filter = ChatFilter.ALL
        }
    }

    val contactsByJid = remember(contacts) { contacts.associateBy { it.jid } }
    val allChatsByJid = remember(activeChats, archivedChats) {
        (activeChats + archivedChats).associateBy { it.chat.jid }
    }

    LaunchedEffect(query, filter, hiddenChatJids) {
        val clean = query.trim()
        if (filter == ChatFilter.STATUS_VAULT || clean.length < 2) {
            globalMessageHits = emptyList()
            searchingMessages = false
            return@LaunchedEffect
        }
        searchingMessages = true
        delay(180L)
        val raw = onSearchMessagesGlobal(clean)
        globalMessageHits = raw.filter { it.chatId !in hiddenChatJids }
        searchingMessages = false
    }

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
        val cutoff = (System.currentTimeMillis() / 1000L) - 86_400L
        val recentOnly = statusMessages.filter { it.ts <= 0L || it.ts >= cutoff }
        if (q.isEmpty()) {
            recentOnly
        } else {
            recentOnly.filter { msg ->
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
    val drafts by WaDraftStore.drafts.collectAsState()

    fun openSecretVaultGate() {
        pinInput = ""
        pinError = ""
        pendingHideJids = emptyList()
        showPinPrompt = true
    }

    val bottomClearance = LocalBottomOverlayPadding.current
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Contextual multi-select header OR frosted obsidian Chats top bar
            if (selectedChatJids.isNotEmpty()) {
                val selectedRows = remember(selectedChatJids, allChatsByJid) {
                    selectedChatJids.mapNotNull { allChatsByJid[it] }
                }
                val nowSec = System.currentTimeMillis() / 1000L
                val allPinned = selectedRows.isNotEmpty() && selectedRows.all { it.chat.pinned }
                val allArchived = selectedRows.isNotEmpty() && selectedRows.all { it.chat.archived }
                val allMuted = selectedRows.isNotEmpty() && selectedRows.all { it.chat.mutedUntil > nowSec }
                val anyUnread = selectedRows.any { it.chat.unreadCount > 0 }
                val allHidden = selectedRows.isNotEmpty() && selectedRows.all { it.chat.jid in hiddenChatJids }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = WaDimens.HeaderHeight)
                        .background(
                            Brush.verticalGradient(listOf(WaColors.GlassChromeTop, WaColors.GlassChromeBottom))
                        )
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = { selectedChatJids = emptySet() },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = WaColors.TextPrimary)
                        }
                        Text(
                            text = selectedChatJids.size.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = WaColors.Primary,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val nextPinned = !allPinned
                                selectedChatJids.forEach { onTogglePin(it, nextPinned) }
                                selectedChatJids = emptySet()
                            },
                            modifier = Modifier.size(42.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (allPinned) "Unpin" else "Pin",
                                tint = if (allPinned) WaColors.Primary else WaColors.TextPrimary,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (allMuted) {
                                    selectedChatJids.forEach { onMuteChatFor(it, 0L) }
                                    selectedChatJids = emptySet()
                                } else {
                                    mutePickerJids = selectedChatJids.toList()
                                }
                            },
                            modifier = Modifier.size(42.dp),
                        ) {
                            Icon(
                                imageVector = if (allMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = if (allMuted) "Unmute" else "Mute",
                                tint = WaColors.TextPrimary,
                            )
                        }
                        IconButton(
                            onClick = {
                                val nextArch = !allArchived
                                selectedChatJids.forEach { onToggleArchive(it, nextArch) }
                                selectedChatJids = emptySet()
                            },
                            modifier = Modifier.size(42.dp),
                        ) {
                            Icon(
                                imageVector = if (allArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                contentDescription = if (allArchived) "Unarchive" else "Archive",
                                tint = WaColors.TextPrimary,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (anyUnread) {
                                    selectedChatJids.forEach { onMarkRead(it) }
                                } else {
                                    selectedChatJids.forEach { onMarkUnread(it) }
                                }
                                selectedChatJids = emptySet()
                            },
                            modifier = Modifier.size(42.dp),
                        ) {
                            Icon(
                                imageVector = if (anyUnread) Icons.Rounded.DoneAll else Icons.Rounded.MarkChatUnread,
                                contentDescription = if (anyUnread) "Mark read" else "Mark unread",
                                tint = WaColors.TextPrimary,
                            )
                        }
                        IconButton(
                            onClick = { pendingDeleteJids = selectedChatJids.toList() },
                            modifier = Modifier.size(42.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete chat",
                                tint = WaColors.Danger,
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showSelectionMenu = true },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = WaColors.TextPrimary)
                            }
                            DropdownMenu(
                                expanded = showSelectionMenu,
                                onDismissRequest = { showSelectionMenu = false },
                                containerColor = WaColors.SurfaceElevated,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Select all (${filteredChats.size})", color = WaColors.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.SelectAll, contentDescription = null, tint = WaColors.Primary) },
                                    onClick = {
                                        showSelectionMenu = false
                                        selectedChatJids = filteredChats.map { it.chat.jid }.toSet()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Mark as unread", color = WaColors.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.MarkChatUnread, contentDescription = null, tint = WaColors.TextSecondary) },
                                    onClick = {
                                        showSelectionMenu = false
                                        selectedChatJids.forEach { onMarkUnread(it) }
                                        selectedChatJids = emptySet()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Mute options (8h / 1w / Always)", color = WaColors.TextPrimary) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null, tint = WaColors.TextSecondary) },
                                    onClick = {
                                        showSelectionMenu = false
                                        mutePickerJids = selectedChatJids.toList()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (allHidden) "Unhide selected" else "Hide in secret vault", color = WaColors.TextPrimary) },
                                    leadingIcon = {
                                        Icon(
                                            if (allHidden) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = WaColors.Primary,
                                        )
                                    },
                                    onClick = {
                                        showSelectionMenu = false
                                        val list = selectedChatJids.toList()
                                        selectedChatJids = emptySet()
                                        if (allHidden) {
                                            list.forEach { onToggleHideChat(it, false) }
                                        } else if (vaultPinHash.isBlank()) {
                                            pendingHideJids = list
                                            pinInput = ""
                                            pinError = ""
                                            showPinPrompt = true
                                        } else {
                                            list.forEach { onToggleHideChat(it, true) }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                // Top bar: Secret long-press on "Chats" opens Hidden Vault; trailing has App-Only DND toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = WaDimens.HeaderHeight)
                        .background(
                            Brush.verticalGradient(
                                listOf(WaColors.GlassChromeTop, WaColors.GlassChromeBottom.copy(alpha = 0.72f))
                            )
                        )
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
                        WaProfileHeaderAction(
                            displayName = selfName,
                            avatarPath = selfAvatar,
                            onClick = onOpenProfileSettings,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            WaSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = if (filter == ChatFilter.STATUS_VAULT) "Search saved statuses" else "Search chats and messages",
                height = 44.dp,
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
                        onClick = {
                            filter = item
                            selectedChatJids = emptySet()
                        },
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
                        contentPadding = PaddingValues(bottom = bottomClearance + 84.dp),
                    ) {
                        item(key = "vault_banner") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp)
                                    .waGlass(
                                        shape = RoundedCornerShape(WaShapes.InputRadius),
                                        style = WaGlassStyle.CARD,
                                        accentGlow = true,
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = WaColors.Primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Live 24h Vault • Older saved media in File Manager",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WaColors.PrimaryLight,
                                    )
                                }
                                TextButton(onClick = onOpenFileManager) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(15.dp))
                                    Text(" Files", color = WaColors.Primary, style = MaterialTheme.typography.labelMedium)
                                }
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
                val isGlobalMsgSearch = query.trim().length >= 2
                if (filteredChats.isEmpty() && globalMessageHits.isEmpty() && !searchingMessages) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddComment,
                            contentDescription = null,
                            tint = WaColors.Primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (query.isNotBlank()) "No matching chats or messages" else "No conversations yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = WaColors.TextPrimary,
                        )
                        if (query.isBlank() && filter == ChatFilter.ALL) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tap below to message a contact or start a group.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextMuted,
                            )
                            Spacer(Modifier.height(16.dp))
                            WaPrimaryButton(
                                text = "Start chatting",
                                icon = Icons.Rounded.AddComment,
                                onClick = { showQuickSheet = true },
                            )
                        }
                    }
                } else {
                    val listNowSec = remember(filteredChats.size) { System.currentTimeMillis() / 1000L }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomClearance + 84.dp),
                    ) {
                        if (filter == ChatFilter.ALL && query.isBlank() && visibleArchived.isNotEmpty()) {
                            item(key = "archived_top_row") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 4.dp)
                                        .waGlass(
                                            shape = RoundedCornerShape(WaShapes.InputRadius),
                                            style = WaGlassStyle.CARD,
                                        )
                                        .clickable { filter = ChatFilter.ARCHIVED }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Archive,
                                            contentDescription = "Archived",
                                            tint = WaColors.TextSecondary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    Text(
                                        text = "Archived",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WaColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = visibleArchived.size.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = WaColors.Primary,
                                    )
                                }
                            }
                        }
                        if (isGlobalMsgSearch && filteredChats.isNotEmpty()) {
                            item(key = "hdr_chats") {
                                Text(
                                    text = "CHATS (${filteredChats.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.Primary,
                                    modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                                )
                            }
                        }
                        items(
                            items = filteredChats,
                            key = { it.chat.jid },
                            contentType = { "chat_row" },
                        ) { row ->
                            if (row.resolvedAvatar.isBlank()) {
                                LaunchedEffect(row.chat.jid) {
                                    onRequestAvatar(row.chat.jid)
                                }
                            }
                            val isSelected = row.chat.jid in selectedChatJids
                            ChatListItemRow(
                                row = row,
                                draftText = drafts[normalizeJid(row.chat.jid)].orEmpty(),
                                nowSec = listNowSec,
                                isSelected = isSelected,
                                onClick = {
                                    if (selectedChatJids.isNotEmpty()) {
                                        selectedChatJids = if (isSelected) {
                                            selectedChatJids - row.chat.jid
                                        } else {
                                            selectedChatJids + row.chat.jid
                                        }
                                    } else {
                                        onOpenChat(row.chat.jid)
                                    }
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedChatJids = if (isSelected) {
                                        selectedChatJids - row.chat.jid
                                    } else {
                                        selectedChatJids + row.chat.jid
                                    }
                                },
                            )
                        }

                        if (isGlobalMsgSearch && searchingMessages) {
                            item(key = "hdr_searching") {
                                LinearProgressIndicator(
                                    color = WaColors.Primary,
                                    trackColor = WaColors.Surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                                )
                            }
                        }

                        if (isGlobalMsgSearch && globalMessageHits.isNotEmpty()) {
                            item(key = "hdr_msgs") {
                                Text(
                                    text = "MESSAGES (${globalMessageHits.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.Primary,
                                    modifier = Modifier.padding(
                                        start = WaDimens.ScreenHorizontal,
                                        end = WaDimens.ScreenHorizontal,
                                        top = 12.dp,
                                        bottom = 6.dp,
                                    ),
                                )
                            }
                            items(
                                items = globalMessageHits,
                                key = { "gmsg_${it.id}" },
                            ) { hit ->
                                val parentChat = allChatsByJid[hit.chatId]
                                val ct = contactsByJid[hit.chatId]
                                val chatTitle = parentChat?.displayName ?: WaDisplayFormatter.resolveDisplayName(
                                    rawName = "",
                                    jid = hit.chatId,
                                    contactFullName = ct?.fullName,
                                    contactPushName = ct?.pushName,
                                    contactPhone = ct?.phone,
                                )
                                GlobalMessageSearchRow(
                                    msg = hit,
                                    chatTitle = chatTitle,
                                    onClick = { onOpenChatAtMessage(hit.chatId, hit.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // WhatsApp MD3 Squircle New Chat FAB
        FloatingActionButton(
            onClick = { showQuickSheet = true },
            containerColor = WaColors.Primary,
            contentColor = WaColors.ButtonText,
            shape = RoundedCornerShape(16.dp),
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomClearance + 14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AddComment,
                contentDescription = "Select contact or quick chat",
            )
        }
    }

    // Mute Duration Picker Sheet (8h / 1w / Always / Unmute)
    if (mutePickerJids.isNotEmpty()) {
        val targetList = mutePickerJids
        ModalBottomSheet(
            onDismissRequest = { mutePickerJids = emptyList() },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Mute ${targetList.size} chat${if (targetList.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = WaColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
                MuteDurationOption.entries.forEach { option ->
                    SheetActionRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeOff,
                        label = option.label,
                        onClick = {
                            targetList.forEach { onMuteChatFor(it, option.seconds) }
                            mutePickerJids = emptyList()
                            selectedChatJids = emptySet()
                        },
                    )
                }
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Unmute notifications",
                    onClick = {
                        targetList.forEach { onMuteChatFor(it, 0L) }
                        mutePickerJids = emptyList()
                        selectedChatJids = emptySet()
                    },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Delete Chat Confirmation Dialog
    if (pendingDeleteJids.isNotEmpty()) {
        val list = pendingDeleteJids
        AlertDialog(
            onDismissRequest = { pendingDeleteJids = emptyList() },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            textContentColor = WaColors.TextSecondary,
            title = { Text("Delete ${list.size} chat${if (list.size == 1) "" else "s"}?") },
            text = {
                Text("This clears local chat history from this device for the selected conversation${if (list.size == 1) "" else "s"}.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        list.forEach { onDeleteChat(it) }
                        pendingDeleteJids = emptyList()
                        selectedChatJids = emptySet()
                    },
                ) {
                    Text("Delete", color = WaColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteJids = emptyList() }) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }

    // Secret Vault PIN / Biometric Gate
    if (showPinPrompt) {
        val isCreatingPin = vaultPinHash.isBlank()
        AlertDialog(
            onDismissRequest = {
                showPinPrompt = false
                pendingHideJids = emptyList()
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
                                val toHide = pendingHideJids
                                pendingHideJids = emptyList()
                                showPinPrompt = false
                                if (toHide.isNotEmpty()) {
                                    toHide.forEach { onToggleHideChat(it, true) }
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
                        pendingHideJids = emptyList()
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
            containerColor = WaColors.GlassSheet,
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

    // Select Contact / New Chat / New Group / Unsaved Number / QR Sheet (WhatsApp style)
    if (showQuickSheet) {
        var sheetMode by remember { mutableStateOf("contacts") } // "contacts" | "unsaved" | "group" | "qr"
        var contactFilter by remember { mutableStateOf("") }
        var groupNameDraft by remember { mutableStateOf("") }
        var selectedGroupJids by remember { mutableStateOf<Set<String>>(emptySet()) }
        var groupCreateErr by remember { mutableStateOf("") }
        var creatingGroup by remember { mutableStateOf(false) }
        var qrCodeInput by remember { mutableStateOf("") }
        var qrResolving by remember { mutableStateOf(false) }
        var qrError by remember { mutableStateOf("") }

        val cleanPeople = remember(contacts, contactFilter) {
            val q = contactFilter.trim().lowercase()
            contacts.filter { c ->
                !c.jid.endsWith("@g.us") &&
                    !WaDisplayFormatter.isStatusBroadcast(c.jid) &&
                    !WaDisplayFormatter.isNamelessRawLid(c.jid, c.fullName, c.pushName, c.phone) &&
                    (q.isEmpty() ||
                        WaDisplayFormatter.resolveDisplayName(c.fullName, c.jid, c.fullName, c.pushName, c.phone).lowercase().contains(q) ||
                        c.phone.lowercase().contains(q))
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showQuickSheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (sheetMode) {
                    "unsaved" -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text("Quick chat or call", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                                Text("Message or dial without saving contact", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                            }
                            TextButton(onClick = { sheetMode = "contacts" }) {
                                Text("Back", color = WaColors.Primary)
                            }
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

                    "qr" -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text("Resolve Contact QR", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                                Text("Paste WhatsApp QR link or code", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                            }
                            TextButton(onClick = { sheetMode = "contacts" }) {
                                Text("Back", color = WaColors.Primary)
                            }
                        }
                        WaLabeledInput(
                            value = qrCodeInput,
                            onValueChange = { qrCodeInput = it; qrError = "" },
                            label = "QR URL or code",
                            placeholder = "https://wa.me/qr/...",
                        )
                        if (qrError.isNotBlank()) {
                            Text(qrError, style = MaterialTheme.typography.labelSmall, color = WaColors.Danger)
                        }
                        WaPrimaryButton(
                            text = if (qrResolving) "Resolving..." else "Lookup & Open Chat",
                            icon = Icons.Rounded.QrCode2,
                            loading = qrResolving,
                            enabled = qrCodeInput.isNotBlank() && !qrResolving,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                qrResolving = true
                                scope.launch {
                                    val res = onResolveQrLink(qrCodeInput)
                                    qrResolving = false
                                    res.onSuccess { resolvedJid ->
                                        showQuickSheet = false
                                        qrCodeInput = ""
                                        onOpenChat(resolvedJid)
                                    }.onFailure { err ->
                                        qrError = err.message ?: "QR lookup failed"
                                    }
                                }
                            },
                        )
                    }

                    "group" -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text("New group", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                                Text("${selectedGroupJids.size} selected", style = MaterialTheme.typography.labelMedium, color = WaColors.Primary)
                            }
                            TextButton(onClick = { sheetMode = "contacts" }) {
                                Text("Back", color = WaColors.Primary)
                            }
                        }
                        WaLabeledInput(
                            value = groupNameDraft,
                            onValueChange = { groupNameDraft = it; groupCreateErr = "" },
                            label = "Group subject",
                            placeholder = "Weekend plans",
                        )
                        if (groupCreateErr.isNotBlank()) {
                            Text(groupCreateErr, style = MaterialTheme.typography.labelMedium, color = WaColors.Danger)
                        }
                        LazyColumn(modifier = Modifier.heightIn(min = 140.dp, max = 260.dp)) {
                            items(cleanPeople, key = { "grp_cand_${it.jid}" }) { ct ->
                                val title = WaDisplayFormatter.resolveDisplayName(ct.fullName, ct.jid, ct.fullName, ct.pushName, ct.phone)
                                val checked = ct.jid in selectedGroupJids
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(WaShapes.InputRadius))
                                        .clickable {
                                            selectedGroupJids = if (checked) selectedGroupJids - ct.jid else selectedGroupJids + ct.jid
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    WaAvatar(name = title, avatarPath = ct.avatarPath, size = 38.dp)
                                    Text(title, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (checked) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = WaColors.Primary)
                                    }
                                }
                            }
                        }
                        WaPrimaryButton(
                            text = if (creatingGroup) "Creating..." else "Create group (${selectedGroupJids.size})",
                            loading = creatingGroup,
                            enabled = !creatingGroup && groupNameDraft.isNotBlank() && selectedGroupJids.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                creatingGroup = true
                                scope.launch {
                                    onCreateGroup(groupNameDraft.trim(), selectedGroupJids.toList())
                                        .onSuccess { newGroupJid ->
                                            creatingGroup = false
                                            showQuickSheet = false
                                            if (newGroupJid.isNotBlank()) onOpenChat(newGroupJid)
                                        }
                                        .onFailure { err ->
                                            creatingGroup = false
                                            groupCreateErr = err.message ?: "Failed to create group"
                                        }
                                }
                            },
                        )
                    }

                    else -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text("Select contact", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                                Text("${cleanPeople.size} contacts", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                            }
                        }
                        WaSearchBar(
                            value = contactFilter,
                            onValueChange = { contactFilter = it },
                            placeholder = "Search name or number",
                            height = 42.dp,
                            shape = RoundedCornerShape(WaShapes.PillRadius),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(WaShapes.InputRadius))
                                .clickable { sheetMode = "group" }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(color = WaColors.Primary, shape = CircleShape, modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = WaColors.ButtonText, modifier = Modifier.size(20.dp))
                                }
                            }
                            Text("New group", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(WaShapes.InputRadius))
                                .clickable { sheetMode = "unsaved" }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(color = WaColors.Primary, shape = CircleShape, modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Dialpad, contentDescription = null, tint = WaColors.ButtonText, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column {
                                Text("Message or call unsaved number", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                                Text("Dial or chat any phone directly", style = MaterialTheme.typography.labelSmall, color = WaColors.TextSecondary)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(WaShapes.InputRadius))
                                .clickable { sheetMode = "qr" }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(color = WaColors.SurfaceElevated, shape = CircleShape, modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column {
                                Text("Open contact QR link", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                                Text("Resolve https://wa.me/qr/... code directly", style = MaterialTheme.typography.labelSmall, color = WaColors.TextSecondary)
                            }
                        }
                        if (selfJid.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(WaShapes.InputRadius))
                                    .clickable {
                                        showQuickSheet = false
                                        onOpenQuickChat(normalizeJid(selfJid))
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                WaAvatar(name = selfName.ifBlank { "You" }, avatarPath = selfAvatar, size = 40.dp)
                                Column {
                                    Text("${selfName.ifBlank { "My Number" }} (You)", style = MaterialTheme.typography.titleMedium, color = WaColors.Primary)
                                    Text("Message yourself • notes & files", style = MaterialTheme.typography.labelSmall, color = WaColors.TextSecondary)
                                }
                            }
                        }
                        Text(
                            text = "Contacts on WhatsApp",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.TextSecondary,
                        )
                        LazyColumn(modifier = Modifier.heightIn(min = 160.dp, max = 300.dp)) {
                            items(cleanPeople, key = { "nc_${it.jid}" }) { ct ->
                                val title = WaDisplayFormatter.resolveDisplayName(ct.fullName, ct.jid, ct.fullName, ct.pushName, ct.phone)
                                val sub = ct.about.ifBlank { WaDisplayFormatter.formatPhoneDisplay(ct.phone.ifBlank { ct.jid }) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 58.dp)
                                        .clip(RoundedCornerShape(WaShapes.InputRadius))
                                        .clickable {
                                            showQuickSheet = false
                                            onOpenChat(ct.jid)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    WaAvatar(name = title, avatarPath = ct.avatarPath, size = 42.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title, style = MaterialTheme.typography.titleSmall, color = WaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(sub, style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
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
    draftText: String = "",
    nowSec: Long = System.currentTimeMillis() / 1000L,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val isMuted = row.chat.mutedUntil > nowSec
    val shortTime = remember(row.chat.lastTs) { formatShortTime(row.chat.lastTs) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(if (isSelected) WaColors.Primary.copy(alpha = 0.14f) else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            WaAvatar(
                name = row.displayName,
                avatarPath = row.resolvedAvatar,
                isOnline = row.isOnline,
                size = 52.dp,
            )
            if (isSelected) {
                Surface(
                    color = WaColors.Background,
                    shape = CircleShape,
                    modifier = Modifier.size(20.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = WaColors.Primary,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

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
                    text = shortTime,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (row.chat.unreadCount > 0) WaColors.Primary else WaColors.TextMuted,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val previewAnnotated = remember(row.isTyping, draftText, row.chat.lastPreview, row.displayName) {
                    when {
                        row.isTyping -> WaMarkdown.format("_Typing..._")
                        draftText.isNotBlank() -> WaMarkdown.format("*Draft:* $draftText")
                        else -> WaMarkdown.format(row.chat.lastPreview.ifBlank { row.displayName })
                    }
                }
                Text(
                    text = previewAnnotated,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        row.isTyping -> WaColors.Primary
                        draftText.isNotBlank() -> WaColors.PrimaryLight
                        else -> WaColors.TextSecondary
                    },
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

@Composable
private fun GlobalMessageSearchRow(
    msg: MessageEntity,
    chatTitle: String,
    onClick: () -> Unit,
) {
    val bodySnippet = (if (msg.isDeleted && msg.originalBody.isNotBlank()) msg.originalBody else msg.body)
        .replace('\n', ' ')
        .trim()
        .ifBlank { "[${msg.msgType}]" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = chatTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = WaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = formatShortTime(msg.ts),
                    style = MaterialTheme.typography.labelSmall,
                    color = WaColors.TextMuted,
                )
            }
            Text(
                text = (if (msg.fromMe) "You: " else "") + bodySnippet,
                style = MaterialTheme.typography.bodyMedium,
                color = WaColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
