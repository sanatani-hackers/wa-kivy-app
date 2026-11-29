package kt.sanatani.wapower.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        ContactEntity::class,
        CallLogEntity::class,
        ProfileHistoryEntity::class,
        ScheduledMessageEntity::class,
        NewsletterEntity::class,
        NewsletterMessageEntity::class,
        BlockedContactEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class WaDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun contactDao(): ContactDao
    abstract fun callLogDao(): CallLogDao
    abstract fun profileHistoryDao(): ProfileHistoryDao
    abstract fun scheduledMessageDao(): ScheduledMessageDao
    abstract fun newsletterDao(): NewsletterDao
    abstract fun blockedContactDao(): BlockedContactDao

    companion object {
        @Volatile
        private var instance: WaDatabase? = null

        internal val MIGRATION_1_2_SQL: List<String> = listOf(
            "ALTER TABLE chats ADD COLUMN ephemeral_duration_sec INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE chats ADD COLUMN is_parent_community INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE chats ADD COLUMN linked_parent_jid TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE messages ADD COLUMN is_starred INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE messages ADD COLUMN delivered_ts INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE messages ADD COLUMN read_ts INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE messages ADD COLUMN sender_platform TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE messages ADD COLUMN is_forwarded INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE contacts ADD COLUMN typing_media TEXT NOT NULL DEFAULT ''",
            """
            CREATE TABLE IF NOT EXISTS profile_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                jid TEXT NOT NULL,
                field_type TEXT NOT NULL,
                old_value TEXT NOT NULL DEFAULT '',
                new_value TEXT NOT NULL DEFAULT '',
                changed_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_profile_history_jid ON profile_history (jid, changed_at)",
            """
            CREATE TABLE IF NOT EXISTS scheduled_messages (
                id TEXT PRIMARY KEY NOT NULL,
                chat_id TEXT NOT NULL,
                body TEXT NOT NULL,
                quoted_id TEXT NOT NULL DEFAULT '',
                send_at_sec INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'pending',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_scheduled_status ON scheduled_messages (status, send_at_sec)",
            """
            CREATE TABLE IF NOT EXISTS newsletters (
                jid TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL DEFAULT '',
                description TEXT NOT NULL DEFAULT '',
                invite_code TEXT NOT NULL DEFAULT '',
                subscriber_count INTEGER NOT NULL DEFAULT 0,
                verification TEXT NOT NULL DEFAULT '',
                role TEXT NOT NULL DEFAULT 'SUBSCRIBER',
                muted INTEGER NOT NULL DEFAULT 0,
                avatar_path TEXT NOT NULL DEFAULT '',
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS newsletter_messages (
                id TEXT PRIMARY KEY NOT NULL,
                newsletter_id TEXT NOT NULL,
                server_id INTEGER NOT NULL DEFAULT 0,
                ts INTEGER NOT NULL DEFAULT 0,
                msg_type TEXT NOT NULL DEFAULT 'text',
                body TEXT NOT NULL DEFAULT '',
                media_path TEXT NOT NULL DEFAULT '',
                views_count INTEGER NOT NULL DEFAULT 0,
                reactions_json TEXT NOT NULL DEFAULT '{}',
                raw_json TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_nl_msg_ts ON newsletter_messages (newsletter_id, ts)",
            """
            CREATE TABLE IF NOT EXISTS blocked_contacts (
                jid TEXT PRIMARY KEY NOT NULL,
                blocked_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (sql in MIGRATION_1_2_SQL) {
                    db.execSQL(sql)
                }
            }
        }

        fun getInstance(context: Context): WaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaDatabase::class.java,
                    "wa_client.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
