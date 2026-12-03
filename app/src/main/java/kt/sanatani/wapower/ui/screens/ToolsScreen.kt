package kt.sanatani.wapower.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.ReplyAll
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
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
import kt.sanatani.wapower.ui.components.WaFlatMenuRow
import kt.sanatani.wapower.ui.components.WaLabeledInput
import kt.sanatani.wapower.ui.components.WaPrimaryButton
import kt.sanatani.wapower.ui.components.WaProfileHeaderAction
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes

private enum class ToolsSheetKind {
    AI_CONFIG,
    CALL_GUARD,
    AUTO_RESPONDER,
    REMINDERS,
    BACKUP,
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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

    var activeSheet by remember { mutableStateOf<ToolsSheetKind?>(null) }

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
        baseUrl = powerState.ai.baseUrl
        apiKey = powerState.ai.apiKey
        model = powerState.ai.model
        persona = powerState.ai.systemPrompt
    }
    LaunchedEffect(powerState.callGuard) {
        holdQuery = powerState.callGuard.holdQueryOrUrl
        replyAnswer = powerState.callGuard.replyOnAnswer
        replyReject = powerState.callGuard.replyOnReject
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
        // WhatsApp-clean Tools Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = WaDimens.HeaderHeight)
                .padding(start = WaDimens.ScreenHorizontal, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Tools", style = MaterialTheme.typography.headlineMedium, color = WaColors.TextPrimary)
                Text(
                    text = "Vault, File Manager, AI & automation",
                    style = MaterialTheme.typography.labelMedium,
                    color = WaColors.TextSecondary,
                )
            }
            WaProfileHeaderAction(
                displayName = selfName,
                avatarPath = selfAvatar,
                onClick = onOpenProfileSettings,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            // 1. Sleek Protection Quick Toggles Strip
            item(key = "quick_shields") {
                Surface(
                    color = WaColors.Surface,
                    shape = RoundedCornerShape(WaShapes.CardRadius),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.06f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        WaSwitchRow(
                            title = "Anti-delete & edits",
                            subtitle = "Preserve deleted/edited originals ($antiDeleteCount caught)",
                            checked = powerState.anti.antiDeleteEnabled,
                            onCheckedChange = { v -> onUpdateAnti { it.copy(antiDeleteEnabled = v) } },
                        )
                        HorizontalDivider(color = WaColors.Divider, thickness = 0.5.dp)
                        WaSwitchRow(
                            title = "Anti-delete notifications",
                            subtitle = "Alert when someone revokes a message",
                            checked = powerState.anti.antiDeleteNotify,
                            onCheckedChange = { v -> onUpdateAnti { it.copy(antiDeleteNotify = v) } },
                        )
                        HorizontalDivider(color = WaColors.Divider, thickness = 0.5.dp)
                        WaSwitchRow(
                            title = "Anti-view-once vault",
                            subtitle = "Save view-once media automatically ($antiViewOnceCount unlocked)",
                            checked = powerState.anti.antiViewOnceEnabled,
                            onCheckedChange = { v -> onUpdateAnti { it.copy(antiViewOnceEnabled = v) } },
                        )
                    }
                }
            }

            item(key = "hdr_modules") {
                Text(
                    text = "Power Modules",
                    style = MaterialTheme.typography.labelLarge,
                    color = WaColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                )
            }

            // 2. Flat WhatsApp-style Power Menu Rows
            item(key = "row_file_mgr") {
                WaFlatMenuRow(
                    icon = Icons.Rounded.Folder,
                    title = "In-App File Manager",
                    subtitle = "Filter saved media, View-Once, Status & Calls by contact",
                    badgeText = "Browse",
                    onClick = onOpenFileManager,
                )
            }
            item(key = "row_ai") {
                WaFlatMenuRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Universal AI (!ai)",
                    subtitle = "${powerState.ai.format.label} • ${powerState.ai.model.ifBlank { "Configure model" }}",
                    badgeText = if (powerState.ai.enabled) "ON" else "",
                    onClick = { activeSheet = ToolsSheetKind.AI_CONFIG },
                )
            }
            item(key = "row_call_guard") {
                WaFlatMenuRow(
                    icon = Icons.Rounded.PhoneInTalk,
                    title = "Call Guard & Auto-DJ",
                    subtitle = "Policy: ${powerState.callGuard.voiceMode.label} • ${powerState.callGuard.vipNumbers.size} VIP, ${powerState.callGuard.blockedNumbers.size} blocked",
                    iconTint = WaColors.PrimaryLight,
                    onClick = { activeSheet = ToolsSheetKind.CALL_GUARD },
                )
            }
            item(key = "row_responder") {
                WaFlatMenuRow(
                    icon = Icons.Rounded.ReplyAll,
                    title = "Auto-Responder & !commands",
                    subtitle = "${powerState.responder.rules.size} keyword rule(s) • commands ${if (powerState.responder.commandsEnabled) "active" else "off"}",
                    iconTint = WaColors.Success,
                    badgeText = if (powerState.responder.autoReplyEnabled) "Auto" else "",
                    onClick = { activeSheet = ToolsSheetKind.AUTO_RESPONDER },
                )
            }
            item(key = "row_reminders") {
                WaFlatMenuRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Scheduled Reminders (!remind)",
                    subtitle = if (reminders.isEmpty()) "Send '!remind 10m task' in any chat" else "${reminders.size} pending alert(s)",
                    iconTint = WaColors.Info,
                    badgeText = if (reminders.isNotEmpty()) reminders.size.toString() else "",
                    onClick = { activeSheet = ToolsSheetKind.REMINDERS },
                )
            }
            item(key = "row_backup") {
                WaFlatMenuRow(
                    icon = Icons.Rounded.Backup,
                    title = "Session Backup & Restore",
                    subtitle = "Export/import keys, Room chat DB & preferences ZIP",
                    iconTint = WaColors.TextSecondary,
                    onClick = { activeSheet = ToolsSheetKind.BACKUP },
                )
            }
        }
    }

    // ---- Focused Bottom Sheets for Each Power Module ----
    activeSheet?.let { kind ->
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            containerColor = WaColors.Surface,
            contentColor = WaColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = WaDimens.ScreenHorizontal)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (kind) {
                    ToolsSheetKind.AI_CONFIG -> {
                        Text("Universal AI (!ai)", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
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
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AiFormat.entries.forEach { fmt ->
                                WaFilterChip(label = fmt.label, selected = powerState.ai.format == fmt, onClick = { onUpdateAi { it.copy(format = fmt) } })
                            }
                        }
                        WaLabeledInput(value = baseUrl, onValueChange = { baseUrl = it }, label = "Base URL", placeholder = "https://api.groq.com/openai/v1")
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
                        WaLabeledInput(value = model, onValueChange = { model = it }, label = "Model", placeholder = "llama-3.3-70b-versatile")
                        WaLabeledInput(value = persona, onValueChange = { persona = it }, label = "System persona", placeholder = "Concise WhatsApp assistant", singleLine = false)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap)) {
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

                    ToolsSheetKind.CALL_GUARD -> {
                        Text("Call Guard & Auto-DJ", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        Text("Incoming voice policy", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CallGuardMode.entries.forEach { mode ->
                                WaFilterChip(label = mode.label, selected = powerState.callGuard.voiceMode == mode, onClick = { onUpdateCallGuard { it.copy(voiceMode = mode) } })
                            }
                        }
                        Text("Incoming video policy", style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("same" to "Same", "music" to "Music", "reject" to "Reject", "off" to "Off").forEach { (id, lbl) ->
                                WaFilterChip(label = lbl, selected = powerState.callGuard.videoMode == id, onClick = { onUpdateCallGuard { it.copy(videoMode = id) } })
                            }
                        }
                        WaLabeledInput(value = holdQuery, onValueChange = { holdQuery = it }, label = "Hold music / YouTube query", placeholder = "lofi hip hop beats")
                        WaLabeledInput(value = replyAnswer, onValueChange = { replyAnswer = it }, label = "Auto-reply DM on answer", placeholder = "Answered with hold music")
                        WaLabeledInput(value = replyReject, onValueChange = { replyReject = it }, label = "Auto-reply DM on reject", placeholder = "Busy right now, text me")
                        WaPrimaryButton(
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                powerState.callGuard.vipNumbers.forEach { num ->
                                    WaFilterChip(
                                        label = "VIP $num ×",
                                        selected = true,
                                        onClick = { onUpdateCallGuard { it.copy(vipNumbers = it.vipNumbers.filterNot { n -> n == num }) } },
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                powerState.callGuard.blockedNumbers.forEach { num ->
                                    WaFilterChip(
                                        label = "Blk $num ×",
                                        selected = true,
                                        accentDanger = true,
                                        onClick = { onUpdateCallGuard { it.copy(blockedNumbers = it.blockedNumbers.filterNot { n -> n == num }) } },
                                    )
                                }
                            }
                        }
                    }

                    ToolsSheetKind.AUTO_RESPONDER -> {
                        Text("Auto-responder & !commands", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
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
                        WaLabeledInput(value = kwInput, onValueChange = { kwInput = it }, label = "Keyword trigger", placeholder = "price")
                        WaLabeledInput(value = repInput, onValueChange = { repInput = it }, label = "Reply text", placeholder = "Sending catalog...")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WaPrimaryButton(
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
                                        cur.copy(rules = cur.rules + defaults.filter { it.keyword !in existingKws })
                                    }
                                },
                            )
                        }
                        for (rule in powerState.responder.rules) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(WaColors.SurfaceElevated, RoundedCornerShape(WaShapes.InputRadius))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.keyword, style = MaterialTheme.typography.bodyLarge, color = WaColors.Primary)
                                    Text(rule.reply, style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    onUpdateResponder { cur -> cur.copy(rules = cur.rules.filterNot { it.keyword == rule.keyword }) }
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete rule", tint = WaColors.TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    ToolsSheetKind.REMINDERS -> {
                        Text("Scheduled reminders (!remind)", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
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
                                        .background(WaColors.SurfaceElevated, RoundedCornerShape(WaShapes.InputRadius))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rem.task, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
                                        Text("Due ${formatShortTime(rem.triggerAtSec)}", style = MaterialTheme.typography.labelMedium, color = WaColors.Primary)
                                    }
                                    IconButton(onClick = { onCancelReminder(rem.id) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = WaColors.TextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    ToolsSheetKind.BACKUP -> {
                        Text("Session backup & restore", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                        Text(
                            text = "Exports WhatsApp keys, Room chat DB, and Tools settings to a single ZIP snapshot.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WaColors.TextSecondary,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap)) {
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
            }
        }
    }
}
