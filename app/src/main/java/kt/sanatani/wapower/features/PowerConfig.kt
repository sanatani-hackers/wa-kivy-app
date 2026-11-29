package kt.sanatani.wapower.features

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.powerDataStore: DataStore<Preferences> by preferencesDataStore(name = "wa_power_tools")

enum class AiFormat(val label: String) {
    AUTO("Auto"),
    OPENAI("OpenAI"),
    ANTHROPIC("Anthropic"),
    GEMINI("Gemini"),
}

enum class CallGuardMode(val label: String) {
    OFF("Off"),
    MUSIC("Music"),
    REJECT("Reject"),
    VIP("VIP"),
}

data class AntiFeaturesConfig(
    val antiDeleteEnabled: Boolean = true,
    val antiDeleteNotify: Boolean = true,
    val antiViewOnceEnabled: Boolean = true,
)

data class AiConfig(
    val enabled: Boolean = false,
    val autoReplyDms: Boolean = false,
    val allowFromOthers: Boolean = false,
    val format: AiFormat = AiFormat.AUTO,
    val baseUrl: String = "https://api.groq.com/openai/v1",
    val apiKey: String = "",
    val model: String = "llama-3.3-70b-versatile",
    val systemPrompt: String = DEFAULT_AI_PERSONA,
    val autoReplyChats: Set<String> = emptySet(),
) {
    companion object {
        const val DEFAULT_AI_PERSONA =
            "You are a helpful assistant chatting on WhatsApp. Reply in the same language and style as the user (Hinglish if they write Hinglish). Be concise. Plain text with WhatsApp formatting (*bold*, _italic_), no markdown tables or headings."
    }
}

data class CallGuardConfig(
    val voiceMode: CallGuardMode = CallGuardMode.OFF,
    val videoMode: String = "same", // same | music | reject | off
    val holdQueryOrUrl: String = "lofi hip hop beats",
    val autoDelaySec: Float = 1.2f,
    val vipNumbers: List<String> = emptyList(),
    val blockedNumbers: List<String> = emptyList(),
    val replyOnAnswer: String = "",
    val replyOnReject: String = "",
)

data class AutoReplyRule(
    val keyword: String,
    val reply: String,
    val exact: Boolean = false,
)

data class AutoResponderConfig(
    val commandsEnabled: Boolean = true,
    val allowCommandsFromOthers: Boolean = false,
    val autoReplyEnabled: Boolean = false,
    val rules: List<AutoReplyRule> = emptyList(),
)

data class PowerToolsState(
    val anti: AntiFeaturesConfig = AntiFeaturesConfig(),
    val ai: AiConfig = AiConfig(),
    val callGuard: CallGuardConfig = CallGuardConfig(),
    val responder: AutoResponderConfig = AutoResponderConfig(),
    val appDndEnabled: Boolean = false,
    val hiddenChatJids: Set<String> = emptySet(),
    val pinnedChatJids: Set<String> = emptySet(),
    val vaultPinHash: String = "",
    val blueTickAfterReplyJids: Set<String> = emptySet(),
    val chatGhostReadAlwaysJids: Set<String> = emptySet(),
    val freezeLastSeen: Boolean = false,
    val livePresenceToasts: Boolean = false,
    val fakeRejectSilentJids: Set<String> = emptySet(),
    val fakeRejectBusyJids: Set<String> = emptySet(),
)

class PowerSettingsStore(context: Context) {
    private val store = context.applicationContext.powerDataStore

    val state: Flow<PowerToolsState> = store.data.map { prefs ->
        PowerToolsState(
            anti = AntiFeaturesConfig(
                antiDeleteEnabled = prefs[K_ANTI_DELETE] ?: true,
                antiDeleteNotify = prefs[K_ANTI_DELETE_NOTIFY] ?: true,
                antiViewOnceEnabled = prefs[K_ANTI_VIEW_ONCE] ?: true,
            ),
            ai = AiConfig(
                enabled = prefs[K_AI_ENABLED] ?: false,
                autoReplyDms = prefs[K_AI_AUTO_DMS] ?: false,
                allowFromOthers = prefs[K_AI_ALLOW_OTHERS] ?: false,
                format = runCatching {
                    AiFormat.valueOf(prefs[K_AI_FORMAT] ?: AiFormat.AUTO.name)
                }.getOrDefault(AiFormat.AUTO),
                baseUrl = prefs[K_AI_BASE_URL] ?: "https://api.groq.com/openai/v1",
                apiKey = prefs[K_AI_API_KEY] ?: "",
                model = prefs[K_AI_MODEL] ?: "llama-3.3-70b-versatile",
                systemPrompt = prefs[K_AI_PERSONA] ?: AiConfig.DEFAULT_AI_PERSONA,
                autoReplyChats = decodeStringList(prefs[K_AI_CHATS_JSON]).toSet(),
            ),
            callGuard = CallGuardConfig(
                voiceMode = runCatching {
                    CallGuardMode.valueOf(prefs[K_CG_VOICE_MODE] ?: CallGuardMode.OFF.name)
                }.getOrDefault(CallGuardMode.OFF),
                videoMode = prefs[K_CG_VIDEO_MODE] ?: "same",
                holdQueryOrUrl = prefs[K_CG_HOLD_QUERY] ?: "lofi hip hop beats",
                autoDelaySec = prefs[K_CG_DELAY] ?: 1.2f,
                vipNumbers = decodeStringList(prefs[K_CG_VIP_JSON]),
                blockedNumbers = decodeStringList(prefs[K_CG_BLOCK_JSON]),
                replyOnAnswer = prefs[K_CG_REPLY_ANSWER] ?: "",
                replyOnReject = prefs[K_CG_REPLY_REJECT] ?: "",
            ),
            responder = AutoResponderConfig(
                commandsEnabled = prefs[K_CMD_ENABLED] ?: true,
                allowCommandsFromOthers = prefs[K_CMD_OTHERS] ?: false,
                autoReplyEnabled = prefs[K_AR_ENABLED] ?: false,
                rules = decodeRules(prefs[K_AR_RULES_JSON]),
            ),
            appDndEnabled = prefs[K_APP_DND] ?: false,
            hiddenChatJids = decodeStringList(prefs[K_HIDDEN_CHATS_JSON]).toSet(),
            pinnedChatJids = decodeStringList(prefs[K_PINNED_CHATS_JSON]).toSet(),
            vaultPinHash = prefs[K_VAULT_PIN_HASH].orEmpty(),
            blueTickAfterReplyJids = decodeStringList(prefs[K_BLUE_AFTER_REPLY_JSON]).toSet(),
            chatGhostReadAlwaysJids = decodeStringList(prefs[K_CHAT_GHOST_READ_JSON]).toSet(),
            freezeLastSeen = prefs[K_FREEZE_LAST_SEEN] ?: false,
            livePresenceToasts = prefs[K_LIVE_PRESENCE_TOASTS] ?: false,
            fakeRejectSilentJids = decodeStringList(prefs[K_FAKE_REJECT_SILENT_JSON]).toSet(),
            fakeRejectBusyJids = decodeStringList(prefs[K_FAKE_REJECT_BUSY_JSON]).toSet(),
        )
    }

    suspend fun updateAnti(transform: (AntiFeaturesConfig) -> AntiFeaturesConfig) {
        store.edit { prefs ->
            val cur = AntiFeaturesConfig(
                antiDeleteEnabled = prefs[K_ANTI_DELETE] ?: true,
                antiDeleteNotify = prefs[K_ANTI_DELETE_NOTIFY] ?: true,
                antiViewOnceEnabled = prefs[K_ANTI_VIEW_ONCE] ?: true,
            )
            val next = transform(cur)
            prefs[K_ANTI_DELETE] = next.antiDeleteEnabled
            prefs[K_ANTI_DELETE_NOTIFY] = next.antiDeleteNotify
            prefs[K_ANTI_VIEW_ONCE] = next.antiViewOnceEnabled
        }
    }

    suspend fun updateAi(transform: (AiConfig) -> AiConfig) {
        store.edit { prefs ->
            val cur = AiConfig(
                enabled = prefs[K_AI_ENABLED] ?: false,
                autoReplyDms = prefs[K_AI_AUTO_DMS] ?: false,
                allowFromOthers = prefs[K_AI_ALLOW_OTHERS] ?: false,
                format = runCatching {
                    AiFormat.valueOf(prefs[K_AI_FORMAT] ?: AiFormat.AUTO.name)
                }.getOrDefault(AiFormat.AUTO),
                baseUrl = prefs[K_AI_BASE_URL] ?: "https://api.groq.com/openai/v1",
                apiKey = prefs[K_AI_API_KEY] ?: "",
                model = prefs[K_AI_MODEL] ?: "llama-3.3-70b-versatile",
                systemPrompt = prefs[K_AI_PERSONA] ?: AiConfig.DEFAULT_AI_PERSONA,
                autoReplyChats = decodeStringList(prefs[K_AI_CHATS_JSON]).toSet(),
            )
            val next = transform(cur)
            prefs[K_AI_ENABLED] = next.enabled
            prefs[K_AI_AUTO_DMS] = next.autoReplyDms
            prefs[K_AI_ALLOW_OTHERS] = next.allowFromOthers
            prefs[K_AI_FORMAT] = next.format.name
            prefs[K_AI_BASE_URL] = next.baseUrl.trim()
            prefs[K_AI_API_KEY] = next.apiKey.trim()
            prefs[K_AI_MODEL] = next.model.trim()
            prefs[K_AI_PERSONA] = next.systemPrompt
            prefs[K_AI_CHATS_JSON] = encodeStringList(next.autoReplyChats.toList())
        }
    }

    suspend fun updateCallGuard(transform: (CallGuardConfig) -> CallGuardConfig) {
        store.edit { prefs ->
            val cur = CallGuardConfig(
                voiceMode = runCatching {
                    CallGuardMode.valueOf(prefs[K_CG_VOICE_MODE] ?: CallGuardMode.OFF.name)
                }.getOrDefault(CallGuardMode.OFF),
                videoMode = prefs[K_CG_VIDEO_MODE] ?: "same",
                holdQueryOrUrl = prefs[K_CG_HOLD_QUERY] ?: "lofi hip hop beats",
                autoDelaySec = prefs[K_CG_DELAY] ?: 1.2f,
                vipNumbers = decodeStringList(prefs[K_CG_VIP_JSON]),
                blockedNumbers = decodeStringList(prefs[K_CG_BLOCK_JSON]),
                replyOnAnswer = prefs[K_CG_REPLY_ANSWER] ?: "",
                replyOnReject = prefs[K_CG_REPLY_REJECT] ?: "",
            )
            val next = transform(cur)
            prefs[K_CG_VOICE_MODE] = next.voiceMode.name
            prefs[K_CG_VIDEO_MODE] = next.videoMode
            prefs[K_CG_HOLD_QUERY] = next.holdQueryOrUrl
            prefs[K_CG_DELAY] = next.autoDelaySec.coerceIn(0f, 10f)
            prefs[K_CG_VIP_JSON] = encodeStringList(next.vipNumbers)
            prefs[K_CG_BLOCK_JSON] = encodeStringList(next.blockedNumbers)
            prefs[K_CG_REPLY_ANSWER] = next.replyOnAnswer
            prefs[K_CG_REPLY_REJECT] = next.replyOnReject
        }
    }

    suspend fun updateResponder(transform: (AutoResponderConfig) -> AutoResponderConfig) {
        store.edit { prefs ->
            val cur = AutoResponderConfig(
                commandsEnabled = prefs[K_CMD_ENABLED] ?: true,
                allowCommandsFromOthers = prefs[K_CMD_OTHERS] ?: false,
                autoReplyEnabled = prefs[K_AR_ENABLED] ?: false,
                rules = decodeRules(prefs[K_AR_RULES_JSON]),
            )
            val next = transform(cur)
            prefs[K_CMD_ENABLED] = next.commandsEnabled
            prefs[K_CMD_OTHERS] = next.allowCommandsFromOthers
            prefs[K_AR_ENABLED] = next.autoReplyEnabled
            prefs[K_AR_RULES_JSON] = encodeRules(next.rules)
        }
    }

    suspend fun replaceFrom(restored: Preferences) {
        store.edit { prefs ->
            prefs.clear()
            prefs += restored
        }
    }

    suspend fun setAppDnd(enabled: Boolean) {
        store.edit { prefs -> prefs[K_APP_DND] = enabled }
    }

    suspend fun setChatHidden(chatJid: String, hidden: Boolean) =
        mutateStringSetKey(K_HIDDEN_CHATS_JSON, chatJid, hidden)

    suspend fun setChatPinnedLocal(chatJid: String, pinned: Boolean) =
        mutateStringSetKey(K_PINNED_CHATS_JSON, chatJid, pinned)

    suspend fun setBlueTickAfterReply(chatJid: String, enabled: Boolean) =
        mutateStringSetKey(K_BLUE_AFTER_REPLY_JSON, chatJid, enabled)

    suspend fun setChatGhostReadAlways(chatJid: String, enabled: Boolean) =
        mutateStringSetKey(K_CHAT_GHOST_READ_JSON, chatJid, enabled)

    suspend fun setFakeRejectSilent(jid: String, enabled: Boolean) =
        mutateStringSetKey(K_FAKE_REJECT_SILENT_JSON, jid, enabled)

    suspend fun setFakeRejectBusy(jid: String, enabled: Boolean) =
        mutateStringSetKey(K_FAKE_REJECT_BUSY_JSON, jid, enabled)

    suspend fun setFreezeLastSeen(enabled: Boolean) {
        store.edit { prefs -> prefs[K_FREEZE_LAST_SEEN] = enabled }
    }

    suspend fun setLivePresenceToasts(enabled: Boolean) {
        store.edit { prefs -> prefs[K_LIVE_PRESENCE_TOASTS] = enabled }
    }

    suspend fun setVaultPinHash(hash: String) {
        store.edit { prefs -> prefs[K_VAULT_PIN_HASH] = hash }
    }

    private suspend fun mutateStringSetKey(
        key: Preferences.Key<String>,
        item: String,
        add: Boolean,
    ) {
        val clean = item.trim()
        if (clean.isEmpty()) return
        store.edit { prefs ->
            val cur = decodeStringList(prefs[key]).toMutableSet()
            if (add) cur.add(clean) else cur.remove(clean)
            prefs[key] = encodeStringList(cur.toList())
        }
    }

    companion object {
        private val K_APP_DND = booleanPreferencesKey("app_dnd_enabled")
        private val K_HIDDEN_CHATS_JSON = stringPreferencesKey("hidden_chats_json")
        private val K_PINNED_CHATS_JSON = stringPreferencesKey("pinned_chats_json")
        private val K_VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        private val K_BLUE_AFTER_REPLY_JSON = stringPreferencesKey("blue_tick_after_reply_json")
        private val K_CHAT_GHOST_READ_JSON = stringPreferencesKey("chat_ghost_read_json")
        private val K_FREEZE_LAST_SEEN = booleanPreferencesKey("freeze_last_seen")
        private val K_LIVE_PRESENCE_TOASTS = booleanPreferencesKey("live_presence_toasts")
        private val K_FAKE_REJECT_SILENT_JSON = stringPreferencesKey("fake_reject_silent_json")
        private val K_FAKE_REJECT_BUSY_JSON = stringPreferencesKey("fake_reject_busy_json")
        private val K_ANTI_DELETE = booleanPreferencesKey("anti_delete_enabled")
        private val K_ANTI_DELETE_NOTIFY = booleanPreferencesKey("anti_delete_notify")
        private val K_ANTI_VIEW_ONCE = booleanPreferencesKey("anti_view_once_enabled")

        private val K_AI_ENABLED = booleanPreferencesKey("ai_enabled")
        private val K_AI_AUTO_DMS = booleanPreferencesKey("ai_auto_dms")
        private val K_AI_ALLOW_OTHERS = booleanPreferencesKey("ai_allow_others")
        private val K_AI_FORMAT = stringPreferencesKey("ai_format")
        private val K_AI_BASE_URL = stringPreferencesKey("ai_base_url")
        private val K_AI_API_KEY = stringPreferencesKey("ai_api_key")
        private val K_AI_MODEL = stringPreferencesKey("ai_model")
        private val K_AI_PERSONA = stringPreferencesKey("ai_persona")
        private val K_AI_CHATS_JSON = stringPreferencesKey("ai_chats_json")

        private val K_CG_VOICE_MODE = stringPreferencesKey("cg_voice_mode")
        private val K_CG_VIDEO_MODE = stringPreferencesKey("cg_video_mode")
        private val K_CG_HOLD_QUERY = stringPreferencesKey("cg_hold_query")
        private val K_CG_DELAY = floatPreferencesKey("cg_delay")
        private val K_CG_VIP_JSON = stringPreferencesKey("cg_vip_json")
        private val K_CG_BLOCK_JSON = stringPreferencesKey("cg_block_json")
        private val K_CG_REPLY_ANSWER = stringPreferencesKey("cg_reply_answer")
        private val K_CG_REPLY_REJECT = stringPreferencesKey("cg_reply_reject")

        private val K_CMD_ENABLED = booleanPreferencesKey("cmd_enabled")
        private val K_CMD_OTHERS = booleanPreferencesKey("cmd_others")
        private val K_AR_ENABLED = booleanPreferencesKey("ar_enabled")
        private val K_AR_RULES_JSON = stringPreferencesKey("ar_rules_json")

        internal fun decodeStringList(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i, "").trim().takeIf { it.isNotEmpty() }
                }
            }.getOrDefault(emptyList())
        }

        internal fun encodeStringList(items: List<String>): String =
            JSONArray(items.map { it.trim() }.filter { it.isNotEmpty() }.distinct()).toString()

        internal fun decodeRules(raw: String?): List<AutoReplyRule> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val kw = o.optString("kw", "").trim()
                    val rep = o.optString("rep", "").trim()
                    if (kw.isEmpty() || rep.isEmpty()) return@mapNotNull null
                    AutoReplyRule(keyword = kw, reply = rep, exact = o.optBoolean("exact", false))
                }
            }.getOrDefault(emptyList())
        }

        internal fun encodeRules(rules: List<AutoReplyRule>): String {
            val arr = JSONArray()
            for (r in rules) {
                if (r.keyword.isBlank() || r.reply.isBlank()) continue
                arr.put(
                    JSONObject().apply {
                        put("kw", r.keyword.trim())
                        put("rep", r.reply.trim())
                        put("exact", r.exact)
                    }
                )
            }
            return arr.toString()
        }
    }
}
