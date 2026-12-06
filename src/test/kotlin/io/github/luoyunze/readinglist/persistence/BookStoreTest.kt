package io.github.luoyunze.readinglist.persistence

import io.github.luoyunze.readinglist.domain.Book
import io.github.luoyunze.readinglist.domain.ReadingList
import io.github.luoyunze.readinglist.domain.ReadingStatus
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BookStoreTest {
    @TempDir
    lateinit var directory: Path

    private val file: Path get() = directory.resolve("books.json")

    private fun book(isbn: String = "9780306406157", rating: Int? = 4, tags: Set<String> = setOf("kotlin")): Book =
        requireNotNull(Book.create(isbn, "Clean Code", "Robert Martin", rating, tags).getOrNull())

    @Test
    fun `treats a missing file as an empty list`() {
        assertEquals(0, BookStore(file).load().size)
    }

    @Test
    fun `round-trips a book with its id, status, rating and tags`() {
        val original = book()
        val store = BookStore(file)
        store.save(ReadingList(listOf(original)))
        val loaded = store.load().find(original.id)
        assertEquals(original, loaded)
    }

    @Test
    fun `keeps the status across a reload`() {
        val original = book().withStatus(ReadingStatus.READING).getOrNull()!!
        BookStore(file).save(ReadingList(listOf(original)))
        assertEquals(ReadingStatus.READING, BookStore(file).load().all().single().status)
    }

    @Test
    fun `leaves no temporary files behind`() {
        BookStore(file).save(ReadingList(listOf(book())))
        val names = Files.list(directory).use { stream -> stream.map { it.fileName.toString() }.toList() }
        assertEquals(listOf("books.json"), names)
    }

    @Test
    fun `moves a corrupt file aside and refuses to load it`() {
        Files.writeString(file, "{ this is not a list")
        assertThrows<StorageException> { BookStore(file).load() }
        val backups = Files.list(directory).use { stream ->
            stream.filter { it.fileName.toString().startsWith("books.json.corrupt-") }.toList()
        }
        assertEquals(1, backups.size)
        assertTrue(Files.notExists(file))
    }

    @Test
    fun `refuses a schema version it does not know`() {
        Files.writeString(file, """{"schemaVersion":99,"books":[]}""")
        assertThrows<StorageException> { BookStore(file).load() }
    }
    @Test
    fun `refuses a file it is not allowed to read`() {
        // Windows has no POSIX permission bits, and the textbook replacement (an ACL) is a
        // different mechanism with different semantics; the read path is the same code, so the
        // test is skipped there rather than faked.
        assumeTrue(!System.getProperty("os.name").lowercase().contains("windows"))
        Files.writeString(file, """{"schemaVersion":1,"books":[]}""")
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("---------"))
        assertThrows<StorageException> { BookStore(file).load() }
    }
}
