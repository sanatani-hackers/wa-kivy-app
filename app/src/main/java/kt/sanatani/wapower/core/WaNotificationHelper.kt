package kt.sanatani.wapower.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import kt.sanatani.wapower.MainActivity
import kt.sanatani.wapower.R
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object WaNotificationHelper {

    const val CHANNEL_MESSAGES = "wa_messages_v1"
    const val CHANNEL_GROUPS = "wa_groups_v1"
    const val CHANNEL_HIDDEN = "wa_hidden_vault_v1"
    private const val GROUP_KEY_CHATS = "wa_chats_group"
    private const val SUMMARY_ID = 1999
    const val KEY_DIRECT_REPLY = "key_wa_direct_reply"
    const val EXTRA_CHAT_JID = "extra_notif_chat_jid"
    const val EXTRA_OPEN_CHAT_JID = "extra_open_chat_jid"

    data class MessageLine(
        val senderName: String,
        val text: String,
        val timestampMs: Long,
        val senderAvatarPath: String = "",
    )

    private val chatHistory = ConcurrentHashMap<String, MutableList<MessageLine>>()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(CHANNEL_MESSAGES, "Direct Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Incoming 1:1 WhatsApp messages"
                enableVibration(true)
            },
            NotificationChannel(CHANNEL_GROUPS, "Group Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Incoming WhatsApp group messages"
                enableVibration(true)
            },
            NotificationChannel(CHANNEL_HIDDEN, "Protected Alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Discreet alerts for locked vault conversations"
                setShowBadge(false)
            },
        )
        nm.createNotificationChannels(channels)
    }

    fun postIncomingMessageNotification(
        context: Context,
        chatJid: String,
        chatTitle: String,
        senderName: String,
        messageText: String,
        timestampSec: Long,
        isGroup: Boolean,
        isHiddenVault: Boolean,
        avatarPath: String = "",
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannels(context)
        val nm = NotificationManagerCompat.from(context)
        val notifId = notifIdForChat(chatJid)

        if (isHiddenVault) {
            val openAppIntent = PendingIntent.getActivity(
                context,
                notifId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val hiddenNotif = NotificationCompat.Builder(context, CHANNEL_HIDDEN)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("WA power")
                .setContentText("New hidden message")
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent)
                .build()
            nm.notify(notifId, hiddenNotif)
            return
        }

        val line = MessageLine(
            senderName = senderName.ifBlank { chatTitle },
            text = messageText.ifBlank { "New message" },
            timestampMs = (if (timestampSec > 0L) timestampSec * 1000L else System.currentTimeMillis()),
            senderAvatarPath = avatarPath,
        )
        val lines = chatHistory.compute(chatJid) { _, existing ->
            val list = existing ?: mutableListOf()
            list.add(line)
            if (list.size > 6) list.removeAt(0)
            list
        } ?: listOf(line)

        val mePerson = Person.Builder().setName("You").setKey("me").build()
        val style = NotificationCompat.MessagingStyle(mePerson)
            .setGroupConversation(isGroup)
            .also { if (isGroup) it.setConversationTitle(chatTitle) }

        val cachedIcon = loadCircularAvatarIcon(avatarPath)
        for (item in lines) {
            val senderPerson = Person.Builder()
                .setName(item.senderName)
                .setKey("${chatJid}_${item.senderName}")
                .apply { if (cachedIcon != null) setIcon(cachedIcon) }
                .build()
            style.addMessage(item.text, item.timestampMs, senderPerson)
        }

        val openChatPending = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_CHAT_JID, chatJid)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val remoteInput = RemoteInput.Builder(KEY_DIRECT_REPLY)
            .setLabel("Reply")
            .build()

        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPending = PendingIntent.getBroadcast(
            context,
            notifId + 10_000,
            Intent(context, WaNotificationReceiver::class.java).apply {
                action = WaNotificationReceiver.ACTION_DIRECT_REPLY
                putExtra(EXTRA_CHAT_JID, chatJid)
            },
            replyFlags,
        )
        val replyAction = NotificationCompat.Action.Builder(
            0,
            "Reply",
            replyPending,
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        val markReadPending = PendingIntent.getBroadcast(
            context,
            notifId + 20_000,
            Intent(context, WaNotificationReceiver::class.java).apply {
                action = WaNotificationReceiver.ACTION_MARK_READ
                putExtra(EXTRA_CHAT_JID, chatJid)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val markReadAction = NotificationCompat.Action.Builder(
            0,
            "Mark as read",
            markReadPending,
        ).build()

        val channelId = if (isGroup) CHANNEL_GROUPS else CHANNEL_MESSAGES
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY_CHATS)
            .setAutoCancel(true)
            .setContentIntent(openChatPending)
            .addAction(replyAction)
            .addAction(markReadAction)

        nm.notify(notifId, builder.build())

        if (chatHistory.size > 1) {
            val totalMsgs = chatHistory.values.sumOf { it.size }
            val summary = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("WA power")
                .setContentText("$totalMsgs new messages across ${chatHistory.size} chats")
                .setGroup(GROUP_KEY_CHATS)
                .setGroupSummary(true)
                .setAutoCancel(true)
                .build()
            nm.notify(SUMMARY_ID, summary)
        }
    }

    fun clearChatNotification(context: Context, chatJid: String) {
        chatHistory.remove(chatJid)
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(notifIdForChat(chatJid))
        if (chatHistory.isEmpty()) {
            nm.cancel(SUMMARY_ID)
        }
    }

    fun notifIdForChat(chatJid: String): Int = 2000 + (abs(chatJid.hashCode()) % 100_000)

    private fun loadCircularAvatarIcon(path: String): IconCompat? {
        if (path.isBlank() || path.startsWith("http", ignoreCase = true)) return null
        val f = File(path)
        if (!f.exists() || f.length() <= 0L) return null
        return runCatching {
            val raw = BitmapFactory.decodeFile(f.absolutePath) ?: return null
            val size = 128
            val scaled = Bitmap.createScaledBitmap(raw, size, size, true)
            if (scaled !== raw) raw.recycle()
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, size, size)
            canvas.drawARGB(0, 0, 0, 0)
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, rect, rect, paint)
            scaled.recycle()
            IconCompat.createWithBitmap(out)
        }.getOrNull()
    }
}
