package pt.aguiarvieira.filum.ui.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RedditMarkdownTextTest {
    private fun prep(s: String, reveal: Boolean = false) = RedditMarkdownText.prepare(s, reveal)

    @Test
    fun `links bare subreddit and user mentions`() {
        assertEquals(
            "see [r/androiddev](https://www.reddit.com/r/androiddev) and [u/spez](https://www.reddit.com/u/spez)",
            prep("see r/androiddev and /u/spez"),
        )
    }

    @Test
    fun `leaves urls, existing links and code alone`() {
        val url = "https://www.reddit.com/r/androiddev/comments/abc"
        assertEquals(url, prep(url))
        assertEquals("[r/kotlin](https://x.y)", prep("[r/kotlin](https://x.y)"))
        assertEquals("`r/inline` and\n```\nr/block\n```", prep("`r/inline` and\n```\nr/block\n```"))
    }

    @Test
    fun `masks spoilers until revealed`() {
        val masked = prep("the end: >!he dies!<")
        assertTrue(masked.contains("(${RedditMarkdownText.SPOILER_SCHEME}:reveal)"))
        assertTrue(!masked.contains("he dies"))
        assertEquals("the end: _he dies_", prep("the end: >!he dies!<", reveal = true))
    }

    @Test
    fun `strips superscript carets`() {
        assertEquals("x squared is x2 and tiny words", prep("x squared is x^2 and ^(tiny words)"))
    }
}
