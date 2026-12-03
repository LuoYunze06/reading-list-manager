package io.github.luoyunze.readinglist.domain

import java.util.UUID

/** Stable identity for a book: the ISBN may be corrected later, the id may not change. */
@JvmInline
value class BookId(val value: String) {
    companion object {
        fun random(): BookId = BookId(UUID.randomUUID().toString())
    }
}

/**
 * An entry in the reading list. Immutable, so an edit replaces the value instead of
 * mutating it; that is what lets [ReadingList] keep its indexes in step by removing
 * the old book and adding the new one.
 */
data class Book private constructor(
    val id: BookId,
    val isbn: String,
    val title: String,
    val author: String,
    val status: ReadingStatus,
    val rating: Int?,
    val tags: Set<String>
) {
    /**
     * Moves the book along its lifecycle. Kept on the book so that a future import path
     * cannot skip the transition check that the command layer performs.
     */
    fun withStatus(next: ReadingStatus): Outcome<Book> {
        val error = status.transitionTo(next)
        return if (error == null) Outcome.Success(copy(status = next)) else Outcome.Failure(error)
    }

    companion object {
        private const val MIN_RATING = 1
        private const val MAX_RATING = 5
        private const val ISBN_10_LENGTH = 10
        private const val ISBN_13_LENGTH = 13
        private const val ISBN_10_CHECK_MODULUS = 11
        private const val ISBN_13_CHECK_MODULUS = 10
        private const val ISBN_13_BODY_LENGTH = 12
        private const val ROMAN_X_VALUE = 10
        private const val WEIGHT_ODD = 1
        private const val WEIGHT_EVEN = 3
        private const val TITLE_FIELD = "title"
        private const val AUTHOR_FIELD = "author"
        private const val ISBN_FIELD = "isbn"
        private const val RATING_FIELD = "rating"

        /**
         * Validates and normalises the input. Returns the first problem found, so the
         * caller can report one actionable message rather than a list of complaints.
         */
        fun create(
            isbn: String,
            title: String,
            author: String,
            rating: Int? = null,
            tags: Set<String> = emptySet()
        ): Outcome<Book> {
            val normalizedIsbn = normalizeIsbn(isbn)
            val error = validateIsbn(normalizedIsbn)
                ?: blankFieldError(TITLE_FIELD, title)
                ?: blankFieldError(AUTHOR_FIELD, author)
                ?: ratingError(rating)
            return if (error != null) {
                Outcome.Failure(error)
            } else {
                Outcome.Success(
                    Book(
                        id = BookId.random(),
                        isbn = normalizedIsbn,
                        title = title.trim(),
                        author = author.trim(),
                        status = ReadingStatus.TO_READ,
                        rating = rating,
                        tags = normalizeTags(tags)
                    )
                )
            }
        }

        fun normalizeIsbn(raw: String): String = raw.filterNot { it == '-' || it.isWhitespace() }.uppercase()

        fun normalizeTags(raw: Set<String>): Set<String> =
            raw.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        private fun blankFieldError(field: String, value: String): DomainError? =
            if (value.isBlank()) DomainError.ValidationError(field, "must not be blank") else null

        private fun ratingError(rating: Int?): DomainError? = when {
            rating == null -> null
            rating in MIN_RATING..MAX_RATING -> null
            else -> DomainError.ValidationError(RATING_FIELD, "must be between $MIN_RATING and $MAX_RATING")
        }

        private fun validateIsbn(isbn: String): DomainError? = when (isbn.length) {
            ISBN_10_LENGTH -> if (isValidIsbn10(isbn)) null else invalidIsbn(isbn)
            ISBN_13_LENGTH -> if (isValidIsbn13(isbn)) null else invalidIsbn(isbn)
            else -> invalidIsbn(isbn)
        }

        private fun invalidIsbn(isbn: String): DomainError =
            DomainError.ValidationError(ISBN_FIELD, "\"$isbn\" is not a valid ISBN-10 or ISBN-13")

        /** Weights 10..1 over the first nine digits, with X allowed as the check digit. */
        private fun isValidIsbn10(isbn: String): Boolean {
            val body = isbn.dropLast(1)
            val checkValue = if (isbn.last() == 'X') ROMAN_X_VALUE else isbn.last().digitToIntOrNull()
            val digits = body.map { it.digitToIntOrNull() }
            if (checkValue == null || digits.any { it == null }) return false
            val sum = digits.filterNotNull()
                .mapIndexed { index, digit -> (ISBN_10_LENGTH - index) * digit }
                .sum() + checkValue
            return sum % ISBN_10_CHECK_MODULUS == 0
        }

        /** Alternating weights 1 and 3 over the first twelve digits; the last digit is the check. */
        private fun isValidIsbn13(isbn: String): Boolean {
            if (isbn.any { !it.isDigit() }) return false
            val digits = isbn.map { it.digitToInt() }
            val sum = digits.take(ISBN_13_BODY_LENGTH)
                .mapIndexed { index, digit -> digit * if (index % 2 == 0) WEIGHT_ODD else WEIGHT_EVEN }
                .sum()
            val expected = (ISBN_13_CHECK_MODULUS - sum % ISBN_13_CHECK_MODULUS) % ISBN_13_CHECK_MODULUS
            return digits.last() == expected
        }
    }
}
