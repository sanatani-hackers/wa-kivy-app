package kt.sanatani.wapower.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kt.sanatani.wapower.BuildConfig
import kt.sanatani.wapower.core.GhostConfig
import kt.sanatani.wapower.core.SyncState
import kt.sanatani.wapower.core.WaUiState
import kt.sanatani.wapower.ui.components.WaAnimatedSection
import kt.sanatani.wapower.ui.components.WaPulseDot
import kt.sanatani.wapower.ui.components.WaSecondaryButton
import kt.sanatani.wapower.ui.components.WaSectionCard
import kt.sanatani.wapower.ui.components.WaSwitchRow
import kt.sanatani.wapower.ui.components.WaTabHeader
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens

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
            .background(WaColors.Background),
    ) {
        WaTabHeader(
            title = "Settings",
            subtitle = "${state.selfJid ?: "Not paired"}  •  ${state.syncState.name}",
            trailing = {
                WaPulseDot(active = state.syncState == SyncState.READY)
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(WaDimens.SectionGap),
        ) {
            item(key = "set_session") {
                WaSectionCard(
                    title = state.pushName?.takeIf { it.isNotBlank() } ?: (state.selfJid ?: "WA power session"),
                    icon = Icons.Rounded.Settings,
                ) {
                    Text(
                        text = "${state.chatCount} chats  •  ${state.messageCount} msgs  •  ${state.contactCount} contacts",
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                    ) {
                        WaSecondaryButton(
                            text = "Connection",
                            onClick = onOpenConnectionView,
                            icon = Icons.Rounded.SettingsEthernet,
                            modifier = Modifier.weight(1f),
                        )
                        WaSecondaryButton(
                            text = "Resync",
                            onClick = onResyncContacts,
                            icon = Icons.Rounded.Sync,
                            iconTint = WaColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    WaSecondaryButton(
                        text = "Unlink session",
                        onClick = onLogoutReset,
                        icon = Icons.Rounded.LinkOff,
                        iconTint = WaColors.Danger,
                        textColor = WaColors.Danger,
                        borderColor = WaColors.Danger.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item(key = "set_ghost") {
                WaSectionCard(title = "Privacy controls", icon = Icons.Rounded.Shield) {
                    WaSwitchRow("Ghost read", "Hide blue read receipts", state.ghostConfig.ghostRead) { v ->
                        onUpdateGhost { it.copy(ghostRead = v) }
                    }
                    WaSwitchRow("Ghost presence", "Appear offline while active", state.ghostConfig.ghostPresence) { v ->
                        onUpdateGhost { it.copy(ghostPresence = v) }
                    }
                    WaSwitchRow("Ghost typing", "Hide typing and recording status", state.ghostConfig.ghostTyping) { v ->
                        onUpdateGhost { it.copy(ghostTyping = v) }
                    }
                    WaSwitchRow("Ghost view-once", "Save view-once media locally", state.ghostConfig.ghostViewOnceInline) { v ->
                        onUpdateGhost { it.copy(ghostViewOnceInline = v) }
                    }
                }
            }

            item(key = "set_perms") {
                WaSectionCard(title = "Permissions & service", icon = Icons.Rounded.Notifications) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                    ) {
                        WaSecondaryButton(
                            text = "Notifications",
                            onClick = {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            icon = Icons.Rounded.Notifications,
                            modifier = Modifier.weight(1f),
                        )
                        WaSecondaryButton(
                            text = "App / Battery",
                            onClick = {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            icon = Icons.Rounded.BatteryChargingFull,
                            iconTint = WaColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "set_ota") {
                WaSectionCard(title = "About & updates", icon = Icons.Rounded.SystemUpdate) {
                    Text(
                        text = "WA power v${BuildConfig.VERSION_NAME} • Neonize ${state.nativeVersion.ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WaColors.TextSecondary,
                    )
                    WaSecondaryButton(
                        text = if (otaBusy) "Checking..." else "Check release",
                        loading = otaBusy,
                        onClick = {
                            otaBusy = true
                            scope.launch {
                                otaStatus = onCheckUpdates()
                                otaBusy = false
                            }
                        },
                        icon = Icons.Rounded.SystemUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    WaAnimatedSection(visible = otaStatus.isNotBlank()) {
                        Text(otaStatus, style = MaterialTheme.typography.labelMedium, color = WaColors.PrimaryLight)
                    }
                }
            }

            if (state.logs.isNotEmpty()) {
                item(key = "set_logs") {
                    WaSectionCard(title = "Diagnostics & storage") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WaDimens.RowGap),
                        ) {
                            WaSecondaryButton(
                                text = "Export logs",
                                onClick = { exportLogLauncher.launch("wa-power-logs.txt") },
                                modifier = Modifier.weight(1f),
                            )
                            WaSecondaryButton(
                                text = "Clear cache",
                                onClick = {
                                    scope.launch {
                                        maintNote = onClearMediaCache().getOrElse { "Clear failed: ${it.message}" }
                                    }
                                },
                                textColor = WaColors.TextSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        WaAnimatedSection(visible = maintNote.isNotBlank()) {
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
}
