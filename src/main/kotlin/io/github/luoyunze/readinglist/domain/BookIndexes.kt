package io.github.luoyunze.readinglist.domain

import java.util.TreeMap
import java.util.TreeSet

/**
 * The two secondary lookups the application actually uses.
 *
 * 1. A tag inverted index (`list --tag` would otherwise scan every book).
 * 2. A rating-ordered index (`stats` asks for the highest rated books first).
 *
 * Both are maintained by [ReadingList]; this class holds no book data of its own, only
 * ids, so it cannot drift out of date in content, only in membership.
 */
class BookIndexes {
    private val idsByTag = HashMap<String, MutableSet<BookId>>()
    private val idsByRating = TreeMap<Int, MutableSet<BookId>>()

    fun add(book: Book) {
        book.tags.forEach { tag -> idsByTag.getOrPut(tag) { LinkedHashSet() }.add(book.id) }
        book.rating?.let { rating -> idsByRating.getOrPut(rating) { orderedIds() }.add(book.id) }
    }

    fun remove(book: Book) {
        book.tags.forEach { tag -> drop(idsByTag, tag, book.id) }
        book.rating?.let { rating -> drop(idsByRating, rating, book.id) }
    }

    fun idsForTag(tag: String): Set<BookId> = idsByTag[tag.trim().lowercase()]?.toSet().orEmpty()

    fun idsWithRating(rating: Int): Set<BookId> = idsByRating[rating]?.toSet().orEmpty()

    /**
     * Highest rating first, stopping after [limit] ids. The `take(limit)` this replaced
     * flattened the whole index on every call: with 20,000 books `stats` spent 3 ms per
     * call copying ids it then threw away (measured with `./gradlew benchmark`).
     */
    fun topRatedIds(limit: Int): List<BookId> {
        val result = ArrayList<BookId>(limit.coerceAtMost(idsByRating.size + 1))
        for (ids in idsByRating.descendingMap().values) {
            for (id in ids) {
                if (result.size == limit) return result
                result.add(id)
            }
        }
        return result
    }

    private fun <K> drop(index: MutableMap<K, MutableSet<BookId>>, key: K, id: BookId) {
        val ids = index[key] ?: return
        ids.remove(id)
        if (ids.isEmpty()) index.remove(key)
    }

    private fun orderedIds(): MutableSet<BookId> = TreeSet(compareBy { it.value })
}
