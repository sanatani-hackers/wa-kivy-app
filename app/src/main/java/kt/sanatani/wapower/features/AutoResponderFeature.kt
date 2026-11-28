package kt.sanatani.wapower.features

import java.util.concurrent.ConcurrentHashMap

class AutoResponderFeature(
    private val cooldownMs: Long = 10_000L,
) {
    private val lastReplyAt = ConcurrentHashMap<String, Long>()

    fun matchReply(
        chatJid: String,
        incomingText: String,
        fromMe: Boolean,
        cfg: AutoResponderConfig,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        if (fromMe || !cfg.autoReplyEnabled || cfg.rules.isEmpty()) return null
        val normText = incomingText.trim().lowercase()
        if (normText.isEmpty()) return null

        val prev = lastReplyAt[chatJid]
        if (prev != null && nowMs - prev < cooldownMs) return null

        for (rule in cfg.rules) {
            val kw = rule.keyword.trim().lowercase()
            if (kw.isEmpty()) continue
            val matched = if (rule.exact) normText == kw else kw in normText
            if (matched) {
                lastReplyAt[chatJid] = nowMs
                return rule.reply
            }
        }
        return null
    }
}
