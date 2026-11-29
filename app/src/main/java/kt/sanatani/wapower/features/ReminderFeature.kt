package kt.sanatani.wapower.features

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kt.sanatani.wapower.MainActivity
import kt.sanatani.wapower.R
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ReminderItem(
    val id: String,
    val chatJid: String,
    val task: String,
    val triggerAtSec: Long,
)

class ReminderFeature(
    context: Context,
    private val scope: CoroutineScope,
    private val onDueSendMessage: suspend (String, String) -> Unit,
    private val onLog: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val jobs = ConcurrentHashMap<String, Job>()

    private val _reminders = MutableStateFlow<List<ReminderItem>>(emptyList())
    val reminders: StateFlow<List<ReminderItem>> = _reminders.asStateFlow()

    fun schedule(chatJid: String, delaySec: Long, task: String): ReminderItem {
        val cleanTask = task.trim().ifBlank { "Reminder" }
        val clampedSec = delaySec.coerceIn(1L, 7L * 86400L)
        val id = UUID.randomUUID().toString().take(8)
        val item = ReminderItem(
            id = id,
            chatJid = chatJid,
            task = cleanTask,
            triggerAtSec = (System.currentTimeMillis() / 1000L) + clampedSec,
        )
        _reminders.update { (it + item).sortedBy { r -> r.triggerAtSec } }

        val job = scope.launch {
            delay(clampedSec * 1000L)
            jobs.remove(id)
            _reminders.update { list -> list.filterNot { it.id == id } }
            postReminderNotification(item)
            runCatching { onDueSendMessage(item.chatJid, "Reminder: ${item.task}") }
            onLog("Reminder fired: ${item.task}")
        }
        jobs[id] = job
        return item
    }

    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        _reminders.update { list -> list.filterNot { it.id == id } }
    }

    private fun postReminderNotification(item: ReminderItem) {
        val openIntent = PendingIntent.getActivity(
            appContext,
            40,
            Intent(appContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(appContext, "wa_power_alerts")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Reminder")
            .setContentText(item.task)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.task))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            appContext.getSystemService(NotificationManager::class.java)?.notify(2003, notif)
        }
    }

    companion object {
        private val DURATION_REGEX = Regex("^(\\d+)([smhdSMHD])$")

        fun parseDurationSec(token: String): Long? {
            val m = DURATION_REGEX.matchEntire(token.trim()) ?: return null
            val n = m.groupValues[1].toLongOrNull() ?: return null
            if (n <= 0L) return null
            val unit = m.groupValues[2].lowercase()
            return when (unit) {
                "s" -> n
                "m" -> n * 60L
                "h" -> n * 3600L
                "d" -> n * 86400L
                else -> null
            }
        }
    }
}
