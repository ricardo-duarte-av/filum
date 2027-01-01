package pt.aguiarvieira.filum.data

import java.time.OffsetDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.ageLabel
import pt.aguiarvieira.filum.data.reddit.dto.Kinds
import pt.aguiarvieira.filum.data.reddit.dto.ModActionDto
import pt.aguiarvieira.filum.data.reddit.dto.ModmailConversationDto
import pt.aguiarvieira.filum.data.reddit.dto.ModmailMessageDto
import pt.aguiarvieira.filum.data.reddit.dto.ModmailThreadDto
import pt.aguiarvieira.filum.data.reddit.toProfileItems
import pt.aguiarvieira.filum.model.ModItem
import pt.aguiarvieira.filum.model.ModLogEntry
import pt.aguiarvieira.filum.model.ModQueue
import pt.aguiarvieira.filum.model.ModmailConversation
import pt.aguiarvieira.filum.model.ModmailFilter
import pt.aguiarvieira.filum.model.ModmailMessage
import pt.aguiarvieira.filum.model.ModmailThread
import pt.aguiarvieira.filum.model.ProfileItem
import pt.aguiarvieira.filum.model.RelUser
import pt.aguiarvieira.filum.model.RemovalNotice
import pt.aguiarvieira.filum.model.RemovalReason

/** "mod" is Reddit's name for every subreddit the user moderates, in moderator listings. */
const val ALL_MODERATED = "mod"

enum class ModRelation(val path: String, val label: String) { Banned("banned", "Banned"), Muted("muted", "Muted") }

/** The moderator workspace: queues, mod log, banned and muted users, modmail. */
class ModRepository(
    private val api: RedditApi,
    private val posts: PostRepository,
    private val json: Json,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val _unreadModmail = MutableStateFlow(0)

    /** Unread modmail across the user's subreddits, for the drawer badge. */
    val unreadModmail: StateFlow<Int> = _unreadModmail.asStateFlow()

    suspend fun refreshUnread(isModerator: Boolean) {
        _unreadModmail.value = if (!isModerator) 0 else runCatching {
            api.modmailUnreadCount().filterKeys { it !in setOf("archived", "highlighted") }.values.sum()
        }.getOrDefault(_unreadModmail.value)
    }

    suspend fun queuePage(subreddit: String, queue: ModQueue, after: String?, limit: Int): Page<ModItem> {
        val listing = api.modListing(subreddit, queue.path, after, limit)
        val items = listing.data.children.toProfileItems(json, nowEpochSec()).map { item ->
            when (item) {
                is ProfileItem.PostItem -> ModItem.PostItem(item.post).also { posts.remember(item.post) }
                is ProfileItem.CommentItem -> ModItem.CommentItem(item.comment)
            }
        }
        return Page(items, listing.data.after)
    }

    suspend fun logPage(subreddit: String, after: String?, limit: Int): Page<ModLogEntry> {
        val listing = api.modLog(subreddit, after, limit)
        val now = nowEpochSec()
        val entries = listing.data.children.mapNotNull { thing ->
            if (thing.kind != Kinds.MOD_ACTION) return@mapNotNull null
            runCatching { json.decodeFromJsonElement(ModActionDto.serializer(), thing.data) }.getOrNull()?.let { a ->
                ModLogEntry(
                    id = a.id,
                    moderator = a.mod,
                    action = a.action,
                    details = listOfNotNull(a.details, a.description).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null },
                    targetAuthor = a.targetAuthor?.takeIf { it.isNotBlank() },
                    targetTitle = (a.targetTitle ?: a.targetBody)?.takeIf { it.isNotBlank() },
                    targetPermalink = a.targetPermalink?.takeIf { it.isNotBlank() },
                    subreddit = a.subreddit,
                    ageLabel = ageLabel(a.createdUtc, now),
                )
            }
        }
        return Page(entries, listing.data.after)
    }

    suspend fun relPage(subreddit: String, relation: ModRelation, after: String?, limit: Int): Page<RelUser> {
        val list = api.relUsers(subreddit, relation.path, after, limit)
        val now = nowEpochSec()
        return Page(
            list.data.children.map { RelUser(it.name, it.note?.takeIf { n -> n.isNotBlank() }, it.daysLeft, ageLabel(it.date, now)) },
            list.data.after,
        )
    }

    suspend fun ban(subreddit: String, name: String, days: Int?, reason: String?, message: String?, note: String?) =
        api.ban(subreddit, name, days, reason, message, note)

    suspend fun mute(subreddit: String, name: String, note: String?) = api.mute(subreddit, name, note)

    suspend fun lift(subreddit: String, name: String, relation: ModRelation) = api.unrelate(subreddit, name, relation.path)

    /** Modmail conversations, newest first. [subreddits] null = all of the user's. */
    suspend fun modmailPage(subreddits: List<String>?, filter: ModmailFilter, after: String?, limit: Int): Page<ModmailConversation> {
        val list = api.modmailConversations(subreddits, filter.param, after, limit)
        val conversations = list.conversationIds.mapNotNull { id -> list.conversations[id]?.toModel(list.messages) }
        return Page(conversations, list.conversationIds.lastOrNull()?.takeIf { list.conversationIds.size >= limit })
    }

    suspend fun thread(id: String): ModmailThread = api.modmailConversation(id).toModel().also { refreshUnread(true) }

    suspend fun reply(id: String, body: String, internal: Boolean, hideAuthor: Boolean): ModmailThread =
        api.modmailReply(id, body, internal, hideAuthor).toModel()

    private val reasons = java.util.concurrent.ConcurrentHashMap<String, List<RemovalReason>>()

    /** The subreddit's saved removal reasons, in its order (cached for the session). */
    suspend fun removalReasons(subreddit: String): List<RemovalReason> = reasons.getOrPut(subreddit.lowercase()) {
        val dto = api.removalReasons(subreddit)
        dto.order.mapNotNull { id -> dto.data[id]?.let { RemovalReason(id, it.title, it.message) } }
            .ifEmpty { dto.data.map { (id, r) -> RemovalReason(id, r.title, r.message) } }
    }

    /**
     * Removes [fullname]; with a [reason], tags it; with a [message] and a [notice] that sends
     * something, tells the author.
     */
    suspend fun remove(fullname: String, reason: RemovalReason?, message: String?, notice: RemovalNotice, note: String?) {
        api.remove(fullname, spam = false)
        reason?.let { api.setRemovalReason(fullname, it.id, note) }
        val type = notice.param
        if (type != null && !message.isNullOrBlank()) {
            api.sendRemovalMessage(fullname, reason?.title ?: "Removed", message, type)
        }
    }

    /** Starts a conversation with [to] from [subreddit]; returns the new conversation. */
    suspend fun newModmail(subreddit: String, to: String, subject: String, body: String, hideAuthor: Boolean): ModmailThread =
        api.newModmail(subreddit, to, subject, body, hideAuthor).toModel()

    suspend fun archive(id: String, archived: Boolean) = api.modmailArchive(id, archived)

    suspend fun highlight(id: String, highlighted: Boolean) = api.modmailHighlight(id, highlighted)

    private fun ModmailThreadDto.toModel(): ModmailThread {
        val now = nowEpochSec()
        val ordered = conversation.objIds.filter { it.key == "messages" }.mapNotNull { messages[it.id] }
            .ifEmpty { messages.values.sortedBy { it.date.orEmpty() } }
        return ModmailThread(
            conversation = conversation.toModel(messages),
            messages = ordered.map { it.toModel(now) },
            userBanned = user?.banStatus?.isBanned == true,
            userMuted = user?.muteStatus?.isMuted == true,
            userAccountAge = user?.created?.let { isoAge(it, now) },
        )
    }

    private fun ModmailConversationDto.toModel(messages: Map<String, ModmailMessageDto>): ModmailConversation {
        val last = objIds.lastOrNull { it.key == "messages" }?.let { messages[it.id] }
        return ModmailConversation(
            id = id,
            subject = subject.ifBlank { "(no subject)" },
            subreddit = owner?.displayName.orEmpty(),
            participant = participant?.name?.takeIf { it.isNotBlank() },
            snippet = last?.bodyMarkdown?.replace('\n', ' ')?.take(200),
            lastAuthor = last?.author?.name,
            ageLabel = isoAge(lastUpdated, nowEpochSec()),
            isUnread = lastUnread != null,
            isHighlighted = isHighlighted,
            isArchived = state == 2,
            isInternal = isInternal,
            messageCount = numMessages,
        )
    }

    private fun ModmailMessageDto.toModel(now: Long) = ModmailMessage(
        id = id,
        author = author?.name.orEmpty().ifBlank { "[deleted]" },
        isMod = author?.isMod == true,
        isAdmin = author?.isAdmin == true,
        isAuthorHidden = author?.isHidden == true,
        isInternal = isInternal,
        body = bodyMarkdown,
        ageLabel = isoAge(date, now),
    )

    private fun isoAge(iso: String?, now: Long): String =
        iso?.let { runCatching { ageLabel(OffsetDateTime.parse(it).toEpochSecond().toDouble(), now) }.getOrNull() }.orEmpty()
}
