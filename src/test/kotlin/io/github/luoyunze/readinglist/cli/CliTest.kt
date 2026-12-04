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

    private fun addBook(title: String = "Clean Code", isbn: String = "9780306406157", rating: String? = null): String {
        val options = mutableListOf("add", "--isbn", isbn, "--title", title, "--author", "Robert Martin")
        if (rating != null) options += listOf("--rating", rating)
        run(*options.toTypedArray())
        val line = output().lineSequence().last { it.startsWith("added ") }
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
    @Test
    fun `lists only the books that are being read`() {
        val first = addBook("Clean Code")
        addBook("Refactoring")
        run("update", "--id", first, "--status", "reading")
        val mark = output().length
        run("list", "--status", "READING")
        val printed = output().substring(mark).lines()
            .filter { it.contains("Clean Code") || it.contains("Refactoring") }
        assertEquals(1, printed.count { it.contains("Clean Code") })
        assertTrue(printed.none { it.contains("Refactoring") })
    }

    @Test
    fun `lists only the books that carry a tag`() {
        val tagged = addBook("Clean Code")
        addBook("Refactoring")
        run("update", "--id", tagged, "--tags", "kotlin, design")
        val mark = output().length
        run("list", "--tag", "kotlin")
        val lines = output().substring(mark).lines()
            .filter { it.contains("Clean Code") || it.contains("Refactoring") }
        assertEquals(1, lines.size)
        assertTrue(lines.single().contains("[design,kotlin]"))
    }

    @Test
    fun `prints an empty answer for a tag nobody used`() {
        addBook()
        assertEquals(ExitCode.OK, run("list", "--tag", "absent"))
        assertTrue(output().endsWith("no books" + System.lineSeparator()))
    }

    @Test
    fun `sorts the list by rating`() {
        addBook("Alpha", isbn = "9780132350884", rating = "2")
        addBook("Beta", isbn = "9780201633610", rating = "5")
        addBook("Gamma", isbn = "9780306406157", rating = "3")
        run("list", "--sort", "rating")
        val titles = output().lines().mapNotNull { line ->
            listOf("Alpha", "Beta", "Gamma").firstOrNull { line.endsWith("$it - Robert Martin") }
        }
        assertEquals(listOf("Beta", "Gamma", "Alpha"), titles)
    }

    @Test
    fun `reports the average rating in the statistics`() {
        addBook("Alpha", isbn = "9780132350884", rating = "2")
        addBook("Beta", isbn = "9780201633610", rating = "4")
        assertEquals(ExitCode.OK, run("stats"))
        assertTrue(output().contains("rated: 2  average: 3.00"))
        assertTrue(output().contains("top: "))
    }

    @Test
    fun `rejects a rating that is not a number`() {
        assertEquals(
            ExitCode.USER,
            run(
                "add", "--isbn", "9780306406157", "--title", "Clean Code",
                "--author", "Robert Martin", "--rating", "five"
            )
        )
        assertTrue(error().contains("--rating expects a number"))
    }

    @Test
    fun `rejects an option left without a value`() {
        assertEquals(ExitCode.USER, run("list", "--status"))
        assertTrue(error().contains("--status needs a value"))
    }

    @Test
    fun `reports an unknown command`() {
        assertEquals(ExitCode.USER, run("delete", "--id", "whatever"))
        assertTrue(error().contains("unknown command"))
    }

    @Test
    fun `finds nothing when the search text matches no book`() {
        addBook()
        assertEquals(ExitCode.OK, run("search", "--text", "zzz"))
        assertTrue(output().endsWith("no books" + System.lineSeparator()))
    }

    @Test
    fun `shows the tags of a book`() {
        val id = addBook()
        run("update", "--id", id, "--tags", "kotlin,design")
        run("show", "--id", id)
        assertTrue(output().contains("tags: design, kotlin"))
    }

    @Test
    fun `refuses an update that would duplicate an ISBN`() {
        addBook("Alpha", isbn = "9780132350884")
        val second = addBook("Beta", isbn = "9780201633610")
        assertEquals(ExitCode.USER, run("update", "--id", second, "--isbn", "9780132350884"))
        assertTrue(error().contains("already in the list"))
    }

    @Test
    fun `reports a stored status the program does not know`() {
        Files.writeString(
            directory.resolve("books.json"),
            """
            {"schemaVersion":1,"books":[
              {"id":"7fd","isbn":"9780306406157","title":"Clean Code",
               "author":"Robert Martin","status":"SHELVED"}]}
            """.trimIndent()
        )
        assertEquals(ExitCode.IO, run("list"))
        assertTrue(error().contains("unknown status"))
    }

    @Test
    fun `reports a stored book that no longer validates`() {
        Files.writeString(
            directory.resolve("books.json"),
            """
            {"schemaVersion":1,"books":[
              {"id":"7fd","isbn":"12345","title":"Clean Code",
               "author":"Robert Martin","status":"TO_READ"}]}
            """.trimIndent()
        )
        assertEquals(ExitCode.IO, run("list"))
        assertTrue(error().contains("does not pass validation"))
    }
}
