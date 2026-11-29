package kt.sanatani.wapower.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SessionBackupTest {

    @Test
    fun stageBackupStream_unpacksFullZipAndStripsPathTraversal() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("../../session.sqlite3"))
            zos.write("SQLite format 3\u0000dummy".toByteArray(Charsets.US_ASCII))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("wa_client.db"))
            zos.write("room-db-bytes".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("wa_power_tools.preferences_pb"))
            zos.write("prefs-bytes".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("nested/ghost_policy.preferences_pb"))
            zos.write("ghost-bytes".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("../../etc/passwd"))
            zos.write("ignored".toByteArray())
            zos.closeEntry()
        }

        val stageDir = Files.createTempDirectory("backup_test_zip").toFile()
        try {
            val staged = SessionBackupManager.stageBackupStream(
                ByteArrayInputStream(baos.toByteArray()),
                stageDir,
            )
            assertEquals(4, staged.count)
            assertNotNull(staged.sessionDb)
            assertNotNull(staged.roomDb)
            assertNotNull(staged.powerPrefs)
            assertNotNull(staged.ghostPrefs)
            assertEquals(stageDir.canonicalPath, staged.sessionDb!!.parentFile!!.canonicalPath)
            assertEquals("session.sqlite3", staged.sessionDb!!.name)
        } finally {
            stageDir.deleteRecursively()
        }
    }

    @Test
    fun resolveBackupEntryTarget_supportsCurrentAndLegacyGhostFilenames() {
        assertEquals(BackupTarget.GHOST_PREFS, SessionBackupManager.resolveBackupEntryTarget("ghost_policy.preferences_pb"))
        assertEquals(BackupTarget.GHOST_PREFS, SessionBackupManager.resolveBackupEntryTarget("wa_ghost_policy.preferences_pb"))
        assertNull(SessionBackupManager.resolveBackupEntryTarget("random_file.txt"))
    }

    @Test
    fun stageBackupStream_acceptsRawSqliteSessionFile() {
        val raw = "SQLite format 3\u0000session-payload".toByteArray(Charsets.US_ASCII)
        val stageDir = Files.createTempDirectory("backup_test_raw").toFile()
        try {
            val staged = SessionBackupManager.stageBackupStream(ByteArrayInputStream(raw), stageDir)
            assertEquals(1, staged.count)
            assertNotNull(staged.sessionDb)
            assertNull(staged.roomDb)
        } finally {
            stageDir.deleteRecursively()
        }
    }

    @Test
    fun stageBackupStream_rejectsUnrecognizedOrEmptyPayload() {
        val stageDir = Files.createTempDirectory("backup_test_bad").toFile()
        try {
            val garbageErr = runCatching {
                SessionBackupManager.stageBackupStream(ByteArrayInputStream("not-a-backup".toByteArray()), stageDir)
            }.exceptionOrNull()
            assertTrue(garbageErr != null)

            val emptyZipBaos = ByteArrayOutputStream()
            ZipOutputStream(emptyZipBaos).use { zos ->
                zos.putNextEntry(ZipEntry("unrelated.txt"))
                zos.write("hello".toByteArray())
                zos.closeEntry()
            }
            val emptyZipErr = runCatching {
                SessionBackupManager.stageBackupStream(ByteArrayInputStream(emptyZipBaos.toByteArray()), stageDir)
            }.exceptionOrNull()
            assertTrue(emptyZipErr is IllegalArgumentException)
        } finally {
            stageDir.deleteRecursively()
        }
    }
}
