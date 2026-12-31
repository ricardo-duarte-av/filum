package pt.aguiarvieira.filum.ui.compose

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownFormattingTest {
    @Test
    fun `wraps the selection and keeps it selected`() {
        val r = MarkdownFormatting.wrap("say hello now", 4, 9, "**")
        assertEquals("say **hello** now", r.text)
        assertEquals("hello", r.text.substring(r.selectionStart, r.selectionEnd))
    }

    @Test
    fun `inserts a selected placeholder when nothing is selected`() {
        val r = MarkdownFormatting.wrap("ab", 1, 1, ">!", "!<", placeholder = "spoiler")
        assertEquals("a>!spoiler!<b", r.text)
        assertEquals("spoiler", r.text.substring(r.selectionStart, r.selectionEnd))
    }

    @Test
    fun `wrapping twice unwraps`() {
        val once = MarkdownFormatting.wrap("x hi y", 2, 4, "*")
        val twice = MarkdownFormatting.wrap(once.text, once.selectionStart, once.selectionEnd, "*")
        assertEquals("x hi y", twice.text)
        assertEquals("hi", twice.text.substring(twice.selectionStart, twice.selectionEnd))
    }

    @Test
    fun `link selects the url`() {
        val r = MarkdownFormatting.link("see docs", 4, 8)
        assertEquals("see [docs](https://)", r.text)
        assertEquals("https://", r.text.substring(r.selectionStart, r.selectionEnd))
    }

    @Test
    fun `quotes and unquotes every touched line`() {
        val text = "one\ntwo\nthree"
        val quoted = MarkdownFormatting.linePrefix(text, 1, 6, "> ")
        assertEquals("> one\n> two\nthree", quoted.text)
        val back = MarkdownFormatting.linePrefix(quoted.text, quoted.selectionStart, quoted.selectionEnd, "> ")
        assertEquals(text, back.text)
    }

    @Test
    fun `quotes the current line with a caret only`() {
        assertEquals("a\n> b\nc", MarkdownFormatting.linePrefix("a\nb\nc", 2, 2, "> ").text)
        assertEquals("> a", MarkdownFormatting.linePrefix("a", 0, 0, "> ").text)
    }

    @Test
    fun `code is inline for one line and indented for several`() {
        assertEquals("run `ls` now", MarkdownFormatting.code("run ls now", 4, 6).text)
        assertEquals("    a\n    b", MarkdownFormatting.code("a\nb", 0, 3).text)
    }
}
