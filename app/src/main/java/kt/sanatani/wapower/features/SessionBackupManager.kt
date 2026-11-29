package kt.sanatani.wapower.features

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kt.sanatani.wapower.db.WaDatabase
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val filesIncluded: Int,
    val bytesWritten: Long,
)

data class RestoreSummary(
    val filesRestored: Int,
    val dbRowsRestored: Int,
    val hasSessionKeys: Boolean,
)

internal enum class BackupTarget(val canonicalName: String) {
    SESSION_DB("session.sqlite3"),
    ROOM_DB("wa_client.db"),
    POWER_PREFS("wa_power_tools.preferences_pb"),
    GHOST_PREFS("ghost_policy.preferences_pb"),
}

internal data class StagedBackup(
    val sessionDb: File? = null,
    val roomDb: File? = null,
    val powerPrefs: File? = null,
    val ghostPrefs: File? = null,
) {
    val count: Int
        get() = listOfNotNull(sessionDb, roomDb, powerPrefs, ghostPrefs).size
}

object SessionBackupManager {

    private val SQLITE_MAGIC = "SQLite format 3".toByteArray(Charsets.US_ASCII)
    private val RESTORE_TABLES = listOf("chats", "messages", "contacts", "call_log")

    suspend fun exportBackup(
        context: Context,
        db: WaDatabase,
        destUri: Uri,
        sessionDbPath: String,
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            // Flush Room WAL pages into wa_client.db before copying
            runCatching {
                db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            }

            val candidates = linkedMapOf<String, File>()
            val sessionFile = File(sessionDbPath)
            if (sessionFile.exists()) {
                candidates[BackupTarget.SESSION_DB.canonicalName] = sessionFile
            }
            val roomDbFile = context.getDatabasePath("wa_client.db")
            if (roomDbFile.exists()) {
                candidates[BackupTarget.ROOM_DB.canonicalName] = roomDbFile
            }
            val dsFile = File(context.filesDir, "datastore/${BackupTarget.POWER_PREFS.canonicalName}")
            if (dsFile.exists()) {
                candidates[BackupTarget.POWER_PREFS.canonicalName] = dsFile
            }
            val ghostFile = File(context.filesDir, "datastore/${BackupTarget.GHOST_PREFS.canonicalName}")
            if (ghostFile.exists()) {
                candidates[BackupTarget.GHOST_PREFS.canonicalName] = ghostFile
            }

            require(candidates.isNotEmpty()) { "No session or database files found to back up" }

            var count = 0
            context.contentResolver.openOutputStream(destUri)?.use { os ->
                ZipOutputStream(os).use { zos ->
                    for ((name, f) in candidates) {
                        zos.putNextEntry(ZipEntry(name))
                        f.inputStream().use { inp -> inp.copyTo(zos) }
                        zos.closeEntry()
                        count++
                    }
                }
            } ?: error("Cannot write destination URI")

            val size = runCatching {
                context.contentResolver.openAssetFileDescriptor(destUri, "r")?.use { it.length } ?: 0L
            }.getOrDefault(0L)

            BackupSummary(filesIncluded = count, bytesWritten = size.coerceAtLeast(0L))
        }
    }

    suspend fun importBackup(
        context: Context,
        db: WaDatabase,
        srcUri: Uri,
        sessionDbPath: String,
        onRestorePowerPrefs: (suspend (Preferences) -> Unit)? = null,
        onRestoreGhostPrefs: (suspend (Preferences) -> Unit)? = null,
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val stageDir = File(context.cacheDir, "restore_stage_${System.nanoTime()}").apply { mkdirs() }
            try {
                val staged = context.contentResolver.openInputStream(srcUri)?.use { inp ->
                    stageBackupStream(inp, stageDir)
                } ?: error("Cannot open backup file")

                staged.sessionDb?.let { srcSession ->
                    val dstSession = File(sessionDbPath)
                    dstSession.parentFile?.mkdirs()
                    File("${dstSession.absolutePath}-wal").delete()
                    File("${dstSession.absolutePath}-shm").delete()
                    srcSession.copyTo(dstSession, overwrite = true)
                }

                val rowsRestored = staged.roomDb?.let { srcRoom ->
                    importRoomTables(db, srcRoom)
                } ?: 0

                staged.powerPrefs?.let { srcPower ->
                    val dstPower = File(context.filesDir, "datastore/${BackupTarget.POWER_PREFS.canonicalName}")
                    dstPower.parentFile?.mkdirs()
                    srcPower.copyTo(dstPower, overwrite = true)
                    if (onRestorePowerPrefs != null) {
                        readPreferencesFile(srcPower)?.let { prefs -> onRestorePowerPrefs(prefs) }
                    }
                }

                staged.ghostPrefs?.let { srcGhost ->
                    val dstGhost = File(context.filesDir, "datastore/${BackupTarget.GHOST_PREFS.canonicalName}")
                    dstGhost.parentFile?.mkdirs()
                    srcGhost.copyTo(dstGhost, overwrite = true)
                    if (onRestoreGhostPrefs != null) {
                        readPreferencesFile(srcGhost)?.let { prefs -> onRestoreGhostPrefs(prefs) }
                    }
                }

                RestoreSummary(
                    filesRestored = staged.count,
                    dbRowsRestored = rowsRestored,
                    hasSessionKeys = staged.sessionDb != null,
                )
            } finally {
                stageDir.deleteRecursively()
            }
        }
    }

    internal fun isZipHeader(header: ByteArray, length: Int): Boolean =
        length >= 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()

    internal fun isSqliteHeader(header: ByteArray, length: Int): Boolean {
        if (length < SQLITE_MAGIC.size) return false
        for (i in SQLITE_MAGIC.indices) {
            if (header[i] != SQLITE_MAGIC[i]) return false
        }
        return true
    }

    internal fun resolveBackupEntryTarget(rawEntryName: String): BackupTarget? {
        val clean = rawEntryName.replace('\\', '/').substringAfterLast('/').trim()
        return when (clean) {
            BackupTarget.SESSION_DB.canonicalName -> BackupTarget.SESSION_DB
            BackupTarget.ROOM_DB.canonicalName -> BackupTarget.ROOM_DB
            BackupTarget.POWER_PREFS.canonicalName -> BackupTarget.POWER_PREFS
            BackupTarget.GHOST_PREFS.canonicalName,
            "wa_ghost_policy.preferences_pb", // backwards compatibility with older exports
            -> BackupTarget.GHOST_PREFS
            else -> null
        }
    }

    internal fun stageBackupStream(inputStream: InputStream, stageDir: File): StagedBackup {
        stageDir.mkdirs()
        val buffered = BufferedInputStream(inputStream, 64 * 1024)
        buffered.mark(32)
        val header = ByteArray(32)
        val readLen = buffered.read(header)
        buffered.reset()

        var sessionDb: File? = null
        var roomDb: File? = null
        var powerPrefs: File? = null
        var ghostPrefs: File? = null

        if (isZipHeader(header, readLen)) {
            ZipInputStream(buffered).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val target = if (!entry.isDirectory) resolveBackupEntryTarget(entry.name) else null
                    if (target != null) {
                        val outFile = File(stageDir, target.canonicalName)
                        outFile.outputStream().use { out -> zis.copyTo(out) }
                        when (target) {
                            BackupTarget.SESSION_DB -> sessionDb = outFile
                            BackupTarget.ROOM_DB -> roomDb = outFile
                            BackupTarget.POWER_PREFS -> powerPrefs = outFile
                            BackupTarget.GHOST_PREFS -> ghostPrefs = outFile
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } else if (isSqliteHeader(header, readLen)) {
            val outFile = File(stageDir, BackupTarget.SESSION_DB.canonicalName)
            outFile.outputStream().use { out -> buffered.copyTo(out) }
            sessionDb = outFile
        } else {
            error("Selected file is not a valid backup ZIP or SQLite session")
        }

        val staged = StagedBackup(
            sessionDb = sessionDb,
            roomDb = roomDb,
            powerPrefs = powerPrefs,
            ghostPrefs = ghostPrefs,
        )
        require(staged.count > 0) { "Backup archive contained no recognized session files" }
        return staged
    }

    private fun importRoomTables(db: WaDatabase, stagedRoomDb: File): Int {
        // Open OPEN_READWRITE on our temporary copy so SQLite can handle WAL header bytes cleanly
        val srcDb = SQLiteDatabase.openDatabase(
            stagedRoomDb.absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE,
        )
        var importedRows = 0
        try {
            val dst = db.openHelper.writableDatabase
            dst.beginTransaction()
            try {
                for (table in RESTORE_TABLES) {
                    if (!sqliteTableExists(srcDb, table)) continue
                    val dstCols = readTableColumns(dst, table)
                    if (dstCols.isEmpty()) continue
                    srcDb.rawQuery("SELECT * FROM $table", null).use { cursor ->
                        val cols = cursor.columnNames.mapIndexedNotNull { idx, col ->
                            if (col in dstCols) idx to col else null
                        }
                        if (cols.isEmpty()) return@use
                        val colSql = cols.joinToString(",") { it.second }
                        val placeholders = cols.joinToString(",") { "?" }
                        val sql = "INSERT OR REPLACE INTO $table ($colSql) VALUES ($placeholders)"
                        while (cursor.moveToNext()) {
                            val args = Array<Any?>(cols.size) { pos ->
                                val idx = cols[pos].first
                                when (cursor.getType(idx)) {
                                    Cursor.FIELD_TYPE_NULL -> null
                                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(idx)
                                    Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(idx)
                                    Cursor.FIELD_TYPE_STRING -> cursor.getString(idx)
                                    Cursor.FIELD_TYPE_BLOB -> cursor.getBlob(idx)
                                    else -> cursor.getString(idx)
                                }
                            }
                            dst.execSQL(sql, args)
                            importedRows++
                        }
                    }
                }
                dst.setTransactionSuccessful()
            } finally {
                dst.endTransaction()
            }
            db.invalidationTracker.refreshVersionsAsync()
        } finally {
            runCatching { srcDb.close() }
        }
        return importedRows
    }

    private fun sqliteTableExists(db: SQLiteDatabase, table: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=? LIMIT 1", arrayOf(table)).use {
            it.moveToFirst()
        }

    private fun readTableColumns(db: SupportSQLiteDatabase, table: String): Set<String> {
        val cols = hashSetOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) {
                    cols.add(cursor.getString(nameIdx))
                }
            }
        }
        return cols
    }

    private suspend fun readPreferencesFile(file: File): Preferences? = runCatching {
        val scope = CoroutineScope(Dispatchers.IO + Job())
        try {
            val tmpStore = PreferenceDataStoreFactory.create(scope = scope) { file }
            tmpStore.data.first()
        } finally {
            scope.cancel()
        }
    }.getOrNull()
}
