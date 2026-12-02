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

data class PinnedMessageInfo(
    val chatJid: String,
    val msgId: String,
    val preview: String,
    val senderLabel: String,
    val expiresAtSec: Long,
)

object WaPinnedMessageStore {
    private val _pinned = MutableStateFlow<Map<String, PinnedMessageInfo>>(emptyMap())
    val pinned: StateFlow<Map<String, PinnedMessageInfo>> = _pinned.asStateFlow()

    fun pin(chatJid: String, msgId: String, preview: String, senderLabel: String, durationSeconds: Int) {
        val key = normalizeJid(chatJid)
        if (key.isBlank() || msgId.isBlank()) return
        if (durationSeconds <= 0) {
            unpin(key)
            return
        }
        val exp = (System.currentTimeMillis() / 1000L) + durationSeconds.toLong()
        _pinned.update { it + (key to PinnedMessageInfo(key, msgId, preview.take(120), senderLabel, exp)) }
    }

    fun unpin(chatJid: String) {
        val key = normalizeJid(chatJid)
        if (key.isBlank()) return
        _pinned.update { it - key }
    }
}

data class DecodedPollData(
    val question: String,
    val options: List<String>,
    val allowMultiple: Boolean,
)

object WaPollHelper {
    private const val PREFIX = "WAPOWER_POLL:"

    fun encode(question: String, options: List<String>, allowMultiple: Boolean): String {
        val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }
        val arr = org.json.JSONArray()
        cleanOpts.forEach { arr.put(it) }
        return PREFIX + org.json.JSONObject()
            .put("q", question.trim())
            .put("multi", allowMultiple)
            .put("opts", arr)
            .toString()
    }

    fun decode(body: String): DecodedPollData? {
        if (!body.startsWith(PREFIX)) return null
        return runCatching {
            val obj = org.json.JSONObject(body.removePrefix(PREFIX))
            val q = obj.optString("q").trim()
            val multi = obj.optBoolean("multi", false)
            val arr = obj.optJSONArray("opts") ?: org.json.JSONArray()
            val opts = buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
            if (q.isBlank()) null else DecodedPollData(q, opts, multi)
        }.getOrNull()
    }
}

data class DecodedLocationData(
    val latitude: Double,
    val longitude: Double,
    val name: String,
    val address: String,
)

object WaLocationHelper {
    private const val PREFIX = "WAPOWER_LOC:"

    fun encode(latitude: Double, longitude: Double, name: String, address: String): String {
        return PREFIX + org.json.JSONObject()
            .put("lat", latitude)
            .put("lng", longitude)
            .put("name", name.trim())
            .put("addr", address.trim())
            .toString()
    }

    fun decode(body: String): DecodedLocationData? {
        if (!body.startsWith(PREFIX)) return null
        return runCatching {
            val obj = org.json.JSONObject(body.removePrefix(PREFIX))
            DecodedLocationData(
                latitude = obj.optDouble("lat", 0.0),
                longitude = obj.optDouble("lng", 0.0),
                name = obj.optString("name"),
                address = obj.optString("addr"),
            )
        }.getOrNull()
    }

    fun buildMapsUri(lat: Double, lng: Double, label: String): String {
        val q = if (label.isNotBlank()) android.net.Uri.encode(label) else "$lat,$lng"
        return "https://maps.google.com/?q=$lat,$lng($q)"
    }
}

data class ChatStorageUsage(
    val chatJid: String,
    val chatName: String,
    val mediaBytes: Long,
    val mediaFiles: Int,
)
