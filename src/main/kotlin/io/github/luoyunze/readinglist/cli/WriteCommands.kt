package io.github.luoyunze.readinglist.cli

import io.github.luoyunze.readinglist.domain.Book
import io.github.luoyunze.readinglist.persistence.BookStore
import java.io.PrintStream

/** The commands that change the list. Each one saves only after the domain accepted the change. */
class WriteCommands(private val store: BookStore, private val out: PrintStream) {

    fun add(args: ParsedArgs) {
        val list = store.load()
        val book = Book.create(
            isbn = Options.required(args, "isbn"),
            title = Options.required(args, "title"),
            author = Options.required(args, "author"),
            rating = Options.int(args, "rating"),
            tags = Options.tags(args)
        ).orThrow()
        list.add(book).orThrow()
        store.save(list)
        out.println("added ${book.id.value}  ${book.title}")
    }

    fun update(args: ParsedArgs) {
        val id = Options.id(args)
        val list = store.load()
        list.update(id) { current -> adjusted(current, args) }.orThrow()
        store.save(list)
        out.println("updated ${id.value}")
    }

    fun remove(args: ParsedArgs) {
        val id = Options.id(args)
        val list = store.load()
        val removed = list.remove(id).orThrow()
        store.save(list)
        out.println("removed ${removed.id.value}  ${removed.title}")
    }

    /** Rebuilds the entry through `Book.create`, so `update` applies the same rules as `add`. */
    private fun adjusted(current: Book, args: ParsedArgs): Book {
        val title = args.value("title")?.trim() ?: current.title
        val author = args.value("author")?.trim() ?: current.author
        val rating = if (args.has("rating")) Options.int(args, "rating") else current.rating
        val tags = if (args.has("tags")) Options.tags(args) else current.tags
        val isbn = args.value("isbn") ?: current.isbn
        val validated = Book.create(isbn, title, author, rating, tags)
            .orThrow()
            .copy(id = current.id, status = current.status)
        val status = Options.status(args)
        if (status != null) current.withStatus(status).orThrow()
        return if (status == null) validated else validated.copy(status = status)
    }
}
