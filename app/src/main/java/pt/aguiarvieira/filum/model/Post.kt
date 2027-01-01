package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

/** UI-facing post model. M1 maps Reddit `t3` things into this. */
@Immutable
data class Post(
    val id: String,
    val subreddit: String,
    val author: String,
    val title: String,
    val body: String? = null,
    val score: Int,
    val commentCount: Int,
    val ageLabel: String,
    val domain: String? = null,
    val flair: String? = null,
    val media: PostMedia? = null,
    val isNsfw: Boolean = false,
    val isSpoiler: Boolean = false,
    /** Reddit fullname (t3_xxx), used by vote/save/hide. */
    val fullname: String = "t3_$id",
    val permalink: String = "",
    val url: String? = null,
    val isStickied: Boolean = false,
    val vote: Vote = Vote.None,
    val isSaved: Boolean = false,
    /** Sort the author/mods suggest for the comments (Reddit's `suggested_sort`). */
    val suggestedCommentSort: String? = null,
    /** Media referenced from [body]. */
    val bodyMedia: Map<String, InlineMedia> = emptyMap(),
    /** Full-size media for the viewer, in gallery order. Empty for text posts. */
    val mediaItems: List<MediaItem> = emptyList(),
    /** No new comments. */
    val isLocked: Boolean = false,
    /** Older than six months: no votes or comments. */
    val isArchived: Boolean = false,
    /** Subreddit and id of the original post, for crossposts. */
    val crosspostSubreddit: String? = null,
    val crosspostId: String? = null,
    val poll: Poll? = null,
    /** Marked [M] by a moderator. */
    val isDistinguished: Boolean = false,
    /** Moderator view (reports, approved/removed); null unless Reddit sent moderator fields. */
    val mod: ModState? = null,
) {
    val canReply: Boolean get() = !isLocked && !isArchived
    val canVote: Boolean get() = !isArchived
}

enum class Vote(val dir: Int) { Up(1), None(0), Down(-1) }

@Immutable
data class PostMedia(
    /** Remote URL, or null for locally-rendered placeholder art (sample data / screenshots). */
    val url: String? = null,
    val aspectRatio: Float,
    /** ARGB used as placeholder / sample art colour. */
    val placeholderArgb: Long,
    val isVideo: Boolean = false,
    val galleryCount: Int = 0,
    /** Playable stream for videos / GIFs (HLS preferred). */
    val videoUrl: String? = null,
    /** Sample data only: a drawn illustration instead of a remote image. */
    val sampleScene: SampleScene? = null,
)

enum class FeedLayout { List, Card, Gallery }
