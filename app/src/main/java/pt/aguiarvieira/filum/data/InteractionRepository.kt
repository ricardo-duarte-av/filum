package pt.aguiarvieira.filum.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.media.UploadFile
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.ReportReason
import pt.aguiarvieira.filum.data.reddit.SubmitKind
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuth
import pt.aguiarvieira.filum.data.reddit.dto.Kinds
import pt.aguiarvieira.filum.data.reddit.dto.LinkDto
import pt.aguiarvieira.filum.data.reddit.dto.SubmitData
import pt.aguiarvieira.filum.data.reddit.toCommentNodes
import pt.aguiarvieira.filum.data.reddit.toPost
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.PostOverride
import pt.aguiarvieira.filum.model.Vote

/** Changes made through Filum that open screens should reflect. */
sealed interface ContentEvent {
    data class CommentAdded(val postId: String, val parentFullname: String, val comment: CommentNode.Item) : ContentEvent
    data class CommentEdited(val comment: CommentNode.Item) : ContentEvent
    data class CommentDeleted(val fullname: String) : ContentEvent
    data class PostEdited(val post: Post) : ContentEvent
    data class PostDeleted(val postId: String) : ContentEvent
}

/**
 * Votes, saves, hides, replies, edits, deletes, reports and submissions. Post votes and saves are
 * applied optimistically as [overrides] (keyed by fullname) that every feed and post screen renders
 * on top of the fetched data, and rolled back if Reddit refuses. Writes go out one at a time so
 * quick toggles reach Reddit in order.
 */
class InteractionRepository(
    private val api: RedditApi,
    private val auth: RedditAuth,
    private val posts: PostRepository,
    private val json: Json,
    private val messenger: Messenger,
    private val scope: CoroutineScope,
    private val uploader: pt.aguiarvieira.filum.data.media.MediaUploader,
    private val watcher: pt.aguiarvieira.filum.data.media.SubmissionWatcher,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val writes = Mutex()

    private val _overrides = MutableStateFlow<Map<String, PostOverride>>(emptyMap())
    val overrides: StateFlow<Map<String, PostOverride>> = _overrides.asStateFlow()

    private val _hidden = MutableStateFlow<Set<String>>(emptySet())

    /** Fullnames of posts hidden (or deleted) in this session; feeds filter them out. */
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    private val _events = MutableSharedFlow<ContentEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<ContentEvent> = _events.asSharedFlow()

    suspend fun currentUser(): String? = auth.state.first().username

    private suspend fun requireUser(action: String): String =
        currentUser() ?: throw LoginRequiredException(action)

    private suspend fun <T> write(action: String, block: suspend () -> T): T {
        requireUser(action)
        return writes.withLock { block() }
    }

    /** Runs [block] in the app scope (survives leaving the screen) and reports failures. */
    fun launchReporting(block: suspend () -> Unit) {
        scope.launch { runCatching { block() }.onFailure { messenger.error(it) } }
    }

    // ---- Moderation: optimistic, like votes ----

    private suspend fun requireModAccess() {
        requireUser("moderate")
        if (!auth.hasModScopes()) throw ModAccessRequiredException()
    }

    /** Runs a moderator action on [post], showing [change] at once and undoing it if Reddit refuses. */
    fun moderatePost(
        post: Post,
        done: String?,
        change: (PostOverride) -> PostOverride,
        call: suspend () -> Unit,
    ): Unit = launchReporting {
        requireModAccess()
        val previous = _overrides.value[post.fullname]
        _overrides.update { it + (post.fullname to change(previous ?: PostOverride())) }
        try {
            write("moderate") { call() }
        } catch (e: Throwable) {
            restore(post.fullname, previous)
            throw e
        }
        done?.let { messenger.show(it) }
    }

    /** A moderator action; the caller updates what's on screen. */
    suspend fun moderate(call: suspend () -> Unit) {
        requireModAccess()
        write("moderate") { call() }
    }

    suspend fun moderateComment(call: suspend () -> Unit) = moderate(call)

    // ---- Posts: fire-and-forget, optimistic ----

    fun votePost(post: Post, vote: Vote): Unit = launchReporting {
        val previous = _overrides.value[post.fullname]
        _overrides.update { it + (post.fullname to (previous ?: PostOverride()).copy(vote = vote)) }
        try {
            write("vote") { api.vote(post.fullname, vote.dir) }
        } catch (e: Throwable) {
            restore(post.fullname, previous)
            throw e
        }
    }

    fun setPostSaved(post: Post, saved: Boolean): Unit = launchReporting {
        val previous = _overrides.value[post.fullname]
        _overrides.update { it + (post.fullname to (previous ?: PostOverride()).copy(isSaved = saved)) }
        try {
            write("save posts") { api.setSaved(post.fullname, saved) }
        } catch (e: Throwable) {
            restore(post.fullname, previous)
            throw e
        }
        messenger.show(if (saved) "Saved" else "Removed from saved")
    }

    fun setPostHidden(post: Post, hidden: Boolean): Unit = launchReporting {
        requireUser("hide posts")
        _hidden.update { if (hidden) it + post.fullname else it - post.fullname }
        try {
            write("hide posts") { api.setHidden(post.fullname, hidden) }
        } catch (e: Throwable) {
            _hidden.update { if (hidden) it - post.fullname else it + post.fullname }
            throw e
        }
        if (hidden) messenger.show("Post hidden", actionLabel = "Undo") { setPostHidden(post, hidden = false) }
    }

    private fun restore(fullname: String, previous: PostOverride?) {
        _overrides.update { if (previous == null) it - fullname else it + (fullname to previous) }
    }

    // ---- Comments and text: suspending, the caller updates its own tree ----

    suspend fun voteComment(fullname: String, vote: Vote) = write("vote") { api.vote(fullname, vote.dir) }

    suspend fun setCommentSaved(fullname: String, saved: Boolean) =
        write("save comments") { api.setSaved(fullname, saved) }

    /** Replies to a post, comment or private message (t4: nothing to add to a thread). */
    suspend fun reply(postId: String, parentFullname: String, markdown: String): CommentNode.Item? {
        val thing = write("comment") { api.comment(parentFullname, markdown) }
        if (parentFullname.startsWith("t4_") || thing.kind != Kinds.COMMENT) return null
        val comment = listOf(thing).toCommentNodes(json, nowEpochSec()).firstOrNull() as? CommentNode.Item
            ?: error("Reddit returned an unexpected reply")
        _events.emit(ContentEvent.CommentAdded(postId, parentFullname, comment))
        return comment
    }

    suspend fun editComment(fullname: String, markdown: String): CommentNode.Item {
        val thing = write("edit") { api.editText(fullname, markdown) }
        val comment = listOf(thing).toCommentNodes(json, nowEpochSec()).firstOrNull() as? CommentNode.Item
            ?: error("Reddit returned an unexpected comment")
        _events.emit(ContentEvent.CommentEdited(comment.copy(isEdited = true)))
        return comment
    }

    suspend fun editPost(fullname: String, markdown: String): Post {
        val thing = write("edit") { api.editText(fullname, markdown) }
        check(thing.kind == Kinds.LINK) { "Reddit returned an unexpected post" }
        val edited = json.decodeFromJsonElement(LinkDto.serializer(), thing.data).toPost(nowEpochSec())
        // Keep what the edit response may leave out (media resolved from the original listing).
        val merged = posts.cached(edited.id)?.copy(body = edited.body, bodyMedia = edited.bodyMedia) ?: edited
        posts.remember(merged)
        _events.emit(ContentEvent.PostEdited(merged))
        return merged
    }

    suspend fun deleteComment(fullname: String) {
        write("delete") { api.delete(fullname) }
        _events.emit(ContentEvent.CommentDeleted(fullname))
    }

    suspend fun deletePost(post: Post) {
        write("delete") { api.delete(post.fullname) }
        _hidden.update { it + post.fullname }
        _events.emit(ContentEvent.PostDeleted(post.id))
    }

    suspend fun sendMessage(to: String, subject: String, markdown: String) =
        write("send messages") { api.compose(to.removePrefix("u/").removePrefix("/u/"), subject, markdown) }

    /**
     * Image or video post: lease and upload the file (and a video's poster frame), submit, then
     * wait for Reddit to announce the new post. Returns its id, or null if Reddit didn't say in time;
     * the post then shows up on the user's profile.
     */
    suspend fun submitMedia(
        subreddit: String,
        kind: SubmitKind,
        title: String,
        file: UploadFile,
        poster: UploadFile?,
        flairId: String?,
        flairText: String?,
        nsfw: Boolean,
        spoiler: Boolean,
        sendReplies: Boolean,
        onSubmitted: () -> Unit = {},
    ): String? {
        requireUser("post")
        // Uploads run outside the write lock, so votes and saves don't wait behind a long video.
        val url = uploader.upload(api.mediaAssetLease(file.fileName, file.mimeType), file)
        val posterUrl = poster?.let { uploader.upload(api.mediaAssetLease(it.fileName, it.mimeType), it) }
        val websocket = write("post") {
            api.submitMedia(subreddit, kind, title, url, posterUrl, flairId, flairText, nsfw, spoiler, sendReplies)
        }
        onSubmitted()
        return websocket?.let { watcher.awaitPostId(it) }
    }

    suspend fun blockUser(name: String) {
        write("block users") { api.blockUser(name) }
        messenger.show("Blocked u/$name")
    }

    suspend fun report(fullname: String, subreddit: String, reason: ReportReason) =
        write("report") { api.report(fullname, subreddit, reason) }

    suspend fun submit(
        subreddit: String,
        kind: SubmitKind,
        title: String,
        body: String?,
        url: String?,
        flairId: String?,
        flairText: String?,
        nsfw: Boolean,
        spoiler: Boolean,
        sendReplies: Boolean,
    ): SubmitData = write("post") {
        api.submit(subreddit, kind, title, body, url, flairId, flairText, nsfw, spoiler, sendReplies)
    }
}
