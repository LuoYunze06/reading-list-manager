package io.github.luoyunze.readinglist.persistence

import kotlinx.serialization.Serializable
import io.github.luoyunze.readinglist.domain.Book
import io.github.luoyunze.readinglist.domain.BookId
import io.github.luoyunze.readinglist.domain.ReadingStatus

/**
 * The on-disk shape of a book. Separate from the domain type on purpose: the file format
 * is a contract with previous versions, while `Book` is free to change.
 */
@Serializable
data class StoredBook(
    val id: String,
    val isbn: String,
    val title: String,
    val author: String,
    val status: String,
    val rating: Int? = null,
    val tags: List<String> = emptyList()
) {
    fun toBook(): Book {
        val parsedStatus = ReadingStatus.entries.firstOrNull { it.name == status }
            ?: throw StorageException("stored entry $id has an unknown status \"$status\"")
        val created = Book.create(isbn, title, author, rating, tags.toSet()).getOrNull()
            ?: throw StorageException("stored entry $id does not pass validation")
        return created.copy(id = BookId(id), status = parsedStatus)
    }

    companion object {
        fun from(book: Book): StoredBook = StoredBook(
            id = book.id.value,
            isbn = book.isbn,
            title = book.title,
            author = book.author,
            status = book.status.name,
            rating = book.rating,
            tags = book.tags.sorted()
        )
    }
}

/** The file root. `schemaVersion` exists so a later format change can refuse to guess. */
@Serializable
data class StoredList(
    val schemaVersion: Int = SCHEMA_VERSION,
    val books: List<StoredBook> = emptyList()
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}
