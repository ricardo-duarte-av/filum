package pt.aguiarvieira.filum.di

import pt.aguiarvieira.filum.data.media.VideoDownloader
import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import pt.aguiarvieira.filum.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import pt.aguiarvieira.filum.data.CommunityRepository
import pt.aguiarvieira.filum.data.DraftStore
import pt.aguiarvieira.filum.data.UserRepository
import pt.aguiarvieira.filum.data.media.MediaUploader
import pt.aguiarvieira.filum.data.media.SubmissionWatcher
import io.ktor.client.plugins.websocket.WebSockets
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.data.LinkInbox
import pt.aguiarvieira.filum.data.Messenger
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
        store = pt.aguiarvieira.filum.data.reddit.auth.DefaultClientAuthStore(
            EncryptedAuthStore(context, KeystoreSecretBox(), json),
            pt.aguiarvieira.filum.BuildConfig.DEFAULT_CLIENT_ID.takeIf { it.isNotBlank() }?.let {
                pt.aguiarvieira.filum.data.reddit.auth.ClientCredentials(it, pt.aguiarvieira.filum.BuildConfig.DEFAULT_CLIENT_SECRET)
            },
        ),
        http = tokenHttp,
        json = json,
    )

    /** OkHttp follows redirects on its own; share-link resolution needs to see them. */
    private val noRedirectEngine = HttpClient(OkHttp) {
        followRedirects = false
        engine {
            config {
                followRedirects(false)
                followSslRedirects(false)
            }
        }
    }

    val http = RedditHttp(auth = auth, json = json, userAgent = userAgent, engine = engine, noRedirectEngine = noRedirectEngine)
    val api = RedditApi(http, json)
    val posts = PostRepository(api, json)
    val settings = SettingsRepository(context)

    /** Outlives screens: writes started from a closing sheet or dialog still finish. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val messenger = Messenger()
    val interactions by lazy { InteractionRepository(api, auth, posts, json, messenger, appScope, MediaUploader(uploadHttp), SubmissionWatcher(socketHttp)) }
    val communities = CommunityRepository(api, json)
    val moderation = pt.aguiarvieira.filum.data.ModRepository(api, posts, json)
    val users = UserRepository(api, posts, json)
    val drafts = DraftStore()
    val links = LinkInbox()

    /** Uploads to Reddit's media bucket: no credentials, and long enough for a big video. */
    private val uploadHttp = engine.config {
        expectSuccess = false
        install(UserAgent) { agent = userAgent }
        install(HttpTimeout) {
            requestTimeoutMillis = 30 * 60_000
            socketTimeoutMillis = 120_000
        }
    }

    /** Reddit's "your post is ready" websocket after an image or video post. */
    private val socketHttp = engine.config {
        install(UserAgent) { agent = userAgent }
        install(WebSockets)
    }

    /** Third-party media hosts (redgifs, streamable): plain client, no Reddit credentials. */
    private val mediaHttp = engine.config {
        expectSuccess = false
        install(UserAgent) { agent = userAgent }
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }
    val media = MediaResolver(mediaHttp, json)

    /** Long downloads (videos): no overall request timeout, only a stalled-socket one. */
    val videoDownloader = VideoDownloader(context, engine.config {
        expectSuccess = false
        install(UserAgent) { agent = userAgent }
        install(HttpTimeout) { socketTimeoutMillis = 30_000 }
    })
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer not provided")
}
