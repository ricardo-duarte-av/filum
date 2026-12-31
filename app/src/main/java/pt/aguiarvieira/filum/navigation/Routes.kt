package pt.aguiarvieira.filum.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** A feed: front page (null subreddit), r/popular, r/all or any subreddit. */
@Serializable
data class FeedKey(val subreddit: String? = null) : NavKey

/** A post; [focusCommentId] shows a single thread ("continue this thread" / permalinks). */
@Serializable
data class PostKey(val postId: String, val focusCommentId: String? = null) : NavKey

@Serializable
data object AccountKey : NavKey

@Serializable
data object ClientSetupKey : NavKey

/** Full-screen media of a (cached) post; [origin] names the shared-element source ("feed"/"detail"). */
@Serializable
data class MediaKey(val postId: String, val index: Int = 0, val origin: String? = null) : NavKey

enum class ComposeMode { Reply, EditComment, EditPost }

/**
 * Write a reply to [targetFullname] (a post or comment), or edit it. [contextAuthor]/[contextText]
 * show what you're replying to; [parentDepth] places a reply in the thread (-1 for the post).
 */
@Serializable
data class ComposeKey(
    val mode: ComposeMode,
    val postId: String,
    val targetFullname: String,
    val contextAuthor: String? = null,
    val contextText: String? = null,
    val parentDepth: Int = -1,
) : NavKey {
    val draftKey: String get() = "$mode:$targetFullname"
}

/** New post, optionally into [subreddit]. */
@Serializable
data class SubmitKey(val subreddit: String? = null) : NavKey
