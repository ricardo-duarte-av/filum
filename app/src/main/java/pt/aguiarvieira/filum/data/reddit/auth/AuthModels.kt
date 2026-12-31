package pt.aguiarvieira.filum.data.reddit.auth

import kotlinx.serialization.Serializable

/**
 * The Reddit app the user registered at reddit.com/prefs/apps. "script" and "web app" types have a
 * secret (confidential client); "installed app" types have an empty secret.
 */
@Serializable
data class ClientCredentials(val clientId: String, val clientSecret: String = "") {
    val isConfidential: Boolean get() = clientSecret.isNotEmpty()
}

@Serializable
data class OAuthToken(
    val accessToken: String,
    val refreshToken: String? = null,
    val expiresAtEpochSec: Long,
    val scope: String = "",
) {
    fun isFresh(nowEpochSec: Long, marginSec: Long = 60) = nowEpochSec + marginSec < expiresAtEpochSec
}

@Serializable
data class AuthState(
    val client: ClientCredentials? = null,
    /** Stable random id required by the installed_client grant. */
    val deviceId: String? = null,
    /** Logged-out (application-only) token. */
    val appOnly: OAuthToken? = null,
    /** Logged-in user token (has a refresh token: duration=permanent). */
    val user: OAuthToken? = null,
    val username: String? = null,
    /** CSRF state of an in-flight authorization request. */
    val pendingState: String? = null,
) {
    val isLoggedIn: Boolean get() = user != null
}

class RedditAuthException(message: String, val httpStatus: Int? = null) : Exception(message)
