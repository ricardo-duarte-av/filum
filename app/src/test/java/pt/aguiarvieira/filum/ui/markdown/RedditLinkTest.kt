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

    @Test
    fun `parses short links and media hosts`() {
        assertEquals(RedditLink.Redirect("r/Android/s/AbC123"), RedditLink.parse("https://www.reddit.com/r/Android/s/AbC123"))
        assertEquals(RedditLink.Redirect("video/f5u435ljyrfe1"), RedditLink.parse("https://v.redd.it/f5u435ljyrfe1"))
        assertEquals(RedditLink.Post("1abc"), RedditLink.parse("https://www.reddit.com/gallery/1abc"))
        assertEquals(RedditLink.Image("https://i.redd.it/x1y2.jpeg"), RedditLink.parse("https://i.redd.it/x1y2.jpeg"))
        assertEquals(
            RedditLink.Redgifs("happyblueotter", "https://www.redgifs.com/watch/HappyBlueOtter"),
            RedditLink.parse("https://www.redgifs.com/watch/HappyBlueOtter"),
        )
        assertEquals(RedditLink.External("https://i.imgur.com/a/album"), RedditLink.parse("https://i.imgur.com/a/album"))
        assertEquals(RedditLink.Subreddit("Android"), RedditLink.parse("https://www.reddit.com/r/Android/"))
    }
}
