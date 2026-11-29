package kt.sanatani.wapower.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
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
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaShapes

@Composable
fun ToolsScreen(
    powerState: PowerToolsState,
    antiDeleteCount: Int,
    antiViewOnceCount: Int,
    reminders: List<ReminderItem> = emptyList(),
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "tools_hdr") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Tools",
                    style = MaterialTheme.typography.headlineMedium,
                    color = WaColors.TextPrimary,
                )
                Text(
                    text = "Built-in protection, universal AI, Call Guard & backup",
                    style = MaterialTheme.typography.labelMedium,
                    color = WaColors.TextSecondary,
                )
            }
        }

        // 1. Anti-Delete & Anti-ViewOnce
        item(key = "tools_anti") {
            ToolsCard(title = "Message protection", icon = Icons.Rounded.Shield) {
                ToolSwitchRow(
                    title = "Anti-delete & edits",
                    subtitle = "Preserve deleted/edited originals inline ($antiDeleteCount caught)",
                    checked = powerState.anti.antiDeleteEnabled,
                    onCheckedChange = { v -> onUpdateAnti { it.copy(antiDeleteEnabled = v) } },
                )
                ToolSwitchRow(
                    title = "Anti-delete alerts",
                    subtitle = "Post notification when a message is revoked",
                    checked = powerState.anti.antiDeleteNotify,
                    onCheckedChange = { v -> onUpdateAnti { it.copy(antiDeleteNotify = v) } },
                )
                ToolSwitchRow(
                    title = "Anti-view-once",
                    subtitle = "Auto-save view-once media locally ($antiViewOnceCount unlocked)",
                    checked = powerState.anti.antiViewOnceEnabled,
                    onCheckedChange = { v -> onUpdateAnti { it.copy(antiViewOnceEnabled = v) } },
                )
            }
        }

        // 2. Universal AI Assistant
        item(key = "tools_ai") {
            ToolsCard(title = "Universal AI assistant (!ai)", icon = Icons.Rounded.AutoAwesome) {
                ToolSwitchRow(
                    title = "Enable AI engine",
                    subtitle = "Supports OpenAI, Anthropic, and Gemini formats",
                    checked = powerState.ai.enabled,
                    onCheckedChange = { v -> onUpdateAi { it.copy(enabled = v) } },
                )
                ToolSwitchRow(
                    title = "Auto-reply DMs",
                    subtitle = "Reply automatically to private incoming texts",
                    checked = powerState.ai.autoReplyDms,
                    onCheckedChange = { v -> onUpdateAi { it.copy(autoReplyDms = v) } },
                )
                ToolSwitchRow(
                    title = "Allow !ai from contacts",
                    subtitle = "Let others trigger !ai in chats",
                    checked = powerState.ai.allowFromOthers,
                    onCheckedChange = { v -> onUpdateAi { it.copy(allowFromOthers = v) } },
                )

                Text("Provider format", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiFormat.entries, key = { "fmt_${it.name}" }) { fmt ->
                        FilterChip(
                            selected = powerState.ai.format == fmt,
                            onClick = { onUpdateAi { it.copy(format = fmt) } },
                            label = { Text(fmt.label) },
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaColors.SurfaceElevated,
                                selectedLabelColor = WaColors.Primary,
                                containerColor = WaColors.Surface,
                                labelColor = WaColors.TextSecondary,
                            ),
                        )
                    }
                }

                ToolsTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = "Base URL",
                    placeholder = "https://api.groq.com/openai/v1",
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("API key", color = WaColors.TextSecondary) },
                    placeholder = { Text("gsk_... / sk-ant-... / AIza...", color = WaColors.TextMuted) },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = WaColors.TextSecondary,
                            )
                        }
                    },
                    shape = RoundedCornerShape(WaShapes.InputRadius),
                    colors = toolsInputColors(),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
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
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WaColors.ButtonBackground,
                            contentColor = WaColors.ButtonText,
                        ),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Text("Save AI", fontWeight = FontWeight.Medium)
                    }
                    OutlinedButton(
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
                        enabled = !aiTestBusy,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        if (aiTestBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = WaColors.Primary)
                        } else {
                            Text("Test AI", color = WaColors.TextPrimary)
                        }
                    }
                }
                if (aiTestOutput.isNotBlank()) {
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
            ToolsCard(title = "Call Guard & Auto-DJ", icon = Icons.Rounded.Shield) {
                Text("Incoming voice policy", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CallGuardMode.entries, key = { "cgv_${it.name}" }) { mode ->
                        FilterChip(
                            selected = powerState.callGuard.voiceMode == mode,
                            onClick = { onUpdateCallGuard { it.copy(voiceMode = mode) } },
                            label = { Text(mode.label) },
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaColors.SurfaceElevated,
                                selectedLabelColor = WaColors.Primary,
                                containerColor = WaColors.Surface,
                                labelColor = WaColors.TextSecondary,
                            ),
                        )
                    }
                }

                Text("Incoming video policy", style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("same" to "Same", "music" to "Music", "reject" to "Reject", "off" to "Off"), key = { "cgvid_${it.first}" }) { (id, lbl) ->
                        FilterChip(
                            selected = powerState.callGuard.videoMode == id,
                            onClick = { onUpdateCallGuard { it.copy(videoMode = id) } },
                            label = { Text(lbl) },
                            shape = RoundedCornerShape(WaShapes.InputRadius),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaColors.SurfaceElevated,
                                selectedLabelColor = WaColors.Primary,
                                containerColor = WaColors.Surface,
                                labelColor = WaColors.TextSecondary,
                            ),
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
                OutlinedButton(
                    onClick = {
                        onUpdateCallGuard {
                            it.copy(
                                holdQueryOrUrl = holdQuery.trim().ifBlank { "lofi hip hop beats" },
                                replyOnAnswer = replyAnswer.trim(),
                                replyOnReject = replyReject.trim(),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                    shape = RoundedCornerShape(WaShapes.ButtonRadius),
                ) {
                    Text("Save Call Guard text", color = WaColors.TextPrimary)
                }

                HorizontalDivider(color = WaColors.Divider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = vipInput,
                        onValueChange = { vipInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Add VIP number", color = WaColors.TextMuted) },
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                        colors = toolsInputColors(),
                    )
                    IconButton(onClick = {
                        val clean = vipInput.filter { it.isDigit() }
                        if (clean.length >= 6) {
                            onUpdateCallGuard { it.copy(vipNumbers = (it.vipNumbers + clean).distinct()) }
                            vipInput = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add VIP", tint = WaColors.Primary)
                    }
                }
                if (powerState.callGuard.vipNumbers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(powerState.callGuard.vipNumbers, key = { "vip_$it" }) { num ->
                            FilterChip(
                                selected = true,
                                onClick = {
                                    onUpdateCallGuard { it.copy(vipNumbers = it.vipNumbers.filterNot { n -> n == num }) }
                                },
                                label = { Text("VIP $num ×") },
                                shape = RoundedCornerShape(WaShapes.InputRadius),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WaColors.SurfaceElevated,
                                    selectedLabelColor = WaColors.PrimaryLight,
                                ),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = blockInput,
                        onValueChange = { blockInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Add blocked number", color = WaColors.TextMuted) },
                        shape = RoundedCornerShape(WaShapes.InputRadius),
                        colors = toolsInputColors(),
                    )
                    IconButton(onClick = {
                        val clean = blockInput.filter { it.isDigit() }
                        if (clean.length >= 6) {
                            onUpdateCallGuard { it.copy(blockedNumbers = (it.blockedNumbers + clean).distinct()) }
                            blockInput = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Blocked", tint = WaColors.Danger)
                    }
                }
                if (powerState.callGuard.blockedNumbers.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(powerState.callGuard.blockedNumbers, key = { "blk_$it" }) { num ->
                            FilterChip(
                                selected = true,
                                onClick = {
                                    onUpdateCallGuard { it.copy(blockedNumbers = it.blockedNumbers.filterNot { n -> n == num }) }
                                },
                                label = { Text("Blk $num ×") },
                                shape = RoundedCornerShape(WaShapes.InputRadius),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WaColors.SurfaceElevated,
                                    selectedLabelColor = WaColors.Danger,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // 4. Auto-Responder & Commands
        item(key = "tools_responder") {
            ToolsCard(title = "Auto-responder & !commands", icon = Icons.Rounded.AutoAwesome) {
                ToolSwitchRow(
                    title = "Built-in !commands",
                    subtitle = "!ping, !stats, !echo, !ai, !yt, !call, !help",
                    checked = powerState.responder.commandsEnabled,
                    onCheckedChange = { v -> onUpdateResponder { it.copy(commandsEnabled = v) } },
                )
                ToolSwitchRow(
                    title = "Allow commands from contacts",
                    subtitle = "Permit others to run !ping / !stats / !help",
                    checked = powerState.responder.allowCommandsFromOthers,
                    onCheckedChange = { v -> onUpdateResponder { it.copy(allowCommandsFromOthers = v) } },
                )
                ToolSwitchRow(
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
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
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Text("Add rule", color = WaColors.TextPrimary)
                    }
                    OutlinedButton(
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
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Text("+Greetings", color = WaColors.Primary)
                    }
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
            ToolsCard(title = "Session backup & restore", icon = Icons.Rounded.Backup) {
                Text(
                    text = "Exports WhatsApp keys, Room chat DB, and Tools settings to a single ZIP snapshot.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WaColors.TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { exportLauncher.launch("wa-power-backup.zip") },
                        enabled = !backupBusy,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WaColors.ButtonBackground,
                            contentColor = WaColors.ButtonText,
                        ),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export ZIP")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        enabled = !backupBusy,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore", color = WaColors.TextPrimary)
                    }
                }
                if (backupNote.isNotBlank()) {
                    Text(backupNote, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                }
            }
        }

        // 6. Active Reminders (!remind <10s|5m|1h> <task>)
        item(key = "tools_reminders") {
            ToolsCard(title = "Scheduled reminders (!remind)", icon = Icons.Rounded.AutoAwesome) {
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

@Composable
private fun ToolsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = WaColors.CardBackground),
        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
        shape = RoundedCornerShape(WaShapes.CardRadius),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(icon, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
            }
            HorizontalDivider(color = WaColors.Divider)
            content()
        }
    }
}

@Composable
private fun ToolSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = WaColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = WaColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WaColors.ButtonText,
                checkedTrackColor = WaColors.Primary,
                uncheckedThumbColor = WaColors.TextSecondary,
                uncheckedTrackColor = WaColors.SurfaceElevated,
                uncheckedBorderColor = WaColors.Border,
            ),
        )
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
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        label = { Text(label, color = WaColors.TextSecondary) },
        placeholder = { Text(placeholder, color = WaColors.TextMuted) },
        shape = RoundedCornerShape(WaShapes.InputRadius),
        colors = toolsInputColors(),
    )
}

@Composable
private fun toolsInputColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = WaColors.InputBackground,
    unfocusedContainerColor = WaColors.InputBackground,
    focusedBorderColor = WaColors.Primary,
    unfocusedBorderColor = WaColors.InputBorder,
    focusedTextColor = WaColors.TextPrimary,
    unfocusedTextColor = WaColors.TextPrimary,
)
