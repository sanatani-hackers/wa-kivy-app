package kt.sanatani.wapower.core

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.normalizeJid
import kotlin.math.abs

object WaUxPolishHelper {

    private val GROUP_SENDER_PALETTE = listOf(
        Color(0xFFE5C17B), // Warm Gold
        Color(0xFF7CE0A8), // Soft Mint
        Color(0xFF79B8FF), // Sky Blue
        Color(0xFFFF8B7B), // Coral
        Color(0xFFC792EA), // Lavender
        Color(0xFFFFCB6B), // Amber
        Color(0xFF64DFDF), // Cyan Teal
        Color(0xFFF78C6C), // Warm Peach
    )

    private val STATUS_BG_PALETTE = listOf(
        Color(0xFF1A150E),
        Color(0xFF12231B),
        Color(0xFF1E1729),
        Color(0xFF281914),
        Color(0xFF13202B),
        Color(0xFF221A14),
    )

    const val EDIT_WINDOW_SEC = 900L // 15 minutes
    const val REVOKE_WINDOW_SEC = 216_000L // 2 days 12 hours

    fun senderColorForJid(senderJid: String): Color {
        val norm = normalizeJid(senderJid)
        if (norm.isBlank()) return GROUP_SENDER_PALETTE[0]
        val idx = abs(norm.hashCode()) % GROUP_SENDER_PALETTE.size
        return GROUP_SENDER_PALETTE[idx]
    }

    fun canEditWithinWindow(
        msgTsSec: Long,
        nowSec: Long = System.currentTimeMillis() / 1000L,
    ): Boolean {
        if (msgTsSec <= 0L) return true
        return (nowSec - msgTsSec) <= EDIT_WINDOW_SEC
    }

    fun canDeleteForEveryone(
        msgTsSec: Long,
        nowSec: Long = System.currentTimeMillis() / 1000L,
    ): Boolean {
        if (msgTsSec <= 0L) return true
        return (nowSec - msgTsSec) <= REVOKE_WINDOW_SEC
    }

    fun groupMembersSubtitle(
        messages: List<MessageEntity>,
        resolveName: (String) -> String,
        maxNames: Int = 3,
    ): String {
        val names = LinkedHashSet<String>()
        for (i in messages.indices.reversed()) {
            val m = messages[i]
            if (m.fromMe) continue
            val n = resolveName(m.senderId).trim()
            if (n.isNotEmpty() && !n.equals("Member", ignoreCase = true)) {
                names += n
                if (names.size >= maxNames) break
            }
        }
        return if (names.isEmpty()) "Group conversation" else names.joinToString(", ")
    }

    fun statusBackgroundColor(seed: String): Color {
        if (seed.isBlank()) return STATUS_BG_PALETTE[0]
        return STATUS_BG_PALETTE[abs(seed.hashCode()) % STATUS_BG_PALETTE.size]
    }
}

object WaDraftStore {
    private val _drafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val drafts: StateFlow<Map<String, String>> = _drafts.asStateFlow()

    fun getDraft(chatJid: String): String = _drafts.value[normalizeJid(chatJid)].orEmpty()

    fun setDraft(chatJid: String, text: String) {
        val key = normalizeJid(chatJid)
        if (key.isBlank()) return
        _drafts.update { cur ->
            if (text.isBlank()) cur - key else cur + (key to text)
        }
    }

    fun clearAll() {
        _drafts.value = emptyMap()
    }
}
