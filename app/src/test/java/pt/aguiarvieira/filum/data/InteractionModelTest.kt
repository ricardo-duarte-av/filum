package pt.aguiarvieira.filum.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.aguiarvieira.filum.data.reddit.dto.JsonApiResponse
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.PostOverride
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.model.applying
import pt.aguiarvieira.filum.model.scoreWith

class InteractionModelTest {
    private fun c(id: String, parent: String, depth: Int, vararg replies: CommentNode) = CommentNode.Item(
        id = id, depth = depth, fullname = "t1_$id", parentFullname = parent, author = "a", body = id,
        score = 1, scoreHidden = false, ageLabel = "1h", isSubmitter = false, distinguished = null,
        flair = null, vote = Vote.None, isStickied = false, replies = replies.toList(),
    )

    @Test
    fun `score follows vote changes`() {
        assertEquals(11, scoreWith(10, Vote.None, Vote.Up))
        assertEquals(8, scoreWith(10, Vote.Up, Vote.Down))
        assertEquals(10, scoreWith(11, Vote.Up, Vote.None))
    }

    @Test
    fun `override applies vote and save`() {
        val post = Post(id = "p", subreddit = "s", author = "a", title = "t", score = 5, commentCount = 0, ageLabel = "1h")
        val voted = post.applying(PostOverride(vote = Vote.Up, isSaved = true))
        assertEquals(6, voted.score)
        assertEquals(Vote.Up, voted.vote)
        assertEquals(true, voted.isSaved)
        assertEquals(post, post.applying(null))
    }

    @Test
    fun `replies go first under their parent, one level deeper`() {
        val tree = listOf(c("a", "t3_p", 0, c("b", "t1_a", 1)), c("d", "t3_p", 0))
        val reply = c("new", "t1_b", 0)
        val updated = CommentTree.insertReply(tree, "t3_p", "t1_b", reply)!!
        val b = CommentTree.find(updated, "b")!!
        assertEquals("new", b.replies.first().id)
        assertEquals(2, b.replies.first().depth)

        val top = CommentTree.insertReply(tree, "t3_p", "t3_p", c("top", "t3_p", 3))!!
        assertEquals(listOf("top", "a", "d"), top.map { it.id })
        assertEquals(0, top.first().depth)

        assertNull(CommentTree.insertReply(tree, "t3_p", "t1_missing", reply))
    }

    @Test
    fun `updates a nested comment by fullname`() {
        val tree = listOf(c("a", "t3_p", 0, c("b", "t1_a", 1)))
        val updated = CommentTree.updateItem(tree, "t1_b") { it.copy(body = "edited") }
        assertEquals("edited", CommentTree.find(updated, "b")!!.body)
        assertEquals("a", CommentTree.find(updated, "a")!!.body)
    }

    @Test
    fun `reads reddit's json errors`() {
        val json = Json { ignoreUnknownKeys = true }
        val limited = json.decodeFromString(
            JsonApiResponse.serializer(),
            """{"json": {"errors": [["RATELIMIT", "Take a break for 5 minutes before trying again.", "ratelimit"]]}}""",
        )
        assertEquals("Take a break for 5 minutes before trying again.", limited.json.firstError)
        val ok = json.decodeFromString(JsonApiResponse.serializer(), """{"json": {"errors": [], "data": {"things": []}}}""")
        assertNull(ok.json.firstError)
    }
}
