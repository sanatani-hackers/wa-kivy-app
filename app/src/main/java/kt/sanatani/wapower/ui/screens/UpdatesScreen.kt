package kt.sanatani.wapower.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.MediaAttachmentHelper
import kt.sanatani.wapower.core.StatusPosterGroup
import kt.sanatani.wapower.core.UpdatesAndProfileHelper
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.NewsletterEntity
import kt.sanatani.wapower.db.NewsletterMessageEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaLabeledInput
import kt.sanatani.wapower.ui.components.WaMarkdown
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSectionCard
import kt.sanatani.wapower.ui.components.WaTabHeader
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File

private enum class UpdatesSectionFilter(val label: String) {
    ALL("All"),
    STATUS("Status"),
    CHANNELS("Channels"),
    COMMUNITIES("Communities"),
}

private val CHANNEL_QUICK_REACTIONS = listOf("❤️", "👍", "🔥", "😂", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    selfJid: String,
    selfName: String,
    selfAvatar: String,
    statusMessages: List<MessageEntity>,
    contacts: List<ContactEntity>,
    newsletters: List<NewsletterEntity>,
    communities: List<ChatListRow>,
    observeChannelMessages: (String) -> Flow<List<NewsletterMessageEntity>>,
    observeCommunitySubGroups: (String) -> Flow<List<ChatListRow>>,
    onOpenProfileSettings: () -> Unit,
    onPostTextStatus: suspend (String, Int, Int) -> Result<String>,
    onPostMediaStatus: suspend (Uri, String, String, String) -> Result<String>,
    onDownloadStatusMedia: suspend (String) -> Result<String>,
    onSyncChannels: suspend () -> Int,
    onFetchChannelMessages: suspend (String) -> Result<Int>,
    onFollowChannel: suspend (String) -> Result<NewsletterEntity>,
    onCreateChannel: suspend (String, String) -> Result<NewsletterEntity>,
    onToggleChannelMute: suspend (String, Boolean) -> Result<Unit>,
    onUnfollowChannel: suspend (String) -> Result<Unit>,
    onReactChannelPost: suspend (String, Int, String, String) -> Result<Unit>,
    onRefreshCommunitySubGroups: suspend (String) -> Result<Int>,
    onOpenGroupChat: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sectionFilter by rememberSaveable { mutableStateOf(UpdatesSectionFilter.ALL) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var postingStatus by remember { mutableStateOf(false) }

    var showTextStatusDialog by remember { mutableStateOf(false) }
    var pendingStatusMedia by remember { mutableStateOf<StagedAttachment?>(null) }
    var viewingPosterGroup by remember { mutableStateOf<StatusPosterGroup?>(null) }
    var downloadingStatusIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showChannelActionSheet by remember { mutableStateOf(false) }
    var syncingChannels by remember { mutableStateOf(false) }
    var activeChannel by remember { mutableStateOf<NewsletterEntity?>(null) }
    var activeCommunity by remember { mutableStateOf<ChatListRow?>(null) }

    val contactsByJid = remember(contacts) { contacts.associateBy { normalizeJid(it.jid) } }
    val posterGroups = remember(statusMessages, selfJid) {
        UpdatesAndProfileHelper.groupStatusesByPoster(statusMessages, selfJid)
    }
    val myPosterGroup = remember(posterGroups) { posterGroups.firstOrNull { it.isMine } }
    val otherPosterGroups = remember(posterGroups) { posterGroups.filterNot { it.isMine } }

    fun resolvePosterName(posterJid: String, isMine: Boolean): String {
        if (isMine) return "My status"
        val ct = contactsByJid[normalizeJid(posterJid)]
        return WaDisplayFormatter.resolveDisplayName(
            rawName = "",
            jid = posterJid,
            contactFullName = ct?.fullName,
            contactPushName = ct?.pushName,
            contactPhone = ct?.phone,
        )
    }

    val statusMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val name = resolveUriDisplayName(context, uri)
            pendingStatusMedia = StagedAttachment(uri, mime, name)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background),
    ) {
        WaTabHeader(
            title = "Updates",
            subtitle = "${posterGroups.sumOf { it.items.size }} status • ${newsletters.size} channels • ${communities.size} communities",
            trailing = {
                WaProfileHeaderAction(
                    displayName = selfName,
                    avatarPath = selfAvatar,
                    onClick = onOpenProfileSettings,
                )
            },
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
        ) {
            items(UpdatesSectionFilter.entries, key = { it.name }) { item ->
                WaFilterChip(
                    label = item.label,
                    selected = sectionFilter == item,
                    onClick = { sectionFilter = item },
                )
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
                Text(note, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight, modifier = Modifier.weight(1f))
                TextButton(onClick = { statusNotice = null }) {
                    Text("OK", color = WaColors.Primary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = WaDimens.ScreenHorizontal,
                end = WaDimens.ScreenHorizontal,
                top = 6.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(WaDimens.SectionGap),
        ) {
            // 1. Status Rings + Upload + Passive Vault
            if (sectionFilter == UpdatesSectionFilter.ALL || sectionFilter == UpdatesSectionFilter.STATUS) {
                item(key = "updates_status") {
                    WaSectionCard(title = "Status & Auto-Vault") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = WaColors.Primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Ghost view active — seen receipts never sent",
                                style = MaterialTheme.typography.labelMedium,
                                color = WaColors.PrimaryLight,
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            item(key = "ring_mine") {
                                StatusRingItem(
                                    label = if (myPosterGroup != null) "My status (${myPosterGroup.items.size})" else "My status",
                                    avatarPath = selfAvatar,
                                    displayName = selfName.ifBlank { "Me" },
                                    hasRing = myPosterGroup != null,
                                    showAddBadge = myPosterGroup == null,
                                    onClick = {
                                        if (myPosterGroup != null) {
                                            viewingPosterGroup = myPosterGroup
                                        } else {
                                            showTextStatusDialog = true
                                        }
                                    },
                                )
                            }

                            items(otherPosterGroups, key = { "ring_${it.posterJid}" }) { grp ->
                                val ct = contactsByJid[normalizeJid(grp.posterJid)]
                                val name = resolvePosterName(grp.posterJid, false)
                                StatusRingItem(
                                    label = name,
                                    avatarPath = ct?.avatarPath.orEmpty(),
                                    displayName = name,
                                    hasRing = true,
                                    showAddBadge = false,
                                    onClick = { viewingPosterGroup = grp },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                        ) {
                            WaSecondaryButton(
                                text = "Text status",
                                icon = Icons.Rounded.Edit,
                                enabled = !postingStatus,
                                modifier = Modifier.weight(1f),
                                onClick = { showTextStatusDialog = true },
                            )
                            WaPrimaryButton(
                                text = "Photo / Video",
                                icon = Icons.Rounded.PhotoLibrary,
                                enabled = !postingStatus,
                                loading = postingStatus,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    statusMediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // 2. Channels (Newsletters)
            if (sectionFilter == UpdatesSectionFilter.ALL || sectionFilter == UpdatesSectionFilter.CHANNELS) {
                item(key = "updates_channels") {
                    WaSectionCard(title = "Channels") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                        ) {
                            WaSecondaryButton(
                                text = "Follow / Create",
                                icon = Icons.Rounded.Add,
                                modifier = Modifier.weight(1f),
                                onClick = { showChannelActionSheet = true },
                            )
                            WaSecondaryButton(
                                text = if (syncingChannels) "Syncing..." else "Sync",
                                icon = Icons.Rounded.Refresh,
                                loading = syncingChannels,
                                enabled = !syncingChannels,
                                iconTint = WaColors.TextSecondary,
                                onClick = {
                                    syncingChannels = true
                                    scope.launch {
                                        val count = onSyncChannels()
                                        syncingChannels = false
                                        statusNotice = "Synced $count channel(s)"
                                    }
                                },
                            )
                        }

                        if (newsletters.isEmpty()) {
                            Text(
                                text = "No channels followed yet. Paste a WhatsApp Channel link or create your own.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextMuted,
                            )
                        } else {
                            newsletters.forEachIndexed { idx, ch ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .clip(RoundedCornerShape(WaShapes.InputRadius))
                                        .clickable { activeChannel = ch }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    WaAvatar(name = ch.name, avatarPath = ch.avatarPath, size = 46.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = ch.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = WaColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (ch.verification.equals("VERIFIED", ignoreCase = true)) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Verified,
                                                    contentDescription = "Verified",
                                                    tint = WaColors.Primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${UpdatesAndProfileHelper.formatSubscriberCount(ch.subscriberCount)} followers${if (ch.role != "SUBSCRIBER") " • ${ch.role.lowercase()}" else ""}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WaColors.TextSecondary,
                                            maxLines = 1,
                                        )
                                    }
                                    if (ch.muted) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                            contentDescription = "Muted",
                                            tint = WaColors.TextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (idx < newsletters.lastIndex) {
                                    HorizontalDivider(color = WaColors.Divider, modifier = Modifier.padding(start = 58.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 3. Communities
            if (sectionFilter == UpdatesSectionFilter.ALL || sectionFilter == UpdatesSectionFilter.COMMUNITIES) {
                item(key = "updates_communities") {
                    WaSectionCard(title = "Communities", icon = Icons.Rounded.Groups) {
                        if (communities.isEmpty()) {
                            Text(
                                text = "No communities synced yet. Linked communities appear here automatically after group sync.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextMuted,
                            )
                        } else {
                            communities.forEachIndexed { idx, comm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .clip(RoundedCornerShape(WaShapes.InputRadius))
                                        .clickable { activeCommunity = comm }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    WaAvatar(name = comm.displayName, avatarPath = comm.resolvedAvatar, size = 46.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = comm.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WaColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Tap to view announcement & linked groups",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WaColors.TextSecondary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (idx < communities.lastIndex) {
                                    HorizontalDivider(color = WaColors.Divider, modifier = Modifier.padding(start = 58.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Text Status Dialog
    if (showTextStatusDialog) {
        CreateTextStatusDialog(
            busy = postingStatus,
            onDismiss = { if (!postingStatus) showTextStatusDialog = false },
            onPost = { text, bgArgb ->
                postingStatus = true
                scope.launch {
                    onPostTextStatus(text, bgArgb, 0)
                        .onSuccess {
                            statusNotice = "Text status published"
                            showTextStatusDialog = false
                        }
                        .onFailure { statusNotice = it.message ?: "Failed posting status" }
                    postingStatus = false
                }
            },
        )
    }

    // Media Status Caption Preview Dialog
    pendingStatusMedia?.let { staged ->
        MediaCaptionPreviewDialog(
            staged = staged,
            initialCaption = "",
            uploading = postingStatus,
            onDismiss = { if (!postingStatus) pendingStatusMedia = null },
            onSend = { caption, _ ->
                postingStatus = true
                scope.launch {
                    onPostMediaStatus(staged.uri, staged.mimeType, staged.fileName, caption)
                        .onSuccess {
                            statusNotice = "Status uploaded"
                            pendingStatusMedia = null
                        }
                        .onFailure { statusNotice = it.message ?: "Status upload failed" }
                    postingStatus = false
                }
            },
        )
    }

    // Fullscreen Status Story Viewer
    viewingPosterGroup?.let { grp ->
        FullscreenStatusViewerDialog(
            posterName = resolvePosterName(grp.posterJid, grp.isMine),
            posterAvatar = if (grp.isMine) selfAvatar else contactsByJid[normalizeJid(grp.posterJid)]?.avatarPath.orEmpty(),
            isMine = grp.isMine,
            statuses = grp.items,
            downloadingIds = downloadingStatusIds,
            onDownload = { msgId ->
                scope.launch {
                    downloadingStatusIds = downloadingStatusIds + msgId
                    onDownloadStatusMedia(msgId)
                        .onFailure { statusNotice = it.message ?: "Download failed" }
                    downloadingStatusIds = downloadingStatusIds - msgId
                }
            },
            onNotice = { statusNotice = it },
            onDismiss = { viewingPosterGroup = null },
        )
    }

    // Follow / Create Channel Modal Sheet
    if (showChannelActionSheet) {
        FollowOrCreateChannelSheet(
            onDismiss = { showChannelActionSheet = false },
            onFollow = { input ->
                scope.launch {
                    onFollowChannel(input)
                        .onSuccess { ch ->
                            statusNotice = "Following ${ch.name}"
                            showChannelActionSheet = false
                        }
                        .onFailure { statusNotice = it.message ?: "Follow failed" }
                }
            },
            onCreate = { name, desc ->
                scope.launch {
                    onCreateChannel(name, desc)
                        .onSuccess { ch ->
                            statusNotice = "Created channel ${ch.name}"
                            showChannelActionSheet = false
                        }
                        .onFailure { statusNotice = it.message ?: "Create failed" }
                }
            },
        )
    }

    // Channel Feed Viewer Dialog
    activeChannel?.let { channel ->
        val posts by observeChannelMessages(channel.jid).collectAsStateWithLifecycle(initialValue = emptyList())
        LaunchedEffect(channel.jid) {
            onFetchChannelMessages(channel.jid)
        }
        ChannelFeedDialog(
            channel = channel,
            posts = posts,
            onToggleMute = { mute ->
                scope.launch {
                    onToggleChannelMute(channel.jid, mute)
                        .onSuccess {
                            activeChannel = channel.copy(muted = mute)
                            statusNotice = if (mute) "Channel muted" else "Channel unmuted"
                        }
                        .onFailure { statusNotice = it.message ?: "Mute failed" }
                }
            },
            onUnfollow = {
                scope.launch {
                    onUnfollowChannel(channel.jid)
                        .onSuccess {
                            activeChannel = null
                            statusNotice = "Unfollowed ${channel.name}"
                        }
                        .onFailure { statusNotice = it.message ?: "Unfollow failed" }
                }
            },
            onReact = { serverId, emoji, msgId ->
                scope.launch {
                    onReactChannelPost(channel.jid, serverId, emoji, msgId)
                        .onSuccess { onFetchChannelMessages(channel.jid) }
                        .onFailure { statusNotice = it.message ?: "Reaction failed" }
                }
            },
            onRefresh = {
                scope.launch { onFetchChannelMessages(channel.jid) }
            },
            onDismiss = { activeChannel = null },
        )
    }

    // Community Sub-Groups Sheet
    activeCommunity?.let { comm ->
        val subGroups by observeCommunitySubGroups(comm.chat.jid).collectAsStateWithLifecycle(initialValue = emptyList())
        var refreshing by remember { mutableStateOf(false) }
        LaunchedEffect(comm.chat.jid) {
            refreshing = true
            onRefreshCommunitySubGroups(comm.chat.jid)
            refreshing = false
        }
        ModalBottomSheet(
            onDismissRequest = { activeCommunity = null },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    WaAvatar(name = comm.displayName, avatarPath = comm.resolvedAvatar, size = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(comm.displayName, style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        Text(
                            text = "${subGroups.size} linked groups",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.Primary,
                        )
                    }
                    if (refreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = WaColors.Primary)
                    }
                }

                if (subGroups.isEmpty() && !refreshing) {
                    Text(
                        text = "No linked groups cached yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextMuted,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(subGroups, key = { "subg_${it.chat.jid}" }) { sub ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(WaShapes.InputRadius))
                                    .clickable {
                                        activeCommunity = null
                                        onOpenGroupChat(sub.chat.jid)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                WaAvatar(name = sub.displayName, avatarPath = sub.resolvedAvatar, size = 40.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sub.displayName, style = MaterialTheme.typography.titleSmall, color = WaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (sub.chat.lastPreview.isNotBlank()) {
                                        Text(sub.chat.lastPreview, style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatusRingItem(
    label: String,
    avatarPath: String,
    displayName: String,
    hasRing: Boolean,
    showAddBadge: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(70.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            val ringModifier = if (hasRing) {
                Modifier
                    .size(62.dp)
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(WaColors.Primary, WaColors.PrimaryLight)),
                        shape = CircleShape,
                    )
                    .padding(3.dp)
            } else {
                Modifier
                    .size(62.dp)
                    .padding(3.dp)
            }
            Box(modifier = ringModifier, contentAlignment = Alignment.Center) {
                WaAvatar(name = displayName, avatarPath = avatarPath, size = 54.dp)
            }
            if (showAddBadge) {
                Surface(
                    color = WaColors.Primary,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(20.dp)
                        .border(2.dp, WaColors.Background, CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add status", tint = WaColors.ButtonText, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = WaColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CreateTextStatusDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onPost: (String, Int) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var bgIdx by remember { mutableIntStateOf(0) }
    val bgColorLong = UpdatesAndProfileHelper.STATUS_BG_PALETTE[bgIdx % UpdatesAndProfileHelper.STATUS_BG_PALETTE.size]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(bgColorLong))
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UpdatesAndProfileHelper.STATUS_BG_PALETTE.forEachIndexed { idx, argb ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (idx == bgIdx) 2.dp else 1.dp,
                                    color = if (idx == bgIdx) WaColors.Primary else Color.White.copy(alpha = 0.5f),
                                    shape = CircleShape,
                                )
                                .clickable { bgIdx = idx },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Type a status...", color = Color.White.copy(alpha = 0.6f), fontSize = 22.sp) },
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = Color.White, textAlign = TextAlign.Center),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    cursorColor = WaColors.Primary,
                ),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )

            Surface(
                color = WaColors.Primary,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .size(54.dp),
            ) {
                IconButton(
                    onClick = { if (text.isNotBlank()) onPost(text, bgColorLong.toInt()) },
                    enabled = !busy && text.isNotBlank(),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = WaColors.ButtonText)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Post status", tint = WaColors.ButtonText)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenStatusViewerDialog(
    posterName: String,
    posterAvatar: String,
    isMine: Boolean,
    statuses: List<MessageEntity>,
    downloadingIds: Set<String>,
    onDownload: (String) -> Unit,
    onNotice: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { statuses.size.coerceAtLeast(1) })
    val currentStatus = statuses.getOrNull(pagerState.currentPage)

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
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val item = statuses[page]
                val file = if (item.mediaPath.isNotBlank()) File(item.mediaPath) else null
                val hasFile = file != null && file.exists()

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        item.msgType == "text" -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF1A150E))
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = WaColors.TextPrimary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        item.msgType == "video" && hasFile && pagerState.currentPage == page -> {
                            val player = remember(item.mediaPath) {
                                ExoPlayer.Builder(context).build().apply {
                                    setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                                    prepare()
                                    playWhenReady = true
                                }
                            }
                            DisposableEffect(player) { onDispose { player.release() } }
                            AndroidView(
                                factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        item.msgType == "image" && hasFile -> {
                            AsyncImage(
                                model = file,
                                contentDescription = item.body,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (item.msgType == "video") Icons.Rounded.PlayArrow else Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = WaColors.Primary,
                                    modifier = Modifier.size(44.dp),
                                )
                                WaPrimaryButton(
                                    text = if (item.id in downloadingIds) "Saving..." else "Load ${item.msgType}",
                                    loading = item.id in downloadingIds,
                                    onClick = { onDownload(item.id) },
                                )
                            }
                        }
                    }
                }
            }

            // Top progress & identity bar
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    statuses.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (idx <= pagerState.currentPage) WaColors.Primary else Color.White.copy(alpha = 0.25f)),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    WaAvatar(name = posterName, avatarPath = posterAvatar, size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(posterName, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = buildString {
                                append(currentStatus?.let { formatShortTime(it.ts) }.orEmpty())
                                if (!isMine) append(" • Ghost View")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = WaColors.PrimaryLight,
                        )
                    }
                    if (currentStatus != null && currentStatus.mediaPath.isNotBlank() && File(currentStatus.mediaPath).exists()) {
                        IconButton(
                            onClick = {
                                val res = MediaAttachmentHelper.saveMediaFileToGallery(
                                    context,
                                    File(currentStatus.mediaPath),
                                    currentStatus.mediaMime,
                                )
                                onNotice(res.getOrElse { it.message ?: "Save failed" })
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Save to gallery", tint = WaColors.Primary)
                        }
                    }
                }
            }

            // Bottom caption
            if (currentStatus != null && currentStatus.msgType != "text" && currentStatus.body.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(currentStatus.body, style = MaterialTheme.typography.bodyLarge, color = Color.White, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FollowOrCreateChannelSheet(
    onDismiss: () -> Unit,
    onFollow: (String) -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var modeCreate by remember { mutableStateOf(false) }
    var inviteInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = WaColors.Surface,
        contentColor = WaColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WaFilterChip("Follow Channel", selected = !modeCreate, onClick = { modeCreate = false })
                WaFilterChip("Create Channel", selected = modeCreate, onClick = { modeCreate = true })
            }

            if (!modeCreate) {
                WaLabeledInput(
                    value = inviteInput,
                    onValueChange = { inviteInput = it },
                    label = "Invite URL, code, or @newsletter JID",
                    placeholder = "https://whatsapp.com/channel/0029Va...",
                )
                WaPrimaryButton(
                    text = "Follow Channel",
                    enabled = inviteInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onFollow(inviteInput) },
                )
            } else {
                WaLabeledInput(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = "Channel name",
                    placeholder = "Tech Updates",
                )
                WaLabeledInput(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = "Description",
                    placeholder = "Channel description (optional)",
                    singleLine = false,
                )
                WaPrimaryButton(
                    text = "Create Channel",
                    enabled = nameInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onCreate(nameInput, descInput) },
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ChannelFeedDialog(
    channel: NewsletterEntity,
    posts: List<NewsletterMessageEntity>,
    onToggleMute: (Boolean) -> Unit,
    onUnfollow: () -> Unit,
    onReact: (Int, String, String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmUnfollow by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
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
                    .background(WaColors.BackgroundSecondary)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = WaColors.TextPrimary)
                }
                WaAvatar(name = channel.name, avatarPath = channel.avatarPath, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(channel.name, style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${UpdatesAndProfileHelper.formatSubscriberCount(channel.subscriberCount)} followers",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaColors.TextSecondary,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = WaColors.Primary)
                }
                IconButton(onClick = { onToggleMute(!channel.muted) }, modifier = Modifier.size(42.dp)) {
                    Icon(
                        imageVector = if (channel.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (channel.muted) "Unmute" else "Mute",
                        tint = if (channel.muted) WaColors.Primary else WaColors.TextSecondary,
                    )
                }
                IconButton(onClick = { confirmUnfollow = true }, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Rounded.NotificationsOff, contentDescription = "Unfollow", tint = WaColors.Danger)
                }
            }

            if (posts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No posts loaded yet.", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextMuted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(posts, key = { it.id }) { post ->
                        val reactions = remember(post.reactionsJson) {
                            UpdatesAndProfileHelper.parseReactionCounts(post.reactionsJson)
                        }
                        Surface(
                            color = WaColors.Surface,
                            shape = RoundedCornerShape(WaShapes.CardRadius),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = WaMarkdown.formatRich(post.body),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = WaColors.TextPrimary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = WaColors.TextMuted, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = UpdatesAndProfileHelper.formatSubscriberCount(post.viewsCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WaColors.TextMuted,
                                        )
                                    }
                                    Text(formatShortTime(post.ts), style = MaterialTheme.typography.labelSmall, color = WaColors.TextMuted)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CHANNEL_QUICK_REACTIONS.forEach { emoji ->
                                        val count = reactions[emoji] ?: 0
                                        Surface(
                                            color = if (count > 0) WaColors.Primary.copy(alpha = 0.14f) else WaColors.SurfaceElevated,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { onReact(post.serverId.toInt(), emoji, post.id) },
                                        ) {
                                            Text(
                                                text = if (count > 0) "$emoji $count" else emoji,
                                                fontSize = 12.sp,
                                                color = WaColors.TextPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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

    if (confirmUnfollow) {
        AlertDialog(
            onDismissRequest = { confirmUnfollow = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            textContentColor = WaColors.TextSecondary,
            title = { Text("Unfollow ${channel.name}?") },
            text = { Text("This channel and its cached posts will be removed from your Updates tab.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmUnfollow = false
                        onUnfollow()
                    },
                ) { Text("Unfollow", color = WaColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnfollow = false }) {
                    Text("Cancel", color = WaColors.TextSecondary)
                }
            },
        )
    }
}

private fun resolveUriDisplayName(context: android.content.Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, null, null, null, null)
    cursor?.use {
        val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && it.moveToFirst()) {
            val name = it.getString(idx)
            if (!name.isNullOrBlank()) return name
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "status_media"
}
