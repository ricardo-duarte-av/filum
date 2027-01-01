package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

@Immutable
data class Community(
    val name: String,
    val title: String = "",
    val description: String = "",
    val iconUrl: String? = null,
    val bannerUrl: String? = null,
    val subscribers: Int? = null,
    val activeUsers: Int? = null,
    val isSubscribed: Boolean = false,
    val isNsfw: Boolean = false,
)

/** A custom feed (multireddit). */
@Immutable
data class CustomFeed(
    val name: String,
    val displayName: String,
    val path: String,
    val iconUrl: String? = null,
    val subreddits: List<String> = emptyList(),
)

@Immutable
data class UserProfile(
    val name: String,
    val iconUrl: String? = null,
    val bannerUrl: String? = null,
    val bio: String = "",
    val totalKarma: Int = 0,
    val linkKarma: Int = 0,
    val commentKarma: Int = 0,
    /** "Redditor for 3y". */
    val accountAge: String = "",
    val isSuspended: Boolean = false,
)

/** A comment shown outside its thread (profile, saved), with the post it belongs to. */
@Immutable
data class UserComment(
    val id: String,
    val fullname: String,
    val postId: String,
    val postTitle: String,
    val subreddit: String,
    val author: String,
    val body: String,
    val score: Int,
    val vote: Vote,
    val ageLabel: String,
    val isSaved: Boolean = false,
    val media: Map<String, InlineMedia> = emptyMap(),
    /** Moderator view; only in moderator listings. */
    val mod: ModState? = null,
)

/** Profile and saved listings mix posts and comments. */
@Immutable
sealed interface ProfileItem {
    val key: String

    data class PostItem(val post: Post) : ProfileItem {
        override val key: String get() = post.fullname
    }

    data class CommentItem(val comment: UserComment) : ProfileItem {
        override val key: String get() = comment.fullname
    }
}

@Immutable
data class InboxMessage(
    val id: String,
    val fullname: String,
    val author: String?,
    val recipient: String?,
    val subject: String,
    val body: String,
    val ageLabel: String,
    val isNew: Boolean,
    /** A reply to your post/comment or a mention, rather than a private message. */
    val isComment: Boolean,
    val postId: String? = null,
    val commentId: String? = null,
    val postTitle: String? = null,
    val subreddit: String? = null,
    /** "comment_reply", "post_reply", "username_mention", or null for messages. */
    val type: String? = null,
)
