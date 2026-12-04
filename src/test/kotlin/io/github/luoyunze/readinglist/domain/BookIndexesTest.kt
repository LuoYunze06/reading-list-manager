package io.github.luoyunze.readinglist.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BookIndexesTest {
    private fun book(isbn: String, rating: Int?, tags: Set<String> = emptySet()): Book =
        requireNotNull(Book.create(isbn, "Clean Code", "Robert Martin", rating, tags).getOrNull())

    @Test
    fun `removing a book drops it from the tag index`() {
        val indexes = BookIndexes()
        val kept = book("9780306406157", null, setOf("kotlin"))
        val dropped = book("9780131103627", null, setOf("kotlin"))
        indexes.add(kept)
        indexes.add(dropped)
        indexes.remove(dropped)
        assertEquals(setOf(kept.id), indexes.idsForTag("kotlin"))
    }

    @Test
    fun `removing the last book of a tag clears the entry itself`() {
        val indexes = BookIndexes()
        val only = book("0131103628", null, setOf("kotlin"))
        indexes.add(only)
        indexes.remove(only)
        assertTrue(indexes.idsForTag("kotlin").isEmpty())
    }

    @Test
    fun `lists the highest rated ids first`() {
        val indexes = BookIndexes()
        val low = book("9780306406157", 2)
        val high = book("9780131103627", 5)
        indexes.add(low)
        indexes.add(high)
        assertEquals(listOf(high.id, low.id), indexes.topRatedIds(Int.MAX_VALUE))
    }

    @Test
    fun `ignores unrated books in the rating index`() {
        val indexes = BookIndexes()
        indexes.add(book("9780306406157", null))
        assertTrue(indexes.topRatedIds(Int.MAX_VALUE).isEmpty())
    }
}
