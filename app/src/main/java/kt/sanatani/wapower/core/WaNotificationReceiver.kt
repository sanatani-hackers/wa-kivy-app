package kt.sanatani.wapower.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WaNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val chatJid = intent.getStringExtra(WaNotificationHelper.EXTRA_CHAT_JID).orEmpty()
        if (chatJid.isBlank()) return

        WaClientManager.init(context.applicationContext)
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        when (intent.action) {
            ACTION_MARK_READ -> {
                scope.launch {
                    runCatching {
                        WaClientManager.repository.markChatRead(chatJid, force = true)
                        WaNotificationHelper.clearChatNotification(context.applicationContext, chatJid)
                    }
                    pendingResult.finish()
                }
            }

            ACTION_DIRECT_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(WaNotificationHelper.KEY_DIRECT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                if (replyText.isEmpty()) {
                    pendingResult.finish()
                    return
                }
                scope.launch {
                    runCatching {
                        val ok = WaClientManager.repository.sendTextMessage(chatJid, replyText)
                        if (ok) {
                            WaClientManager.repository.markChatRead(chatJid, force = false)
                            WaNotificationHelper.clearChatNotification(context.applicationContext, chatJid)
                        }
                    }
                    pendingResult.finish()
                }
            }

            else -> pendingResult.finish()
        }
    }

    companion object {
        const val ACTION_DIRECT_REPLY = "kt.sanatani.wapower.action.DIRECT_REPLY"
        const val ACTION_MARK_READ = "kt.sanatani.wapower.action.MARK_READ"
    }
}
