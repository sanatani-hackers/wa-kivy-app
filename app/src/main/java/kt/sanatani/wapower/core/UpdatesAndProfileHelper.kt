package kt.sanatani.wapower.core

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.db.normalizeJid
import org.json.JSONObject

data class StatusPosterGroup(
    val posterJid: String,
    val isMine: Boolean,
    val latestTs: Long,
    val items: List<MessageEntity>,
)

data class PrivacyOptionSpec(
    val settingKey: String,
    val label: String,
    val allowedValues: List<String>,
)

object UpdatesAndProfileHelper {

    val STATUS_BG_PALETTE: List<Long> = listOf(
        0xFF1A150E, // Deep Warm Gold Dark
        0xFF1F2C34, // Charcoal Slate
        0xFF1B3B2B, // Emerald Night
        0xFF1E2B48, // Midnight Cobalt
        0xFF3D1C2E, // Plum Noir
        0xFF4A2511, // Burnt Amber
    )

    val OFFICIAL_PRIVACY_ROWS: List<PrivacyOptionSpec> = listOf(
        PrivacyOptionSpec("last", "Last seen", listOf("all", "contacts", "contact_blacklist", "none")),
        PrivacyOptionSpec("online", "Who can see when I'm online", listOf("all", "match_last_seen")),
        PrivacyOptionSpec("profile", "Profile photo", listOf("all", "contacts", "contact_blacklist", "none")),
        PrivacyOptionSpec("status", "About bio", listOf("all", "contacts", "contact_blacklist", "none")),
        PrivacyOptionSpec("groupadd", "Groups", listOf("all", "contacts", "contact_blacklist")),
        PrivacyOptionSpec("calladd", "Call relaying / add", listOf("all", "known")),
    )

    fun privacyValueLabel(wire: String): String = when (wire.lowercase()) {
        "all" -> "Everyone"
        "contacts" -> "My contacts"
        "contact_blacklist" -> "Except..."
        "match_last_seen" -> "Same as last seen"
        "known" -> "Known contacts"
        "none" -> "Nobody"
        else -> wire.replaceFirstChar { it.uppercase() }
    }

    fun extractChannelInviteCode(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.endsWith("@newsletter", ignoreCase = true)) return ""
        val afterPath = when {
            "whatsapp.com/channel/" in trimmed -> trimmed.substringAfter("whatsapp.com/channel/")
            '/' in trimmed -> trimmed.substringAfterLast('/')
            else -> trimmed
        }
        return afterPath.substringBefore('?').substringBefore('#').trim()
    }

    fun groupStatusesByPoster(
        messages: List<MessageEntity>,
        selfJidRaw: String = "",
    ): List<StatusPosterGroup> {
        if (messages.isEmpty()) return emptyList()
        val selfDigits = selfJidRaw.substringBefore('@').substringBefore(':').filter { it.isDigit() }
        val mineList = ArrayList<MessageEntity>()
        val bySender = LinkedHashMap<String, MutableList<MessageEntity>>()

        for (msg in messages.sortedByDescending { it.ts }) {
            val sender = normalizeJid(msg.senderId)
            val senderDigits = sender.substringBefore('@').substringBefore(':').filter { it.isDigit() }
            val isMine = msg.fromMe ||
                sender == "me" ||
                (selfDigits.isNotBlank() && senderDigits == selfDigits)
            if (isMine) {
                mineList.add(msg)
            } else {
                val key = sender.ifBlank { "unknown_poster" }
                bySender.getOrPut(key) { ArrayList() }.add(msg)
            }
        }

        val out = ArrayList<StatusPosterGroup>()
        if (mineList.isNotEmpty()) {
            val asc = mineList.sortedBy { it.ts }
            out.add(
                StatusPosterGroup(
                    posterJid = selfJidRaw.ifBlank { "me" },
                    isMine = true,
                    latestTs = asc.last().ts,
                    items = asc,
                )
            )
        }
        val others = bySender.entries.map { (poster, items) ->
            val asc = items.sortedBy { it.ts }
            StatusPosterGroup(
                posterJid = poster,
                isMine = false,
                latestTs = asc.last().ts,
                items = asc,
            )
        }.sortedByDescending { it.latestTs }
        out.addAll(others)
        return out
    }

    fun formatSubscriberCount(count: Long): String = when {
        count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0).replace(".0M", "M")
        count >= 1_000L -> String.format("%.1fK", count / 1_000.0).replace(".0K", "K")
        else -> count.coerceAtLeast(0L).toString()
    }

    fun parseReactionCounts(reactionsJson: String): Map<String, Int> {
        if (reactionsJson.isBlank() || reactionsJson == "{}") return emptyMap()
        return runCatching {
            val obj = JSONObject(reactionsJson)
            val out = linkedMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optInt(k, 0)
                if (k.isNotBlank() && v > 0) out[k] = v
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun generateQrBitmap(content: String, sizePx: Int = 540): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (y in 0 until sizePx) {
                for (x in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }
}
