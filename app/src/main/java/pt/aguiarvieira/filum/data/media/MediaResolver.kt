package pt.aguiarvieira.filum.data.media

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.model.MediaHost
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.VideoFormat

class MediaResolveException(message: String) : Exception(message)

/** Finds the playable file behind third-party video hosts. Uses a plain client (no Reddit auth). */
class MediaResolver(
    private val http: HttpClient,
    private val json: Json,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val cache = HashMap<String, MediaItem.Video>()
    private val mutex = Mutex()
    private var redgifsToken: Pair<String, Long>? = null

    suspend fun resolve(item: MediaItem.Resolvable): MediaItem.Video {
        val key = "${item.host}:${item.id}"
        mutex.withLock { cache[key] }?.let { return it }
        val video = when (item.host) {
            MediaHost.Redgifs -> redgifs(item)
            MediaHost.Streamable -> streamable(item)
        }
        mutex.withLock { cache[key] = video }
        return video
    }

    private suspend fun redgifs(item: MediaItem.Resolvable): MediaItem.Video {
        suspend fun fetch(token: String) = http.get("https://api.redgifs.com/v2/gifs/${item.id}") { bearerAuth(token) }
        var response = fetch(redgifsToken())
        if (response.status.value == 401) {
            mutex.withLock { redgifsToken = null }
            response = fetch(redgifsToken())
        }
        if (!response.status.isSuccess()) throw MediaResolveException("Redgifs returned HTTP ${response.status.value}")
        val gif = json.decodeFromString(RedgifsGifResponse.serializer(), response.bodyAsText()).gif
        val url = gif.urls.hd ?: gif.urls.sd ?: throw MediaResolveException("Redgifs has no playable file")
        return MediaItem.Video(
            url = url,
            format = VideoFormat.Progressive,
            previewUrl = item.previewUrl ?: gif.urls.poster,
            width = gif.width,
            height = gif.height,
            isGif = !gif.hasAudio,
            downloadUrl = url,
        )
    }

    private suspend fun redgifsToken(): String {
        mutex.withLock { redgifsToken?.takeIf { it.second > nowMillis() }?.let { return it.first } }
        val response = http.get("https://api.redgifs.com/v2/auth/temporary")
        if (!response.status.isSuccess()) throw MediaResolveException("Redgifs refused a token (HTTP ${response.status.value})")
        val token = json.decodeFromString(RedgifsToken.serializer(), response.bodyAsText()).token
        // Temporary tokens last ~24h; refresh well before that.
        mutex.withLock { redgifsToken = token to nowMillis() + 12 * 60 * 60 * 1000L }
        return token
    }

    private suspend fun streamable(item: MediaItem.Resolvable): MediaItem.Video {
        val response = http.get("https://api.streamable.com/videos/${item.id}")
        if (!response.status.isSuccess()) throw MediaResolveException("Streamable returned HTTP ${response.status.value}")
        val video = json.decodeFromString(StreamableVideo.serializer(), response.bodyAsText())
        val file = video.files["mp4"] ?: video.files["mp4-mobile"] ?: throw MediaResolveException("Streamable video isn't ready")
        val url = normalizeStreamableUrl(file.url ?: throw MediaResolveException("Streamable video isn't ready"))
        return MediaItem.Video(
            url = url,
            format = VideoFormat.Progressive,
            previewUrl = item.previewUrl ?: video.thumbnailUrl?.let(::normalizeStreamableUrl),
            width = file.width,
            height = file.height,
            downloadUrl = url,
        )
    }

    companion object {
        /** Streamable returns protocol-relative and sometimes doubled-scheme ("https:https://") URLs. */
        fun normalizeStreamableUrl(raw: String): String {
            var url = raw.trim()
            while (url.startsWith("https:https:") || url.startsWith("http:https:")) url = url.substringAfter(':')
            if (url.startsWith("//")) url = "https:$url"
            return url
        }
    }
}

@Serializable
private data class RedgifsToken(val token: String)

@Serializable
private data class RedgifsGifResponse(val gif: RedgifsGif)

@Serializable
private data class RedgifsGif(
    val width: Int = 0,
    val height: Int = 0,
    val hasAudio: Boolean = false,
    val urls: RedgifsUrls = RedgifsUrls(),
)

@Serializable
private data class RedgifsUrls(val hd: String? = null, val sd: String? = null, val poster: String? = null)

@Serializable
private data class StreamableVideo(
    val files: Map<String, StreamableFile> = emptyMap(),
    @kotlinx.serialization.SerialName("thumbnail_url") val thumbnailUrl: String? = null,
)

@Serializable
private data class StreamableFile(val url: String? = null, val width: Int = 0, val height: Int = 0)
