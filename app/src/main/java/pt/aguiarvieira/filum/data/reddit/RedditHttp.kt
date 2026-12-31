package pt.aguiarvieira.filum.data.reddit

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.plugin
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuth

/** Snapshot of Reddit's `X-Ratelimit-*` headers (requests per ~10 minute window, per client). */
data class RateLimit(
    val used: Int = 0,
    val remaining: Float? = null,
    val resetAtMillis: Long = 0,
)

/**
 * HTTP client for oauth.reddit.com. Every request gets a fresh bearer token; a 401 triggers one
 * forced refresh and a retry. When the window is exhausted, requests wait for the reset instead of
 * getting the client throttled.
 */
class RedditHttp(
    private val auth: RedditAuth,
    private val json: Json,
    private val userAgent: String,
    engine: HttpClient = HttpClient(),
    /** An engine that doesn't follow redirects by itself (OkHttp follows them by default). */
    noRedirectEngine: HttpClient = engine,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val _rateLimit = MutableStateFlow(RateLimit())
    val rateLimit: StateFlow<RateLimit> = _rateLimit.asStateFlow()

    val client: HttpClient = build(engine, followRedirects = true)

    /** Same auth and rate limiting, but 3xx responses come back as-is (to resolve share links). */
    val noRedirectClient: HttpClient = build(noRedirectEngine, followRedirects = false)

    private fun build(base: HttpClient, followRedirects: Boolean): HttpClient = base.config {
        expectSuccess = false
        this.followRedirects = followRedirects
        install(ContentNegotiation) { json(json) }
        install(UserAgent) { agent = userAgent }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
        }
        defaultRequest {
            url(RedditAuth.OAUTH + "/")
        }
    }.also { built ->
        built.plugin(HttpSend).intercept { request ->
            waitForWindow()
            request.headers[HttpHeaders.Authorization] = "bearer ${auth.accessToken()}"
            if (!request.url.parameters.contains("raw_json")) request.url.parameters.append("raw_json", "1")
            var call = execute(request)
            record(call.response)
            if (call.response.status == HttpStatusCode.Unauthorized) {
                request.headers[HttpHeaders.Authorization] = "bearer ${auth.accessToken(forceRefresh = true)}"
                call = execute(request)
                record(call.response)
            }
            call
        }
    }

    private suspend fun waitForWindow() {
        val limit = _rateLimit.value
        val remaining = limit.remaining ?: return
        val wait = limit.resetAtMillis - nowMillis()
        if (remaining < 1f && wait > 0) delay(wait.coerceAtMost(MAX_WAIT_MS))
    }

    private fun record(response: HttpResponse) {
        val remaining = response.headers["x-ratelimit-remaining"]?.toFloatOrNull() ?: return
        val used = response.headers["x-ratelimit-used"]?.toFloatOrNull()?.toInt() ?: 0
        val resetSec = response.headers["x-ratelimit-reset"]?.toFloatOrNull() ?: 0f
        _rateLimit.value = RateLimit(used, remaining, nowMillis() + (resetSec * 1000).toLong())
    }

    private companion object {
        const val MAX_WAIT_MS = 10 * 60 * 1000L
    }
}
