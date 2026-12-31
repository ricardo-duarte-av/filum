package pt.aguiarvieira.filum.ui.markdown

import io.ktor.http.Url

/** In-app destinations for reddit.com / redd.it / redgifs links. */
sealed interface RedditLink {
    data class Subreddit(val name: String) : RedditLink
    data class Post(val postId: String, val commentId: String? = null) : RedditLink
    data class User(val name: String) : RedditLink

    /** Short links that only Reddit can expand: share links (`/r/x/s/abc`) and `v.redd.it/abc`. */
    data class Redirect(val oauthPath: String) : RedditLink

    /** A bare image on Reddit's or imgur's image hosts: opens in the media viewer. */
    data class Image(val url: String) : RedditLink

    data class Redgifs(val id: String, val url: String) : RedditLink
    data class External(val url: String) : RedditLink

    companion object {
        val redditHosts = setOf(
            "reddit.com", "www.reddit.com", "old.reddit.com", "new.reddit.com", "np.reddit.com",
            "m.reddit.com", "sh.reddit.com", "oauth.reddit.com",
        )
        private val imageHosts = setOf("i.redd.it", "preview.redd.it", "i.imgur.com")
        private val redgifsHosts = setOf("redgifs.com", "www.redgifs.com", "v3.redgifs.com")
        private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif")

        fun parse(raw: String): RedditLink {
            val absolute = when {
                raw.startsWith("/") -> "https://www.reddit.com$raw"
                raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true) -> raw
                else -> return External(raw)
            }
            val url = runCatching { Url(absolute) }.getOrNull() ?: return External(raw)
            val host = url.host.lowercase()
            val segments = url.segments.filter { it.isNotBlank() }
            when (host) {
                "redd.it" -> if (segments.size == 1) return Post(segments[0])
                "v.redd.it" -> if (segments.isNotEmpty()) return Redirect("video/${segments[0]}")
                in imageHosts -> {
                    val extension = segments.lastOrNull()?.substringAfterLast('.', "")?.lowercase()
                    if (extension in imageExtensions) return Image(absolute)
                    return External(raw)
                }
                in redgifsHosts -> {
                    if (segments.size >= 2 && (segments[0] == "watch" || segments[0] == "ifr")) {
                        return Redgifs(segments[1].lowercase(), absolute)
                    }
                    return External(raw)
                }
            }
            if (host !in redditHosts) return External(raw)
            return when {
                segments.size >= 4 && segments[0] == "r" && segments[2] == "comments" ->
                    Post(segments[3], segments.getOrNull(5))
                // Share links: reddit.com/r/sub/s/AbC123 (also u/name/s/...).
                segments.size == 4 && segments[2] == "s" && (segments[0] == "r" || segments[0] == "u") ->
                    Redirect(segments.joinToString("/"))
                segments.size >= 2 && segments[0] == "comments" -> Post(segments[1], segments.getOrNull(3))
                segments.size >= 2 && segments[0] == "gallery" -> Post(segments[1])
                segments.size >= 2 && segments[0] == "video" -> Redirect("video/${segments[1]}")
                segments.size >= 2 && segments[0] == "r" -> Subreddit(segments[1])
                segments.size >= 2 && (segments[0] == "u" || segments[0] == "user") -> User(segments[1])
                else -> External(raw)
            }
        }
    }
}
