package io.github.luoyunze.readinglist.cli

import io.github.luoyunze.readinglist.domain.BookId
import io.github.luoyunze.readinglist.domain.DomainError
import io.github.luoyunze.readinglist.domain.Outcome
import io.github.luoyunze.readinglist.domain.ReadingStatus
import io.github.luoyunze.readinglist.persistence.BookStore
import io.github.luoyunze.readinglist.persistence.StorageException
import java.io.PrintStream
import java.nio.file.Path
import java.nio.file.Paths

object ExitCode {
    const val OK = 0
    const val USER = 1
    const val IO = 2
}

/** A refusal from the domain, carried to the boundary so the exit code is decided in one place. */
class DomainException(val error: DomainError) : Exception()

fun <T> Outcome<T>.orThrow(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> throw DomainException(error)
}

/**
 * The command layer: parse, dispatch, and be the only place that decides an exit code.
 * Exit codes are 0 for success, 1 for anything the user can fix, and 2 for a storage
 * failure, so a script can tell "you typed it wrong" from "the disk is unavailable".
 */
class Cli(
    private val out: PrintStream = System.out,
    private val err: PrintStream = System.err,
    dataPath: Path = Paths.get("books.json")
) {
    private val store = BookStore(dataPath)
    private val reads = ReadCommands(store, out)
    private val writes = WriteCommands(store, out)

    fun run(args: Array<String>): Int = when (val parsed = ArgParser.parse(args)) {
        is ParseResult.Invalid -> fail(parsed.message)
        is ParseResult.Ok -> attempt(parsed.args)
    }

    private fun attempt(args: ParsedArgs): Int = try {
        dispatch(args)
        ExitCode.OK
    } catch (e: UsageException) {
        fail(e.message ?: "invalid arguments")
    } catch (e: DomainException) {
        fail(describe(e.error))
    } catch (e: StorageException) {
        err.println("error: ${e.message}")
        ExitCode.IO
    }

    private fun dispatch(args: ParsedArgs) {
        val allowed = allowedOptions[args.command]
            ?: throw UsageException("unknown command \"${args.command}\"; try help")
        args.options.keys.firstOrNull { it !in allowed }
            ?.let { throw UsageException("--$it is not valid for ${args.command}") }
        when (args.command) {
            "add" -> writes.add(args)
            "update" -> writes.update(args)
            "remove" -> writes.remove(args)
            "list" -> reads.listBooks(args)
            "show" -> reads.show(args)
            "search" -> reads.search(args)
            "stats" -> reads.stats()
            else -> out.println(Usage.TEXT)
        }
    }

    private fun fail(message: String): Int {
        err.println("error: $message")
        return ExitCode.USER
    }

    private fun describe(error: DomainError): String = when (error) {
        is DomainError.ValidationError -> "invalid ${error.field}: ${error.reason}"
        is DomainError.DuplicateBook -> "already in the list: ${error.isbn}"
        is DomainError.BookNotFound -> "no book with id ${error.id.value}"
        is DomainError.InvalidTransition -> "cannot move from ${error.from} to ${error.to}"
    }

    private companion object {
        val allowedOptions = mapOf(
            "add" to setOf("isbn", "title", "author", "rating", "tags"),
            "list" to setOf("status", "tag", "sort"),
            "show" to setOf("id"),
            "update" to setOf("id", "isbn", "title", "author", "rating", "tags", "status"),
            "remove" to setOf("id"),
            "search" to setOf("text"),
            "stats" to emptySet<String>(),
            "help" to emptySet<String>()
        )
    }
}

/** Shared option reading: every command fails the same way, with the same message shape. */
object Options {
    fun required(args: ParsedArgs, name: String): String =
        args.value(name) ?: throw UsageException("${args.command} requires --$name")

    fun id(args: ParsedArgs): BookId = BookId(required(args, "id"))

    fun int(args: ParsedArgs, name: String): Int? {
        val raw = args.value(name) ?: return null
        return raw.toIntOrNull() ?: throw UsageException("--$name expects a number, got \"$raw\"")
    }

    fun tags(args: ParsedArgs): Set<String> =
        args.value("tags")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()

    fun status(args: ParsedArgs): ReadingStatus? = args.value("status")?.let { raw ->
        ReadingStatus.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: throw UsageException("--status must be one of ${ReadingStatus.entries.joinToString(", ")}")
    }
}
