package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

/** Moderator listings of posts and comments; [path] is Reddit's name under `r/{sub}/about/`. */
enum class ModQueue(val path: String, val label: String) {
    Queue("modqueue", "Queue"),
    Reports("reports", "Reports"),
    Unmoderated("unmoderated", "Unmoderated"),
    Spam("spam", "Spam"),
    Edited("edited", "Edited"),
}

/** A post or comment waiting for a moderator. */
@Immutable
sealed interface ModItem {
    val key: String
    val fullname: String
    val subreddit: String
    val mod: ModState?

    data class PostItem(val post: Post) : ModItem {
        override val key: String get() = post.fullname
        override val fullname: String get() = post.fullname
        override val subreddit: String get() = post.subreddit
        override val mod: ModState? get() = post.mod
    }

    data class CommentItem(val comment: UserComment) : ModItem {
        override val key: String get() = comment.fullname
        override val fullname: String get() = comment.fullname
        override val subreddit: String get() = comment.subreddit
        override val mod: ModState? get() = comment.mod
    }
}

@Immutable
data class ModLogEntry(
    val id: String,
    val moderator: String,
    val action: String,
    val details: String?,
    val targetAuthor: String?,
    val targetTitle: String?,
    val targetPermalink: String?,
    val subreddit: String,
    val ageLabel: String,
)

/** A banned or muted user. [daysLeft] is null for permanent bans (and for mutes). */
@Immutable
data class RelUser(val name: String, val note: String?, val daysLeft: Int?, val ageLabel: String)

enum class ModmailFilter(val param: String, val label: String) {
    New("new", "New"),
    InProgress("inprogress", "In progress"),
    Mod("mod", "Mod discussions"),
    Archived("archived", "Archived"),
    All("all", "All"),
}

@Immutable
data class ModmailConversation(
    val id: String,
    val subject: String,
    val subreddit: String,
    /** The user the conversation is with; null for moderator-only discussions. */
    val participant: String?,
    val snippet: String?,
    val lastAuthor: String?,
    val ageLabel: String,
    val isUnread: Boolean,
    val isHighlighted: Boolean,
    val isArchived: Boolean,
    val isInternal: Boolean,
    val messageCount: Int,
)

@Immutable
data class ModmailMessage(
    val id: String,
    val author: String,
    val isMod: Boolean,
    val isAdmin: Boolean,
    /** Sent as the subreddit, hiding the moderator's name from the user. */
    val isAuthorHidden: Boolean,
    /** A private moderator note, invisible to the user. */
    val isInternal: Boolean,
    val body: String,
    val ageLabel: String,
)

@Immutable
data class ModmailThread(
    val conversation: ModmailConversation,
    val messages: List<ModmailMessage>,
    val userBanned: Boolean = false,
    val userMuted: Boolean = false,
    val userAccountAge: String? = null,
)

/** One of a subreddit's saved removal reasons: [message] is the text sent to the author. */
@Immutable
data class RemovalReason(val id: String, val title: String, val message: String)

/** How the author hears about a removal. [param] is Reddit's `type`; null sends nothing. */
enum class RemovalNotice(val param: String?, val label: String) {
    CommentAsSubreddit("public_as_subreddit", "Reply as the subreddit"),
    Comment("public", "Reply as me"),
    Modmail("private", "Send as modmail"),
    Silent(null, "Don't tell them"),
}
