package io.github.luoyunze.readinglist.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertIs
import kotlin.test.assertNull

class ReadingStatusTest {

    @Test
    fun `allows starting a book`() {
        assertNull(ReadingStatus.TO_READ.transitionTo(ReadingStatus.READING))
    }

    @Test
    fun `allows finishing a book`() {
        assertNull(ReadingStatus.READING.transitionTo(ReadingStatus.FINISHED))
    }

    @Test
    fun `refuses to reopen a finished book`() {
        val error = ReadingStatus.FINISHED.transitionTo(ReadingStatus.TO_READ)
        assertIs<DomainError.InvalidTransition>(error)
    }

    @Test
    fun `refuses to resume from abandoned`() {
        assertIs<DomainError.InvalidTransition>(ReadingStatus.ABANDONED.transitionTo(ReadingStatus.READING))
    }
}
