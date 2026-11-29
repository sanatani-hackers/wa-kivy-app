package kt.sanatani.wapower.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kt.sanatani.wapower.BuildConfig
import kt.sanatani.wapower.core.GhostConfig
import kt.sanatani.wapower.core.WaUiState
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaShapes

@Composable
fun SettingsScreen(
    state: WaUiState,
    onUpdateGhost: ((GhostConfig) -> GhostConfig) -> Unit,
    onResyncContacts: () -> Unit,
    onOpenConnectionView: () -> Unit,
    onLogoutReset: () -> Unit,
    onCheckUpdates: suspend () -> String = { "Installed: v${BuildConfig.VERSION_NAME}" },
    onExportLogs: suspend (Uri) -> Result<String> = { Result.failure(IllegalStateException("Unavailable")) },
    onClearMediaCache: suspend () -> Result<String> = { Result.success("Cleared") },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var otaStatus by remember { mutableStateOf("") }
    var otaBusy by remember { mutableStateOf(false) }
    var maintNote by remember { mutableStateOf("") }

    val exportLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                maintNote = onExportLogs(uri).getOrElse { "Export failed: ${it.message}" }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WaColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = WaColors.TextPrimary,
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = WaColors.CardBackground),
            border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
            shape = RoundedCornerShape(WaShapes.CardRadius),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = state.pushName?.takeIf { it.isNotBlank() } ?: (state.selfJid ?: "WA power session"),
                    style = MaterialTheme.typography.titleMedium,
                    color = WaColors.TextPrimary,
                )
                Text(
                    text = "${state.selfJid ?: "Not paired"}  •  ${state.syncState.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = WaColors.TextSecondary,
                )
                Text(
                    text = "${state.chatCount} chats  •  ${state.messageCount} msgs  •  ${state.contactCount} contacts",
                    style = MaterialTheme.typography.labelMedium,
                    color = WaColors.TextMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenConnectionView,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Icon(Icons.Rounded.SettingsEthernet, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Connection", color = WaColors.TextPrimary)
                    }
                    OutlinedButton(
                        onClick = onResyncContacts,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = WaColors.TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Resync", color = WaColors.TextPrimary)
                    }
                }
                OutlinedButton(
                    onClick = onLogoutReset,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(WaShapes.BorderWidth, WaColors.Danger.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(WaShapes.ButtonRadius),
                ) {
                    Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = WaColors.Danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unlink session", color = WaColors.Danger)
                }
            }
        }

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
                Text("Privacy controls", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                HorizontalDivider(color = WaColors.Divider)
                SettingsSwitch("Ghost read", "Hide blue read receipts", state.ghostConfig.ghostRead) { v ->
                    onUpdateGhost { it.copy(ghostRead = v) }
                }
                SettingsSwitch("Ghost presence", "Appear offline while active", state.ghostConfig.ghostPresence) { v ->
                    onUpdateGhost { it.copy(ghostPresence = v) }
                }
                SettingsSwitch("Ghost typing", "Hide typing and recording status", state.ghostConfig.ghostTyping) { v ->
                    onUpdateGhost { it.copy(ghostTyping = v) }
                }
                SettingsSwitch("Ghost view-once", "Save view-once media locally", state.ghostConfig.ghostViewOnceInline) { v ->
                    onUpdateGhost { it.copy(ghostViewOnceInline = v) }
                }
            }
        }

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
                Text("Permissions & background service", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                HorizontalDivider(color = WaColors.Divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Notifications", color = WaColors.TextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                        shape = RoundedCornerShape(WaShapes.ButtonRadius),
                    ) {
                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = WaColors.TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("App / Battery", color = WaColors.TextPrimary)
                    }
                }
            }
        }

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
                Text("About & updates", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                HorizontalDivider(color = WaColors.Divider)
                Text(
                    text = "WA power v${BuildConfig.VERSION_NAME} • Neonize ${state.nativeVersion.ifBlank { "-" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WaColors.TextSecondary,
                )
                OutlinedButton(
                    onClick = {
                        otaBusy = true
                        scope.launch {
                            otaStatus = onCheckUpdates()
                            otaBusy = false
                        }
                    },
                    enabled = !otaBusy,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                    shape = RoundedCornerShape(WaShapes.ButtonRadius),
                ) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = WaColors.Primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (otaBusy) "Checking..." else "Check release", color = WaColors.TextPrimary)
                }
                if (otaStatus.isNotBlank()) {
                    Text(otaStatus, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                }
            }
        }

        if (state.logs.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = WaColors.CardBackground),
                border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                shape = RoundedCornerShape(WaShapes.CardRadius),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Recent diagnostics", style = MaterialTheme.typography.titleMedium, color = WaColors.TextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { exportLogLauncher.launch("wa-power-logs.txt") },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                            shape = RoundedCornerShape(WaShapes.ButtonRadius),
                        ) {
                            Text("Export logs", color = WaColors.TextPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    maintNote = onClearMediaCache().getOrElse { "Clear failed: ${it.message}" }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(WaShapes.BorderWidth, WaColors.CardBorder),
                            shape = RoundedCornerShape(WaShapes.ButtonRadius),
                        ) {
                            Text("Clear cache", color = WaColors.TextSecondary)
                        }
                    }
                    if (maintNote.isNotBlank()) {
                        Text(maintNote, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                    }
                    HorizontalDivider(color = WaColors.Divider)
                    state.logs.takeLast(12).reversed().forEach { line ->
                        Text(line, style = MaterialTheme.typography.labelMedium, color = WaColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitch(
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
