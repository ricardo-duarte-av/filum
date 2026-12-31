package pt.aguiarvieira.filum.ui.markdown

import io.ktor.http.Url

/** In-app destinations for reddit.com / redd.it links. */
sealed interface RedditLink {
    data class Subreddit(val name: String) : RedditLink
    data class Post(val postId: String, val commentId: String? = null) : RedditLink
    data class User(val name: String) : RedditLink
    data class External(val url: String) : RedditLink

    companion object {
        private val redditHosts = setOf("reddit.com", "www.reddit.com", "old.reddit.com", "new.reddit.com", "np.reddit.com", "m.reddit.com", "oauth.reddit.com")

        fun parse(raw: String): RedditLink {
            val url = runCatching { Url(if (raw.startsWith("/")) "https://www.reddit.com$raw" else raw) }.getOrNull()
                ?: return External(raw)
            val host = url.host.lowercase()
            val segments = url.segments.filter { it.isNotBlank() }
            if (host == "redd.it" && segments.size == 1) return Post(segments[0])
            if (host !in redditHosts) return External(raw)
            return when {
                segments.size >= 4 && segments[0] == "r" && segments[2] == "comments" ->
                    Post(segments[3], segments.getOrNull(5))
                segments.size >= 2 && segments[0] == "comments" -> Post(segments[1], segments.getOrNull(3))
                segments.size >= 2 && segments[0] == "r" -> Subreddit(segments[1])
                segments.size >= 2 && (segments[0] == "u" || segments[0] == "user") -> User(segments[1])
                else -> External(raw)
            }
        }
    }
}
