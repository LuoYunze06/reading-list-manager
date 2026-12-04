package io.github.luoyunze.readinglist.cli

import io.github.luoyunze.readinglist.persistence.BookStore
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CliTest {
    @TempDir
    lateinit var directory: Path

    private val out = ByteArrayOutputStream()
    private val err = ByteArrayOutputStream()

    private fun run(vararg args: String): Int =
        Cli(PrintStream(out, true, "UTF-8"), PrintStream(err, true, "UTF-8"), directory.resolve("books.json"))
            .run(arrayOf(*args))

    private fun output(): String = out.toString("UTF-8")

    private fun error(): String = err.toString("UTF-8")

    private fun addBook(title: String = "Clean Code"): String {
        run("add", "--isbn", "9780306406157", "--title", title, "--author", "Robert Martin")
        val line = output().lineSequence().first { it.startsWith("added ") }
        return line.removePrefix("added ").trim().substringBefore(" ")
    }

    @Test
    fun `adds a book and lists it`() {
        val exit = run(
            "add", "--isbn", "9780306406157", "--title", "Clean Code", "--author", "Robert Martin"
        )
        assertEquals(ExitCode.OK, exit)
        assertEquals(ExitCode.OK, run("list"))
        assertTrue(output().contains("Clean Code"))
    }

    @Test
    fun `refuses a duplicate ISBN`() {
        addBook()
        assertEquals(ExitCode.USER, run("add", "--isbn", "9780306406157", "--title", "Other", "--author", "Someone"))
        assertTrue(error().contains("already in the list"))
    }

    @Test
    fun `reports an unknown id`() {
        assertEquals(ExitCode.USER, run("show", "--id", "missing"))
        assertTrue(error().contains("no book with id missing"))
    }

    @Test
    fun `persists an updated rating`() {
        val id = addBook()
        assertEquals(ExitCode.OK, run("update", "--id", id, "--rating", "5"))
        run("show", "--id", id)
        assertTrue(output().contains(" 5  "))
    }

    @Test
    fun `refuses a status move that the lifecycle forbids`() {
        val id = addBook()
        assertEquals(ExitCode.OK, run("update", "--id", id, "--status", "reading"))
        assertEquals(ExitCode.OK, run("update", "--id", id, "--status", "finished"))
        assertEquals(ExitCode.USER, run("update", "--id", id, "--status", "to_read"))
        assertTrue(error().contains("cannot move from FINISHED to TO_READ"))
    }

    @Test
    fun `rejects an option that does not belong to the command`() {
        assertEquals(ExitCode.USER, run("list", "--isbn", "9780306406157"))
        assertTrue(error().contains("not valid for list"))
    }

    @Test
    fun `rejects a missing required option`() {
        assertEquals(ExitCode.USER, run("add", "--isbn", "9780306406157"))
        assertTrue(error().contains("add requires --title"))
    }

    @Test
    fun `rejects an unknown status`() {
        assertEquals(ExitCode.USER, run("list", "--status", "shelved"))
        assertTrue(error().contains("--status must be one of"))
    }

    @Test
    fun `searches by author`() {
        addBook()
        run("search", "--text", "martin")
        assertTrue(output().contains("Clean Code"))
    }

    @Test
    fun `removes a book`() {
        val id = addBook()
        assertEquals(ExitCode.OK, run("remove", "--id", id))
        run("list")
        assertTrue(output().contains("no books"))
    }

    @Test
    fun `reports statistics for an empty list`() {
        assertEquals(ExitCode.OK, run("stats"))
        assertTrue(output().contains("books: 0"))
    }

    @Test
    fun `prints the usage when asked`() {
        assertEquals(ExitCode.OK, run("help"))
        assertTrue(output().contains("reading-list-manager"))
    }

    @Test
    fun `returns the storage exit code for a corrupt file`() {
        val file = directory.resolve("books.json")
        Files.writeString(file, "{ not json")
        assertEquals(ExitCode.IO, run("list"))
        assertTrue(error().contains("not valid JSON"))
        val backups = Files.list(directory).use { stream ->
            stream.filter { it.fileName.toString().contains("corrupt") }.count()
        }
        assertEquals(1L, backups)
    }

    @Test
    fun `creates the file on the first save`() {
        addBook()
        assertTrue(Files.exists(directory.resolve("books.json")))
        assertEquals(1, BookStore(directory.resolve("books.json")).load().size)
    }
}
