package pt.aguiarvieira.filum.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.filum.data.reddit.dto.MessageDto
import pt.aguiarvieira.filum.data.reddit.toInboxMessage
import pt.aguiarvieira.filum.model.FeedTarget

class DiscoveryTest {
    @Test
    fun `multireddit feeds use their path`() {
        val multi = FeedTarget.of(null, "/user/filum/m/tech/", "Tech")
        assertTrue(multi is FeedTarget.Multi)
        assertEquals("user/filum/m/tech", multi.basePath)
        assertEquals("Tech", multi.title)
        assertNull(FeedTarget.Home.basePath)
        assertEquals("r/kotlin", FeedTarget.Subreddit("kotlin").basePath)
    }

    @Test
    fun `comment replies point at the comment in context`() {
        val message = MessageDto(
            id = "abc",
            name = "t1_abc",
            author = "someone",
            body = "hi",
            createdUtc = 0.0,
            new = true,
            wasComment = true,
            context = "/r/kotlin/comments/1x2y3z/some_title/abc/?context=3",
            linkTitle = "Some title",
            subreddit = "kotlin",
            type = "comment_reply",
        ).toInboxMessage(nowEpochSec = 3600)
        assertTrue(message.isComment)
        assertTrue(message.isNew)
        assertEquals("1x2y3z", message.postId)
        assertEquals("abc", message.commentId)
    }

    @Test
    fun `private messages have no thread`() {
        val message = MessageDto(id = "m1", name = "t4_m1", author = "someone", subject = "Hello", body = "hi")
            .toInboxMessage(nowEpochSec = 0)
        assertFalse(message.isComment)
        assertNull(message.postId)
        assertEquals("Hello", message.subject)
    }
}
