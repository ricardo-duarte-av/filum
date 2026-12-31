package pt.aguiarvieira.filum.ui.markdown

import org.junit.Assert.assertEquals
import org.junit.Test

class RedditLinkTest {
    @Test
    fun `parses reddit urls`() {
        assertEquals(RedditLink.Subreddit("androiddev"), RedditLink.parse("https://www.reddit.com/r/androiddev/"))
        assertEquals(RedditLink.Subreddit("pics"), RedditLink.parse("/r/pics"))
        assertEquals(RedditLink.Post("abc123"), RedditLink.parse("https://old.reddit.com/r/x/comments/abc123/some_title/"))
        assertEquals(RedditLink.Post("abc123", "def"), RedditLink.parse("https://reddit.com/r/x/comments/abc123/t/def/?context=3"))
        assertEquals(RedditLink.Post("abc123"), RedditLink.parse("https://redd.it/abc123"))
        assertEquals(RedditLink.User("spez"), RedditLink.parse("https://www.reddit.com/user/spez"))
        assertEquals(RedditLink.External("https://example.com/r/x"), RedditLink.parse("https://example.com/r/x"))
    }
}
