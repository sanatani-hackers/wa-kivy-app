package kt.sanatani.wapower.features

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kt.sanatani.wapower.MainActivity
import kt.sanatani.wapower.R
import kt.sanatani.wapower.db.WaDatabase
import kt.sanatani.wapower.db.normalizeJid
import java.util.concurrent.atomic.AtomicInteger

class AntiDeleteHandler(
    context: Context,
    private val db: WaDatabase,
    private val onLog: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val notifCounter = AtomicInteger(3000)

    private val _interceptedCount = MutableStateFlow(0)
    val interceptedCount: StateFlow<Int> = _interceptedCount.asStateFlow()

    init {
        ensureAlertChannel()
    }

    suspend fun onRevoke(
        targetMsgId: String,
        chatJidRaw: String,
        config: AntiFeaturesConfig,
    ) {
        if (!config.antiDeleteEnabled || targetMsgId.isBlank()) return
        val existing = db.messageDao().getById(targetMsgId)
        val chatJid = normalizeJid(chatJidRaw).ifBlank { existing?.chatId.orEmpty() }
        db.messageDao().markMessageDeleted(targetMsgId, chatJid)
        _interceptedCount.value += 1

        val senderLabel = (existing?.senderId?.ifBlank { existing.chatId } ?: chatJid)
            .substringBefore('@')
            .substringBefore(':')
            .ifBlank { "Someone" }
        val snippet = existing?.body?.ifBlank { "[${existing.msgType}]" } ?: "[Message deleted]"
        onLog("AntiDelete: $senderLabel deleted '${snippet.take(60)}'")

        if (config.antiDeleteNotify) {
            postAlertNotification(
                title = "Deleted by $senderLabel",
                text = snippet,
            )
        }
    }

    suspend fun onEdit(
        targetMsgId: String,
        newBody: String,
        chatJidRaw: String,
        config: AntiFeaturesConfig,
    ) {
        if (!config.antiDeleteEnabled || targetMsgId.isBlank() || newBody.isBlank()) return
        val existing = db.messageDao().getById(targetMsgId)
        val oldBody = existing?.body.orEmpty()
        val chatJid = normalizeJid(chatJidRaw).ifBlank { existing?.chatId.orEmpty() }
        db.messageDao().markMessageEdited(targetMsgId, newBody, chatJid)
        _interceptedCount.value += 1

        val senderLabel = (existing?.senderId?.ifBlank { existing.chatId } ?: chatJid)
            .substringBefore('@')
            .substringBefore(':')
            .ifBlank { "Someone" }
        onLog("AntiEdit: $senderLabel edited '$oldBody' -> '${newBody.take(60)}'")

        if (config.antiDeleteNotify && oldBody.isNotBlank() && oldBody != newBody) {
            postAlertNotification(
                title = "Edited by $senderLabel",
                text = "Was: $oldBody\nNow: $newBody",
            )
        }
    }

    private fun ensureAlertChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Anti-Delete & Protection Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts when someone deletes or edits a WhatsApp message"
            }
            appContext.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
    }

    private fun postAlertNotification(title: String, text: String) {
        val openIntent = PendingIntent.getActivity(
            appContext,
            30,
            Intent(appContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(appContext, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            appContext.getSystemService(NotificationManager::class.java)
                ?.notify(3000 + (notifCounter.incrementAndGet() % 8), notif)
        }
    }

    companion object {
        private const val ALERT_CHANNEL_ID = "wa_power_alerts"
    }
}
