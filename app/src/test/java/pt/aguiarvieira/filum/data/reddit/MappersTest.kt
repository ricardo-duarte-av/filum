package pt.aguiarvieira.filum.data.reddit

import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.filum.data.reddit.dto.Listing
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Vote

class MappersTest {
    private val json = RedditJson
    private val now = 1_767_000_000L

    @Test
    fun `parses a feed with self, image, gallery and video posts`() {
        val page = json.decodeFromString(Listing.serializer(), Fixtures.FEED).toFeedPage(json, now)

        assertEquals("t3_after", page.after)
        assertEquals(4, page.posts.size)

        val self = page.posts[0]
        assertEquals("Self post", self.title)
        assertEquals("Body text", self.body)
        assertNull(self.media)
        assertNull(self.domain)
        assertEquals(Vote.Up, self.vote)
        assertEquals("2h", self.ageLabel)

        val image = page.posts[1].media
        assertNotNull(image)
        assertEquals("https://preview.redd.it/img-1080.jpg", image!!.url)
        assertEquals(4000f / 3000f, image.aspectRatio, 0.001f)
        assertTrue(page.posts[1].isNsfw)

        val gallery = page.posts[2].media!!
        assertEquals(2, gallery.galleryCount)
        assertEquals("https://preview.redd.it/g1-640.jpg", gallery.url)
        assertEquals(640f / 480f, gallery.aspectRatio, 0.001f)

        val video = page.posts[3].media!!
        assertTrue(video.isVideo)
        assertEquals("https://v.redd.it/abc/HLSPlaylist.m3u8", video.videoUrl)
        assertEquals(9f / 16f, video.aspectRatio, 0.001f)
        assertEquals(Vote.Down, page.posts[3].vote)
    }

    @Test
    fun `parses a nested comment tree with more and continue-thread nodes`() {
        val listings = json.decodeFromString(ListSerializer(Listing.serializer()), Fixtures.COMMENTS)
        val post = listings[0].toFeedPage(json, now).posts.single()
        assertEquals("p1", post.id)

        val tree = listings[1].toCommentTree(json, now)
        assertEquals(2, tree.size)

        val top = tree[0] as CommentNode.Item
        assertEquals("first!", top.body)
        assertTrue(top.isSubmitter)
        assertEquals(2, top.replies.size)

        val reply = top.replies[0] as CommentNode.Item
        assertEquals(1, reply.depth)
        assertTrue(reply.replies.isEmpty()) // replies == ""

        val cont = top.replies[1] as CommentNode.More
        assertTrue(cont.isContinueThread)

        val more = tree[1] as CommentNode.More
        assertEquals(12, more.count)
        assertEquals(listOf("x1", "x2"), more.childIds)
        assertTrue(!more.isContinueThread)
    }

    @Test
    fun `age labels`() {
        assertEquals("now", ageLabel((now - 10).toDouble(), now))
        assertEquals("5m", ageLabel((now - 300).toDouble(), now))
        assertEquals("3d", ageLabel((now - 3 * 86_400).toDouble(), now))
        assertEquals("2y", ageLabel((now - 2 * 365L * 86_400).toDouble(), now))
    }
}
