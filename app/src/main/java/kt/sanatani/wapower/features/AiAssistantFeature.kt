package kt.sanatani.wapower.features

import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class AiAssistantFeature(
    private val http: OkHttpClient = defaultOkHttpClient(),
) {
    private data class ChatTurn(
        val role: String, // "user" | "assistant"
        val text: String,
    )

    private data class ChatHistory(
        val turns: MutableList<ChatTurn> = mutableListOf(),
        var lastActiveMs: Long = System.currentTimeMillis(),
    )

    private val histories = ConcurrentHashMap<String, ChatHistory>()

    fun clearMemory(chatJid: String) {
        histories.remove(chatJid)
    }

    fun ask(
        chatJid: String,
        prompt: String,
        cfg: AiConfig,
        recordHistory: Boolean = true,
    ): Result<String> = runCatching {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Prompt cannot be empty" }
        require(cfg.apiKey.isNotBlank()) { "AI API key is missing" }
        require(cfg.baseUrl.isNotBlank()) { "AI Base URL is missing" }

        val (format, endpoint) = resolveEndpointAndFormat(cfg)
        val priorTurns = if (recordHistory) snapshotValidHistory(chatJid) else emptyList()
        val payload = buildRequestPayload(format, cfg, priorTurns, cleanPrompt)

        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(JSON_MT))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")

        when (format) {
            AiFormat.OPENAI -> reqBuilder.header("Authorization", "Bearer ${cfg.apiKey.trim()}")
            AiFormat.ANTHROPIC -> {
                reqBuilder.header("x-api-key", cfg.apiKey.trim())
                reqBuilder.header("anthropic-version", "2023-06-01")
            }
            AiFormat.GEMINI -> reqBuilder.header("x-goog-api-key", cfg.apiKey.trim())
            AiFormat.AUTO -> Unit
        }

        val raw = http.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val apiErr = extractErrorMessage(body)
                val msg = if (apiErr.isNotBlank()) "AI HTTP ${resp.code}: $apiErr" else "AI HTTP ${resp.code}"
                throw IllegalStateException(msg)
            }
            body
        }

        val answer = parseAiResponseText(raw)
        if (answer.isBlank()) {
            throw IllegalStateException("AI returned empty response")
        }

        if (recordHistory) {
            appendHistory(chatJid, cleanPrompt, answer)
        }
        answer
    }

    private fun snapshotValidHistory(chatJid: String): List<ChatTurn> {
        val now = System.currentTimeMillis()
        val entry = histories[chatJid] ?: return emptyList()
        synchronized(entry) {
            if (now - entry.lastActiveMs > HISTORY_TTL_MS) {
                entry.turns.clear()
                return emptyList()
            }
            return entry.turns.toList()
        }
    }

    private fun appendHistory(chatJid: String, userText: String, assistantText: String) {
        if (histories.size > MAX_CACHED_CHATS) {
            histories.clear()
        }
        val entry = histories.getOrPut(chatJid) { ChatHistory() }
        synchronized(entry) {
            entry.turns.add(ChatTurn("user", userText))
            entry.turns.add(ChatTurn("assistant", assistantText))
            val maxItems = MAX_TURNS * 2
            while (entry.turns.size > maxItems) {
                entry.turns.removeAt(0)
            }
            entry.lastActiveMs = System.currentTimeMillis()
        }
    }

    companion object {
        private val JSON_MT = "application/json; charset=utf-8".toMediaType()
        private const val MAX_TURNS = 8
        private const val HISTORY_TTL_MS = 30 * 60_000L
        private const val MAX_CACHED_CHATS = 200

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(4, 3, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        internal fun detectEffectiveFormat(cfg: AiConfig): AiFormat {
            if (cfg.format != AiFormat.AUTO) return cfg.format
            val url = cfg.baseUrl.trim().lowercase()
            val model = cfg.model.trim().lowercase()
            return when {
                "generativelanguage.googleapis.com" in url || ":generatecontent" in url -> AiFormat.GEMINI
                "api.anthropic.com" in url || ("/messages" in url && !url.endsWith("/chat/completions")) || model.startsWith("claude-") -> AiFormat.ANTHROPIC
                else -> AiFormat.OPENAI
            }
        }

        internal fun resolveEndpointAndFormat(cfg: AiConfig): Pair<AiFormat, String> {
            val fmt = detectEffectiveFormat(cfg)
            val base = cfg.baseUrl.trim().trimEnd('/')
            val endpoint = when (fmt) {
                AiFormat.OPENAI, AiFormat.AUTO -> {
                    if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                }
                AiFormat.ANTHROPIC -> {
                    when {
                        base.endsWith("/messages") -> base
                        base.endsWith("/v1") -> "$base/messages"
                        else -> "$base/v1/messages"
                    }
                }
                AiFormat.GEMINI -> {
                    val m = cfg.model.trim().ifBlank { "gemini-2.5-flash" }
                    when {
                        ":generatecontent" in base.lowercase() -> base
                        base.endsWith("/models") -> "$base/$m:generateContent"
                        else -> "$base/models/$m:generateContent"
                    }
                }
            }
            return fmt to endpoint
        }

        private fun buildRequestPayload(
            fmt: AiFormat,
            cfg: AiConfig,
            history: List<ChatTurn>,
            prompt: String,
        ): JSONObject {
            val sysPrompt = cfg.systemPrompt.trim().ifBlank { AiConfig.DEFAULT_AI_PERSONA }
            val model = cfg.model.trim().ifBlank {
                when (fmt) {
                    AiFormat.ANTHROPIC -> "claude-sonnet-4-20250514"
                    AiFormat.GEMINI -> "gemini-2.5-flash"
                    else -> "llama-3.3-70b-versatile"
                }
            }

            return when (fmt) {
                AiFormat.OPENAI, AiFormat.AUTO -> JSONObject().apply {
                    put("model", model)
                    val msgs = JSONArray()
                    msgs.put(JSONObject().put("role", "system").put("content", sysPrompt))
                    for (t in history) {
                        msgs.put(JSONObject().put("role", t.role).put("content", t.text))
                    }
                    msgs.put(JSONObject().put("role", "user").put("content", prompt))
                    put("messages", msgs)
                }

                AiFormat.ANTHROPIC -> JSONObject().apply {
                    put("model", model)
                    put("max_tokens", 1024)
                    put("system", sysPrompt)
                    val msgs = JSONArray()
                    for (t in history) {
                        msgs.put(JSONObject().put("role", t.role).put("content", t.text))
                    }
                    msgs.put(JSONObject().put("role", "user").put("content", prompt))
                    put("messages", msgs)
                }

                AiFormat.GEMINI -> JSONObject().apply {
                    put(
                        "systemInstruction",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", sysPrompt)),
                        ),
                    )
                    val contents = JSONArray()
                    for (t in history) {
                        val gRole = if (t.role == "assistant") "model" else "user"
                        contents.put(
                            JSONObject().apply {
                                put("role", gRole)
                                put("parts", JSONArray().put(JSONObject().put("text", t.text)))
                            },
                        )
                    }
                    contents.put(
                        JSONObject().apply {
                            put("role", "user")
                            put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                        },
                    )
                    put("contents", contents)
                }
            }
        }

        internal fun parseAiResponseText(rawJson: String): String {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return ""

            // 1. OpenAI shape: choices[0].message.content (string or parts array) / choices[0].text
            val choices = root.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val c0 = choices.optJSONObject(0)
                val msg = c0?.optJSONObject("message")
                if (msg != null) {
                    val contentVal = msg.opt("content")
                    when (contentVal) {
                        is String -> if (contentVal.isNotBlank()) return contentVal.trim()
                        is JSONArray -> {
                            val joined = buildString {
                                for (i in 0 until contentVal.length()) {
                                    val part = contentVal.optJSONObject(i)
                                    val txt = part?.optString("text", "").orEmpty()
                                    if (txt.isNotEmpty()) append(txt)
                                }
                            }.trim()
                            if (joined.isNotEmpty()) return joined
                        }
                    }
                }
                val legacyText = c0?.optString("text", "").orEmpty().trim()
                if (legacyText.isNotEmpty()) return legacyText
            }

            // 2. Anthropic shape: content[] -> text
            val anthropicContent = root.optJSONArray("content")
            if (anthropicContent != null && anthropicContent.length() > 0) {
                val joined = buildString {
                    for (i in 0 until anthropicContent.length()) {
                        val item = anthropicContent.optJSONObject(i) ?: continue
                        val txt = item.optString("text", "")
                        if (txt.isNotEmpty()) {
                            if (isNotEmpty()) append('\n')
                            append(txt)
                        }
                    }
                }.trim()
                if (joined.isNotEmpty()) return joined
            }

            // 3. Google Gemini shape: candidates[0].content.parts[].text
            val candidates = root.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val parts = candidates.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                if (parts != null && parts.length() > 0) {
                    val joined = buildString {
                        for (i in 0 until parts.length()) {
                            val txt = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                            if (txt.isNotEmpty()) append(txt)
                        }
                    }.trim()
                    if (joined.isNotEmpty()) return joined
                }
            }

            return ""
        }

        private fun extractErrorMessage(rawJson: String): String {
            return runCatching {
                val root = JSONObject(rawJson)
                root.optJSONObject("error")?.optString("message", "").orEmpty()
                    .ifBlank { root.optString("message", "") }
                    .trim()
            }.getOrDefault("")
        }
    }
}
