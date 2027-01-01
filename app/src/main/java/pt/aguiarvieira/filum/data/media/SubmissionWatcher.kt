package pt.aguiarvieira.filum.data.media

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pt.aguiarvieira.filum.data.reddit.RedditApiException

/**
 * After an image or video post, Reddit processes the media and then announces the new post on the
 * websocket named in the submit response: `{"type": "success", "payload": {"redirect": permalink}}`,
 * or `{"type": "failed"}`. Reddit's own web app follows the same socket.
 */
class SubmissionWatcher(private val http: HttpClient) {

    /** The new post's id; null if Reddit doesn't say in time (the post may still appear later). */
    suspend fun awaitPostId(websocketUrl: String, timeoutMillis: Long = 120_000): String? {
        var postId: String? = null
        var failed = false
        withTimeoutOrNull(timeoutMillis) {
            try {
                http.webSocket(urlString = websocketUrl) {
                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val message = runCatching { Json.parseToJsonElement(frame.readText()).jsonObject }.getOrNull() ?: continue
                        when (message["type"]?.jsonPrimitive?.content) {
                            "success" -> {
                                val redirect = message["payload"]?.jsonObject?.get("redirect")?.jsonPrimitive?.content
                                postId = redirect?.let { COMMENTS.find(it)?.groupValues?.get(1) }
                                break
                            }
                            "failed" -> {
                                failed = true
                                break
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Socket trouble only costs us the redirect; the post itself went through.
            }
        }
        if (failed) throw RedditApiException(500, "Reddit couldn't process the media")
        return postId
    }

    private companion object {
        val COMMENTS = Regex("/comments/([a-z0-9]+)")
    }
}
