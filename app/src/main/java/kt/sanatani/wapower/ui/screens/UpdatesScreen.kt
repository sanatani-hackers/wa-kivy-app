package kt.sanatani.wapower.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.MediaAttachmentHelper
import kt.sanatani.wapower.core.StatusPosterGroup
import kt.sanatani.wapower.core.UpdatesAndProfileHelper
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WaUxPolishHelper
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.NewsletterEntity
import kt.sanatani.wapower.db.NewsletterMessageEntity
import kt.sanatani.wapower.db.normalizeJid
import kt.sanatani.wapower.ui.components.LocalBottomOverlayPadding
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaGlassStyle
import kt.sanatani.wapower.ui.components.WaLabeledInput
import kt.sanatani.wapower.ui.components.WaMarkdown
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaTabHeader
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.components.waGlass
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File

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

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = searchOpen || searchQuery.isNotBlank()) {
        searchOpen = false
        searchQuery = ""
    }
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
        val cutoff = (System.currentTimeMillis() / 1000L) - 86_400L
        val liveOnly = statusMessages.filter { it.ts <= 0L || it.ts >= cutoff }
        UpdatesAndProfileHelper.groupStatusesByPoster(liveOnly, selfJid)
    }
    val myPosterGroup = remember(posterGroups) { posterGroups.firstOrNull { it.isMine } }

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

    val otherPosterGroups = remember(posterGroups, searchQuery, contactsByJid) {
        val base = posterGroups.filterNot { it.isMine }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base else base.filter { resolvePosterName(it.posterJid, false).lowercase().contains(q) }
    }
    val filteredChannels = remember(newsletters, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) newsletters else newsletters.filter { it.name.lowercase().contains(q) }
    }
    val filteredCommunities = remember(communities, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) communities else communities.filter { it.displayName.lowercase().contains(q) }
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

    val bottomClearance = LocalBottomOverlayPadding.current
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            WaTabHeader(
                title = "Updates",
                subtitle = "Zero-seen Status Vault, channels & communities",
            ) {
                IconButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search updates",
                        tint = WaColors.TextPrimary,
                    )
                }
                IconButton(
                    enabled = !syncingChannels,
                    onClick = {
                        syncingChannels = true
                        scope.launch {
                            val count = onSyncChannels()
                            syncingChannels = false
                            statusNotice = "Synced $count channel(s)"
                        }
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    if (syncingChannels) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = WaColors.Primary)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync channels", tint = WaColors.TextPrimary)
                    }
                }
                WaProfileHeaderAction(
                    displayName = selfName,
                    avatarPath = selfAvatar,
                    onClick = onOpenProfileSettings,
                )
            }

            WaAnimatedSection(visible = searchOpen) {
                WaSearchBar(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search status, channels, communities",
                    height = 44.dp,
                    shape = RoundedCornerShape(WaShapes.PillRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                )
            }

            statusNotice?.let { note ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 4.dp)
                        .waGlass(
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            style = WaGlassStyle.ELEVATED,
                            accentGlow = true,
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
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
                contentPadding = PaddingValues(bottom = bottomClearance + 132.dp),
            ) {
                // ---- Status Section Header ----
                item(key = "hdr_status") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Status", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        Box(
                            modifier = Modifier.waGlass(
                                shape = RoundedCornerShape(WaShapes.PillRadius),
                                style = WaGlassStyle.GOLD,
                                accentGlow = true,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(14.dp))
                                Text("Ghost Vault", style = MaterialTheme.typography.labelSmall, color = WaColors.PrimaryLight)
                            }
                        }
                    }
                }

                // ---- Add Status / My Status Row ----
                item(key = "my_status_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .clickable {
                                if (myPosterGroup != null) {
                                    viewingPosterGroup = myPosterGroup
                                } else {
                                    showTextStatusDialog = true
                                }
                            }
                            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            val ringModifier = if (myPosterGroup != null) {
                                Modifier
                                    .size(56.dp)
                                    .border(2.dp, Brush.linearGradient(listOf(WaColors.Primary, WaColors.PrimaryLight)), CircleShape)
                                    .padding(3.dp)
                            } else {
                                Modifier.size(56.dp).padding(2.dp)
                            }
                            Box(modifier = ringModifier, contentAlignment = Alignment.Center) {
                                WaAvatar(name = selfName.ifBlank { "Me" }, avatarPath = selfAvatar, size = 50.dp)
                            }
                            if (myPosterGroup == null) {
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (myPosterGroup != null) "My status (${myPosterGroup.items.size})" else "Add status",
                                style = MaterialTheme.typography.titleMedium,
                                color = WaColors.TextPrimary,
                            )
                            Text(
                                text = if (myPosterGroup != null) {
                                    "Updated ${formatShortTime(myPosterGroup.latestTs)} • Tap to view"
                                } else {
                                    "Disappears after 24 hours"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextSecondary,
                            )
                        }
                    }
                }

                // ---- Contact Statuses List (Flat WhatsApp Rows) ----
                if (otherPosterGroups.isNotEmpty()) {
                    item(key = "hdr_viewed_status") {
                        Text(
                            text = "Recent & vaulted updates",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.TextSecondary,
                            modifier = Modifier.padding(
                                start = WaDimens.ScreenHorizontal,
                                end = WaDimens.ScreenHorizontal,
                                top = 8.dp,
                                bottom = 4.dp,
                            ),
                        )
                    }
                    items(otherPosterGroups, key = { "st_grp_${it.posterJid}" }) { grp ->
                        val ct = contactsByJid[normalizeJid(grp.posterJid)]
                        val name = resolvePosterName(grp.posterJid, false)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 66.dp)
                                .clickable { viewingPosterGroup = grp }
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.linearGradient(listOf(WaColors.Primary, WaColors.PrimaryLight)),
                                        shape = CircleShape,
                                    )
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                WaAvatar(name = name, avatarPath = ct?.avatarPath.orEmpty(), size = 48.dp)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WaColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatShortTime(grp.latestTs)} • ${grp.items.size} update${if (grp.items.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WaColors.TextSecondary,
                                )
                            }
                        }
                    }
                }

                // ---- Channels Section (Flat) ----
                item(key = "div_channels") {
                    HorizontalDivider(color = WaColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Channels", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        TextButton(onClick = { showChannelActionSheet = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Explore / Follow", color = WaColors.Primary)
                        }
                    }
                }

                if (filteredChannels.isEmpty()) {
                    item(key = "empty_channels") {
                        Text(
                            text = "Stay updated on topics that matter to you. Tap 'Explore / Follow' to join or create a Channel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WaColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                        )
                    }
                } else {
                    items(filteredChannels, key = { "ch_${it.jid}" }) { ch ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 66.dp)
                                .clickable { activeChannel = ch }
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            WaAvatar(name = ch.name, avatarPath = ch.avatarPath, size = 50.dp)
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
                                        Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = "${UpdatesAndProfileHelper.formatSubscriberCount(ch.subscriberCount)} followers${if (ch.role != "SUBSCRIBER") " • ${ch.role.lowercase()}" else ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WaColors.TextSecondary,
                                    maxLines = 1,
                                )
                            }
                            if (ch.muted) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = "Muted", tint = WaColors.TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // ---- Communities Section (Flat) ----
                item(key = "div_communities") {
                    HorizontalDivider(color = WaColors.Divider, modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = "Communities",
                        style = MaterialTheme.typography.titleLarge,
                        color = WaColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                    )
                }

                if (filteredCommunities.isEmpty()) {
                    item(key = "empty_communities") {
                        Text(
                            text = "Communities bring members together in topic-based groups. Linked communities appear here automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WaColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                        )
                    }
                } else {
                    items(filteredCommunities, key = { "comm_${it.chat.jid}" }) { comm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 66.dp)
                                .clickable { activeCommunity = comm }
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            WaAvatar(name = comm.displayName, avatarPath = comm.resolvedAvatar, size = 50.dp)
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
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WaColors.TextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Authentic WhatsApp Dual Squircle FABs (Frosted Text pencil above Gold Camera+)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomClearance + 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallFloatingActionButton(
                onClick = { showTextStatusDialog = true },
                containerColor = Color.Transparent,
                contentColor = WaColors.TextPrimary,
                shape = RoundedCornerShape(12.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp),
                modifier = Modifier.waGlass(
                    shape = RoundedCornerShape(12.dp),
                    style = WaGlassStyle.ELEVATED,
                ),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Text status", modifier = Modifier.size(20.dp))
            }

            FloatingActionButton(
                onClick = {
                    if (!postingStatus) {
                        statusMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                },
                containerColor = WaColors.Primary,
                contentColor = WaColors.ButtonText,
                shape = RoundedCornerShape(16.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
            ) {
                if (postingStatus) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = WaColors.ButtonText)
                } else {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Photo or video status")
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
            containerColor = WaColors.GlassSheet,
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
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { statuses.size.coerceAtLeast(1) })
    val currentStatus = statuses.getOrNull(pagerState.currentPage)
    var isPaused by remember { mutableStateOf(false) }
    var progress by remember(pagerState.currentPage, currentStatus?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(pagerState.currentPage, currentStatus?.id, isPaused, currentStatus?.msgType) {
        if (currentStatus == null || currentStatus.msgType == "video") return@LaunchedEffect
        while (progress < 1f) {
            delay(50L)
            if (!isPaused) {
                progress = (progress + 0.01f).coerceAtMost(1f)
            }
        }
        if (pagerState.currentPage < pagerState.pageCount - 1) {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WaColors.Background)
                .pointerInput(pagerState.currentPage, pagerState.pageCount) {
                    detectTapGestures(
                        onPress = {
                            isPaused = true
                            tryAwaitRelease()
                            isPaused = false
                        },
                        onTap = { offset ->
                            val isLeft = offset.x < (size.width * 0.33f)
                            scope.launch {
                                if (isLeft) {
                                    if (pagerState.currentPage > 0) {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    } else {
                                        progress = 0f
                                    }
                                } else {
                                    if (pagerState.currentPage < pagerState.pageCount - 1) {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    } else {
                                        onDismiss()
                                    }
                                }
                            }
                        },
                    )
                },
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
                                    .background(WaUxPolishHelper.statusBackgroundColor(item.id + item.body))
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
                        val segFill = when {
                            idx < pagerState.currentPage -> 1f
                            idx == pagerState.currentPage -> if (currentStatus?.msgType == "video") 1f else progress.coerceIn(0.02f, 1f)
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.25f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(segFill)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(WaColors.Primary),
                            )
                        }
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
        containerColor = WaColors.GlassSheet,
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
