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
