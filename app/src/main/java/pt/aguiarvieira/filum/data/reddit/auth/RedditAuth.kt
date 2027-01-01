package pt.aguiarvieira.filum.data.reddit.auth

import io.ktor.client.HttpClient
import io.ktor.client.request.basicAuth
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.dto.AccountDto
import pt.aguiarvieira.filum.data.reddit.dto.TokenResponse
import java.security.SecureRandom

/**
 * Reddit OAuth2 (https://github.com/reddit-archive/reddit/wiki/OAuth2):
 * - Logged out: application-only token (`client_credentials` for confidential clients,
 *   `installed_client` for installed apps).
 * - Logged in: authorization code flow in a Custom Tab, `duration=permanent`, refreshed on expiry.
 *
 * All token mutations are serialized by a mutex so concurrent requests refresh once.
 */
class RedditAuth(
    private val store: AuthStore,
    private val http: HttpClient,
    private val json: Json,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    val state: Flow<AuthState> = store.state
    private val mutex = Mutex()
    private val random = SecureRandom()

    suspend fun setClient(client: ClientCredentials?) {
        mutex.withLock {
            store.update { AuthState(client = client, deviceId = it.deviceId) }
        }
    }

    /** Verifies credentials by fetching an application-only token. */
    suspend fun verifyClient(client: ClientCredentials) {
        val deviceId = ensureDeviceId()
        requestToken(client, appOnlyGrant(client, deviceId))
    }

    /** Returns the authorize URL to open in a Custom Tab. */
    suspend fun beginLogin(): String {
        val client = store.state.first().client ?: throw RedditAuthException("No Reddit API client configured")
        val csrf = randomToken(24)
        store.update { it.copy(pendingState = csrf) }
        return URLBuilder("$WWW/api/v1/authorize.compact").apply {
            parameters.append("client_id", client.clientId)
            parameters.append("response_type", "code")
            parameters.append("state", csrf)
            parameters.append("redirect_uri", REDIRECT_URI)
            parameters.append("duration", "permanent")
            parameters.append("scope", SCOPES.joinToString(" "))
        }.buildString()
    }

    fun isRedirect(uri: String): Boolean = uri.startsWith(REDIRECT_URI)

    /** Handles `pt.aguiarvieira.filum://oauth?state=..&code=..`. Returns the logged-in username. */
    suspend fun completeLogin(redirect: String): String = mutex.withLock {
        val params = Url(redirect).parameters
        val current = store.state.first()
        val client = current.client ?: throw RedditAuthException("No Reddit API client configured")
        params["error"]?.let { error ->
            store.update { it.copy(pendingState = null) }
            throw RedditAuthException(
                when (error) {
                    "access_denied" -> "Login was cancelled"
                    else -> "Reddit refused the login ($error)"
                },
            )
        }
        val state = params["state"]
        if (state == null || state != current.pendingState) throw RedditAuthException("Login state mismatch, try again")
        val code = params["code"] ?: throw RedditAuthException("Reddit did not return an authorization code")

        val token = requestToken(
            client,
            parameters {
                append("grant_type", "authorization_code")
                append("code", code)
                append("redirect_uri", REDIRECT_URI)
            },
        )
        val me = fetchMe(token.accessToken)
        store.update { it.copy(user = token, username = me.name, pendingState = null) }
        me.name
    }

    suspend fun logout() {
        val current = mutex.withLock {
            val s = store.state.first()
            store.update { it.copy(user = null, username = null) }
            s
        }
        val client = current.client ?: return
        val refresh = current.user?.refreshToken ?: return
        runCatching {
            http.submitForm(
                url = "$WWW/api/v1/revoke_token",
                formParameters = parameters {
                    append("token", refresh)
                    append("token_type_hint", "refresh_token")
                },
            ) { basicAuth(client.clientId, client.clientSecret) }
        }
    }

    /** A valid bearer token for oauth.reddit.com: the user's when logged in, else application-only. */
    suspend fun accessToken(forceRefresh: Boolean = false): String = mutex.withLock {
        val current = store.state.first()
        val client = current.client ?: throw RedditAuthException("No Reddit API client configured")
        val now = nowEpochSec()

        current.user?.let { user ->
            if (!forceRefresh && user.isFresh(now)) return@withLock user.accessToken
            val refreshToken = user.refreshToken
            if (refreshToken != null) {
                val refreshed = try {
                    requestToken(
                        client,
                        parameters {
                            append("grant_type", "refresh_token")
                            append("refresh_token", refreshToken)
                        },
                    )
                } catch (e: RedditAuthException) {
                    // Refresh token revoked / app changed: fall back to logged-out browsing.
                    if (e.httpStatus == 400 || e.httpStatus == 401) {
                        store.update { it.copy(user = null, username = null) }
                        null
                    } else {
                        throw e
                    }
                }
                if (refreshed != null) {
                    val merged = refreshed.copy(refreshToken = refreshed.refreshToken ?: refreshToken)
                    store.update { it.copy(user = merged) }
                    return@withLock merged.accessToken
                }
            }
        }

        val app = current.appOnly
        if (!forceRefresh && app != null && app.isFresh(now)) return@withLock app.accessToken
        val deviceId = current.deviceId ?: randomToken(20).also { id -> store.update { it.copy(deviceId = id) } }
        val token = requestToken(client, appOnlyGrant(client, deviceId))
        store.update { it.copy(appOnly = token, deviceId = deviceId) }
        token.accessToken
    }

    private suspend fun ensureDeviceId(): String {
        store.state.first().deviceId?.let { return it }
        val id = randomToken(20)
        store.update { it.copy(deviceId = it.deviceId ?: id) }
        return store.state.first().deviceId ?: id
    }

    private fun appOnlyGrant(client: ClientCredentials, deviceId: String): Parameters =
        if (client.isConfidential) {
            parameters { append("grant_type", "client_credentials") }
        } else {
            parameters {
                append("grant_type", "https://oauth.reddit.com/grants/installed_client")
                append("device_id", deviceId)
            }
        }

    private suspend fun requestToken(client: ClientCredentials, form: Parameters): OAuthToken {
        val response = http.submitForm(url = "$WWW/api/v1/access_token", formParameters = form) {
            basicAuth(client.clientId, client.clientSecret)
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw RedditAuthException(
                when (response.status.value) {
                    401 -> "Reddit rejected the client ID / secret"
                    429 -> "Too many requests, try again in a minute"
                    else -> "Token request failed (HTTP ${response.status.value})"
                },
                httpStatus = response.status.value,
            )
        }
        val parsed = runCatching { json.decodeFromString(TokenResponse.serializer(), body) }.getOrNull()
            ?: throw RedditAuthException("Unexpected token response from Reddit")
        val access = parsed.accessToken
            ?: throw RedditAuthException(
                when (parsed.error) {
                    "invalid_grant" -> "Authorization expired, log in again"
                    "unsupported_grant_type" -> "This Reddit app type does not support that login"
                    else -> "Reddit token error: ${parsed.error ?: "unknown"}"
                },
                httpStatus = 400,
            )
        return OAuthToken(
            accessToken = access,
            refreshToken = parsed.refreshToken,
            expiresAtEpochSec = nowEpochSec() + parsed.expiresIn,
            scope = parsed.scope,
        )
    }

    private suspend fun fetchMe(accessToken: String): AccountDto {
        val response = http.get("$OAUTH/api/v1/me?raw_json=1") { bearerAuth(accessToken) }
        if (!response.status.isSuccess()) {
            throw RedditAuthException("Could not load your account (HTTP ${response.status.value})", response.status.value)
        }
        return json.decodeFromString(AccountDto.serializer(), response.bodyAsText())
    }

    private fun randomToken(bytes: Int): String {
        val buf = ByteArray(bytes).also(random::nextBytes)
        return buf.joinToString("") { "%02x".format(it) }
    }

    /** Whether the logged-in token was granted [scope] (older logins predate the moderation scopes). */
    suspend fun hasScope(scope: String): Boolean =
        state.first().user?.scope?.split(' ', ',')?.contains(scope) == true

    /** Whether this login can use every moderator tool (older logins predate some scopes). */
    suspend fun hasModScopes(): Boolean = MOD_SCOPES.all { hasScope(it) }

    companion object {
        val MOD_SCOPES = listOf("modposts", "modflair", "modlog", "modcontributors", "modmail")
        const val WWW = "https://www.reddit.com"
        const val OAUTH = "https://oauth.reddit.com"
        const val REDIRECT_URI = "pt.aguiarvieira.filum://oauth"
        val SCOPES = listOf(
            "identity", "read", "mysubreddits", "subscribe", "vote", "save", "submit", "edit",
            "history", "privatemessages", "report", "flair", "wikiread", "account",
            // Moderation: approve/remove/lock/pin/distinguish, and post flair on others' posts.
            "modposts", "modflair", "modlog", "modcontributors", "modmail",
        )
    }
}
