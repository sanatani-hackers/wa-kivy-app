package kt.sanatani.wapower.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.WaDisplayFormatter
import kt.sanatani.wapower.core.WhatsAppCheckResult
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaAvatar
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

private enum class ContactFilter(val label: String) {
    ALL("All"),
    PEOPLE("People"),
    GROUPS("Groups"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    contacts: List<ContactEntity>,
    selfName: String = "",
    selfAvatar: String = "",
    onOpenProfileSettings: () -> Unit = {},
    onResync: () -> Unit,
    onCheckOnWhatsApp: suspend (String) -> WhatsAppCheckResult,
    onOpenChat: (String) -> Unit,
    onPlaceCall: (String, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf(ContactFilter.ALL) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var showChecker by rememberSaveable { mutableStateOf(false) }
    var checkPhone by rememberSaveable { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<WhatsAppCheckResult?>(null) }

    BackHandler(enabled = searchOpen || query.isNotBlank()) {
        searchOpen = false
        query = ""
    }

    val cleanContacts = remember(contacts) {
        contacts.filterNot { c ->
            WaDisplayFormatter.isStatusBroadcast(c.jid) ||
                WaDisplayFormatter.isNamelessRawLid(c.jid, c.fullName, c.pushName, c.phone)
        }
    }

    val filtered = remember(cleanContacts, filter, query) {
        val base = when (filter) {
            ContactFilter.ALL -> cleanContacts
            ContactFilter.PEOPLE -> cleanContacts.filter { !it.jid.endsWith("@g.us") }
            ContactFilter.GROUPS -> cleanContacts.filter { it.jid.endsWith("@g.us") }
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            base
        } else {
            base.filter { c ->
                val resolved = WaDisplayFormatter.resolveDisplayName(c.fullName, c.jid, c.fullName, c.pushName, c.phone)
                resolved.lowercase().contains(q) ||
                    c.phone.lowercase().contains(q) ||
                    c.jid.lowercase().contains(q)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            // Clean WhatsApp Contacts Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = WaDimens.HeaderHeight)
                    .padding(start = WaDimens.ScreenHorizontal, end = 6.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Contacts",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WaColors.TextPrimary,
                    )
                    Text(
                        text = "${cleanContacts.size} contacts",
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.TextSecondary,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) query = ""
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search contacts",
                            tint = WaColors.TextPrimary,
                        )
                    }
                    IconButton(onClick = onResync, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Resync contacts", tint = WaColors.TextPrimary)
                    }
                    WaProfileHeaderAction(
                        displayName = selfName,
                        avatarPath = selfAvatar,
                        onClick = onOpenProfileSettings,
                    )
                }
            }

            WaAnimatedSection(visible = searchOpen) {
                WaSearchBar(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search name or number",
                    height = 44.dp,
                    shape = RoundedCornerShape(WaShapes.PillRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 4.dp),
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
            ) {
                items(ContactFilter.entries, key = { it.name }) { item ->
                    WaFilterChip(
                        label = item.label,
                        selected = filter == item,
                        onClick = { filter = item },
                    )
                }
            }

            // Clean WhatsApp quick action row: Verify / New WhatsApp number
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable { showChecker = true }
                    .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    color = WaColors.Primary,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PersonSearch, contentDescription = null, tint = WaColors.ButtonText, modifier = Modifier.size(21.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Check or message new number", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                    Text("Verify WhatsApp registration without saving", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (query.isNotBlank()) "No matching contacts" else "Tap refresh icon to sync contacts",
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
                        items = filtered,
                        key = { it.jid },
                        contentType = { "contact_row" },
                    ) { contact ->
                        val title = remember(contact.fullName, contact.pushName, contact.phone, contact.jid) {
                            WaDisplayFormatter.resolveDisplayName(
                                rawName = contact.fullName,
                                jid = contact.jid,
                                contactFullName = contact.fullName,
                                contactPushName = contact.pushName,
                                contactPhone = contact.phone,
                            )
                        }
                        val subtitle = remember(contact.about, contact.phone, contact.jid) {
                            contact.about.ifBlank {
                                if (contact.jid.endsWith("@g.us")) {
                                    "Group"
                                } else {
                                    WaDisplayFormatter.formatPhoneDisplay(contact.phone.ifBlank { contact.jid })
                                }
                            }
                        }
                        val isGroup = contact.jid.endsWith("@g.us")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp)
                                .clickable { onOpenChat(contact.jid) }
                                .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            WaAvatar(
                                name = title,
                                avatarPath = contact.avatarPath,
                                isOnline = contact.isOnline,
                                size = 48.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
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
                            if (!isGroup) {
                                IconButton(
                                    onClick = { onPlaceCall(contact.jid, false) },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Call,
                                        contentDescription = "Voice call",
                                        tint = WaColors.TextMuted,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showChecker = true },
            containerColor = WaColors.Primary,
            contentColor = WaColors.ButtonText,
            shape = RoundedCornerShape(16.dp),
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(56.dp),
        ) {
            Icon(Icons.Rounded.PersonSearch, contentDescription = "Verify or message number", modifier = Modifier.size(24.dp))
        }
    }

    if (showChecker) {
        ModalBottomSheet(
            onDismissRequest = { showChecker = false },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WaDimens.ScreenHorizontal)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Check or message new number", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WaSearchBar(
                        value = checkPhone,
                        onValueChange = { checkPhone = it },
                        placeholder = "919876543210",
                        leadingIcon = null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                    )
                    WaPrimaryButton(
                        text = "Check",
                        loading = checking,
                        onClick = {
                            scope.launch {
                                checking = true
                                checkResult = onCheckOnWhatsApp(checkPhone)
                                checking = false
                            }
                        },
                    )
                }
                checkResult?.let { res ->
                    HorizontalDivider(color = WaColors.Divider)
                    if (!res.ok) {
                        Text(res.error, style = MaterialTheme.typography.bodyMedium, color = WaColors.Danger)
                    } else if (res.registered && res.jid.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = WaDisplayFormatter.formatPhoneDisplay(res.jid),
                                style = MaterialTheme.typography.titleMedium,
                                color = WaColors.Primary,
                                modifier = Modifier.weight(1f),
                            )
                            Row {
                                IconButton(onClick = { showChecker = false; onOpenChat(res.jid) }) {
                                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Chat", tint = WaColors.Primary)
                                }
                                IconButton(onClick = { showChecker = false; onPlaceCall(res.jid, false) }) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Voice call", tint = WaColors.TextSecondary)
                                }
                                IconButton(onClick = { showChecker = false; onPlaceCall(res.jid, true) }) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = WaColors.TextSecondary)
                                }
                            }
                        }
                    } else {
                        Text("Number is not on WhatsApp", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                    }
                }
            }
        }
    }
}
