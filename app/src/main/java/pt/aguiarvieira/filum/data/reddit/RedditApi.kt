package pt.aguiarvieira.filum.data.reddit

import io.ktor.client.request.HttpRequestBuilder
import pt.aguiarvieira.filum.data.reddit.dto.RemovalReasonsDto
import io.ktor.http.contentType
import io.ktor.client.request.setBody
import io.ktor.client.request.post
import pt.aguiarvieira.filum.data.reddit.dto.RelUserListDto
import pt.aguiarvieira.filum.data.reddit.dto.ModmailThreadDto
import pt.aguiarvieira.filum.data.reddit.dto.ModmailListDto
import io.ktor.client.request.delete
import io.ktor.client.request.forms.submitForm
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.ParametersBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import pt.aguiarvieira.filum.data.reddit.dto.AccountDto
import pt.aguiarvieira.filum.data.reddit.dto.FlairDto
import pt.aguiarvieira.filum.data.reddit.dto.JsonApiResponse
import pt.aguiarvieira.filum.data.reddit.dto.MediaLeaseDto
import pt.aguiarvieira.filum.data.reddit.dto.RulesResponse
import pt.aguiarvieira.filum.data.reddit.dto.SubmitData
import pt.aguiarvieira.filum.data.reddit.dto.ThingsData
import pt.aguiarvieira.filum.data.reddit.dto.Listing
import pt.aguiarvieira.filum.data.reddit.dto.MoreChildrenResponse
import pt.aguiarvieira.filum.data.reddit.dto.SubredditDto
import pt.aguiarvieira.filum.data.reddit.dto.Thing

enum class FeedSort(val path: String, val label: String) {
    Best("best", "Best"),
    Hot("hot", "Hot"),
    New("new", "New"),
    Top("top", "Top"),
    Rising("rising", "Rising"),
    Controversial("controversial", "Controversial"),
    ;

    val hasTimeRange: Boolean get() = this == Top || this == Controversial
}

enum class TimeRange(val param: String, val label: String) {
    Hour("hour", "Past hour"),
    Day("day", "Today"),
    Week("week", "This week"),
    Month("month", "This month"),
    Year("year", "This year"),
    All("all", "All time"),
}

enum class CommentSort(val param: String, val label: String) {
    Confidence("confidence", "Best"),
    Top("top", "Top"),
    New("new", "New"),
    Controversial("controversial", "Controversial"),
    Old("old", "Old"),
    QA("qa", "Q&A"),
    ;

    companion object {
        fun fromParam(param: String?): CommentSort? = entries.firstOrNull { it.param == param }
    }
}

class RedditApiException(val status: Int, message: String) : Exception(message)

enum class SubmitKind(val param: String) { Self("self"), Link("link"), Image("image"), Video("video") }

enum class SearchSort(val param: String, val label: String) {
    Relevance("relevance", "Relevance"),
    Hot("hot", "Hot"),
    Top("top", "Top"),
    New("new", "New"),
    Comments("comments", "Most comments"),
    ;

    val hasTimeRange: Boolean get() = this == Top || this == Relevance || this == Comments
}

/** What a report is about: a subreddit rule, a site-wide rule, or free text. */
sealed interface ReportReason {
    val text: String
    data class Rule(override val text: String) : ReportReason
    data class Site(override val text: String) : ReportReason
    data class Other(override val text: String) : ReportReason
}

/** Thin, typed wrapper over the endpoints Filum uses (https://www.reddit.com/dev/api). */
class RedditApi(private val http: RedditHttp, private val json: Json) {

    suspend fun me(): AccountDto = get("api/v1/me", AccountDto.serializer())

    /**
     * A feed of links. [basePath] null = the front page (subscriptions when logged in), else e.g.
     * `r/popular`, `r/androiddev`, `r/a+b` or a custom feed's `user/name/m/feed`.
     */
    suspend fun feed(
        basePath: String?,
        sort: FeedSort,
        time: TimeRange? = null,
        after: String? = null,
        limit: Int = 25,
    ): Listing {
        val effectiveSort = if (basePath != null && sort == FeedSort.Best) FeedSort.Hot else sort
        val path = if (basePath == null) effectiveSort.path else "$basePath/${effectiveSort.path}"
        return get(path, Listing.serializer()) {
            parameter("limit", limit)
            after?.let { parameter("after", it) }
            if (effectiveSort.hasTimeRange) parameter("t", (time ?: TimeRange.Day).param)
            parameter("sr_detail", false)
        }
    }

    /** `[link listing, comment listing]` for a post. */
    suspend fun comments(
        postId: String,
        sort: CommentSort? = null,
        focusCommentId: String? = null,
        limit: Int = 200,
        depth: Int? = null,
    ): List<Listing> {
        val path = "comments/$postId" + (focusCommentId?.let { "/_/$it" } ?: "")
        return get(path, ListSerializer(Listing.serializer())) {
            parameter("limit", limit)
            sort?.let { parameter("sort", it.param) }
            depth?.let { parameter("depth", it) }
            if (focusCommentId != null) parameter("context", 3)
        }
    }

    /** Expands a "more" node. At most 100 ids per call; the things come back flat (use parent_id). */
    suspend fun moreChildren(
        linkFullname: String,
        childIds: List<String>,
        sort: CommentSort? = null,
    ): List<Thing> {
        val response = get("api/morechildren", MoreChildrenResponse.serializer()) {
            parameter("api_type", "json")
            parameter("link_id", linkFullname)
            parameter("children", childIds.take(100).joinToString(","))
            parameter("limit_children", false)
            sort?.let { parameter("sort", it.param) }
        }
        if (response.json.errors.isNotEmpty()) throw RedditApiException(400, "Reddit refused to load more comments")
        return response.json.data?.things.orEmpty()
    }

    suspend fun subredditAbout(name: String): SubredditDto =
        json.decodeFromJsonElement(
            SubredditDto.serializer(),
            get("r/$name/about", Thing.serializer()).data,
        )

    // ---- Discovery, profiles, inbox ----

    suspend fun mySubreddits(after: String? = null): Listing = get("subreddits/mine/subscriber", Listing.serializer()) {
        parameter("limit", 100)
        after?.let { parameter("after", it) }
    }

    suspend fun myMultis(): List<Thing> = get("api/multi/mine", ListSerializer(Thing.serializer()))

    suspend fun searchPosts(
        query: String,
        subreddit: String?,
        sort: SearchSort,
        time: TimeRange?,
        after: String?,
        limit: Int,
    ): Listing = get(if (subreddit != null) "r/$subreddit/search" else "search", Listing.serializer()) {
        parameter("q", query)
        parameter("type", "link")
        parameter("sort", sort.param)
        if (sort.hasTimeRange) parameter("t", (time ?: TimeRange.All).param)
        if (subreddit != null) parameter("restrict_sr", "on")
        parameter("limit", limit)
        after?.let { parameter("after", it) }
    }

    suspend fun searchSubreddits(query: String, after: String?, limit: Int): Listing =
        get("subreddits/search", Listing.serializer()) {
            parameter("q", query)
            parameter("limit", limit)
            parameter("include_over_18", "on")
            after?.let { parameter("after", it) }
        }

    suspend fun searchUsers(query: String, after: String?, limit: Int): Listing =
        get("users/search", Listing.serializer()) {
            parameter("q", query)
            parameter("limit", limit)
            after?.let { parameter("after", it) }
        }

    suspend fun userAbout(name: String): AccountDto =
        json.decodeFromJsonElement(AccountDto.serializer(), get("user/$name/about", Thing.serializer()).data)

    /** [where]: overview, submitted, comments, saved, upvoted, downvoted, hidden. */
    suspend fun userListing(name: String, where: String, sort: String?, after: String?, limit: Int): Listing =
        get("user/$name/$where", Listing.serializer()) {
            parameter("limit", limit)
            sort?.let { parameter("sort", it) }
            after?.let { parameter("after", it) }
        }

    /** [where]: inbox, unread, messages, comments, selfreply, mentions, sent. */
    suspend fun messages(where: String, after: String?, limit: Int): Listing =
        get("message/$where", Listing.serializer()) {
            parameter("limit", limit)
            after?.let { parameter("after", it) }
        }

    suspend fun setSubscribed(subreddit: String, subscribed: Boolean) {
        post("api/subscribe") {
            append("action", if (subscribed) "sub" else "unsub")
            append("sr_name", subreddit)
            if (subscribed) append("skip_initial_defaults", "true")
        }
    }

    suspend fun markRead(fullnames: List<String>) {
        if (fullnames.isEmpty()) return
        post("api/read_message") { append("id", fullnames.joinToString(",")) }
    }

    suspend fun markAllRead() {
        post("api/read_all_messages") {}
    }

    suspend fun compose(to: String, subject: String, markdown: String) {
        postJson("api/compose") {
            append("to", to)
            append("subject", subject)
            append("text", markdown)
        }
    }

    /**
     * Step 1 of an image post: a lease to upload [fileName] straight to Reddit's media bucket.
     * Returns the raw `{"args": {"action", "fields"}, "asset": {...}}` response.
     */
    suspend fun mediaAssetLease(fileName: String, mimeType: String): MediaLeaseDto {
        val response = http.client.submitForm(
            url = "api/media/asset.json",
            formParameters = Parameters.build {
                append("filepath", fileName)
                append("mimetype", mimeType)
            },
        )
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw httpError(response)
        return json.decodeFromString(MediaLeaseDto.serializer(), body)
    }

    /**
     * Image or video post: [mediaUrl] is the uploaded file's URL in the media bucket; videos also
     * need a [posterUrl]. Reddit answers with a `websocket_url` that announces the post once it has
     * processed the media.
     */
    suspend fun submitMedia(
        subreddit: String,
        kind: SubmitKind,
        title: String,
        mediaUrl: String,
        posterUrl: String?,
        flairId: String?,
        flairText: String?,
        nsfw: Boolean,
        spoiler: Boolean,
        sendReplies: Boolean,
    ): String? {
        val data = postJson("api/submit") {
            append("sr", subreddit)
            append("kind", kind.param)
            append("title", title)
            append("url", mediaUrl)
            posterUrl?.let { append("video_poster_url", it) }
            flairId?.let { append("flair_id", it) }
            flairText?.let { append("flair_text", it) }
            append("nsfw", nsfw.toString())
            append("spoiler", spoiler.toString())
            append("sendreplies", sendReplies.toString())
            append("resubmit", "true")
        }
        return (data?.get("websocket_url") as? kotlinx.serialization.json.JsonPrimitive)?.content
    }

    // ---- Writes (need a logged-in token with the matching scope) ----

    /** `dir`: 1, 0 (clear) or -1. Works for posts and comments. */
    suspend fun vote(fullname: String, dir: Int) {
        post("api/vote") {
            append("id", fullname)
            append("dir", dir.toString())
        }
    }

    suspend fun setSaved(fullname: String, saved: Boolean) {
        post(if (saved) "api/save" else "api/unsave") { append("id", fullname) }
    }

    // ---- Moderation (modposts / modflair scopes; only in subreddits the user moderates) ----

    suspend fun approve(fullname: String) = post("api/approve") { append("id", fullname) }

    suspend fun remove(fullname: String, spam: Boolean) = post("api/remove") {
        append("id", fullname)
        append("spam", spam.toString())
    }

    suspend fun setLocked(fullname: String, locked: Boolean) = post(if (locked) "api/lock" else "api/unlock") { append("id", fullname) }

    suspend fun setNsfw(fullname: String, nsfw: Boolean) = post(if (nsfw) "api/marknsfw" else "api/unmarknsfw") { append("id", fullname) }

    suspend fun setSpoiler(fullname: String, spoiler: Boolean) = post(if (spoiler) "api/spoiler" else "api/unspoiler") { append("id", fullname) }

    suspend fun setIgnoreReports(fullname: String, ignore: Boolean) =
        post(if (ignore) "api/ignore_reports" else "api/unignore_reports") { append("id", fullname) }

    /** Pins a post to the top of its subreddit (Reddit allows two). */
    suspend fun setPostPinned(fullname: String, pinned: Boolean) = post("api/set_subreddit_sticky") {
        append("id", fullname)
        append("state", pinned.toString())
    }

    /** Marks the user's own post or comment as a moderator's; [pin] also pins a top-level comment. */
    suspend fun distinguish(fullname: String, on: Boolean, pin: Boolean = false) {
        postJson("api/distinguish") {
            append("id", fullname)
            append("how", if (on) "yes" else "no")
            if (pin) append("sticky", "true")
        }
    }

    /** Sets (or clears, with a null template) the flair of any post in a subreddit the user moderates. */
    suspend fun setPostFlair(subreddit: String, fullname: String, templateId: String?, text: String?) {
        postJson("r/$subreddit/api/selectflair") {
            append("link", fullname)
            templateId?.let { append("flair_template_id", it) }
            text?.let { append("text", it) }
        }
    }

    suspend fun moderatedSubreddits(after: String? = null): Listing = get("subreddits/mine/moderator", Listing.serializer()) {
        parameter("limit", 100)
        after?.let { parameter("after", it) }
    }

    // ---- Moderator tools (modposts, modlog, modcontributors, modmail scopes) ----

    /** A moderator listing of [subreddit] ("mod" = every subreddit the user moderates). */
    suspend fun modListing(subreddit: String, path: String, after: String?, limit: Int): Listing =
        get("r/$subreddit/about/$path", Listing.serializer()) {
            parameter("limit", limit)
            after?.let { parameter("after", it) }
        }

    suspend fun modLog(subreddit: String, after: String?, limit: Int): Listing = get("r/$subreddit/about/log", Listing.serializer()) {
        parameter("limit", limit)
        after?.let { parameter("after", it) }
    }

    /** [relation]: "banned" or "muted". */
    suspend fun relUsers(subreddit: String, relation: String, after: String?, limit: Int): RelUserListDto =
        get("r/$subreddit/about/$relation", RelUserListDto.serializer()) {
            parameter("limit", limit)
            after?.let { parameter("after", it) }
        }

    /** Bans [name]; [days] null = permanent. [message] is sent to the user. */
    suspend fun ban(subreddit: String, name: String, days: Int?, reason: String?, message: String?, note: String?) {
        postJson("r/$subreddit/api/friend") {
            append("type", "banned")
            append("name", name)
            days?.let { append("duration", it.toString()) }
            reason?.let { append("ban_reason", it.take(100)) }
            message?.let { append("ban_message", it) }
            note?.let { append("note", it.take(300)) }
        }
    }

    suspend fun mute(subreddit: String, name: String, note: String?) {
        postJson("r/$subreddit/api/friend") {
            append("type", "muteduser")
            append("name", name)
            note?.let { append("note", it.take(300)) }
        }
    }

    /** [relation]: "banned" or "muted". */
    suspend fun unrelate(subreddit: String, name: String, relation: String) {
        postJson("r/$subreddit/api/unfriend") {
            append("type", if (relation == "muted") "muteduser" else relation)
            append("name", name)
        }
    }

    /** [subreddits] null = every subreddit the user moderates. */
    suspend fun modmailConversations(subreddits: List<String>?, state: String, after: String?, limit: Int): ModmailListDto =
        get("api/mod/conversations", ModmailListDto.serializer()) {
            subreddits?.let { parameter("entity", it.joinToString(",")) }
            parameter("state", state)
            parameter("sort", "recent")
            parameter("limit", limit)
            after?.let { parameter("after", it) }
        }

    suspend fun modmailConversation(id: String): ModmailThreadDto = get("api/mod/conversations/$id", ModmailThreadDto.serializer()) {
        parameter("markRead", "true")
    }

    suspend fun modmailReply(id: String, body: String, internal: Boolean, hideAuthor: Boolean): ModmailThreadDto {
        val response = http.client.submitForm(
            url = "api/mod/conversations/$id",
            formParameters = Parameters.build {
                append("body", body)
                append("isInternal", internal.toString())
                append("isAuthorHidden", hideAuthor.toString())
            },
        )
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw httpError(response)
        return json.decodeFromString(ModmailThreadDto.serializer(), text)
    }

    suspend fun modmailArchive(id: String, archived: Boolean) =
        post(if (archived) "api/mod/conversations/$id/archive" else "api/mod/conversations/$id/unarchive") {}

    suspend fun modmailHighlight(id: String, highlighted: Boolean) {
        if (highlighted) {
            post("api/mod/conversations/$id/highlight") {}
        } else {
            val response = http.client.delete("api/mod/conversations/$id/highlight")
            if (!response.status.isSuccess()) throw httpError(response)
        }
    }

    suspend fun removalReasons(subreddit: String): RemovalReasonsDto =
        get("api/v1/$subreddit/removal_reasons", RemovalReasonsDto.serializer())

    /** Tags removed [fullname] with a removal reason (shown to moderators and in the mod log). */
    suspend fun setRemovalReason(fullname: String, reasonId: String, modNote: String?) {
        val payload = kotlinx.serialization.json.buildJsonObject {
            put("item_ids", kotlinx.serialization.json.JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(fullname))))
            put("reason_id", kotlinx.serialization.json.JsonPrimitive(reasonId))
            put("mod_note", kotlinx.serialization.json.JsonPrimitive(modNote.orEmpty()))
        }
        post("api/v1/modactions/removal_reasons/") { append("json", payload.toString()) }
    }

    /** Tells the author why [fullname] was removed: a reply (public types) or modmail (private). */
    suspend fun sendRemovalMessage(fullname: String, title: String, message: String, type: String) {
        val payload = kotlinx.serialization.json.buildJsonObject {
            put("item_id", kotlinx.serialization.json.JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(fullname))))
            put("title", kotlinx.serialization.json.JsonPrimitive(title))
            put("message", kotlinx.serialization.json.JsonPrimitive(message))
            put("type", kotlinx.serialization.json.JsonPrimitive(type))
        }
        val path = if (fullname.startsWith("t3_")) "api/v1/modactions/removal_link_message" else "api/v1/modactions/removal_comment_message"
        val response = http.client.post(path) {
            contentType(io.ktor.http.ContentType.Application.Json)
            setBody(payload.toString())
        }
        if (!response.status.isSuccess()) throw httpError(response)
    }

    /** Starts a modmail conversation from [subreddit] to [to]. */
    suspend fun newModmail(subreddit: String, to: String, subject: String, body: String, hideAuthor: Boolean): ModmailThreadDto {
        val response = http.client.submitForm(
            url = "api/mod/conversations",
            formParameters = Parameters.build {
                append("srName", subreddit)
                append("to", to)
                append("subject", subject.take(100))
                append("body", body)
                append("isAuthorHidden", hideAuthor.toString())
            },
        )
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw httpError(response)
        return json.decodeFromString(ModmailThreadDto.serializer(), text)
    }

    /** Unread modmail per folder ("new", "inprogress", "mod", …). */
    suspend fun modmailUnreadCount(): Map<String, Int> =
        get("api/mod/conversations/unread/count", MapSerializer(String.serializer(), Int.serializer()))

    /** Blocks [name]: their posts, comments and messages stop reaching this account. */
    suspend fun blockUser(name: String) {
        post("api/block_user") { append("name", name) }
    }

    suspend fun setHidden(fullname: String, hidden: Boolean) {
        post(if (hidden) "api/hide" else "api/unhide") { append("id", fullname) }
    }

    suspend fun delete(fullname: String) {
        post("api/del") { append("id", fullname) }
    }

    suspend fun report(fullname: String, subreddit: String, reason: ReportReason) {
        postJson("api/report") {
            append("thing_id", fullname)
            append("sr_name", subreddit)
            when (reason) {
                is ReportReason.Rule -> {
                    append("reason", reason.text.take(100))
                    append("rule_reason", reason.text.take(100))
                }
                is ReportReason.Site -> {
                    append("reason", reason.text.take(100))
                    append("site_reason", reason.text.take(100))
                }
                is ReportReason.Other -> {
                    append("reason", "other")
                    append("other_reason", reason.text.take(100))
                }
            }
        }
    }

    /** Replies to a post or comment; returns the new comment thing. */
    suspend fun comment(parentFullname: String, markdown: String): Thing {
        val data = postJson("api/comment") {
            append("thing_id", parentFullname)
            append("text", markdown)
        }
        return data.things().firstOrNull() ?: throw RedditApiException(500, "Reddit didn't return the new comment")
    }

    /** Edits the body of your own comment or self post; returns the updated thing. */
    suspend fun editText(fullname: String, markdown: String): Thing {
        val data = postJson("api/editusertext") {
            append("thing_id", fullname)
            append("text", markdown)
        }
        return data.things().firstOrNull() ?: throw RedditApiException(500, "Reddit didn't return the edited text")
    }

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
    ): SubmitData {
        val data = postJson("api/submit") {
            append("sr", subreddit)
            append("kind", kind.param)
            append("title", title)
            when (kind) {
                SubmitKind.Self -> append("text", body.orEmpty())
                SubmitKind.Link -> append("url", url.orEmpty())
                SubmitKind.Image, SubmitKind.Video -> error("Image and video posts go through submitMedia")
            }
            flairId?.let { append("flair_id", it) }
            flairText?.let { append("flair_text", it) }
            append("nsfw", nsfw.toString())
            append("spoiler", spoiler.toString())
            append("sendreplies", sendReplies.toString())
            append("resubmit", "true")
        }
        val submitted = data?.let { json.decodeFromJsonElement(SubmitData.serializer(), it) }
        if (submitted?.id == null) throw RedditApiException(500, "Reddit didn't confirm the post")
        return submitted
    }

    /** Post flairs users can pick in [subreddit]; empty when user flair is disabled there. */
    suspend fun linkFlairs(subreddit: String, includeModOnly: Boolean = false): List<FlairDto> = try {
        get("r/$subreddit/api/link_flair_v2", ListSerializer(FlairDto.serializer())).filter { includeModOnly || !it.modOnly }
    } catch (e: RedditApiException) {
        if (e.status == 403 || e.status == 404) emptyList() else throw e
    }

    suspend fun rules(subreddit: String): RulesResponse = get("r/$subreddit/about/rules", RulesResponse.serializer())

    /**
     * Where a short link redirects: share links (`/r/x/s/abc`) and `v.redd.it` (`/video/abc`) answer
     * oauth.reddit.com with a 30x to the full permalink. www.reddit.com refuses API clients, so the
     * path is replayed against oauth.reddit.com. Returns null when there's no redirect.
     */
    suspend fun redirectTarget(path: String): String? {
        val response = http.noRedirectClient.get(path.removePrefix("/"))
        return response.headers[HttpHeaders.Location]?.takeIf { response.status.value in 300..399 }
    }

    private fun JsonObject?.things(): List<Thing> =
        this?.let { json.decodeFromJsonElement(ThingsData.serializer(), it).things }.orEmpty()

    /** Form POST to an endpoint that answers `{}` (or nothing useful). */
    private suspend fun post(path: String, form: ParametersBuilder.() -> Unit) {
        val response = http.client.submitForm(url = path, formParameters = Parameters.build(form))
        if (!response.status.isSuccess()) throw httpError(response)
    }

    /** Form POST with `api_type=json`; throws Reddit's first error and returns `json.data`. */
    private suspend fun postJson(path: String, form: ParametersBuilder.() -> Unit): JsonObject? {
        val response = http.client.submitForm(
            url = path,
            formParameters = Parameters.build {
                append("api_type", "json")
                form()
            },
        )
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw httpError(response)
        val parsed = runCatching { json.decodeFromString(JsonApiResponse.serializer(), body) }.getOrNull()
            ?: return null
        parsed.json.firstError?.let { throw RedditApiException(400, it) }
        return parsed.json.data
    }

    private suspend fun <T> get(
        path: String,
        serializer: KSerializer<T>,
        block: HttpRequestBuilder.() -> Unit = {},
    ): T {
        val response: HttpResponse = http.client.get(path, block)
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw httpError(response)
        return json.decodeFromString(serializer, body)
    }

    private fun httpError(response: HttpResponse) = RedditApiException(
        response.status.value,
        when (response.status.value) {
            401 -> "Reddit didn't accept the login, try logging in again"
            403 -> "Reddit didn't allow that (private, locked, archived or not permitted)"
            404 -> "Not found"
            429 -> "Reddit is rate limiting us, slow down a bit"
            in 500..599 -> "Reddit is having trouble (HTTP ${response.status.value})"
            else -> "Request failed (HTTP ${response.status.value})"
        },
    )
}
