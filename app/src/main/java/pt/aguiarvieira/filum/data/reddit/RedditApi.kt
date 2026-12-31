package pt.aguiarvieira.filum.data.reddit

import io.ktor.client.request.HttpRequestBuilder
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import pt.aguiarvieira.filum.data.reddit.dto.AccountDto
import pt.aguiarvieira.filum.data.reddit.dto.FlairDto
import pt.aguiarvieira.filum.data.reddit.dto.JsonApiResponse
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

enum class SubmitKind(val param: String) { Self("self"), Link("link") }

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
     * A feed of links. [subreddit] null = the front page (subscriptions when logged in), or names
     * such as "popular", "all", "androiddev", or multis joined with '+'.
     */
    suspend fun feed(
        subreddit: String?,
        sort: FeedSort,
        time: TimeRange? = null,
        after: String? = null,
        limit: Int = 25,
    ): Listing {
        val effectiveSort = if (subreddit != null && sort == FeedSort.Best) FeedSort.Hot else sort
        val path = if (subreddit == null) effectiveSort.path else "r/$subreddit/${effectiveSort.path}"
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
    suspend fun linkFlairs(subreddit: String): List<FlairDto> = try {
        get("r/$subreddit/api/link_flair_v2", ListSerializer(FlairDto.serializer())).filterNot { it.modOnly }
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
