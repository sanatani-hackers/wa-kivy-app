package kt.sanatani.wapower.features

import kt.sanatani.wapower.calls.CallGuardDecision
import kt.sanatani.wapower.calls.CallGuardEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Sprint5FeaturesTest {

    @Test
    fun aiAssistant_detectsProviderFormatAndResolvesEndpointsCleanly() {
        val groq = AiConfig(
            format = AiFormat.AUTO,
            baseUrl = "https://api.groq.com/openai/v1/",
            model = "llama-3.3-70b-versatile",
        )
        assertEquals(AiFormat.OPENAI to "https://api.groq.com/openai/v1/chat/completions", AiAssistantFeature.resolveEndpointAndFormat(groq))

        val anthropic = AiConfig(
            format = AiFormat.AUTO,
            baseUrl = "https://api.anthropic.com/v1",
            model = "claude-sonnet-4-20250514",
        )
        assertEquals(AiFormat.ANTHROPIC to "https://api.anthropic.com/v1/messages", AiAssistantFeature.resolveEndpointAndFormat(anthropic))

        val anthropicRoot = AiConfig(
            format = AiFormat.ANTHROPIC,
            baseUrl = "https://proxy.example.com",
            model = "claude-3-7-sonnet",
        )
        assertEquals(AiFormat.ANTHROPIC to "https://proxy.example.com/v1/messages", AiAssistantFeature.resolveEndpointAndFormat(anthropicRoot))

        val gemini = AiConfig(
            format = AiFormat.AUTO,
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            model = "gemini-2.5-flash",
        )
        assertEquals(
            AiFormat.GEMINI to "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
            AiAssistantFeature.resolveEndpointAndFormat(gemini),
        )
    }

    @Test
    fun aiAssistant_parsesOpenAiAnthropicAndGeminiResponsesDefensively() {
        val openAiStr = """{"choices":[{"message":{"content":"Namaste from Groq"}}]}"""
        assertEquals("Namaste from Groq", AiAssistantFeature.parseAiResponseText(openAiStr))

        val openAiParts = """{"choices":[{"message":{"content":[{"type":"text","text":"Part 1 "},{"type":"text","text":"Part 2"}]}}]}"""
        assertEquals("Part 1 Part 2", AiAssistantFeature.parseAiResponseText(openAiParts))

        val anthropicJson = """{"content":[{"type":"text","text":"Claude reply"}]}"""
        assertEquals("Claude reply", AiAssistantFeature.parseAiResponseText(anthropicJson))

        val geminiJson = """{"candidates":[{"content":{"parts":[{"text":"Gemini "},{"text":"reply"}]}}]}"""
        assertEquals("Gemini reply", AiAssistantFeature.parseAiResponseText(geminiJson))
    }

    @Test
    fun callGuard_evaluatesVipBlockedVoiceAndVideoPolicies() {
        val engine = CallGuardEngine()
        val cfg = CallGuardConfig(
            voiceMode = CallGuardMode.VIP,
            videoMode = "same",
            vipNumbers = listOf("9876543210"),
            blockedNumbers = listOf("+911112223334"),
        )

        assertEquals(CallGuardDecision.REJECT, engine.evaluate("911112223334@s.whatsapp.net", false, cfg))
        assertEquals(CallGuardDecision.RING, engine.evaluate("919876543210@s.whatsapp.net", false, cfg))
        assertEquals(CallGuardDecision.REJECT, engine.evaluate("919999988888@s.whatsapp.net", false, cfg))

        val musicCfg = cfg.copy(voiceMode = CallGuardMode.MUSIC, videoMode = "off")
        assertEquals(CallGuardDecision.ANSWER_MUSIC, engine.evaluate("919999988888@s.whatsapp.net", false, musicCfg))
        assertEquals(CallGuardDecision.RING, engine.evaluate("919999988888@s.whatsapp.net", true, musicCfg))
    }

    @Test
    fun autoResponder_matchesRulesAndHonorsCooldownAndFromMe() {
        val ar = AutoResponderFeature(cooldownMs = 10_000L)
        val cfg = AutoResponderConfig(
            autoReplyEnabled = true,
            rules = listOf(
                AutoReplyRule("price", "Check catalog", exact = false),
                AutoReplyRule("hi", "Hello!", exact = true),
            ),
        )

        assertNull(ar.matchReply("c1@s.whatsapp.net", "what is the price?", fromMe = true, cfg = cfg, nowMs = 1000L))
        assertEquals("Check catalog", ar.matchReply("c1@s.whatsapp.net", "What is the PRICE?", fromMe = false, cfg = cfg, nowMs = 1000L))
        assertNull(ar.matchReply("c1@s.whatsapp.net", "price?", fromMe = false, cfg = cfg, nowMs = 5000L))
        assertEquals("Hello!", ar.matchReply("c2@s.whatsapp.net", "  Hi ", fromMe = false, cfg = cfg, nowMs = 5000L))
        assertNull(ar.matchReply("c3@s.whatsapp.net", "hi there", fromMe = false, cfg = cfg, nowMs = 5000L))
    }

    @Test
    fun commandRouter_parsesSupportedPrefixCommands() {
        assertTrue(CommandRouter.parseCommand("!ping") is ParsedCommand.Ping)
        assertTrue(CommandRouter.parseCommand("  !STATS ") is ParsedCommand.Stats)
        assertEquals(ParsedCommand.Echo("hello world"), CommandRouter.parseCommand("!echo hello world"))
        assertTrue(CommandRouter.parseCommand("!ai reset") is ParsedCommand.AiReset)
        assertEquals(ParsedCommand.AiChatToggle(true), CommandRouter.parseCommand("!ai on"))
        assertEquals(ParsedCommand.AiChatToggle(false), CommandRouter.parseCommand("!ai off"))
        assertEquals(ParsedCommand.AiAsk("explain quicksort"), CommandRouter.parseCommand("!ai explain quicksort"))
        assertEquals(ParsedCommand.Remind("15m", "check server"), CommandRouter.parseCommand("!remind 15m check server"))
        assertEquals(ParsedCommand.YtAction("kesariya"), CommandRouter.parseCommand("!yt kesariya"))
        assertEquals(ParsedCommand.YtDial("91999", "tum hi ho", false), CommandRouter.parseCommand("!yt dial 91999 tum hi ho"))
        assertEquals(ParsedCommand.YtDial("91999", "lofi", true), CommandRouter.parseCommand("!yt vcall 91999 lofi"))
        assertEquals(ParsedCommand.YtDial("here", "lofi", false), CommandRouter.parseCommand("!yt playcall lofi"))
        assertEquals(ParsedCommand.CallAction("pause"), CommandRouter.parseCommand("!call pause"))
        assertEquals(ParsedCommand.CallAction("dial", "91999"), CommandRouter.parseCommand("!call dial 91999"))
        assertNull(CommandRouter.parseCommand("normal message"))
    }

    @Test
    fun reminderFeature_parsesDurationsAccurately() {
        assertEquals(30L, ReminderFeature.parseDurationSec("30s"))
        assertEquals(300L, ReminderFeature.parseDurationSec("5m"))
        assertEquals(7200L, ReminderFeature.parseDurationSec("2H"))
        assertEquals(86400L, ReminderFeature.parseDurationSec("1d"))
        assertNull(ReminderFeature.parseDurationSec("0m"))
        assertNull(ReminderFeature.parseDurationSec("abc"))
    }
}
