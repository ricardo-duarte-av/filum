package pt.aguiarvieira.filum.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** A feed: front page (null subreddit), r/popular, r/all or any subreddit. */
@Serializable
data class FeedKey(
    val subreddit: String? = null,
    /** Custom feed (multireddit) path; takes precedence over [subreddit]. */
    val multiPath: String? = null,
    val multiName: String? = null,
    /** Shared key of the "r/name" label it was opened from (flies into the title). */
    val morphFrom: String? = null,
) : NavKey

/** A post; [focusCommentId] shows a single thread ("continue this thread" / permalinks). */
@Serializable
data class PostKey(
    val postId: String,
    val focusCommentId: String? = null,
    /** Shared key of the row it grows out of, when that isn't the post's own card. */
    val morphFrom: String? = null,
) : NavKey

@Serializable
data object AccountKey : NavKey

@Serializable
data object ClientSetupKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data object AboutKey : NavKey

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
    /** Shared key of the button this screen grows out of (container transform), if any. */
    val morphFrom: String? = null,
) : NavKey {
    val draftKey: String get() = "$mode:$targetFullname"
}

/** New post, optionally into [subreddit]. */
@Serializable
data class SubmitKey(val subreddit: String? = null, val morphFrom: String? = null, val kind: String? = null) : NavKey

/** Search posts (optionally only in [subreddit]), communities and users. */
@Serializable
data class SearchKey(val query: String = "", val subreddit: String? = null, val morphFrom: String? = null) : NavKey

/** A user's profile; [tab] picks the initial tab. */
@Serializable
data class UserKey(val name: String, val tab: String? = null, val morphFrom: String? = null) : NavKey

@Serializable
data object InboxKey : NavKey

/** New private message, optionally pre-addressed. */
@Serializable
data class NewMessageKey(val to: String? = null, val subject: String? = null, val morphFrom: String? = null) : NavKey

/** The moderator workspace, for one subreddit or (null) every one the user moderates. */
@Serializable
data class ModKey(val subreddit: String? = null) : NavKey

/** Starts a modmail conversation, optionally from [subreddit] and to [to]. */
@Serializable
data class NewModmailKey(val subreddit: String? = null, val to: String? = null) : NavKey

/** One modmail conversation. */
@Serializable
data class ModmailThreadKey(val conversationId: String) : NavKey

/**
 * The destination a key names, ignoring how it was reached ([morphFrom]): opening r/pics from a
 * label must find the r/pics already in the back stack.
 */
fun NavKey.destination(): NavKey = when (this) {
    is FeedKey -> copy(morphFrom = null)
    is PostKey -> copy(morphFrom = null)
    is UserKey -> copy(morphFrom = null)
    is SearchKey -> copy(morphFrom = null)
    is SubmitKey -> copy(morphFrom = null, kind = null)
    is NewMessageKey -> copy(morphFrom = null)
    is ComposeKey -> copy(morphFrom = null)
    else -> this
}
