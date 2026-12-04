package io.github.luoyunze.readinglist.cli

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ArgParserTest {

    @Test
    fun `reads a command and its options in both forms`() {
        val result = ArgParser.parse(arrayOf("add", "--isbn=9780306406157", "--title", "Clean Code"))
        val parsed = assertIs<ParseResult.Ok>(result).args
        assertEquals("add", parsed.command)
        assertEquals("9780306406157", parsed.value("isbn"))
        assertEquals("Clean Code", parsed.value("title"))
    }

    @Test
    fun `rejects an empty command line`() {
        assertIs<ParseResult.Invalid>(ArgParser.parse(emptyArray()))
    }

    @Test
    fun `rejects an option where a command belongs`() {
        assertIs<ParseResult.Invalid>(ArgParser.parse(arrayOf("--isbn", "9780306406157")))
    }

    @Test
    fun `rejects an option without a value`() {
        assertIs<ParseResult.Invalid>(ArgParser.parse(arrayOf("add", "--title")))
    }

    @Test
    fun `rejects an option given twice`() {
        assertIs<ParseResult.Invalid>(ArgParser.parse(arrayOf("add", "--title", "a", "--title", "b")))
    }

    @Test
    fun `rejects a stray positional argument`() {
        assertIs<ParseResult.Invalid>(ArgParser.parse(arrayOf("add", "stray")))
    }

    @Test
    fun `rejects an empty option name`() {
        assertIs<ParseResult.Invalid>(ArgParser.parse(arrayOf("add", "--=value")))
    }
}
