package pt.aguiarvieira.filum.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** A feed: front page (null subreddit), r/popular, r/all or any subreddit. */
@Serializable
data class FeedKey(val subreddit: String? = null) : NavKey

@Serializable
data class PostKey(val postId: String) : NavKey

@Serializable
data object AccountKey : NavKey

@Serializable
data object ClientSetupKey : NavKey
