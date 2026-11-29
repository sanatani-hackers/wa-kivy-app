package kt.sanatani.wapower.core

import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.ui.components.WaMarkdown

enum class MuteDurationOption(val label: String, val seconds: Long) {
    HOURS_8("8 hours", 8L * 3600L),
    WEEK_1("1 week", 7L * 86400L),
    ALWAYS("Always", 10L * 365L * 86400L),
}

enum class DisappearingOption(val label: String, val seconds: Long) {
    OFF("Off", 0L),
    HOURS_24("24 hours", 86400L),
    DAYS_7("7 days", 7L * 86400L),
    DAYS_90("90 days", 90L * 86400L),
    ;

    companion object {
        fun labelForSeconds(seconds: Long): String = when {
            seconds <= 0L -> OFF.label
            seconds == HOURS_24.seconds -> HOURS_24.label
            seconds == DAYS_7.seconds -> DAYS_7.label
            seconds == DAYS_90.seconds -> DAYS_90.label
            seconds < 3600L -> "${(seconds / 60L).coerceAtLeast(1)} min"
            seconds < 86400L -> "${seconds / 3600L} hours"
            else -> "${seconds / 86400L} days"
        }
    }
}

data class ChatLinkItem(
    val message: MessageEntity,
    val url: String,
)

object ChatSearchHelper {

    fun findMatchingMessageIds(messages: List<MessageEntity>, query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return messages.asReversed()
            .filter { msg ->
                val text = if (msg.isDeleted && msg.originalBody.isNotBlank()) {
                    msg.originalBody
                } else {
                    msg.body
                }
                text.lowercase().contains(q)
            }
            .map { it.id }
    }

    fun extractChatLinks(messages: List<MessageEntity>): List<ChatLinkItem> {
        val out = ArrayList<ChatLinkItem>()
        for (msg in messages.asReversed()) {
            val text = if (msg.isDeleted && msg.originalBody.isNotBlank()) msg.originalBody else msg.body
            if (text.isBlank()) continue
            val urls = WaMarkdown.extractUrls(text)
            for (url in urls) {
                out.add(ChatLinkItem(message = msg, url = url))
            }
        }
        return out
    }

    fun filterChatMedia(messages: List<MessageEntity>): List<MessageEntity> =
        messages.asReversed().filter { m ->
            (m.msgType == "image" || m.msgType == "video" || m.msgType == "sticker") &&
                m.mediaPath.isNotBlank()
        }

    fun filterChatDocs(messages: List<MessageEntity>): List<MessageEntity> =
        messages.asReversed().filter { m ->
            m.msgType == "document" || m.msgType == "audio"
        }

    fun formatMuteRemainingLabel(
        mutedUntilSec: Long,
        nowSec: Long = System.currentTimeMillis() / 1000L,
    ): String {
        val remaining = mutedUntilSec - nowSec
        if (remaining <= 0L) return "Off"
        return when {
            remaining > 365L * 86400L -> "Muted always"
            remaining >= 86400L -> "Muted (${remaining / 86400L}d left)"
            remaining >= 3600L -> "Muted (${remaining / 3600L}h left)"
            else -> "Muted (${(remaining / 60L).coerceAtLeast(1L)}m left)"
        }
    }
}
