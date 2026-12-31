package pt.aguiarvieira.filum.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.aguiarvieira.filum.model.FeedTarget

class FeedTargetTest {
    @Test
    fun `parses subreddit input`() {
        assertEquals("androiddev", FeedTarget.parseSubredditInput("androiddev"))
        assertEquals("androiddev", FeedTarget.parseSubredditInput(" r/androiddev "))
        assertEquals("androiddev", FeedTarget.parseSubredditInput("/r/androiddev/"))
        assertEquals("pics+aww", FeedTarget.parseSubredditInput("pics+aww"))
        assertNull(FeedTarget.parseSubredditInput("a"))
        assertNull(FeedTarget.parseSubredditInput("has space"))
    }

    @Test
    fun `maps special feeds`() {
        assertEquals(FeedTarget.Home, FeedTarget.of(null))
        assertEquals(FeedTarget.Popular, FeedTarget.of("Popular"))
        assertEquals(FeedTarget.All, FeedTarget.of("all"))
        assertEquals(FeedTarget.Subreddit("Kotlin"), FeedTarget.of("Kotlin"))
    }
}
