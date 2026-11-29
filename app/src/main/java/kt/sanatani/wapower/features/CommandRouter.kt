package kt.sanatani.wapower.features

sealed interface ParsedCommand {
    data object Ping : ParsedCommand
    data object Stats : ParsedCommand
    data object Help : ParsedCommand
    data class Echo(val text: String) : ParsedCommand
    data class AiAsk(val prompt: String) : ParsedCommand
    data object AiReset : ParsedCommand
    data class AiChatToggle(val enabled: Boolean) : ParsedCommand
    data class Remind(val durationToken: String, val task: String) : ParsedCommand
    data class YtAction(val arg: String) : ParsedCommand
    data class YtDial(val target: String, val query: String, val isVideo: Boolean) : ParsedCommand
    data class CallAction(val action: String, val arg: String = "") : ParsedCommand
}

class CommandRouter {

    companion object {
        fun parseCommand(rawText: String): ParsedCommand? {
            val trimmed = rawText.trim()
            if (!trimmed.startsWith("!")) return null
            val parts = trimmed.split(Regex("\\s+"), limit = 2)
            val cmd = parts[0].lowercase()
            val arg = parts.getOrNull(1)?.trim().orEmpty()

            return when (cmd) {
                "!ping" -> ParsedCommand.Ping
                "!stats" -> ParsedCommand.Stats
                "!help" -> ParsedCommand.Help
                "!echo", "!say" -> if (arg.isNotEmpty()) ParsedCommand.Echo(arg) else null
                "!remind" -> {
                    val sub = arg.split(Regex("\\s+"), limit = 2)
                    val dur = sub.getOrNull(0).orEmpty()
                    val task = sub.getOrNull(1).orEmpty().trim()
                    if (dur.isNotEmpty() && task.isNotEmpty()) ParsedCommand.Remind(dur, task) else null
                }
                "!ai", "!groq" -> when {
                    arg.equals("reset", true) || arg.equals("clear", true) -> ParsedCommand.AiReset
                    arg.equals("on", true) -> ParsedCommand.AiChatToggle(true)
                    arg.equals("off", true) -> ParsedCommand.AiChatToggle(false)
                    arg.isNotEmpty() -> ParsedCommand.AiAsk(arg)
                    else -> null
                }
                "!yt", "!ytcall" -> {
                    if (arg.isEmpty()) return null
                    val sub = arg.split(Regex("\\s+"), limit = 3)
                    val subCmd = sub[0].lowercase()
                    when (subCmd) {
                        "dial" -> {
                            val tgt = sub.getOrNull(1).orEmpty()
                            val q = sub.getOrNull(2).orEmpty()
                            if (tgt.isNotEmpty() && q.isNotEmpty()) ParsedCommand.YtDial(tgt, q, false) else null
                        }
                        "vcall" -> {
                            val tgt = sub.getOrNull(1).orEmpty()
                            val q = sub.getOrNull(2).orEmpty()
                            if (tgt.isNotEmpty() && q.isNotEmpty()) ParsedCommand.YtDial(tgt, q, true) else null
                        }
                        "playcall" -> {
                            val q = arg.removePrefix("playcall").trim()
                            if (q.isNotEmpty()) ParsedCommand.YtDial("here", q, false) else null
                        }
                        else -> ParsedCommand.YtAction(arg)
                    }
                }
                "!call", "!music" -> {
                    if (arg.isEmpty()) return null
                    val sub = arg.split(Regex("\\s+"), limit = 2)
                    ParsedCommand.CallAction(sub[0].lowercase(), sub.getOrNull(1)?.trim().orEmpty())
                }
                else -> null
            }
        }
    }
}
