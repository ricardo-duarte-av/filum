package pt.aguiarvieira.filum.data

import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.CommentSort
import pt.aguiarvieira.filum.data.reddit.FeedPage
import pt.aguiarvieira.filum.data.reddit.FeedSort
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.TimeRange
import pt.aguiarvieira.filum.data.reddit.toCommentNodes
import pt.aguiarvieira.filum.data.reddit.toCommentTree
import pt.aguiarvieira.filum.data.reddit.toFeedPage
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post
import java.util.concurrent.ConcurrentHashMap

data class PostWithComments(val post: Post, val comments: List<CommentNode>)

class PostRepository(
    private val api: RedditApi,
    private val json: Json,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    /** Posts seen in feeds, so a post screen can render instantly (and for the container transform). */
    private val cache = ConcurrentHashMap<String, Post>()

    fun cached(postId: String): Post? = cache[postId]

    /** Stores a post that didn't come from a feed (edits, or media opened from a bare link). */
    fun remember(post: Post) {
        cache[post.id] = post
    }

    suspend fun feedPage(
        basePath: String?,
        sort: FeedSort = FeedSort.Best,
        time: TimeRange? = null,
        after: String? = null,
        limit: Int = 25,
    ): FeedPage {
        val page = api.feed(basePath, sort, time, after, limit).toFeedPage(json, nowEpochSec())
        page.posts.forEach { cache[it.id] = it }
        return page
    }

    /** A page of an arbitrary listing of links (search results, a user's posts). */
    fun toPosts(listing: pt.aguiarvieira.filum.data.reddit.dto.Listing): FeedPage {
        val page = listing.toFeedPage(json, nowEpochSec())
        page.posts.forEach { cache[it.id] = it }
        return page
    }

    suspend fun postWithComments(
        postId: String,
        sort: CommentSort? = null,
        focusCommentId: String? = null,
    ): PostWithComments {
        val listings = api.comments(postId, sort, focusCommentId = focusCommentId)
        val now = nowEpochSec()
        val post = listings.getOrNull(0)?.toFeedPage(json, now)?.posts?.firstOrNull()
            ?: cache[postId]
            ?: error("Post not found")
        cache[post.id] = post
        val comments = listings.getOrNull(1)?.toCommentTree(json, now).orEmpty()
        return PostWithComments(post, comments)
    }

    /**
     * Expands a "more" node. Returns the nodes that replace it; when it held more than 100 ids, a
     * smaller "more" with the remainder is appended.
     */
    suspend fun loadMore(linkFullname: String, more: CommentNode.More, sort: CommentSort?): List<CommentNode> {
        val batch = more.childIds.take(MORE_BATCH)
        val things = api.moreChildren(linkFullname, batch, sort)
        val nodes = CommentTree.assemble(things.toCommentNodes(json, nowEpochSec()))
        val rest = more.childIds.drop(MORE_BATCH)
        return if (rest.isEmpty()) {
            nodes
        } else {
            nodes + more.copy(id = rest.first(), count = (more.count - batch.size).coerceAtLeast(rest.size), childIds = rest)
        }
    }

    private companion object {
        const val MORE_BATCH = 100
    }
}
