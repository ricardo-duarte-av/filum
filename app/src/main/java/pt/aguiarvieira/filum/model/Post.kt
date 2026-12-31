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
)

@Immutable
data class PostMedia(
    /** Remote URL, or null for locally-rendered placeholder art (sample data / screenshots). */
    val url: String? = null,
    val aspectRatio: Float,
    /** ARGB used as placeholder / sample art colour. */
    val placeholderArgb: Long,
    val isVideo: Boolean = false,
    val galleryCount: Int = 0,
)

enum class FeedLayout { List, Card, Gallery }
