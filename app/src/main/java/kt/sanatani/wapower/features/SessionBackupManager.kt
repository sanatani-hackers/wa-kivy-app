package kt.sanatani.wapower.features

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kt.sanatani.wapower.db.WaDatabase
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val filesIncluded: Int,
    val bytesWritten: Long,
)

object SessionBackupManager {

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
                candidates["session.sqlite3"] = sessionFile
            }
            val roomDbFile = context.getDatabasePath("wa_client.db")
            if (roomDbFile.exists()) {
                candidates["wa_client.db"] = roomDbFile
            }
            val dsFile = File(context.filesDir, "datastore/wa_power_tools.preferences_pb")
            if (dsFile.exists()) {
                candidates["wa_power_tools.preferences_pb"] = dsFile
            }
            val ghostFile = File(context.filesDir, "datastore/wa_ghost_policy.preferences_pb")
            if (ghostFile.exists()) {
                candidates["wa_ghost_policy.preferences_pb"] = ghostFile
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
        srcUri: Uri,
        sessionDbPath: String,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val tmpFile = File(context.cacheDir, "restore_stage.tmp")
            context.contentResolver.openInputStream(srcUri)?.use { inp ->
                tmpFile.outputStream().use { out -> inp.copyTo(out) }
            } ?: error("Cannot open backup file")

            val header = ByteArray(16)
            val readLen = tmpFile.inputStream().use { it.read(header) }
            val isZip = readLen >= 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()

            var restored = 0
            if (isZip) {
                ZipInputStream(tmpFile.inputStream()).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val name = File(entry.name).name // strip path segments against zip-slip
                        val target = when (name) {
                            "session.sqlite3" -> File(sessionDbPath)
                            "wa_client.db" -> context.getDatabasePath("wa_client.db")
                            "wa_power_tools.preferences_pb" -> File(context.filesDir, "datastore/$name")
                            "wa_ghost_policy.preferences_pb" -> File(context.filesDir, "datastore/$name")
                            else -> null
                        }
                        if (target != null && !entry.isDirectory) {
                            target.parentFile?.mkdirs()
                            if (name == "wa_client.db" || name == "session.sqlite3") {
                                File("${target.absolutePath}-wal").delete()
                                File("${target.absolutePath}-shm").delete()
                            }
                            target.outputStream().use { out -> zis.copyTo(out) }
                            restored++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } else {
                // Single raw session.sqlite3 restore
                val dst = File(sessionDbPath)
                dst.parentFile?.mkdirs()
                File("${dst.absolutePath}-wal").delete()
                File("${dst.absolutePath}-shm").delete()
                tmpFile.copyTo(dst, overwrite = true)
                restored = 1
            }

            tmpFile.delete()
            require(restored > 0) { "Backup archive contained no recognized session files" }
            restored
        }
    }
}
