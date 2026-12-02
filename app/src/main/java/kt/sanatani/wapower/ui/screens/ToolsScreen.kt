package kt.sanatani.wapower.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kt.sanatani.wapower.features.AiConfig
import kt.sanatani.wapower.features.AiFormat
import kt.sanatani.wapower.features.AntiFeaturesConfig
import kt.sanatani.wapower.features.AutoReplyRule
import kt.sanatani.wapower.features.AutoResponderConfig
import kt.sanatani.wapower.features.CallGuardConfig
import kt.sanatani.wapower.features.CallGuardMode
import kt.sanatani.wapower.features.PowerToolsState
import kt.sanatani.wapower.features.ReminderItem
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaLabeledInput
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSectionCard
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.WaTabHeader
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

@OptIn(ExperimentalLayoutApi::class)

@Composable
fun ToolsScreen(
    powerState: PowerToolsState,
    antiDeleteCount: Int,
    antiViewOnceCount: Int,
    reminders: List<ReminderItem> = emptyList(),
    selfName: String = "",
    selfAvatar: String = "",
    onOpenProfileSettings: () -> Unit = {},
    onOpenFileManager: () -> Unit = {},
    onCancelReminder: (String) -> Unit = {},
    onUpdateAnti: ((AntiFeaturesConfig) -> AntiFeaturesConfig) -> Unit,
    onUpdateAi: ((AiConfig) -> AiConfig) -> Unit,
    onUpdateCallGuard: ((CallGuardConfig) -> CallGuardConfig) -> Unit,
    onUpdateResponder: ((AutoResponderConfig) -> AutoResponderConfig) -> Unit,
    onTestAi: suspend (String) -> Result<String>,
    onExportBackup: suspend (Uri) -> Result<String>,
    onImportBackup: suspend (Uri) -> Result<String>,
) {
    val scope = rememberCoroutineScope()

    var baseUrl by rememberSaveable { mutableStateOf(powerState.ai.baseUrl) }
    var apiKey by rememberSaveable { mutableStateOf(powerState.ai.apiKey) }
    var model by rememberSaveable { mutableStateOf(powerState.ai.model) }
    var persona by rememberSaveable { mutableStateOf(powerState.ai.systemPrompt) }
    var showApiKey by remember { mutableStateOf(false) }
    var aiTestBusy by remember { mutableStateOf(false) }
    var aiTestOutput by remember { mutableStateOf("") }

    var holdQuery by rememberSaveable { mutableStateOf(powerState.callGuard.holdQueryOrUrl) }
    var replyAnswer by rememberSaveable { mutableStateOf(powerState.callGuard.replyOnAnswer) }
    var replyReject by rememberSaveable { mutableStateOf(powerState.callGuard.replyOnReject) }
    var vipInput by remember { mutableStateOf("") }
    var blockInput by remember { mutableStateOf("") }

    var kwInput by remember { mutableStateOf("") }
    var repInput by remember { mutableStateOf("") }
    var backupNote by remember { mutableStateOf("") }
    var backupBusy by remember { mutableStateOf(false) }

    LaunchedEffect(powerState.ai) {
        if (baseUrl.isBlank() && powerState.ai.baseUrl.isNotBlank()) baseUrl = powerState.ai.baseUrl
        if (apiKey.isBlank() && powerState.ai.apiKey.isNotBlank()) apiKey = powerState.ai.apiKey
        if (model.isBlank() && powerState.ai.model.isNotBlank()) model = powerState.ai.model
        if (persona.isBlank() && powerState.ai.systemPrompt.isNotBlank()) persona = powerState.ai.systemPrompt
    }

    LaunchedEffect(powerState.callGuard.holdQueryOrUrl) {
        if (holdQuery.isBlank() && powerState.callGuard.holdQueryOrUrl.isNotBlank()) {
            holdQuery = powerState.callGuard.holdQueryOrUrl
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            backupBusy = true
            scope.launch {
                val res = onExportBackup(uri)
                backupBusy = false
                backupNote = res.getOrElse { "Export failed: ${it.message}" }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupBusy = true
            scope.launch {
                val res = onImportBackup(uri)
                backupBusy = false
                backupNote = res.getOrElse { "Restore failed: ${it.message}" }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background),
    ) {
        WaTabHeader(
            title = "Tools",
            subtitle = "Protection, Universal AI, Call Guard & backup",
            trailing = {
                WaProfileHeaderAction(
                    displayName = selfName,
                    avatarPath = selfAvatar,
                    onClick = onOpenProfileSettings,
                )
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(WaDimens.SectionGap),
        ) {
            // 1. Anti-Delete & Anti-ViewOnce
            item(key = "tools_anti") {
                WaSectionCard(title = "Message protection", icon = Icons.Rounded.Shield) {
                    WaSwitchRow(
                        title = "Anti-delete & edits",
                        subtitle = "Preserve deleted/edited originals inline ($antiDeleteCount caught)",
                        checked = powerState.anti.antiDeleteEnabled,
                        onCheckedChange = { v -> onUpdateAnti { it.copy(antiDeleteEnabled = v) } },
                    )
                    WaSwitchRow(
                        title = "Anti-delete alerts",
                        subtitle = "Post notification when a message is revoked",
                        checked = powerState.anti.antiDeleteNotify,
                        onCheckedChange = { v -> onUpdateAnti { it.copy(antiDeleteNotify = v) } },
                    )
                    WaSwitchRow(
                        title = "Anti-view-once",
                        subtitle = "Auto-save view-once media locally ($antiViewOnceCount unlocked)",
                        checked = powerState.anti.antiViewOnceEnabled,
                        onCheckedChange = { v -> onUpdateAnti { it.copy(antiViewOnceEnabled = v) } },
                    )
                }
            }

            // 1B. Dedicated In-App File Manager (Per-Contact & Per-Category)
            item(key = "tools_file_manager") {
                WaSectionCard(title = "In-App File Manager", icon = Icons.Rounded.Folder) {
                    Text(
                        text = "Browse all saved Photos, Videos, Voice Notes, Documents, View-Once, Status Vault & Call Recordings separately from live chats — filter by All Contacts or any specific contact.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextSecondary,
                    )
                    WaPrimaryButton(
                        text = "Open File Manager",
                        icon = Icons.Rounded.Folder,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenFileManager,
                    )
                }
            }

            // 2. Universal AI Assistant
            item(key = "tools_ai") {
                WaSectionCard(title = "Universal AI assistant (!ai)", icon = Icons.Rounded.AutoAwesome) {
                    WaSwitchRow(
                        title = "Enable AI engine",
                        subtitle = "Supports OpenAI, Anthropic, and Gemini formats",
                        checked = powerState.ai.enabled,
                        onCheckedChange = { v -> onUpdateAi { it.copy(enabled = v) } },
                    )
                    WaSwitchRow(
                        title = "Auto-reply DMs",
                        subtitle = "Reply automatically to private incoming texts",
                        checked = powerState.ai.autoReplyDms,
                        onCheckedChange = { v -> onUpdateAi { it.copy(autoReplyDms = v) } },
                    )
                    WaSwitchRow(
                        title = "Allow !ai from contacts",
                        subtitle = "Let others trigger !ai in chats",
                        checked = powerState.ai.allowFromOthers,
                        onCheckedChange = { v -> onUpdateAi { it.copy(allowFromOthers = v) } },
                    )

                Text("Provider format", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                ) {
                    AiFormat.entries.forEach { fmt ->
                        WaFilterChip(
                            label = fmt.label,
                            selected = powerState.ai.format == fmt,
                            onClick = { onUpdateAi { it.copy(format = fmt) } },
                        )
                    }
                }

                WaLabeledInput(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = "Base URL",
                    placeholder = "https://api.groq.com/openai/v1",
                )
                WaLabeledInput(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = "API key",
                    placeholder = "gsk_... / sk-ant-... / AIza...",
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailing = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showApiKey) "Hide API key" else "Show API key",
                                tint = WaColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                )
                ToolsTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = "Model",
                    placeholder = "llama-3.3-70b-versatile",
                )
                ToolsTextField(
                    value = persona,
                    onValueChange = { persona = it },
                    label = "System persona",
                    placeholder = "Concise WhatsApp assistant",
                    singleLine = false,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                ) {
                    WaPrimaryButton(
                        text = "Save AI",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onUpdateAi {
                                it.copy(
                                    baseUrl = baseUrl.trim(),
                                    apiKey = apiKey.trim(),
                                    model = model.trim(),
                                    systemPrompt = persona.ifBlank { AiConfig.DEFAULT_AI_PERSONA },
                                )
                            }
                            aiTestOutput = "AI settings saved"
                        },
                    )
                    WaSecondaryButton(
                        text = "Test AI",
                        loading = aiTestBusy,
                        enabled = !aiTestBusy,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onUpdateAi {
                                it.copy(
                                    baseUrl = baseUrl.trim(),
                                    apiKey = apiKey.trim(),
                                    model = model.trim(),
                                    systemPrompt = persona.ifBlank { AiConfig.DEFAULT_AI_PERSONA },
                                )
                            }
                            aiTestBusy = true
                            aiTestOutput = "Testing endpoint..."
                            scope.launch {
                                val res = onTestAi("Reply with one short line confirming you are online.")
                                aiTestBusy = false
                                aiTestOutput = res.getOrElse { "Error: ${it.message}" }
                            }
                        },
                    )
                }
                WaAnimatedSection(visible = aiTestOutput.isNotBlank()) {
                    Text(
                        text = aiTestOutput,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (aiTestOutput.startsWith("Error:")) WaColors.Danger else WaColors.PrimaryLight,
                    )
                }
            }
        }

        // 3. Call Guard
        item(key = "tools_call_guard") {
            WaSectionCard(title = "Call Guard & Auto-DJ", icon = Icons.Rounded.Shield) {
                Text("Incoming voice policy", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                ) {
                    CallGuardMode.entries.forEach { mode ->
                        WaFilterChip(
                            label = mode.label,
                            selected = powerState.callGuard.voiceMode == mode,
                            onClick = { onUpdateCallGuard { it.copy(voiceMode = mode) } },
                        )
                    }
                }

                Text("Incoming video policy", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                ) {
                    listOf("same" to "Same", "music" to "Music", "reject" to "Reject", "off" to "Off").forEach { (id, lbl) ->
                        WaFilterChip(
                            label = lbl,
                            selected = powerState.callGuard.videoMode == id,
                            onClick = { onUpdateCallGuard { it.copy(videoMode = id) } },
                        )
                    }
                }

                ToolsTextField(
                    value = holdQuery,
                    onValueChange = { holdQuery = it },
                    label = "Hold music / YouTube query",
                    placeholder = "lofi hip hop beats",
                )
                ToolsTextField(
                    value = replyAnswer,
                    onValueChange = { replyAnswer = it },
                    label = "Auto-reply DM on answer (optional)",
                    placeholder = "Answered with hold music",
                )
                ToolsTextField(
                    value = replyReject,
                    onValueChange = { replyReject = it },
                    label = "Auto-reply DM on reject (optional)",
                    placeholder = "Busy right now, text me",
                )
                WaSecondaryButton(
                    text = "Save Call Guard text",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdateCallGuard {
                            it.copy(
                                holdQueryOrUrl = holdQuery.trim().ifBlank { "lofi hip hop beats" },
                                replyOnAnswer = replyAnswer.trim(),
                                replyOnReject = replyReject.trim(),
                            )
                        }
                    },
                )

                HorizontalDivider(color = WaColors.Divider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WaSearchBar(
                        value = vipInput,
                        onValueChange = { vipInput = it },
                        placeholder = "Add VIP number",
                        leadingIcon = null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                    )
                    WaSecondaryButton(
                        text = "VIP",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            val clean = vipInput.filter { it.isDigit() }
                            if (clean.length >= 6) {
                                onUpdateCallGuard { it.copy(vipNumbers = (it.vipNumbers + clean).distinct()) }
                                vipInput = ""
                            }
                        },
                    )
                }
                if (powerState.callGuard.vipNumbers.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                        verticalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    ) {
                        powerState.callGuard.vipNumbers.forEach { num ->
                            WaFilterChip(
                                label = "VIP $num ×",
                                selected = true,
                                onClick = {
                                    onUpdateCallGuard { it.copy(vipNumbers = it.vipNumbers.filterNot { n -> n == num }) }
                                },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WaSearchBar(
                        value = blockInput,
                        onValueChange = { blockInput = it },
                        placeholder = "Add blocked number",
                        leadingIcon = null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                    )
                    WaSecondaryButton(
                        text = "Block",
                        icon = Icons.Rounded.Add,
                        iconTint = WaColors.Danger,
                        textColor = WaColors.Danger,
                        onClick = {
                            val clean = blockInput.filter { it.isDigit() }
                            if (clean.length >= 6) {
                                onUpdateCallGuard { it.copy(blockedNumbers = (it.blockedNumbers + clean).distinct()) }
                                blockInput = ""
                            }
                        },
                    )
                }
                if (powerState.callGuard.blockedNumbers.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                        verticalArrangement = Arrangement.spacedBy(WaDimens.CompactGap),
                    ) {
                        powerState.callGuard.blockedNumbers.forEach { num ->
                            WaFilterChip(
                                label = "Blk $num ×",
                                selected = true,
                                accentDanger = true,
                                onClick = {
                                    onUpdateCallGuard { it.copy(blockedNumbers = it.blockedNumbers.filterNot { n -> n == num }) }
                                },
                            )
                        }
                    }
                }
            }
        }

        // 4. Auto-Responder & Commands
        item(key = "tools_responder") {
            WaSectionCard(title = "Auto-responder & !commands", icon = Icons.Rounded.AutoAwesome) {
                WaSwitchRow(
                    title = "Built-in !commands",
                    subtitle = "!ping, !stats, !echo, !ai, !yt, !call, !help",
                    checked = powerState.responder.commandsEnabled,
                    onCheckedChange = { v -> onUpdateResponder { it.copy(commandsEnabled = v) } },
                )
                WaSwitchRow(
                    title = "Allow commands from contacts",
                    subtitle = "Permit others to run !ping / !stats / !help",
                    checked = powerState.responder.allowCommandsFromOthers,
                    onCheckedChange = { v -> onUpdateResponder { it.copy(allowCommandsFromOthers = v) } },
                )
                WaSwitchRow(
                    title = "Keyword auto-reply",
                    subtitle = "Match incoming messages (10s per-chat cooldown)",
                    checked = powerState.responder.autoReplyEnabled,
                    onCheckedChange = { v -> onUpdateResponder { it.copy(autoReplyEnabled = v) } },
                )

                ToolsTextField(
                    value = kwInput,
                    onValueChange = { kwInput = it },
                    label = "Keyword trigger",
                    placeholder = "price",
                )
                ToolsTextField(
                    value = repInput,
                    onValueChange = { repInput = it },
                    label = "Reply message",
                    placeholder = "Hey! Let me check and get back.",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                ) {
                    WaSecondaryButton(
                        text = "Add rule",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val k = kwInput.trim()
                            val r = repInput.trim()
                            if (k.isNotEmpty() && r.isNotEmpty()) {
                                onUpdateResponder { cur ->
                                    cur.copy(rules = cur.rules.filterNot { it.keyword.equals(k, true) } + AutoReplyRule(k, r))
                                }
                                kwInput = ""
                                repInput = ""
                            }
                        },
                    )
                    WaSecondaryButton(
                        text = "+Greetings",
                        textColor = WaColors.Primary,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val defaults = listOf(
                                AutoReplyRule("hi", "Hey! How can I help?", exact = true),
                                AutoReplyRule("hello", "Hello! I'll reply shortly.", exact = true),
                                AutoReplyRule("namaste", "Namaste! Kaise madad kar sakta hoon?", exact = true),
                                AutoReplyRule("salam", "Walaikum Assalam!", exact = true),
                            )
                            onUpdateResponder { cur ->
                                val existingKws = cur.rules.map { it.keyword.lowercase() }.toSet()
                                val merged = cur.rules + defaults.filter { it.keyword !in existingKws }
                                cur.copy(rules = merged)
                            }
                        },
                    )
                }

                for (rule in powerState.responder.rules) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WaColors.Surface, RoundedCornerShape(WaShapes.InputRadius))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.keyword, style = MaterialTheme.typography.bodyLarge, color = WaColors.Primary)
                            Text(
                                text = rule.reply,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WaColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = {
                            onUpdateResponder { cur ->
                                cur.copy(rules = cur.rules.filterNot { it.keyword == rule.keyword })
                            }
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete rule", tint = WaColors.TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 5. Session Backup & Restore
        item(key = "tools_backup") {
            WaSectionCard(title = "Session backup & restore", icon = Icons.Rounded.Backup) {
                Text(
                    text = "Exports WhatsApp keys, Room chat DB, and Tools settings to a single ZIP snapshot.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WaColors.TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                ) {
                    WaPrimaryButton(
                        text = "Export ZIP",
                        icon = Icons.Rounded.Backup,
                        enabled = !backupBusy,
                        loading = backupBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { exportLauncher.launch("wa-power-backup.zip") },
                    )
                    WaSecondaryButton(
                        text = "Restore",
                        icon = Icons.Rounded.Restore,
                        enabled = !backupBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    )
                }
                if (backupNote.isNotBlank()) {
                    Text(backupNote, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                }
            }
        }

        // 6. Active Reminders (!remind <10s|5m|1h> <task>)
        item(key = "tools_reminders") {
            WaSectionCard(title = "Scheduled reminders (!remind)", icon = Icons.Rounded.AutoAwesome) {
                if (reminders.isEmpty()) {
                    Text(
                        text = "Send '!remind 10m Check build' in any chat to schedule an alert.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextMuted,
                    )
                } else {
                    for (rem in reminders) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(WaColors.Surface, RoundedCornerShape(WaShapes.InputRadius))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rem.task, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                                Text(
                                    text = "Due ${formatShortTime(rem.triggerAtSec)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaColors.Primary,
                                )
                            }
                            IconButton(onClick = { onCancelReminder(rem.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = WaColors.TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ToolsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    singleLine: Boolean = true,
) {
    WaLabeledInput(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        singleLine = singleLine,
    )
}
