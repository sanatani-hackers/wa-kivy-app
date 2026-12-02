package kt.sanatani.wapower.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kt.sanatani.wapower.core.MediaAttachmentHelper
import kt.sanatani.wapower.core.SavedFileCategory
import kt.sanatani.wapower.core.SavedFileEntry
import kt.sanatani.wapower.core.WaFileManager
import kt.sanatani.wapower.ui.components.WaFilterChip
import kt.sanatani.wapower.ui.components.WaSearchBar
import kt.sanatani.wapower.ui.components.formatShortTime
import kt.sanatani.wapower.ui.theme.WaColors
import kt.sanatani.wapower.ui.theme.WaDimens
import kt.sanatani.wapower.ui.theme.WaShapes
import java.io.File

@Composable
fun InAppFileManagerDialog(
    initialCategory: SavedFileCategory = SavedFileCategory.ALL,
    initialContactJid: String? = null,
    onLoadFiles: suspend () -> List<SavedFileEntry>,
    onDeleteFile: suspend (SavedFileEntry) -> Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var entries by remember { mutableStateOf<List<SavedFileEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var selectedContactJid by remember(initialContactJid) { mutableStateOf(initialContactJid) }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var query by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        loading = true
        entries = onLoadFiles()
        loading = false
    }

    val contactSummaries = remember(entries) { WaFileManager.summarizeByContact(entries) }
    val totalBytesAll = remember(entries) { entries.sumOf { it.sizeBytes } }
    val filtered = remember(entries, selectedContactJid, selectedCategory, query) {
        WaFileManager.filterEntries(entries, selectedContactJid, selectedCategory, query)
    }
    val filteredBytes = remember(filtered) { filtered.sumOf { it.sizeBytes } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            containerColor = WaColors.Background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(WaColors.BackgroundSecondary)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = WaColors.TextPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("In-App File Manager", style = MaterialTheme.typography.titleLarge, color = WaColors.TextPrimary)
                            Text(
                                text = "${entries.size} saved files • ${WaFileManager.formatFileSize(totalBytesAll)} total",
                                style = MaterialTheme.typography.labelSmall,
                                color = WaColors.Primary,
                            )
                        }
                        IconButton(onClick = { refreshTick++ }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan files", tint = WaColors.Primary)
                        }
                    }
                    HorizontalDivider(color = WaColors.Divider)
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
            ) {
                WaSearchBar(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search saved files or contact...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 8.dp),
                )

                // Contact Filter Bar (All + Every Contact + Saved MB)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "ct_all") {
                        WaFilterChip(
                            label = "All Contacts (${WaFileManager.formatFileSize(totalBytesAll)})",
                            selected = selectedContactJid == null,
                            onClick = { selectedContactJid = null },
                        )
                    }
                    items(contactSummaries, key = { "ct_${it.chatJid}" }) { summary ->
                        WaFilterChip(
                            label = "${summary.contactLabel} • ${WaFileManager.formatFileSize(summary.totalBytes)} (${summary.fileCount})",
                            selected = selectedContactJid == summary.chatJid,
                            onClick = {
                                selectedContactJid = if (selectedContactJid == summary.chatJid) null else summary.chatJid
                            },
                        )
                    }
                }

                // Category Filter Bar
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = WaDimens.ScreenHorizontal, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SavedFileCategory.entries, key = { "cat_${it.name}" }) { cat ->
                        WaFilterChip(
                            label = cat.label,
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                        )
                    }
                }

                // Filtered Summary & Clear Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${filtered.size} files • ${WaFileManager.formatFileSize(filteredBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.TextSecondary,
                    )
                    if (filtered.isNotEmpty()) {
                        TextButton(onClick = { confirmBulkDelete = true }) {
                            Text("Delete filtered", color = WaColors.Danger)
                        }
                    }
                }

                notice?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = WaColors.PrimaryLight,
                        modifier = Modifier.padding(horizontal = WaDimens.ScreenHorizontal, vertical = 2.dp),
                    )
                }

                HorizontalDivider(color = WaColors.Divider)

                when {
                    loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = WaColors.Primary)
                        }
                    }
                    filtered.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = WaColors.TextMuted, modifier = Modifier.size(40.dp))
                                Text("No saved files match this filter", style = MaterialTheme.typography.bodyLarge, color = WaColors.TextMuted)
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            items(filtered, key = { it.path }) { entry ->
                                val isImage = entry.category == SavedFileCategory.PHOTOS ||
                                    entry.mimeType.startsWith("image/") ||
                                    entry.fileName.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            MediaAttachmentHelper.shareLocalMedia(
                                                context = context,
                                                file = File(entry.path),
                                                mimeType = entry.mimeType,
                                            ).onFailure { notice = it.message ?: "Open failed" }
                                        }
                                        .padding(horizontal = WaDimens.ScreenHorizontal, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        color = WaColors.Surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        if (isImage) {
                                            AsyncImage(
                                                model = File(entry.path),
                                                contentDescription = entry.fileName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = when (entry.category) {
                                                        SavedFileCategory.VIDEOS -> Icons.Rounded.Videocam
                                                        SavedFileCategory.AUDIO -> Icons.Rounded.AudioFile
                                                        SavedFileCategory.VIEW_ONCE -> Icons.Rounded.VisibilityOff
                                                        SavedFileCategory.CALL_RECS -> Icons.Rounded.Call
                                                        SavedFileCategory.STATUS_VAULT -> Icons.Rounded.PhotoLibrary
                                                        else -> Icons.Rounded.Description
                                                    },
                                                    contentDescription = entry.category.label,
                                                    tint = WaColors.Primary,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = entry.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = WaColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${entry.contactLabel} • ${entry.category.label}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WaColors.PrimaryLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${WaFileManager.formatFileSize(entry.sizeBytes)} • ${formatShortTime(entry.timestampMs / 1000L)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WaColors.TextSecondary,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            MediaAttachmentHelper.shareLocalMedia(
                                                context = context,
                                                file = File(entry.path),
                                                mimeType = entry.mimeType,
                                            ).onFailure { notice = it.message ?: "Share failed" }
                                        },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = WaColors.TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                if (onDeleteFile(entry)) {
                                                    entries = entries.filterNot { it.path == entry.path }
                                                    notice = "Deleted ${entry.fileName}"
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", tint = WaColors.Danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                                HorizontalDivider(color = WaColors.Divider, modifier = Modifier.padding(start = 76.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmBulkDelete) {
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            containerColor = WaColors.SurfaceElevated,
            titleContentColor = WaColors.TextPrimary,
            title = { Text("Delete ${filtered.size} saved files?") },
            text = {
                Text(
                    text = "This frees ${WaFileManager.formatFileSize(filteredBytes)} from app storage for the current filter.",
                    color = WaColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmBulkDelete = false
                        val targets = filtered.toList()
                        scope.launch {
                            var removed = 0
                            for (item in targets) {
                                if (onDeleteFile(item)) removed++
                            }
                            val removedPaths = targets.map { it.path }.toSet()
                            entries = entries.filterNot { it.path in removedPaths }
                            notice = "Deleted $removed file(s)"
                        }
                    },
                ) { Text("Delete", color = WaColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel", color = WaColors.TextSecondary) }
            },
        )
    }
}
