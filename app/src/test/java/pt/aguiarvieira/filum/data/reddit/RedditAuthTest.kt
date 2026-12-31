package pt.aguiarvieira.filum.data.reddit

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.filum.data.reddit.auth.AuthState
import pt.aguiarvieira.filum.data.reddit.auth.AuthStore
import pt.aguiarvieira.filum.data.reddit.auth.ClientCredentials
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuth
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuthException

private class MemoryAuthStore(initial: AuthState = AuthState()) : AuthStore {
    val flow = MutableStateFlow(initial)
    override val state = flow
    override suspend fun update(transform: (AuthState) -> AuthState): AuthState {
        flow.value = transform(flow.value)
        return flow.value
    }
}

class RedditAuthTest {
    private val json = RedditJson
    private var now = 1_000L
    private val grants = mutableListOf<String>()

    private fun auth(store: AuthStore, tokenBody: (grant: String) -> String) = RedditAuth(
        store = store,
        http = HttpClient(
            MockEngine { request ->
                val url = request.url.toString()
                when {
                    url.endsWith("/api/v1/access_token") -> {
                        val form = (request.body as FormDataContent).formData
                        val grant = form["grant_type"]!!
                        grants += grant
                        respond(tokenBody(grant), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    }
                    url.contains("/api/v1/me") -> respond("""{"name":"tester"}""", HttpStatusCode.OK)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ),
        json = json,
        nowEpochSec = { now },
    )

    @Test
    fun `confidential clients use client_credentials for logged-out tokens and cache them`() = runTest {
        val store = MemoryAuthStore(AuthState(client = ClientCredentials("id12345678", "secret")))
        val auth = auth(store) { """{"access_token":"app","expires_in":3600,"scope":"*"}""" }
        assertEquals("app", auth.accessToken())
        assertEquals("app", auth.accessToken())
        assertEquals(listOf("client_credentials"), grants)
    }

    @Test
    fun `installed clients use the installed_client grant`() = runTest {
        val store = MemoryAuthStore(AuthState(client = ClientCredentials("id12345678")))
        val auth = auth(store) { """{"access_token":"app","expires_in":3600}""" }
        auth.accessToken()
        assertEquals(listOf("https://oauth.reddit.com/grants/installed_client"), grants)
        assertTrue(store.flow.value.deviceId != null)
    }

    @Test
    fun `login exchanges the code, then refreshes when expired`() = runTest {
        val store = MemoryAuthStore(AuthState(client = ClientCredentials("id12345678", "secret")))
        val auth = auth(store) { grant ->
            when (grant) {
                "authorization_code" -> """{"access_token":"u1","refresh_token":"r1","expires_in":3600}"""
                "refresh_token" -> """{"access_token":"u2","expires_in":3600}"""
                else -> error(grant)
            }
        }
        val authorize = Url(auth.beginLogin())
        val csrf = authorize.parameters["state"]!!
        assertEquals("permanent", authorize.parameters["duration"])
        assertEquals(RedditAuth.REDIRECT_URI, authorize.parameters["redirect_uri"])

        assertEquals("tester", auth.completeLogin("${RedditAuth.REDIRECT_URI}?state=$csrf&code=abc"))
        assertEquals("u1", auth.accessToken())

        now += 7200
        assertEquals("u2", auth.accessToken())
        assertEquals("r1", store.state.first().user?.refreshToken) // kept when not rotated
    }

    @Test(expected = RedditAuthException::class)
    fun `rejects a redirect with the wrong state`() = runTest {
        val store = MemoryAuthStore(AuthState(client = ClientCredentials("id12345678", "secret")))
        val auth = auth(store) { "{}" }
        auth.beginLogin()
        auth.completeLogin("${RedditAuth.REDIRECT_URI}?state=forged&code=abc")
    }

    @Test
    fun `access denied clears pending state`() = runTest {
        val store = MemoryAuthStore(AuthState(client = ClientCredentials("id12345678", "secret")))
        val auth = auth(store) { "{}" }
        auth.beginLogin()
        runCatching { auth.completeLogin("${RedditAuth.REDIRECT_URI}?error=access_denied") }
        assertNull(store.flow.value.pendingState)
    }
}
