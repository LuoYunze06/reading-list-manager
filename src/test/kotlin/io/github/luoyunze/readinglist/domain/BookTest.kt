package io.github.luoyunze.readinglist.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BookTest {
    private val isbn13 = "9780306406157"
    private val isbn10 = "0131103628"
    private val isbn10WithX = "097522980X"

    private fun book(
        isbn: String = isbn13,
        title: String = "Clean Code",
        author: String = "Robert Martin",
        rating: Int? = null,
        tags: Set<String> = emptySet()
    ): Outcome<Book> = Book.create(isbn, title, author, rating = rating, tags = tags)

    @Test
    fun `accepts a valid ISBN-13`() {
        val created = book().getOrNull()
        assertNotNull(created)
        assertEquals(isbn13, created.isbn)
    }

    @Test
    fun `accepts a valid ISBN-10`() {
        assertNotNull(book(isbn = isbn10).getOrNull())
    }

    @Test
    fun `accepts an ISBN-10 whose check digit is X`() {
        assertNotNull(book(isbn = isbn10WithX).getOrNull())
    }

    @Test
    fun `normalises separators before validating`() {
        val created = book(isbn = "978-0-306-40615-7").getOrNull()
        assertNotNull(created)
        assertEquals(isbn13, created.isbn)
    }

    @Test
    fun `rejects an ISBN-13 with a wrong check digit`() {
        val error = book(isbn = "9780306406158").errorOrNull()
        assertIs<DomainError.ValidationError>(error)
        assertEquals("isbn", error.field)
    }

    @Test
    fun `rejects an ISBN of the wrong length`() {
        assertIs<DomainError.ValidationError>(book(isbn = "12345").errorOrNull())
    }

    @Test
    fun `rejects a blank title`() {
        val error = book(title = "").errorOrNull()
        assertIs<DomainError.ValidationError>(error)
        assertEquals("title", error.field)
    }

    @Test
    fun `rejects a title made of spaces`() {
        assertIs<DomainError.ValidationError>(book(title = "   ").errorOrNull())
    }

    @Test
    fun `rejects a rating below the range`() {
        val error = book(rating = 0).errorOrNull()
        assertIs<DomainError.ValidationError>(error)
        assertEquals("rating", error.field)
    }

    @Test
    fun `rejects a rating above the range`() {
        assertIs<DomainError.ValidationError>(book(rating = 6).errorOrNull())
    }

    @Test
    fun `accepts an unrated book`() {
        assertNull(book(rating = null).getOrNull()?.rating)
    }

    @Test
    fun `normalises tags to lowercase without surrounding spaces`() {
        val created = book(tags = setOf(" Kotlin ", "Clean Code")).getOrNull()
        assertEquals(setOf("kotlin", "clean code"), created?.tags)
    }

    @Test
    fun `drops blank tags`() {
        val created = book(tags = setOf("kotlin", "  ")).getOrNull()
        assertEquals(setOf("kotlin"), created?.tags)
    }
}
