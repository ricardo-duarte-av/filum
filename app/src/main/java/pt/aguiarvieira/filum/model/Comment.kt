package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface CommentNode {
    val id: String
    val depth: Int

    @Immutable
    data class Item(
        override val id: String,
        override val depth: Int,
        val fullname: String,
        val parentFullname: String,
        val author: String,
        val body: String,
        val score: Int,
        val scoreHidden: Boolean,
        val ageLabel: String,
        val isSubmitter: Boolean,
        val distinguished: String?,
        val flair: String?,
        val vote: Vote,
        val isStickied: Boolean,
        val isEdited: Boolean = false,
        val isSaved: Boolean = false,
        /** Media referenced from [body], keyed by Reddit media id (e.g. `giphy|abc`). */
        val media: Map<String, InlineMedia> = emptyMap(),
        val isLocked: Boolean = false,
        /** Moderator view; null unless Reddit sent moderator fields. */
        val mod: ModState? = null,
        val replies: List<CommentNode>,
    ) : CommentNode

    /** Collapsed children. [count] == 0 with no children means "continue this thread". */
    @Immutable
    data class More(
        override val id: String,
        override val depth: Int,
        val parentFullname: String,
        val count: Int,
        val childIds: List<String>,
    ) : CommentNode {
        val isContinueThread: Boolean get() = count == 0 && childIds.isEmpty()
    }
}
