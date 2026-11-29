package kt.sanatani.wapower.core

import kt.sanatani.wapower.db.normalizeJid
import java.security.MessageDigest

object WaDisplayFormatter {

    fun isStatusBroadcast(jid: String?): Boolean =
        normalizeJid(jid).equals("status@broadcast", ignoreCase = true)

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
}
