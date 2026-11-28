package kt.sanatani.wapower.features

sealed interface ParsedCommand {
    data object Ping : ParsedCommand
    data object Stats : ParsedCommand
    data object Help : ParsedCommand
    data class Echo(val text: String) : ParsedCommand
    data class AiAsk(val prompt: String) : ParsedCommand
    data object AiReset : ParsedCommand
    data class YtAction(val arg: String) : ParsedCommand
    data class CallAction(val action: String) : ParsedCommand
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
                "!ai", "!groq" -> {
                    if (arg.equals("reset", ignoreCase = true) || arg.equals("clear", ignoreCase = true)) {
                        ParsedCommand.AiReset
                    } else if (arg.isNotEmpty()) {
                        ParsedCommand.AiAsk(arg)
                    } else {
                        null
                    }
                }
                "!yt", "!ytcall" -> if (arg.isNotEmpty()) ParsedCommand.YtAction(arg) else null
                "!call", "!music" -> if (arg.isNotEmpty()) ParsedCommand.CallAction(arg) else null
                else -> null
            }
        }
    }
}
