package io.github.luoyunze.readinglist.cli

/** A command name and the options that followed it, already split into name/value pairs. */
data class ParsedArgs(val command: String, val options: Map<String, String>) {
    fun value(name: String): String? = options[name]

    fun has(name: String): Boolean = options.containsKey(name)
}

sealed class ParseResult {
    data class Ok(val args: ParsedArgs) : ParseResult()

    data class Invalid(val message: String) : ParseResult()
}

/** Raised for anything the user got wrong on the command line; mapped to exit code 1. */
class UsageException(message: String) : Exception(message)

/**
 * Splits the argument array by hand rather than through a library: the grammar is small,
 * and hand-parsing keeps the failure messages in the same voice as the rest of the tool.
 */
object ArgParser {
    private const val PREFIX = "--"

    fun parse(raw: Array<String>): ParseResult = try {
        ParseResult.Ok(parseOrThrow(raw))
    } catch (e: UsageException) {
        ParseResult.Invalid(e.message ?: "invalid arguments")
    }

    private fun parseOrThrow(raw: Array<String>): ParsedArgs {
        val command = raw.firstOrNull() ?: invalid("no command given; try help")
        if (command.startsWith(PREFIX)) invalid("expected a command, found \"$command\"")
        val options = mutableMapOf<String, String>()
        var index = 1
        while (index < raw.size) {
            val flag = readFlag(raw, index)
            if (options.containsKey(flag.name)) invalid("--${flag.name} given twice")
            options[flag.name] = flag.value
            index += flag.consumed
        }
        return ParsedArgs(command, options)
    }

    private fun readFlag(raw: Array<String>, index: Int): Flag {
        val token = raw[index]
        if (!token.startsWith(PREFIX)) invalid("unexpected argument \"$token\"")
        val body = token.substring(PREFIX.length)
        if (body.isEmpty()) invalid("empty option name")
        val separator = body.indexOf('=')
        if (separator == 0) invalid("empty option name")
        return if (separator > 0) {
            val value = body.substring(separator + 1)
            if (value.isEmpty()) invalid("--${body.substring(0, separator)} needs a value")
            Flag(body.substring(0, separator), value, 1)
        } else {
            val next = raw.getOrNull(index + 1)
            if (next == null || next.startsWith(PREFIX)) invalid("--$body needs a value")
            Flag(body, next, 2)
        }
    }

    private fun invalid(message: String): Nothing = throw UsageException(message)

    private data class Flag(val name: String, val value: String, val consumed: Int)
}
