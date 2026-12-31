package pt.aguiarvieira.filum.di

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import pt.aguiarvieira.filum.BuildConfig
import pt.aguiarvieira.filum.data.PostRepository
import pt.aguiarvieira.filum.data.SettingsRepository
import pt.aguiarvieira.filum.data.media.MediaResolver
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.RedditHttp
import pt.aguiarvieira.filum.data.reddit.RedditJson
import pt.aguiarvieira.filum.data.reddit.auth.EncryptedAuthStore
import pt.aguiarvieira.filum.data.reddit.auth.KeystoreSecretBox
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuth

/** Hand-wired object graph. Small enough not to need a DI framework. */
class AppContainer(context: Context) {
    val json = RedditJson

    /** Reddit asks for `<platform>:<app id>:<version>`. */
    val userAgent = "android:${BuildConfig.APPLICATION_ID}:v${BuildConfig.VERSION_NAME}"

    private val engine = HttpClient(OkHttp)

    private val tokenHttp = engine.config {
        expectSuccess = false
        install(UserAgent) { agent = userAgent }
        install(HttpTimeout) { requestTimeoutMillis = 30_000 }
    }

    val auth = RedditAuth(
        store = EncryptedAuthStore(context, KeystoreSecretBox(), json),
        http = tokenHttp,
        json = json,
    )

    val http = RedditHttp(auth = auth, json = json, userAgent = userAgent, engine = engine)
    val api = RedditApi(http, json)
    val posts = PostRepository(api, json)
    val settings = SettingsRepository(context)

    /** Third-party media hosts (redgifs, streamable): plain client, no Reddit credentials. */
    private val mediaHttp = engine.config {
        expectSuccess = false
        install(UserAgent) { agent = userAgent }
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }
    val media = MediaResolver(mediaHttp, json)
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer not provided")
}
