package kt.sanatani.wapower.calls

import kt.sanatani.wapower.features.CallGuardConfig
import kt.sanatani.wapower.features.CallGuardMode

enum class CallGuardDecision {
    RING,
    ANSWER_MUSIC,
    REJECT,
}

class CallGuardEngine {

    fun evaluate(peerJidOrPhone: String, isVideo: Boolean, cfg: CallGuardConfig): CallGuardDecision {
        val callerDigits = normalizePhoneDigits(peerJidOrPhone)
        val blockedSet = cfg.blockedNumbers.map(::normalizePhoneDigits).filter { it.isNotEmpty() }.toSet()
        if (callerDigits.isNotEmpty() && matchesPhoneSet(callerDigits, blockedSet)) {
            return CallGuardDecision.REJECT
        }

        val vipSet = cfg.vipNumbers.map(::normalizePhoneDigits).filter { it.isNotEmpty() }.toSet()
        val isVip = callerDigits.isNotEmpty() && matchesPhoneSet(callerDigits, vipSet)

        if (!isVideo) {
            return when (cfg.voiceMode) {
                CallGuardMode.OFF -> CallGuardDecision.RING
                CallGuardMode.MUSIC -> CallGuardDecision.ANSWER_MUSIC
                CallGuardMode.REJECT -> CallGuardDecision.REJECT
                CallGuardMode.VIP -> if (isVip) CallGuardDecision.RING else CallGuardDecision.REJECT
            }
        }

        return when (cfg.videoMode.lowercase()) {
            "off" -> CallGuardDecision.RING
            "music" -> CallGuardDecision.ANSWER_MUSIC
            "reject" -> CallGuardDecision.REJECT
            else -> when (cfg.voiceMode) {
                CallGuardMode.OFF -> CallGuardDecision.RING
                CallGuardMode.MUSIC -> CallGuardDecision.ANSWER_MUSIC
                CallGuardMode.REJECT -> CallGuardDecision.REJECT
                CallGuardMode.VIP -> if (isVip) CallGuardDecision.RING else CallGuardDecision.REJECT
            }
        }
    }

    companion object {
        internal fun normalizePhoneDigits(input: String): String =
            input.substringBefore('@').substringBefore(':').filter { it.isDigit() }

        private fun matchesPhoneSet(callerDigits: String, set: Set<String>): Boolean {
            if (callerDigits in set) return true
            return set.any { item ->
                item.length >= 7 && callerDigits.length >= 7 &&
                    (callerDigits.endsWith(item) || item.endsWith(callerDigits))
            }
        }
    }
}
