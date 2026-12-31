package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

/** Local changes to a post (your vote, saved state) made since it was fetched. */
@Immutable
data class PostOverride(val vote: Vote? = null, val isSaved: Boolean? = null)

/** Reddit's score already counts your vote, so swapping votes shifts it by the difference. */
fun scoreWith(score: Int, original: Vote, current: Vote): Int = score - original.dir + current.dir

fun Post.applying(override: PostOverride?): Post {
    if (override == null) return this
    val newVote = override.vote ?: vote
    return copy(
        vote = newVote,
        score = scoreWith(score, vote, newVote),
        isSaved = override.isSaved ?: isSaved,
    )
}
