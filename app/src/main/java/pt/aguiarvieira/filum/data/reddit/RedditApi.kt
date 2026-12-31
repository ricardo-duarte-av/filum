package pt.aguiarvieira.filum.data.reddit

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.dto.AccountDto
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

    private suspend fun <T> get(
        path: String,
        serializer: KSerializer<T>,
        block: HttpRequestBuilder.() -> Unit = {},
    ): T {
        val response: HttpResponse = http.client.get(path, block)
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw RedditApiException(
                response.status.value,
                when (response.status.value) {
                    403 -> "This content is private or quarantined"
                    404 -> "Not found"
                    429 -> "Reddit is rate limiting us, slow down a bit"
                    in 500..599 -> "Reddit is having trouble (HTTP ${response.status.value})"
                    else -> "Request failed (HTTP ${response.status.value})"
                },
            )
        }
        return json.decodeFromString(serializer, body)
    }
}
