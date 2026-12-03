package kt.sanatani.wapower.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WaUxPolishHelper
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.ScheduledMessageEntity
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.formatFullDateTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File

private val PRIMARY_REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")
private val EXTRA_REACTIONS = listOf("🔥", "🎉", "💯", "👀", "🤝", "🥳", "⚡", "✨")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MessageActionsSheet(
    msg: MessageEntity,
    isPinned: Boolean = false,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onToggleStar: () -> Unit,
    onPinDuration: (Int) -> Unit = {},
    onForward: () -> Unit,
    onEnterMultiSelect: () -> Unit,
    onEdit: () -> Unit,
    onInspectProtocol: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    var showMoreEmojis by remember { mutableStateOf(false) }
    var showPinOptions by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = WaColors.GlassSheet,
        contentColor = WaColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PRIMARY_REACTIONS.forEach { emoji ->
                    Surface(
                        color = WaColors.SurfaceElevated,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onReact(emoji) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
                Surface(
                    color = WaColors.SurfaceElevated,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { showMoreEmojis = !showMoreEmojis },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "More reactions",
                            tint = WaColors.Primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            WaAnimatedSection(visible = showMoreEmojis) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EXTRA_REACTIONS.forEach { emoji ->
                        Surface(
                            color = WaColors.SurfaceElevated,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { onReact(emoji) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = WaColors.Divider)

            SheetActionItem("Reply", Icons.AutoMirrored.Rounded.Reply, onClick = onReply)
            SheetActionItem("Copy text", Icons.Rounded.ContentCopy, onClick = onCopy)
            SheetActionItem(
                label = if (msg.isStarred) "Unstar message" else "Star message",
                icon = if (msg.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                tint = if (msg.isStarred) WaColors.Primary else WaColors.TextSecondary,
                onClick = onToggleStar,
            )
            SheetActionItem(
                label = if (isPinned) "Unpin message" else "Pin message",
                icon = Icons.Rounded.PushPin,
                tint = if (isPinned) WaColors.Primary else WaColors.TextSecondary,
                onClick = {
                    if (isPinned) onPinDuration(0) else showPinOptions = !showPinOptions
                },
            )
            WaAnimatedSection(visible = showPinOptions && !isPinned) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "24h" to 86_400,
                        "7d" to 604_800,
                        "30d" to 2_592_000,
                    ).forEach { (label, sec) ->
                        WaFilterChip(
                            label = label,
                            selected = false,
                            onClick = { onPinDuration(sec) },
                        )
                    }
                }
            }
            SheetActionItem("Forward", Icons.AutoMirrored.Rounded.Forward, onClick = onForward)
            SheetActionItem("Select multiple", Icons.Rounded.SelectAll, onClick = onEnterMultiSelect)
            if (msg.fromMe && msg.msgType == "text" && !msg.isDeleted && WaUxPolishHelper.canEditWithinWindow(msg.ts)) {
                SheetActionItem("Edit message", Icons.Rounded.Edit, onClick = onEdit)
            }
            SheetActionItem("Protocol info", Icons.Rounded.Info, onClick = onInspectProtocol)
            SheetActionItem(
                label = "Delete",
                icon = Icons.Rounded.DeleteOutline,
                tint = WaColors.Danger,
                textColor = WaColors.Danger,
                onClick = onRequestDelete,
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SheetActionItem(
    label: String,
    icon: ImageVector,
    tint: Color = WaColors.TextSecondary,
    textColor: Color = WaColors.TextPrimary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
        )
    }
}

@Composable
internal fun DeleteMessagesDialog(
    canDeleteForEveryone: Boolean,
    count: Int,
    onDismiss: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WaColors.SurfaceElevated,
        titleContentColor = WaColors.TextPrimary,
        textContentColor = WaColors.TextSecondary,
        title = {
            Text(if (count == 1) "Delete message?" else "Delete $count messages?")
        },
        text = {
            Text(
                if (canDeleteForEveryone) {
                    "Remove locally for yourself, or revoke for everyone in this chat."
                } else {
                    "Delete selected message${if (count == 1) "" else "s"} from local device history?"
                }
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (canDeleteForEveryone) {
                    TextButton(onClick = onDeleteForEveryone) {
                        Text("Delete for everyone", color = WaColors.Danger)
                    }
                }
                TextButton(onClick = onDeleteForMe) {
                    Text("Delete for me", color = WaColors.Primary)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = WaColors.TextSecondary)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CapturedHistorySheet(
    msg: MessageEntity,
    onDismiss: () -> Unit,
    onCopyText: (String) -> Unit,
    onOpenSavedMedia: () -> Unit,
) {
    val label = when {
        msg.isDeleted -> "Captured Deleted Message"
        msg.isEdited -> "Captured Edit History"
        msg.isViewOnce -> "Captured View-Once Media"
        else -> "Captured Message"
    }
    val hasSavedFile = msg.mediaPath.isNotBlank() && File(msg.mediaPath).exists()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = WaColors.GlassSheet,
        contentColor = WaColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = WaColors.Primary)
            Text(
                text = "Captured at ${formatFullDateTime(msg.ts)}",
                style = MaterialTheme.typography.labelMedium,
                color = WaColors.TextSecondary,
            )

            val original = msg.originalBody.ifBlank { msg.body }
            if (original.isNotBlank()) {
                Surface(
                    color = WaColors.SurfaceElevated,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (msg.isEdited) "ORIGINAL MESSAGE" else "CAPTURED BODY",
                            style = MaterialTheme.typography.labelSmall,
                            color = WaColors.TextMuted,
                        )
                        Text(original, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                    }
                }
            }

            if (msg.isEdited && msg.body.isNotBlank() && msg.body != original) {
                Surface(
                    color = WaColors.OutgoingBubble,
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("CURRENT EDITED TEXT", style = MaterialTheme.typography.labelSmall, color = WaColors.Primary)
                        Text(msg.body, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (original.isNotBlank()) {
                    WaPrimaryButton(
                        text = "Copy original",
                        onClick = { onCopyText(original) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (hasSavedFile) {
                    WaPrimaryButton(
                        text = "Open media",
                        onClick = onOpenSavedMedia,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProtocolInspectorSheet(
    msg: MessageEntity,
    senderDisplayName: String,
    onCopyId: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val platform = msg.senderPlatform.ifBlank { WaDisplayFormatter.inferSenderPlatform(msg.id) }
    val flags = buildList {
        if (msg.fromMe) add("Outgoing") else add("Incoming")
        if (msg.isStarred) add("Starred")
        if (msg.isForwarded) add("Forwarded")
        if (msg.isEdited) add("Edited")
        if (msg.isDeleted) add("Revoked (Captured)")
        if (msg.isViewOnce) add("View-Once")
    }.joinToString(" • ")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = WaColors.GlassSheet,
        contentColor = WaColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Protocol Info Inspector", style = MaterialTheme.typography.titleMedium, color = WaColors.Primary)
                IconButton(onClick = { onCopyId(msg.id) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ID", tint = WaColors.TextSecondary)
                }
            }

            Surface(
                color = WaColors.SurfaceElevated,
                shape = RoundedCornerShape(WaShapes.CardRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InspectorRow("Message ID", msg.id, monospace = true)
                    InspectorRow("Chat JID", msg.chatId, monospace = true)
                    InspectorRow("Sender", "$senderDisplayName (${msg.senderId.ifBlank { "Me" }})")
                    InspectorRow("Inferred Platform", platform)
                    InspectorRow("Status", msg.receiptStatus.uppercase())
                    InspectorRow("Sent At", formatFullDateTime(msg.ts))
                    if (msg.deliveredTs > 0L) {
                        InspectorRow("Delivered At", formatFullDateTime(msg.deliveredTs))
                    }
                    if (msg.readTs > 0L) {
                        InspectorRow("Read / Played At", formatFullDateTime(msg.readTs))
                    }
                    InspectorRow("Flags", flags.ifBlank { "Standard" })
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun InspectorRow(
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = WaColors.TextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif,
            ),
            color = WaColors.TextPrimary,
        )
    }
}

private data class ForwardTargetItem(
    val jid: String,
    val title: String,
    val avatarPath: String,
    val subtitle: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ForwardPickerSheet(
    allChats: List<ChatListRow>,
    contacts: List<ContactEntity>,
    messageCount: Int,
    onDismiss: () -> Unit,
    onConfirmForward: (targetJids: List<String>, hideForwardedTag: Boolean) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedTargets by remember { mutableStateOf<Set<String>>(emptySet()) }
    var hideForwardedTag by remember { mutableStateOf(false) }

    val targets = remember(allChats, contacts, query) {
        val seen = linkedMapOf<String, ForwardTargetItem>()
        for (row in allChats) {
            if (!WaDisplayFormatter.isStatusBroadcast(row.chat.jid)) {
                seen[row.chat.jid] = ForwardTargetItem(
                    jid = row.chat.jid,
                    title = row.displayName,
                    avatarPath = row.resolvedAvatar,
                    subtitle = if (row.chat.isGroup) "Group" else WaDisplayFormatter.formatPhoneDisplay(row.chat.jid),
                )
            }
        }
        for (c in contacts) {
            if (c.jid !in seen && !WaDisplayFormatter.isStatusBroadcast(c.jid)) {
                seen[c.jid] = ForwardTargetItem(
                    jid = c.jid,
                    title = WaDisplayFormatter.resolveDisplayName(c.fullName, c.jid, c.fullName, c.pushName, c.phone),
                    avatarPath = c.avatarPath,
                    subtitle = WaDisplayFormatter.formatPhoneDisplay(c.phone.ifBlank { c.jid }),
                )
            }
        }
        val q = query.trim().lowercase()
        seen.values.filter {
            q.isEmpty() || it.title.lowercase().contains(q) || it.jid.lowercase().contains(q)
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
            Text(
                text = "Forward $messageCount message${if (messageCount == 1) "" else "s"}",
                style = MaterialTheme.typography.titleMedium,
                color = WaColors.TextPrimary,
            )

            WaSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search chats or contacts",
                shape = RoundedCornerShape(WaShapes.PillRadius),
            )

            Surface(
                color = WaColors.SurfaceElevated,
                shape = RoundedCornerShape(WaShapes.InputRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Hide \"Forwarded\" tag",
                            style = MaterialTheme.typography.titleSmall,
                            color = WaColors.Primary,
                        )
                        Text(
                            text = "Send cleanly as an original message without forwarding badge",
                            style = MaterialTheme.typography.labelMedium,
                            color = WaColors.TextSecondary,
                        )
                    }
                    Switch(
                        checked = hideForwardedTag,
                        onCheckedChange = { hideForwardedTag = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = WaColors.ButtonText,
                            checkedTrackColor = WaColors.Primary,
                            uncheckedTrackColor = WaColors.InputBackground,
                        ),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 300.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(targets, key = { it.jid }) { item ->
                    val checked = item.jid in selectedTargets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .background(
                                if (checked) WaColors.OutgoingBubble else Color.Transparent,
                                RoundedCornerShape(WaShapes.InputRadius),
                            )
                            .clickable {
                                selectedTargets = if (checked) selectedTargets - item.jid else selectedTargets + item.jid
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WaAvatar(name = item.title, avatarPath = item.avatarPath, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = WaColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = WaColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (checked) {
                            Surface(color = WaColors.Primary, shape = CircleShape, modifier = Modifier.size(24.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = WaColors.ButtonText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            WaPrimaryButton(
                text = if (selectedTargets.isEmpty()) "Select chat to forward" else "Forward (${selectedTargets.size})",
                enabled = selectedTargets.isNotEmpty(),
                onClick = { onConfirmForward(selectedTargets.toList(), hideForwardedTag) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChatStealthAndScheduleSheet(
    initialDraft: String,
    blueTickAfterReply: Boolean,
    chatGhostReadAlways: Boolean,
    scheduledItems: List<ScheduledMessageEntity>,
    onToggleBlueTickAfterReply: (Boolean) -> Unit,
    onToggleChatGhostAlways: (Boolean) -> Unit,
    onScheduleSend: (body: String, sendAtSec: Long) -> Unit,
    onCancelScheduled: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var schedText by remember(initialDraft) { mutableStateOf(initialDraft) }
    var delayMinutes by remember { mutableStateOf(15) }
    var customMinText by remember { mutableStateOf("") }
    val pendingItems = remember(scheduledItems) { scheduledItems.filter { it.status == "pending" } }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(20.dp))
                Text("Per-Chat Stealth & Schedule", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
            }

            Surface(
                color = WaColors.SurfaceElevated,
                shape = RoundedCornerShape(WaShapes.CardRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WaSwitchRow(
                        title = "Blue ticks only after reply",
                        subtitle = "Keep unread until you send a message in this chat",
                        checked = blueTickAfterReply,
                        onCheckedChange = onToggleBlueTickAfterReply,
                    )
                    HorizontalDivider(color = WaColors.Divider)
                    WaSwitchRow(
                        title = "Always hide blue ticks here",
                        subtitle = "Never send automatic read receipts for this chat",
                        checked = chatGhostReadAlways,
                        onCheckedChange = onToggleChatGhostAlways,
                    )
                }
            }

            Surface(
                color = WaColors.SurfaceElevated,
                shape = RoundedCornerShape(WaShapes.CardRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                        Text("Silent Scheduled Message", style = MaterialTheme.typography.titleSmall, color = WaColors.TextPrimary)
                    }
                    OutlinedTextField(
                        value = schedText,
                        onValueChange = { schedText = it },
                        placeholder = { Text("Message to send silently later...", color = WaColors.TextMuted) },
                        maxLines = 3,
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = WaColors.InputBackground,
                            unfocusedContainerColor = WaColors.InputBackground,
                            focusedBorderColor = WaColors.Primary,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = WaColors.TextPrimary,
                            unfocusedTextColor = WaColors.TextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(5 to "+5m", 15 to "+15m", 60 to "+1h", 180 to "+3h", 720 to "+12h").forEach { (mins, label) ->
                            WaFilterChip(
                                label = label,
                                selected = customMinText.isBlank() && delayMinutes == mins,
                                onClick = {
                                    customMinText = ""
                                    delayMinutes = mins
                                },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = customMinText,
                            onValueChange = { s -> customMinText = s.filter { it.isDigit() }.take(4) },
                            placeholder = { Text("Custom min", color = WaColors.TextMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = WaColors.InputBackground,
                                unfocusedContainerColor = WaColors.InputBackground,
                                focusedBorderColor = WaColors.Primary,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = WaColors.TextPrimary,
                                unfocusedTextColor = WaColors.TextPrimary,
                            ),
                            modifier = Modifier.weight(0.45f),
                        )
                        val effectiveMinutes = customMinText.toIntOrNull()?.coerceAtLeast(1) ?: delayMinutes
                        WaPrimaryButton(
                            text = "Schedule (${effectiveMinutes}m)",
                            enabled = schedText.trim().isNotEmpty(),
                            onClick = {
                                val sendAt = (System.currentTimeMillis() / 1000L) + (effectiveMinutes * 60L)
                                onScheduleSend(schedText.trim(), sendAt)
                                schedText = ""
                                customMinText = ""
                            },
                            modifier = Modifier.weight(0.55f),
                        )
                    }
                }
            }

            if (pendingItems.isNotEmpty()) {
                Text(
                    text = "Pending (${pendingItems.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = WaColors.TextSecondary,
                )
                pendingItems.take(5).forEach { item ->
                    Surface(
                        color = WaColors.BackgroundSecondary,
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WaColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Sends at ${formatFullDateTime(item.sendAtSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WaColors.Primary,
                                )
                            }
                            IconButton(onClick = { onCancelScheduled(item.id) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = WaColors.Danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
