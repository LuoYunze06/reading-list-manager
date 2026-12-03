package io.github.luoyunze.readinglist.domain

/**
 * The lifecycle of an entry. Transitions are checked here rather than in the command
 * layer, so `update --status` and any future import path enforce the same rules.
 * FINISHED and ABANDONED are terminal: a book that was finished stays finished, which
 * keeps `stats` meaningful.
 */
enum class ReadingStatus {
    TO_READ,
    READING,
    FINISHED,
    ABANDONED;

    fun allowedNext(): Set<ReadingStatus> = when (this) {
        TO_READ -> setOf(READING, ABANDONED)
        READING -> setOf(FINISHED, ABANDONED)
        FINISHED, ABANDONED -> emptySet()
    }

    fun transitionTo(next: ReadingStatus): DomainError? =
        if (next in allowedNext()) null else DomainError.InvalidTransition(this, next)
}
