package pt.aguiarvieira.filum.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.toInboxMessages
import pt.aguiarvieira.filum.data.reddit.toProfile
import pt.aguiarvieira.filum.data.reddit.toProfileItems
import pt.aguiarvieira.filum.model.InboxMessage
import pt.aguiarvieira.filum.model.ProfileItem
import pt.aguiarvieira.filum.model.UserProfile

/** A profile's tabs; [path] is Reddit's listing name under `user/{name}/`. */
enum class ProfileTab(val path: String, val label: String, val ownOnly: Boolean = false) {
    Posts("submitted", "Posts"),
    Comments("comments", "Comments"),
    Saved("saved", "Saved", ownOnly = true),
    Upvoted("upvoted", "Upvoted", ownOnly = true),
    Hidden("hidden", "Hidden", ownOnly = true),
}

enum class InboxTab(val path: String, val label: String) {
    All("inbox", "All"),
    Unread("unread", "Unread"),
    Messages("messages", "Messages"),
    Mentions("mentions", "Mentions"),
    Sent("sent", "Sent"),
}

/** Profiles, their listings, and the inbox (with the unread count shown on the drawer button). */
class UserRepository(
    private val api: RedditApi,
    private val posts: PostRepository,
    private val json: Json,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val _unread = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unread.asStateFlow()

    private val _me = MutableStateFlow<UserProfile?>(null)

    /** The logged-in user's profile (karma, avatar) once fetched. */
    val me: StateFlow<UserProfile?> = _me.asStateFlow()

    /** Refreshes the logged-in account (avatar, karma, unread count); clears it when logged out. */
    suspend fun refreshMe(loggedIn: Boolean) {
        if (!loggedIn) {
            _me.value = null
            _unread.value = 0
            return
        }
        val account = api.me()
        _me.value = account.toProfile(nowEpochSec())
        _unread.value = account.inboxCount
    }

    suspend fun profile(name: String): UserProfile = api.userAbout(name).toProfile(nowEpochSec())

    suspend fun profilePage(name: String, tab: ProfileTab, after: String?, limit: Int): Page<ProfileItem> {
        val listing = api.userListing(name, tab.path, sort = "new".takeIf { tab == ProfileTab.Posts || tab == ProfileTab.Comments }, after, limit)
        val items = listing.data.children.toProfileItems(json, nowEpochSec())
        items.filterIsInstance<ProfileItem.PostItem>().forEach { posts.remember(it.post) }
        return Page(items, listing.data.after)
    }

    suspend fun inboxPage(tab: InboxTab, after: String?, limit: Int): Page<InboxMessage> {
        val listing = api.messages(tab.path, after, limit)
        return Page(listing.data.children.toInboxMessages(json, nowEpochSec()), listing.data.after)
    }

    suspend fun markRead(messages: List<InboxMessage>) {
        val unread = messages.filter { it.isNew }
        if (unread.isEmpty()) return
        api.markRead(unread.map { it.fullname })
        _unread.update { (it - unread.size).coerceAtLeast(0) }
    }

    suspend fun markAllRead() {
        api.markAllRead()
        _unread.value = 0
    }
}
