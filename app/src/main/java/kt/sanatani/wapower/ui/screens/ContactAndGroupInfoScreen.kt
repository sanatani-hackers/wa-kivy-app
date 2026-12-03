package kt.sanatani.wapower.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.ChatLinkItem
import kt.sanatani.wapower.core.ChatSearchHelper
import kt.sanatani.wapower.core.DisappearingOption
import kt.sanatani.wapower.core.GroupInfoUi
import kt.sanatani.wapower.core.GroupParticipantUi
import kt.sanatani.wapower.core.MediaAttachmentHelper
import kt.sanatani.wapower.core.MuteDurationOption
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.ProfileHistoryEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.WaAmbientBackdrop
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.formatFullDateTime
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File

private enum class SharedTab(val label: String) {
    MEDIA("Media"),
    LINKS("Links"),
    DOCS("Docs"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactAndGroupInfoScreen(
    chatJid: String,
    selfJid: String = "",
    chatRow: ChatListRow?,
    messages: List<MessageEntity>,
    starredMessages: List<MessageEntity>,
    profileHistory: List<ProfileHistoryEntity>,
    blockedJids: Set<String>,
    allContacts: List<ContactEntity>,
    onBack: () -> Unit,
    onOpenSearchInChat: () -> Unit,
    onPlaceVoiceCall: () -> Unit,
    onPlaceVideoCall: () -> Unit,
    onMuteChatFor: suspend (Long) -> Unit,
    onSetDisappearingTimer: suspend (Long) -> Result<Unit>,
    onToggleBlock: suspend (Boolean) -> Result<Int>,
    onFetchUserAbout: suspend () -> Result<String>,
    onFetchGroupInfo: suspend () -> Result<GroupInfoUi>,
    onUpdateGroupParticipants: suspend (List<String>, String) -> Result<Unit>,
    onSetGroupName: suspend (String) -> Result<Unit>,
    onSetGroupTopic: suspend (String, String) -> Result<Unit>,
    onSetGroupAnnounce: suspend (Boolean) -> Result<Unit>,
    onSetGroupLocked: suspend (Boolean) -> Result<Unit>,
    onSetGroupPhoto: suspend (Uri) -> Result<String> = { Result.failure(IllegalStateException("Unavailable")) },
    onSetGroupJoinApproval: suspend (Boolean) -> Result<Unit> = { Result.failure(IllegalStateException("Unavailable")) },
    onSetGroupMemberAddAdminOnly: suspend (Boolean) -> Result<Unit> = { Result.failure(IllegalStateException("Unavailable")) },
    onExportChat: suspend () -> Result<File> = { Result.failure(IllegalStateException("Unavailable")) },
    onOpenFileManager: (String) -> Unit = {},
    onLeaveGroup: suspend () -> Result<Unit>,
    onOpenPrivateChat: (String) -> Unit,
    onJumpToMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var joinApprovalToggle by remember(chatJid) { mutableStateOf(false) }
    var memberAddAdminToggle by remember(chatJid) { mutableStateOf(false) }

    val groupPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onSetGroupPhoto(uri)
                    .onSuccess { statusNotice = "Group icon updated" }
                    .onFailure { statusNotice = it.message ?: "Group icon update failed" }
            }
        }
    }

    val isGroup = remember(chatJid) { chatJid.endsWith("@g.us") }
    val cleanChatJid = remember(chatJid) { normalizeJid(chatJid) }
    val displayTitle = chatRow?.displayName ?: WaDisplayFormatter.resolveDisplayName("", chatJid)
    val subtitlePhone = WaDisplayFormatter.formatPhoneDisplay(chatJid)
    val isBlocked = cleanChatJid in blockedJids
    var fetchedAbout by remember(chatJid) { mutableStateOf(chatRow?.contactAbout.orEmpty()) }
    var groupInfo by remember(chatJid) { mutableStateOf<GroupInfoUi?>(null) }
    var loadingGroup by remember(chatJid) { mutableStateOf(false) }
    var groupError by remember(chatJid) { mutableStateOf<String?>(null) }

    var selectedSharedTab by rememberSaveable { mutableStateOf(SharedTab.MEDIA) }
    var showMuteSheet by remember { mutableStateOf(false) }
    var showDisappearingSheet by remember { mutableStateOf(false) }
    var showStarredSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showAddParticipantSheet by remember { mutableStateOf(false) }
    var selectedParticipant by remember { mutableStateOf<GroupParticipantUi?>(null) }
    var showEditGroupNameDialog by remember { mutableStateOf(false) }
    var groupNameDraft by remember { mutableStateOf("") }
    var showEditTopicDialog by remember { mutableStateOf(false) }
    var groupTopicDraft by remember { mutableStateOf("") }
    var showConfirmBlock by remember { mutableStateOf(false) }
    var showConfirmExitGroup by remember { mutableStateOf(false) }
    var viewerInitialMsg by remember { mutableStateOf<MessageEntity?>(null) }

    fun reloadGroup() {
        if (!isGroup) return
        scope.launch {
            loadingGroup = true
            groupError = null
            onFetchGroupInfo()
                .onSuccess { info -> groupInfo = info }
                .onFailure { err -> groupError = err.message ?: "Failed loading group details" }
            loadingGroup = false
        }
    }

    LaunchedEffect(chatJid) {
        if (isGroup) {
            reloadGroup()
        } else {
            onFetchUserAbout().onSuccess { about ->
                if (about.isNotBlank()) fetchedAbout = about
            }
        }
    }

    val mediaItems = remember(messages) {
        ChatSearchHelper.filterChatMedia(messages).filter { File(it.mediaPath).exists() }
    }
    val linkItems = remember(messages) { ChatSearchHelper.extractChatLinks(messages) }
    val docItems = remember(messages) { ChatSearchHelper.filterChatDocs(messages) }

    val nowSec = System.currentTimeMillis() / 1000L
    val mutedUntilSec = chatRow?.chat?.mutedUntil ?: 0L
    val isMuted = mutedUntilSec > nowSec
    val ephemeralSec = groupInfo?.ephemeralSec ?: (chatRow?.chat?.ephemeralDurationSec ?: 0L)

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
                        .heightIn(min = WaDimens.HeaderHeight)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = WaColors.TextPrimary,
                            )
                        }
                        Text(
                            text = if (isGroup) "Group info" else "Contact info",
                            style = MaterialTheme.typography.titleLarge,
                            color = WaColors.TextPrimary,
                        )
                    }
                    if (isGroup) {
                        IconButton(
                            onClick = { reloadGroup() },
                            enabled = !loadingGroup,
                            modifier = Modifier.size(48.dp),
                        ) {
                            if (loadingGroup) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = WaColors.Primary,
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh group", tint = WaColors.Primary)
                            }
                        }
                    }
                }
                statusNotice?.let { note ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WaColors.Surface)
                            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.PrimaryLight,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { statusNotice = null }) {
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
            contentPadding = PaddingValues(
                horizontal = WaDimens.ScreenHorizontal,
                vertical = 14.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Hero Identity & Quick Actions
            item(key = "hero") {
                Surface(
                    color = WaColors.Surface,
                    shape = RoundedCornerShape(WaShapes.CardRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val avatarFile = chatRow?.resolvedAvatar.orEmpty()
                        var showAvatarFullscreen by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = avatarFile.isNotBlank()) { showAvatarFullscreen = true },
                        ) {
                            WaAvatar(
                                name = groupInfo?.name?.ifBlank { displayTitle } ?: displayTitle,
                                avatarPath = avatarFile,
                                isOnline = chatRow?.isOnline == true,
                                size = 88.dp,
                            )
                        }
                        if (showAvatarFullscreen && avatarFile.isNotBlank()) {
                            Dialog(
                                onDismissRequest = { showAvatarFullscreen = false },
                                properties = DialogProperties(usePlatformDefaultWidth = false),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black)
                                        .clickable { showAvatarFullscreen = false },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(
                                        model = File(avatarFile),
                                        contentDescription = displayTitle,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(16.dp),
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = groupInfo?.name?.ifBlank { displayTitle } ?: displayTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = WaColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isGroup && groupInfo?.iAmAdmin == true) {
                                IconButton(
                                    onClick = {
                                        groupNameDraft = groupInfo?.name.orEmpty().ifBlank { displayTitle }
                                        showEditGroupNameDialog = true
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit group name",
                                        tint = WaColors.Primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isGroup) {
                                val count = groupInfo?.participants?.size
                                if (count != null && count > 0) "Group • $count participants" else "Group conversation"
                            } else {
                                subtitlePhone
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = WaColors.TextSecondary,
                        )

                        Spacer(Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            if (!isGroup) {
                                InfoQuickActionTile(
                                    label = "Audio",
                                    icon = Icons.Rounded.Call,
                                    onClick = onPlaceVoiceCall,
                                )
                                InfoQuickActionTile(
                                    label = "Video",
                                    icon = Icons.Rounded.Videocam,
                                    onClick = onPlaceVideoCall,
                                )
                            }
                            InfoQuickActionTile(
                                label = "Search",
                                icon = Icons.Rounded.Search,
                                onClick = onOpenSearchInChat,
                            )
                            InfoQuickActionTile(
                                label = if (isMuted) "Muted" else "Mute",
                                icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                active = isMuted,
                                onClick = { showMuteSheet = true },
                            )
                        }
                    }
                }
            }

            // 2. About / Bio OR Group Description & Invite Link
            item(key = "about_or_topic") {
                Surface(
                    color = WaColors.Surface,
                    shape = RoundedCornerShape(WaShapes.CardRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isGroup) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Group description", style = MaterialTheme.typography.labelLarge, color = WaColors.Primary)
                                if (groupInfo?.iAmAdmin == true) {
                                    IconButton(
                                        onClick = {
                                            groupTopicDraft = groupInfo?.topic.orEmpty()
                                            showEditTopicDialog = true
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit description", tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(
                                text = groupInfo?.topic?.ifBlank { null } ?: "No group description set.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (groupInfo?.topic.isNullOrBlank()) WaColors.TextMuted else WaColors.TextPrimary,
                            )
                            val inv = groupInfo?.inviteLink.orEmpty()
                            if (inv.isNotBlank()) {
                                HorizontalDivider(color = WaColors.Divider)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(WaShapes.InputRadius))
                                        .clickable {
                                            clipboard.setText(AnnotatedString(inv))
                                            statusNotice = "Group invite link copied"
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Copy invite link", style = MaterialTheme.typography.titleSmall, color = WaColors.TextPrimary)
                                        Text(inv, style = MaterialTheme.typography.labelSmall, color = WaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        } else {
                            Text("About", style = MaterialTheme.typography.labelLarge, color = WaColors.Primary)
                            Text(
                                text = fetchedAbout.ifBlank { chatRow?.contactAbout.orEmpty() }.ifBlank { "No bio available locally" },
                                style = MaterialTheme.typography.bodyLarge,
                                color = WaColors.TextPrimary,
                            )
                            if (profileHistory.isNotEmpty()) {
                                HorizontalDivider(color = WaColors.Divider)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(WaShapes.InputRadius))
                                        .clickable { showHistorySheet = true }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.History, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(20.dp))
                                        Text("DP & Bio Time-Machine", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextPrimary)
                                    }
                                    Text("${profileHistory.size} events", style = MaterialTheme.typography.labelMedium, color = WaColors.Primary)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Controls (Mute, Disappearing, Starred, Group Admin Switches)
            item(key = "controls") {
                Surface(
                    color = WaColors.Surface,
                    shape = RoundedCornerShape(WaShapes.CardRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        InfoSettingRow(
                            icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Mute notifications",
                            subtitle = ChatSearchHelper.formatMuteRemainingLabel(mutedUntilSec, nowSec),
                            onClick = { showMuteSheet = true },
                        )
                        HorizontalDivider(color = WaColors.Divider)
                        InfoSettingRow(
                            icon = Icons.Rounded.Timer,
                            title = "Disappearing messages",
                            subtitle = DisappearingOption.labelForSeconds(ephemeralSec),
                            onClick = { showDisappearingSheet = true },
                        )
                        HorizontalDivider(color = WaColors.Divider)
                        InfoSettingRow(
                            icon = Icons.Rounded.Star,
                            title = "Starred messages",
                            subtitle = if (starredMessages.isEmpty()) "None" else "${starredMessages.size} starred",
                            onClick = { showStarredSheet = true },
                        )
                        HorizontalDivider(color = WaColors.Divider)
                        InfoSettingRow(
                            icon = Icons.Rounded.Folder,
                            title = "Saved files for this chat",
                            subtitle = "Filter in In-App File Manager",
                            onClick = { onOpenFileManager(cleanChatJid) },
                        )
                        HorizontalDivider(color = WaColors.Divider)
                        InfoSettingRow(
                            icon = Icons.Rounded.Share,
                            title = "Export chat (.txt)",
                            subtitle = "Generate readable message transcript & share",
                            onClick = {
                                scope.launch {
                                    onExportChat()
                                        .onSuccess { f ->
                                            MediaAttachmentHelper.shareLocalMedia(context, f, "text/plain")
                                                .onFailure { statusNotice = it.message ?: "Share failed" }
                                        }
                                        .onFailure { statusNotice = it.message ?: "Export failed" }
                                }
                            },
                        )
                        if (isGroup && groupInfo?.iAmAdmin == true) {
                            val gi = groupInfo!!
                            HorizontalDivider(color = WaColors.Divider)
                            InfoSettingRow(
                                icon = Icons.Rounded.CameraAlt,
                                title = "Change group icon",
                                subtitle = "Pick square photo (auto-converted to JPEG)",
                                onClick = {
                                    groupPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                            HorizontalDivider(color = WaColors.Divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Approve new members", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                                    Text("Admins must approve join requests", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                                }
                                Switch(
                                    checked = joinApprovalToggle,
                                    onCheckedChange = { enabled ->
                                        joinApprovalToggle = enabled
                                        scope.launch {
                                            onSetGroupJoinApproval(enabled)
                                                .onSuccess { statusNotice = if (enabled) "Join approval enabled" else "Join approval disabled" }
                                                .onFailure { statusNotice = it.message ?: "Update failed" }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = WaColors.ButtonText, checkedTrackColor = WaColors.Primary),
                                )
                            }
                            HorizontalDivider(color = WaColors.Divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Only admins can add members", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                                    Text("Restrict member additions to admins", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                                }
                                Switch(
                                    checked = memberAddAdminToggle,
                                    onCheckedChange = { adminOnly ->
                                        memberAddAdminToggle = adminOnly
                                        scope.launch {
                                            onSetGroupMemberAddAdminOnly(adminOnly)
                                                .onSuccess { statusNotice = if (adminOnly) "Admin-only add enabled" else "All members can add" }
                                                .onFailure { statusNotice = it.message ?: "Update failed" }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = WaColors.ButtonText, checkedTrackColor = WaColors.Primary),
                                )
                            }
                            HorizontalDivider(color = WaColors.Divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Admins-only messaging", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                                    Text("Only group admins can send messages", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                                }
                                Switch(
                                    checked = gi.isAnnounce,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            onSetGroupAnnounce(enabled)
                                                .onSuccess { reloadGroup() }
                                                .onFailure { statusNotice = it.message ?: "Update failed" }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = WaColors.ButtonText, checkedTrackColor = WaColors.Primary),
                                )
                            }
                            HorizontalDivider(color = WaColors.Divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Admins-only edit info", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                                    Text("Restrict subject & description edits", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                                }
                                Switch(
                                    checked = gi.isLocked,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            onSetGroupLocked(enabled)
                                                .onSuccess { reloadGroup() }
                                                .onFailure { statusNotice = it.message ?: "Update failed" }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = WaColors.ButtonText, checkedTrackColor = WaColors.Primary),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Shared Media, Links & Docs
            item(key = "shared_tabs") {
                Surface(
                    color = WaColors.Surface,
                    shape = RoundedCornerShape(WaShapes.CardRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val counts = mapOf(
                                SharedTab.MEDIA to mediaItems.size,
                                SharedTab.LINKS to linkItems.size,
                                SharedTab.DOCS to docItems.size,
                            )
                            SharedTab.entries.forEach { tab ->
                                WaFilterChip(
                                    label = "${tab.label} (${counts[tab] ?: 0})",
                                    selected = selectedSharedTab == tab,
                                    onClick = { selectedSharedTab = tab },
                                )
                            }
                        }

                        when (selectedSharedTab) {
                            SharedTab.MEDIA -> {
                                if (mediaItems.isEmpty()) {
                                    Text("No downloaded photos or videos yet.", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted)
                                } else {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        items(mediaItems.take(24), key = { "sm_${it.id}" }) { mediaMsg ->
                                            Box(
                                                modifier = Modifier
                                                    .size(84.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(WaColors.SurfaceElevated)
                                                    .clickable { viewerInitialMsg = mediaMsg },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (mediaMsg.msgType == "video") {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Video", tint = WaColors.Primary, modifier = Modifier.size(30.dp))
                                                } else {
                                                    AsyncImage(
                                                        model = File(mediaMsg.mediaPath),
                                                        contentDescription = mediaMsg.msgType,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            SharedTab.LINKS -> {
                                if (linkItems.isEmpty()) {
                                    Text("No shared links in this conversation.", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        linkItems.take(10).forEach { item ->
                                            SharedLinkRow(
                                                item = item,
                                                onClick = { runCatching { uriHandler.openUri(item.url) } },
                                            )
                                        }
                                    }
                                }
                            }

                            SharedTab.DOCS -> {
                                if (docItems.isEmpty()) {
                                    Text("No documents or voice/audio files yet.", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextMuted)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        docItems.take(12).forEach { docMsg ->
                                            val hasFile = docMsg.mediaPath.isNotBlank() && File(docMsg.mediaPath).exists()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(WaShapes.InputRadius))
                                                    .background(WaColors.SurfaceElevated)
                                                    .clickable {
                                                        if (hasFile) {
                                                            MediaAttachmentHelper.shareLocalMedia(context, File(docMsg.mediaPath), docMsg.mediaMime)
                                                                .onFailure { statusNotice = it.message ?: "Unable to open file" }
                                                        } else {
                                                            onJumpToMessage(docMsg.id)
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (docMsg.msgType == "audio") Icons.Rounded.AudioFile else Icons.Rounded.Description,
                                                    contentDescription = null,
                                                    tint = WaColors.Primary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (hasFile) File(docMsg.mediaPath).name else docMsg.body.ifBlank { docMsg.msgType },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = WaColors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = formatShortTime(docMsg.ts),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = WaColors.TextMuted,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Group Participants Section
            if (isGroup) {
                item(key = "participants_card") {
                    Surface(
                        color = WaColors.Surface,
                        shape = RoundedCornerShape(WaShapes.CardRadius),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val parts = groupInfo?.participants.orEmpty()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (parts.isNotEmpty()) "${parts.size} participants" else "Participants",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WaColors.Primary,
                                )
                                if (groupInfo?.iAmAdmin == true) {
                                    TextButton(onClick = { showAddParticipantSheet = true }) {
                                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add", color = WaColors.Primary)
                                    }
                                }
                            }

                            if (groupError != null && parts.isEmpty()) {
                                Text(groupError!!, style = MaterialTheme.typography.bodyMedium, color = WaColors.Danger)
                            } else if (parts.isEmpty() && loadingGroup) {
                                Text("Loading participants...", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                            } else {
                                parts.forEach { p ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(WaShapes.InputRadius))
                                            .clickable(enabled = !p.displayName.endsWith("(You)")) {
                                                selectedParticipant = p
                                            }
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        WaAvatar(name = p.displayName, avatarPath = "", size = 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = p.displayName,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = WaColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (p.phone.isNotBlank()) {
                                                Text(
                                                    text = p.phone,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = WaColors.TextMuted,
                                                )
                                            }
                                        }
                                        if (p.isSuperAdmin || p.isAdmin) {
                                            Surface(
                                                color = WaColors.Primary.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(WaShapes.PillRadius),
                                            ) {
                                                Text(
                                                    text = if (p.isSuperAdmin) "Owner" else "Admin",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = WaColors.Primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Danger Actions (Block Contact / Exit Group)
            item(key = "danger_zone") {
                Surface(
                    color = WaColors.Surface,
                    shape = RoundedCornerShape(WaShapes.CardRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isGroup) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clickable { showConfirmExitGroup = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, tint = WaColors.Danger)
                            Text("Exit group", style = MaterialTheme.typography.titleMedium, color = WaColors.Danger)
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clickable {
                                    if (isBlocked) {
                                        scope.launch {
                                            onToggleBlock(false)
                                                .onSuccess { statusNotice = "Contact unblocked" }
                                                .onFailure { statusNotice = it.message ?: "Unblock failed" }
                                        }
                                    } else {
                                        showConfirmBlock = true
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = if (isBlocked) WaColors.Primary else WaColors.Danger)
                            Text(
                                text = if (isBlocked) "Unblock $displayTitle" else "Block $displayTitle",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isBlocked) WaColors.Primary else WaColors.Danger,
                            )
                        }
                    }
                }
            }
        }
    }

    // Mute Sheet
    if (showMuteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMuteSheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Mute notifications", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary, modifier = Modifier.padding(8.dp))
                MuteDurationOption.entries.forEach { option ->
                    SheetActionItem(option.label) {
                        showMuteSheet = false
                        scope.launch { onMuteChatFor(option.seconds) }
                    }
                }
                if (isMuted) {
                    SheetActionItem("Unmute") {
                        showMuteSheet = false
                        scope.launch { onMuteChatFor(0L) }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Disappearing Messages Sheet
    if (showDisappearingSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDisappearingSheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Disappearing messages timer", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary, modifier = Modifier.padding(8.dp))
                DisappearingOption.entries.forEach { opt ->
                    val active = ephemeralSec == opt.seconds
                    SheetActionItem(if (active) "${opt.label} (Current)" else opt.label, highlight = active) {
                        showDisappearingSheet = false
                        scope.launch {
                            onSetDisappearingTimer(opt.seconds)
                                .onSuccess { statusNotice = "Disappearing timer set to ${opt.label}" }
                                .onFailure { statusNotice = it.message ?: "Timer update failed" }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Starred Messages Sheet
    if (showStarredSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStarredSheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Starred in this chat", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                if (starredMessages.isEmpty()) {
                    Text(
                        text = "No starred messages yet. Long-press any message bubble to star it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextMuted,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(starredMessages, key = { "star_${it.id}" }) { m ->
                            Surface(
                                color = WaColors.SurfaceElevated,
                                shape = RoundedCornerShape(WaShapes.InputRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showStarredSheet = false
                                        onJumpToMessage(m.id)
                                    },
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (m.fromMe) "You" else displayTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WaColors.Primary,
                                    )
                                    Text(
                                        text = m.originalBody.ifBlank { m.body }.ifBlank { "[${m.msgType}]" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = WaColors.TextPrimary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = formatFullDateTime(m.ts),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WaColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // DP & Bio Time-Machine Sheet
    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("DP & Bio Time-Machine", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(profileHistory, key = { "ph_${it.id}" }) { ev ->
                        Surface(
                            color = WaColors.SurfaceElevated,
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "${ev.fieldType.uppercase()} change • ${formatFullDateTime(ev.changedAt)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.Primary,
                                )
                                Text(
                                    text = if (ev.fieldType == "dp") {
                                        if (ev.newValue.isBlank()) "Profile photo removed" else "Profile photo updated"
                                    } else {
                                        ev.newValue.ifBlank { "(empty)" }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WaColors.TextPrimary,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Participant Actions Sheet (Message, Make/Dismiss Admin, Remove)
    selectedParticipant?.let { member ->
        val canManage = groupInfo?.iAmAdmin == true
        ModalBottomSheet(
            onDismissRequest = { selectedParticipant = null },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(member.displayName, style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary, modifier = Modifier.padding(8.dp))
                val targetJid = member.jid.ifBlank { member.lid }
                if (targetJid.isNotBlank()) {
                    SheetActionItem("Message ${member.displayName}") {
                        selectedParticipant = null
                        onOpenPrivateChat(targetJid)
                    }
                }
                if (canManage && targetJid.isNotBlank() && !member.isSuperAdmin) {
                    SheetActionItem(if (member.isAdmin) "Dismiss as admin" else "Make group admin") {
                        selectedParticipant = null
                        val action = if (member.isAdmin) "demote" else "promote"
                        scope.launch {
                            onUpdateGroupParticipants(listOf(targetJid), action)
                                .onSuccess { reloadGroup() }
                                .onFailure { statusNotice = it.message ?: "Action failed" }
                        }
                    }
                    SheetActionItem("Remove from group", danger = true) {
                        selectedParticipant = null
                        scope.launch {
                            onUpdateGroupParticipants(listOf(targetJid), "remove")
                                .onSuccess { reloadGroup() }
                                .onFailure { statusNotice = it.message ?: "Remove failed" }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Add Group Participant Sheet
    if (showAddParticipantSheet) {
        val existingSet = remember(groupInfo) {
            groupInfo?.participants?.flatMap { listOf(it.jid, it.lid) }?.toSet().orEmpty()
        }
        var searchContact by remember { mutableStateOf("") }
        val candidates = remember(allContacts, existingSet, searchContact) {
            val q = searchContact.trim().lowercase()
            allContacts.filter { c ->
                !c.jid.endsWith("@g.us") &&
                    !WaDisplayFormatter.isStatusBroadcast(c.jid) &&
                    c.jid !in existingSet &&
                    (q.isEmpty() || c.fullName.lowercase().contains(q) || c.pushName.lowercase().contains(q) || c.phone.contains(q))
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showAddParticipantSheet = false },
            containerColor = WaColors.GlassSheet,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Add participant", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                WaSearchBar(
                    value = searchContact,
                    onValueChange = { searchContact = it },
                    placeholder = "Search contacts",
                    shape = RoundedCornerShape(WaShapes.PillRadius),
                )
                LazyColumn(modifier = Modifier.heightIn(min = 160.dp, max = 340.dp)) {
                    items(candidates, key = { "addp_${it.jid}" }) { c ->
                        val name = WaDisplayFormatter.resolveDisplayName(c.fullName, c.jid, c.fullName, c.pushName, c.phone)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(WaShapes.InputRadius))
                                .clickable {
                                    showAddParticipantSheet = false
                                    scope.launch {
                                        onUpdateGroupParticipants(listOf(c.jid), "add")
                                            .onSuccess {
                                                statusNotice = "Added $name"
                                                reloadGroup()
                                            }
                                            .onFailure { statusNotice = it.message ?: "Add failed" }
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            WaAvatar(name = name, avatarPath = c.avatarPath, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall, color = WaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(WaDisplayFormatter.formatPhoneDisplay(c.phone.ifBlank { c.jid }), style = MaterialTheme.typography.labelSmall, color = WaColors.TextMuted)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Edit Group Subject Dialog
    if (showEditGroupNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditGroupNameDialog = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            title = { Text("Edit group name") },
            text = {
                OutlinedTextField(
                    value = groupNameDraft,
                    onValueChange = { groupNameDraft = it },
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
                    enabled = groupNameDraft.isNotBlank(),
                    onClick = {
                        val next = groupNameDraft.trim()
                        showEditGroupNameDialog = false
                        scope.launch {
                            onSetGroupName(next)
                                .onSuccess { reloadGroup() }
                                .onFailure { statusNotice = it.message ?: "Rename failed" }
                        }
                    },
                ) { Text("Save", color = WaColors.Primary) }
            },
            dismissButton = {
                TextButton(onClick = { showEditGroupNameDialog = false }) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }

    // Edit Group Description Dialog
    if (showEditTopicDialog) {
        AlertDialog(
            onDismissRequest = { showEditTopicDialog = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            title = { Text("Group description") },
            text = {
                OutlinedTextField(
                    value = groupTopicDraft,
                    onValueChange = { groupTopicDraft = it },
                    maxLines = 5,
                    placeholder = { Text("Add a group description", color = WaColors.TextMuted) },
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
                        val next = groupTopicDraft.trim()
                        val prevId = groupInfo?.topicId.orEmpty()
                        showEditTopicDialog = false
                        scope.launch {
                            onSetGroupTopic(prevId, next)
                                .onSuccess { reloadGroup() }
                                .onFailure { statusNotice = it.message ?: "Topic update failed" }
                        }
                    },
                ) { Text("Save", color = WaColors.Primary) }
            },
            dismissButton = {
                TextButton(onClick = { showEditTopicDialog = false }) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }

    if (showConfirmBlock) {
        AlertDialog(
            onDismissRequest = { showConfirmBlock = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            textContentColor = WaColors.TextSecondary,
            title = { Text("Block $displayTitle?") },
            text = { Text("Blocked contacts can no longer message or call you on WhatsApp.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmBlock = false
                        scope.launch {
                            onToggleBlock(true)
                                .onSuccess { statusNotice = "Contact blocked" }
                                .onFailure { statusNotice = it.message ?: "Block failed" }
                        }
                    },
                ) { Text("Block", color = WaColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmBlock = false }) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }

    if (showConfirmExitGroup) {
        AlertDialog(
            onDismissRequest = { showConfirmExitGroup = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            textContentColor = WaColors.TextSecondary,
            title = { Text("Exit group?") },
            text = { Text("You will leave ${groupInfo?.name?.ifBlank { displayTitle } ?: displayTitle} and stop receiving new messages here.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmExitGroup = false
                        scope.launch {
                            onLeaveGroup()
                                .onSuccess {
                                    statusNotice = "Left group"
                                    onBack()
                                }
                                .onFailure { statusNotice = it.message ?: "Exit failed" }
                        }
                    },
                ) { Text("Exit", color = WaColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmExitGroup = false }) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }

    viewerInitialMsg?.let { msg ->
        FullscreenMediaViewerDialog(
            mediaMessages = mediaItems.ifEmpty { listOf(msg) },
            initialMsgId = msg.id,
            resolveSender = { item -> if (item.fromMe) "You" else displayTitle },
            onNotice = { statusNotice = it },
            onDismiss = { viewerInitialMsg = null },
        )
    }
    }
}

@Composable
private fun InfoQuickActionTile(
    label: String,
    icon: ImageVector,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        color = if (active) WaColors.Primary.copy(alpha = 0.16f) else WaColors.SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .size(width = 72.dp, height = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) WaColors.Primary else WaColors.PrimaryLight,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WaColors.TextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InfoSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(WaShapes.InputRadius))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(21.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
        }
    }
}

@Composable
private fun SharedLinkRow(
    item: ChatLinkItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WaShapes.InputRadius))
            .background(WaColors.SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Link, contentDescription = null, tint = WaColors.Info, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.url,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = WaColors.Info,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatShortTime(item.message.ts),
                style = MaterialTheme.typography.labelSmall,
                color = WaColors.TextMuted,
            )
        }
    }
}

@Composable
internal fun SheetActionItem(
    label: String,
    highlight: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(WaShapes.InputRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                danger -> WaColors.Danger
                highlight -> WaColors.Primary
                else -> WaColors.TextPrimary
            },
        )
    }
}
