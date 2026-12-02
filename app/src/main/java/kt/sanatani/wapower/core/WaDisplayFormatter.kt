package kt.sanatani.wapower.core

import kt.sanatani.wapower.db.normalizeJid
import java.security.MessageDigest

object WaDisplayFormatter {

    fun isStatusBroadcast(jid: String?): Boolean =
        normalizeJid(jid).equals("status@broadcast", ignoreCase = true)

    fun isNamelessRawLid(jid: String, fullName: String?, pushName: String?, phone: String?): Boolean {
        val clean = normalizeJid(jid)
        if (!clean.endsWith("@lid", ignoreCase = true)) return false
        val hasRealFull = !fullName.isNullOrBlank() && !isRawJidLike(fullName, clean)
        val hasRealPush = !pushName.isNullOrBlank() && !isRawJidLike(pushName, clean)
        val hasPhone = !phone.isNullOrBlank() && phone.filter { it.isDigit() }.length >= 7
        return !hasRealFull && !hasRealPush && !hasPhone
    }

    fun phoneToChatJid(input: String): String {
        val trimmed = input.trim()
        if (trimmed.contains('@')) return normalizeJid(trimmed)
        val digits = trimmed.filter { it.isDigit() }
        return if (digits.length >= 6) "$digits@s.whatsapp.net" else ""
    }

    fun formatPhoneDisplay(rawDigitsOrJid: String): String {
        val rawUser = rawDigitsOrJid.substringBefore('@').substringBefore(':').filter { it.isDigit() }
        if (rawUser.length < 7) return rawDigitsOrJid.trim()
        return when {
            rawUser.length == 12 && rawUser.startsWith("91") -> {
                "+91 ${rawUser.substring(2, 7)} ${rawUser.substring(7)}"
            }
            rawUser.length == 11 && rawUser.startsWith("1") -> {
                "+1 ${rawUser.substring(1, 4)} ${rawUser.substring(4, 7)} ${rawUser.substring(7)}"
            }
            rawUser.length == 10 -> {
                "+$rawUser"
            }
            else -> "+$rawUser"
        }
    }

    fun resolveDisplayName(
        rawName: String,
        jid: String,
        contactFullName: String? = null,
        contactPushName: String? = null,
        contactPhone: String? = null,
    ): String {
        val cleanJid = normalizeJid(jid)
        val cleanedRaw = rawName.trim().takeUnless { isRawJidLike(it, cleanJid) }.orEmpty()
        val full = contactFullName?.trim()?.takeUnless { isRawJidLike(it, cleanJid) }.orEmpty()
        val push = contactPushName?.trim()?.takeUnless { isRawJidLike(it, cleanJid) }.orEmpty()

        if (cleanedRaw.isNotEmpty()) return cleanedRaw
        if (full.isNotEmpty()) return full
        if (push.isNotEmpty()) return push

        val phoneDigits = contactPhone.orEmpty().filter { it.isDigit() }
        if (phoneDigits.length >= 7) {
            return formatPhoneDisplay(phoneDigits)
        }

        return when {
            isStatusBroadcast(cleanJid) -> "Status Updates"
            cleanJid.endsWith("@s.whatsapp.net") -> formatPhoneDisplay(cleanJid)
            cleanJid.endsWith("@lid") -> {
                val user = cleanJid.substringBefore('@').ifBlank { cleanJid }
                if (user.length > 8) "Member • ${user.takeLast(6)}" else "Member • $user"
            }
            cleanJid.endsWith("@g.us") -> {
                val g = cleanJid.substringBefore('@').substringBefore('-')
                "Group • ${g.takeLast(6)}"
            }
            else -> cleanJid.ifBlank { "Unknown" }
        }
    }

    private fun isRawJidLike(value: String, normalizedJid: String): Boolean {
        if (value.isBlank()) return true
        val norm = normalizeJid(value)
        return norm == normalizedJid ||
            value.endsWith("@lid", ignoreCase = true) ||
            value.endsWith("@s.whatsapp.net", ignoreCase = true) ||
            value.endsWith("@g.us", ignoreCase = true) ||
            value == "status@broadcast"
    }

    fun hashVaultPin(pin: String): String {
        val clean = pin.trim()
        if (clean.isEmpty()) return ""
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("wapower_vault:$clean".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun inferSenderPlatform(msgId: String): String {
        val id = msgId.trim()
        if (id.isEmpty()) return "Unknown"
        return when {
            id.startsWith("local_", ignoreCase = true) -> "WA power (Local)"
            id.startsWith("3EB0", ignoreCase = true) -> "WhatsApp Web / Multi-Device"
            id.startsWith("3A", ignoreCase = true) -> "iOS (WhatsApp)"
            id.startsWith("2A", ignoreCase = true) -> "Business / Cloud API"
            id.length == 32 && id.all { it in '0'..'9' || it in 'A'..'F' } -> "Android (Official)"
            id.length in 18..24 && id.all { it in '0'..'9' || it in 'A'..'F' } -> "Desktop / Companion"
            else -> "WhatsApp Client"
        }
    }
}
