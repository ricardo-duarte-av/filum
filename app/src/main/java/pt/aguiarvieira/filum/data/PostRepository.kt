package pt.aguiarvieira.filum.data

import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.CommentSort
import pt.aguiarvieira.filum.data.reddit.FeedPage
import pt.aguiarvieira.filum.data.reddit.FeedSort
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.TimeRange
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

    suspend fun feedPage(
        subreddit: String?,
        sort: FeedSort = FeedSort.Best,
        time: TimeRange? = null,
        after: String? = null,
        limit: Int = 25,
    ): FeedPage {
        val page = api.feed(subreddit, sort, time, after, limit).toFeedPage(json, nowEpochSec())
        page.posts.forEach { cache[it.id] = it }
        return page
    }

    suspend fun postWithComments(postId: String, sort: CommentSort? = null): PostWithComments {
        val listings = api.comments(postId, sort)
        val now = nowEpochSec()
        val post = listings.getOrNull(0)?.toFeedPage(json, now)?.posts?.firstOrNull()
            ?: cache[postId]
            ?: error("Post not found")
        cache[post.id] = post
        val comments = listings.getOrNull(1)?.toCommentTree(json, now).orEmpty()
        return PostWithComments(post, comments)
    }
}
