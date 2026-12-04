package io.github.luoyunze.readinglist.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ReadingListTest {
    private val isbn13 = "9780306406157"
    private val otherIsbn13 = "9780131103627"
    private val isbn10 = "0131103628"

    private fun book(
        isbn: String = isbn13,
        rating: Int? = null,
        tags: Set<String> = emptySet(),
        status: ReadingStatus = ReadingStatus.TO_READ
    ): Book {
        val created = requireNotNull(Book.create(isbn, "Clean Code", "Robert Martin", rating, tags).getOrNull())
        return created.withStatus(status).getOrNull() ?: created
    }

    @Test
    fun `returns a book by its id after adding it`() {
        val list = ReadingList()
        val added = book()
        list.add(added)
        assertEquals(added, list.find(added.id))
    }

    @Test
    fun `refuses a second book with the same ISBN`() {
        val list = ReadingList()
        list.add(book())
        val error = list.add(book()).errorOrNull()
        assertIs<DomainError.DuplicateBook>(error)
        assertEquals(1, list.size)
    }

    @Test
    fun `reports an unknown id on removal`() {
        val error = ReadingList().remove(BookId("missing")).errorOrNull()
        assertIs<DomainError.BookNotFound>(error)
    }

    @Test
    fun `moves the rating index when a book is updated`() {
        val list = ReadingList()
        val added = book(rating = 2)
        list.add(added)
        list.update(added.id) { it.copy(rating = 5) }
        assertEquals(5, list.topRated(1).single().rating)
    }

    @Test
    fun `moves the tag index when tags are updated`() {
        val list = ReadingList()
        val added = book(tags = setOf("kotlin"))
        list.add(added)
        list.update(added.id) { it.copy(tags = setOf("java")) }
        assertEquals(emptyList(), list.byTag("kotlin"))
        assertEquals(listOf(added.id), list.byTag("java").map { it.id })
    }

    @Test
    fun `filters by status`() {
        val list = ReadingList()
        val reading = book(isbn = isbn13, status = ReadingStatus.READING)
        val toRead = book(isbn = otherIsbn13, status = ReadingStatus.TO_READ)
        list.add(reading)
        list.add(toRead)
        assertEquals(listOf(reading.id), list.byStatus(ReadingStatus.READING).map { it.id })
    }

    @Test
    fun `refuses an update that duplicates another ISBN`() {
        val list = ReadingList()
        val first = book(isbn = isbn13)
        list.add(first)
        list.add(book(isbn = otherIsbn13))
        val error = list.update(first.id) { it.copy(isbn = otherIsbn13) }.errorOrNull()
        assertIs<DomainError.DuplicateBook>(error)
        assertEquals(first.isbn, list.find(first.id)?.isbn)
    }

    @Test
    fun `re-inserting the same instance is idempotent`() {
        val list = ReadingList()
        val added = book(isbn = isbn10)
        list.add(added)
        assertNotNull(list.add(added).getOrNull())
        assertEquals(1, list.size)
        assertNull(list.add(added).errorOrNull())
    }
}
