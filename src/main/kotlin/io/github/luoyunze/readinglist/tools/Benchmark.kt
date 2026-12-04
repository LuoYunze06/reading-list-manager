package io.github.luoyunze.readinglist.tools

import io.github.luoyunze.readinglist.domain.Book
import io.github.luoyunze.readinglist.domain.ReadingList
import io.github.luoyunze.readinglist.persistence.BookStore
import java.nio.file.Files
import java.util.Locale
import kotlin.system.measureNanoTime

/**
 * A deliberately small measurement harness: it builds a list of [BOOKS] entries, then times
 * the operations the README makes claims about. Run with `./gradlew benchmark`.
 *
 * This is not a micro-benchmark framework. The numbers are meant to be read as "the tag
 * index costs a lookup, not a scan" rather than as a comparison between machines.
 */
private const val BOOKS = 20_000
private const val SAMPLE = 1_000
private const val TAG_COUNT = 40
private const val AUTHOR_COUNT = 500
private const val RATING_LEVELS = 5
private const val TOP_N = 3
private const val WARMUP_ROUNDS = 200
private const val DECADE = 1_000
private const val ISBN_PREFIX = "978"
private const val ISBN_BODY_DIGITS = 9
private const val ISBN_MODULUS = 10
private const val ISBN_ODD_WEIGHT = 3
private const val NANOS_PER_MILLI = 1_000_000.0
private const val NANOS_PER_MICRO = 1_000.0

fun main() {
    val books = (0 until BOOKS).map { index ->
        val rating = 1 + index % RATING_LEVELS
        requireNotNull(
            Book.create(isbnFor(index), "Title $index", "Author ${index % AUTHOR_COUNT}", rating, tagsFor(index))
                .getOrNull()
        )
    }

    val buildNanos = measureNanoTime {
        val list = ReadingList()
        books.forEach { list.add(it) }
        check(list.size == BOOKS)
    }

    val list = ReadingList()
    books.forEach { list.add(it) }
    warmUp(list)

    val tagNanos = measureNanoTime { repeat(SAMPLE) { list.byTag("tag-${it % TAG_COUNT}") } }
    val searchNanos = measureNanoTime { repeat(SAMPLE) { list.all().count { book -> "1" in book.title } } }
    val statsNanos = measureNanoTime { repeat(SAMPLE) { list.topRated(TOP_N) } }

    val file = Files.createTempDirectory("reading-list-bench").resolve("books.json")
    val store = BookStore(file)
    val saveNanos = measureNanoTime { store.save(list) }
    val loadNanos = measureNanoTime { check(store.load().size == BOOKS) }
    Files.deleteIfExists(file)

    println("books: $BOOKS")
    report("insert all", buildNanos, BOOKS)
    report("byTag x$SAMPLE", tagNanos, SAMPLE)
    report("title scan x$SAMPLE", searchNanos, SAMPLE)
    report("topRated x$SAMPLE", statsNanos, SAMPLE)
    report("save", saveNanos, 1)
    report("load", loadNanos, 1)
}

/** The first pass through these loops runs interpreted; timing it would describe the JIT. */
private fun warmUp(list: ReadingList) {
    repeat(WARMUP_ROUNDS) { round ->
        list.byTag("tag-${round % TAG_COUNT}")
        list.all().count { book -> "1" in book.title }
        list.topRated(TOP_N)
    }
}

private fun report(label: String, nanos: Long, operations: Int) {
    val millis = nanos / NANOS_PER_MILLI
    val micros = nanos / NANOS_PER_MICRO / operations
    println(String.format(Locale.ROOT, "%-20s %8.2f ms  %8.1f us/op", label, millis, micros))
}

private fun tagsFor(index: Int): Set<String> = setOf("tag-${index % TAG_COUNT}", "decade-${index / DECADE}")

/** A valid ISBN-13 built from the index, so the domain validation passes on every entry. */
private fun isbnFor(index: Int): String {
    val body = ISBN_PREFIX + index.toString().padStart(ISBN_BODY_DIGITS, '0')
    val sum = body.mapIndexed { position, digit ->
        val value = digit.digitToInt()
        if (position % 2 == 0) value else value * ISBN_ODD_WEIGHT
    }.sum()
    return body + ((ISBN_MODULUS - sum % ISBN_MODULUS) % ISBN_MODULUS)
}
