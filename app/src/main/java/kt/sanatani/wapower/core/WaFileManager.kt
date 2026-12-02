package kt.sanatani.wapower.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kt.sanatani.wapower.db.ChatListRow
import kt.sanatani.wapower.db.ContactEntity
import kt.sanatani.wapower.db.WaDatabase
import kt.sanatani.wapower.db.normalizeJid
import java.io.File
import java.util.Locale

enum class SavedFileCategory(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    AUDIO("Voice & Audio"),
    DOCS("Documents"),
    STATUS_VAULT("Status Vault"),
    VIEW_ONCE("View-Once"),
    CALL_RECS("Call Recordings"),
}

data class SavedFileEntry(
    val path: String,
    val fileName: String,
    val chatJid: String,
    val contactLabel: String,
    val category: SavedFileCategory,
    val mimeType: String,
    val sizeBytes: Long,
    val timestampMs: Long,
    val dbMessageId: String = "",
    val isArchivedOld: Boolean = false,
)

data class ContactStorageSummary(
    val chatJid: String,
    val contactLabel: String,
    val totalBytes: Long,
    val fileCount: Int,
)

object WaFileManager {

    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "avif")
    private val VIDEO_EXTS = setOf("mp4", "mkv", "3gp", "webm", "mov")
    private val AUDIO_EXTS = setOf("ogg", "opus", "mp3", "m4a", "aac", "wav", "pcm")

    fun formatFileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun inferMimeFromFileName(name: String, fallback: String = "application/octet-stream"): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4" -> "video/mp4"
            "3gp" -> "video/3gpp"
            "ogg", "opus" -> "audio/ogg"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            else -> fallback
        }
    }

    fun classifyCategory(
        path: String,
        msgType: String,
        mimeType: String,
        isViewOnce: Boolean,
        chatId: String,
    ): SavedFileCategory {
        val normPath = path.lowercase()
        if (isViewOnce || "view_once_inline" in normPath) return SavedFileCategory.VIEW_ONCE
        if (chatId == "status@broadcast" || "status_vault" in normPath) return SavedFileCategory.STATUS_VAULT
        if ("call_recordings" in normPath || "call_tracks" in normPath) return SavedFileCategory.CALL_RECS

        val ext = normPath.substringAfterLast('.', "")
        val lowerMime = mimeType.lowercase()
        return when {
            msgType == "image" || msgType == "sticker" || lowerMime.startsWith("image/") || ext in IMAGE_EXTS ->
                SavedFileCategory.PHOTOS
            msgType == "video" || lowerMime.startsWith("video/") || ext in VIDEO_EXTS ->
                SavedFileCategory.VIDEOS
            msgType == "audio" || lowerMime.startsWith("audio/") || ext in AUDIO_EXTS ->
                SavedFileCategory.AUDIO
            else -> SavedFileCategory.DOCS
        }
    }

    suspend fun scanAllSavedFiles(
        context: Context,
        db: WaDatabase,
        contacts: List<ContactEntity>,
        chats: List<ChatListRow>,
        recentWindowSec: Long = 86_400L,
    ): List<SavedFileEntry> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val contactsByJid = contacts.associateBy { normalizeJid(it.jid) }
        val chatsByJid = chats.associateBy { normalizeJid(it.chat.jid) }
        val nowSec = System.currentTimeMillis() / 1000L

        fun resolveContact(jidRaw: String): Pair<String, String> {
            val clean = normalizeJid(jidRaw)
            if (clean.isBlank() || clean == "status@broadcast") {
                return "status@broadcast" to "Status Updates"
            }
            val ct = contactsByJid[clean]
            val ch = chatsByJid[clean]
            val label = WaDisplayFormatter.resolveDisplayName(
                rawName = ch?.displayName.orEmpty(),
                jid = clean,
                contactFullName = ct?.fullName,
                contactPushName = ct?.pushName,
                contactPhone = ct?.phone,
            )
            return clean to label
        }

        val entries = ArrayList<SavedFileEntry>()
        val seenPaths = HashSet<String>()

        val dbMediaMsgs = db.messageDao().getMessagesWithMedia()
        for (m in dbMediaMsgs) {
            val f = File(m.mediaPath)
            if (!f.exists() || !f.isFile || f.length() <= 0L) continue
            val canon = f.absolutePath
            if (!seenPaths.add(canon)) continue

            val ownerJidRaw = if (m.chatId == "status@broadcast") {
                m.senderId.ifBlank { m.chatId }
            } else {
                m.chatId.ifBlank { m.senderId }
            }
            val (ownerJid, contactLabel) = resolveContact(ownerJidRaw)
            val cat = classifyCategory(
                path = canon,
                msgType = m.msgType,
                mimeType = m.mediaMime,
                isViewOnce = m.isViewOnce,
                chatId = m.chatId,
            )
            val tsMs = if (m.ts > 0L) m.ts * 1000L else f.lastModified()
            val mime = m.mediaMime.ifBlank { inferMimeFromFileName(f.name) }
            entries += SavedFileEntry(
                path = canon,
                fileName = f.name,
                chatJid = ownerJid,
                contactLabel = contactLabel,
                category = cat,
                mimeType = mime,
                sizeBytes = f.length(),
                timestampMs = tsMs,
                dbMessageId = m.id,
                isArchivedOld = m.ts > 0L && (nowSec - m.ts) > recentWindowSec,
            )
        }

        // Also index any standalone/older files sitting directly in app media folders
        val folderSpecs = listOf(
            "media_cache" to "Unindexed Chat Media",
            "status_vault" to "Archived Status Vault",
            "view_once_inline" to "Archived View-Once",
            "call_recordings" to "Call Recordings",
            "call_tracks" to "Call Media Tracks",
        )
        for ((subdir, defaultLabel) in folderSpecs) {
            val dir = File(appContext.filesDir, subdir)
            if (!dir.exists() || !dir.isDirectory) continue
            dir.walkTopDown().filter { it.isFile && it.length() > 0L }.forEach { f ->
                val canon = f.absolutePath
                if (!seenPaths.add(canon)) return@forEach
                val mime = inferMimeFromFileName(f.name)
                val cat = classifyCategory(
                    path = canon,
                    msgType = "",
                    mimeType = mime,
                    isViewOnce = subdir == "view_once_inline",
                    chatId = if (subdir == "status_vault") "status@broadcast" else "",
                )
                val tsSec = f.lastModified() / 1000L
                val bucketJid = "folder:$subdir"
                entries += SavedFileEntry(
                    path = canon,
                    fileName = f.name,
                    chatJid = bucketJid,
                    contactLabel = defaultLabel,
                    category = cat,
                    mimeType = mime,
                    sizeBytes = f.length(),
                    timestampMs = f.lastModified(),
                    dbMessageId = "",
                    isArchivedOld = tsSec > 0L && (nowSec - tsSec) > recentWindowSec,
                )
            }
        }

        entries.sortedByDescending { it.timestampMs }
    }

    fun summarizeByContact(entries: List<SavedFileEntry>): List<ContactStorageSummary> {
        val grouped = LinkedHashMap<String, MutableList<SavedFileEntry>>()
        for (e in entries) {
            grouped.getOrPut(e.chatJid) { mutableListOf() }.add(e)
        }
        return grouped.entries.map { (jid, list) ->
            ContactStorageSummary(
                chatJid = jid,
                contactLabel = list.first().contactLabel,
                totalBytes = list.sumOf { it.sizeBytes },
                fileCount = list.size,
            )
        }.sortedByDescending { it.totalBytes }
    }

    fun filterEntries(
        entries: List<SavedFileEntry>,
        selectedContactJid: String?,
        category: SavedFileCategory,
        query: String,
    ): List<SavedFileEntry> {
        val q = query.trim().lowercase()
        return entries.filter { e ->
            (selectedContactJid == null || e.chatJid == selectedContactJid) &&
                (category == SavedFileCategory.ALL || e.category == category) &&
                (q.isEmpty() ||
                    e.fileName.lowercase().contains(q) ||
                    e.contactLabel.lowercase().contains(q))
        }
    }

    suspend fun deleteFileEntry(db: WaDatabase, entry: SavedFileEntry): Boolean = withContext(Dispatchers.IO) {
        val file = File(entry.path)
        val deleted = !file.exists() || runCatching { file.delete() }.getOrDefault(false)
        if (entry.dbMessageId.isNotBlank()) {
            runCatching { db.messageDao().updateMediaPath(entry.dbMessageId, "", entry.mimeType) }
        }
        deleted
    }
}
