package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

/** Local changes to a post (your vote, saved state) made since it was fetched. */
@Immutable
data class PostOverride(
    val vote: Vote? = null,
    val isSaved: Boolean? = null,
    // Moderator changes, shown before the feed reloads.
    val isLocked: Boolean? = null,
    val isStickied: Boolean? = null,
    val isNsfw: Boolean? = null,
    val isSpoiler: Boolean? = null,
    val isDistinguished: Boolean? = null,
    /** "" clears the flair. */
    val flair: String? = null,
    val mod: ModState? = null,
)

/** Reddit's score already counts your vote, so swapping votes shifts it by the difference. */
fun scoreWith(score: Int, original: Vote, current: Vote): Int = score - original.dir + current.dir

fun Post.applying(override: PostOverride?): Post {
    if (override == null) return this
    val newVote = override.vote ?: vote
    return copy(
        vote = newVote,
        score = scoreWith(score, vote, newVote),
        isSaved = override.isSaved ?: isSaved,
        isLocked = override.isLocked ?: isLocked,
        isStickied = override.isStickied ?: isStickied,
        isNsfw = override.isNsfw ?: isNsfw,
        isSpoiler = override.isSpoiler ?: isSpoiler,
        isDistinguished = override.isDistinguished ?: isDistinguished,
        flair = when (val f = override.flair) {
            null -> flair
            "" -> null
            else -> f
        },
        mod = override.mod ?: mod,
    )
}
