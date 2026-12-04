package io.github.luoyunze.readinglist.domain

/**
 * The aggregate root: the only place allowed to change a book, because it is also the
 * place that keeps [BookIndexes] in step. Insertion order is preserved so `list`
 * prints the same order the user entered, without sorting on every call.
 */
class ReadingList(initial: Collection<Book> = emptyList()) {
    private val byId = LinkedHashMap<BookId, Book>()
    private val idByIsbn = HashMap<String, BookId>()
    private val indexes = BookIndexes()

    init {
        initial.forEach { book ->
            byId[book.id] = book
            idByIsbn[book.isbn] = book.id
            indexes.add(book)
        }
    }

    fun add(book: Book): Outcome<Book> {
        val holder = idByIsbn[book.isbn]
        if (holder != null && holder != book.id) return Outcome.Failure(DomainError.DuplicateBook(book.isbn))
        byId[book.id] = book
        idByIsbn[book.isbn] = book.id
        indexes.add(book)
        return Outcome.Success(book)
    }

    fun remove(id: BookId): Outcome<Book> {
        val removed = byId.remove(id) ?: return Outcome.Failure(DomainError.BookNotFound(id))
        idByIsbn.remove(removed.isbn)
        indexes.remove(removed)
        return Outcome.Success(removed)
    }

    /**
     * Applies [transform] and re-indexes. Both the old and the new value are removed and
     * added rather than diffed: rating and tags may both change, and a partial update is
     * how the two indexes drift apart. The ISBN is checked here as well as in [add],
     * because `update` is the second way into the map (raised in the review of #2).
     */
    fun update(id: BookId, transform: (Book) -> Book): Outcome<Book> {
        val current = byId[id] ?: return Outcome.Failure(DomainError.BookNotFound(id))
        val updated = transform(current)
        val holder = idByIsbn[updated.isbn]
        return if (holder != null && holder != id) {
            Outcome.Failure(DomainError.DuplicateBook(updated.isbn))
        } else {
            reindex(id, current, updated)
            Outcome.Success(updated)
        }
    }

    private fun reindex(id: BookId, current: Book, updated: Book) {
        indexes.remove(current)
        if (updated.isbn != current.isbn) {
            idByIsbn.remove(current.isbn)
            idByIsbn[updated.isbn] = id
        }
        byId[id] = updated
        indexes.add(updated)
    }

    fun find(id: BookId): Book? = byId[id]

    fun all(): List<Book> = byId.values.toList()

    fun byStatus(status: ReadingStatus): List<Book> = byId.values.filter { it.status == status }

    fun byTag(tag: String): List<Book> = booksFor(indexes.idsForTag(tag))

    fun topRated(limit: Int): List<Book> = booksFor(indexes.idsByRatingDescending()).take(limit)

    val size: Int get() = byId.size

    private fun booksFor(ids: Collection<BookId>): List<Book> = ids.mapNotNull { byId[it] }
}
