package io.github.luoyunze.readinglist.cli

import io.github.luoyunze.readinglist.domain.Book
import io.github.luoyunze.readinglist.domain.DomainError
import io.github.luoyunze.readinglist.domain.ReadingStatus
import io.github.luoyunze.readinglist.persistence.BookStore
import java.io.PrintStream
import java.util.Locale

/** The read-only commands. They never save, so a mistyped query cannot touch the file. */
class ReadCommands(private val store: BookStore, private val out: PrintStream) {
    private companion object {
        const val TOP_RATED = 3
    }

    fun listBooks(args: ParsedArgs) {
        val list = store.load()
        val status = Options.status(args)
        val base = args.value("tag")?.let { list.byTag(it) } ?: list.all()
        val filtered = if (status == null) base else base.filter { it.status == status }
        val rows = if (args.value("sort") == "rating") {
            filtered.sortedByDescending { it.rating ?: 0 }
        } else {
            filtered
        }
        printOrEmpty(rows)
    }

    fun show(args: ParsedArgs) {
        val id = Options.id(args)
        val book = store.load().find(id) ?: throw DomainException(DomainError.BookNotFound(id))
        out.println(format(book))
        out.println("isbn: ${book.isbn}")
        out.println("author: ${book.author}")
        out.println("tags: ${if (book.tags.isEmpty()) "-" else book.tags.sorted().joinToString(", ")}")
    }

    fun search(args: ParsedArgs) {
        val needle = Options.required(args, "text").lowercase()
        val hits = store.load().all().filter {
            needle in it.title.lowercase() || needle in it.author.lowercase()
        }
        printOrEmpty(hits)
    }

    fun stats() {
        val list = store.load()
        val books = list.all()
        out.println("books: ${books.size}")
        ReadingStatus.entries.forEach { status ->
            out.println("${status.name.lowercase()}: ${books.count { it.status == status }}")
        }
        val rated = books.mapNotNull { it.rating }
        val average = if (rated.isEmpty()) "-" else String.format(Locale.ROOT, "%.2f", rated.average())
        out.println("rated: ${rated.size}  average: $average")
        list.topRated(TOP_RATED).forEach { out.println("top: ${format(it)}") }
    }

    private fun printOrEmpty(books: List<Book>) {
        if (books.isEmpty()) {
            out.println("no books")
        } else {
            books.forEach { out.println(format(it)) }
        }
    }

    private fun format(book: Book): String {
        val rating = book.rating?.toString() ?: "-"
        val tags = if (book.tags.isEmpty()) "" else " [" + book.tags.sorted().joinToString(",") + "]"
        return "${book.id.value}  ${book.status.name.lowercase()}  $rating  ${book.title} - ${book.author}$tags"
    }
}
