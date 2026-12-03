package io.github.luoyunze.readinglist.domain

/**
 * Every reason the domain can refuse a request. Errors are returned inside an
 * [Outcome] rather than thrown, so the command layer is forced to translate each one
 * into a message and an exit code instead of letting an exception reach the console.
 */
sealed class DomainError {
    data class ValidationError(val field: String, val reason: String) : DomainError()

    data class DuplicateBook(val isbn: String) : DomainError()

    data class BookNotFound(val id: BookId) : DomainError()

    data class InvalidTransition(val from: ReadingStatus, val to: ReadingStatus) : DomainError()
}

/** A success or a [DomainError]; narrow with `when`. */
sealed class Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>()

    data class Failure(val error: DomainError) : Outcome<Nothing>()

    fun <R> map(transform: (T) -> R): Outcome<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }

    fun getOrNull(): T? = when (this) {
        is Success -> value
        is Failure -> null
    }

    fun errorOrNull(): DomainError? = when (this) {
        is Success -> null
        is Failure -> error
    }
}
