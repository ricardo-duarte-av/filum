package pt.aguiarvieira.filum.navigation

import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.model.MediaHost
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.markdown.RedditLink

/** Expands short links (share links, v.redd.it) through Reddit; other links come back unchanged. */
suspend fun RedditApi.expand(link: RedditLink): RedditLink {
    if (link !is RedditLink.Redirect) return link
    val target = runCatching { redirectTarget(link.oauthPath) }.getOrNull()
    val parsed = target?.let { RedditLink.parse(it) }
    return when {
        parsed == null || parsed is RedditLink.Redirect -> RedditLink.External("https://www.reddit.com/${link.oauthPath}")
        else -> parsed
    }
}

/**
 * A stand-in post for media opened from a bare link (i.redd.it image, redgifs), so the media viewer
 * can show it like any post's media. Null for links that aren't media.
 */
fun linkMediaPost(link: RedditLink): Post? {
    val (url, item) = when (link) {
        is RedditLink.Image -> link.url to MediaItem.Image(
            url = link.url,
            isAnimated = link.url.substringBefore('?').endsWith(".gif", ignoreCase = true),
        )
        is RedditLink.Redgifs -> link.url to MediaItem.Resolvable(MediaHost.Redgifs, link.id, pageUrl = link.url)
        else -> return null
    }
    val id = "link-" + Integer.toHexString(url.hashCode())
    return Post(
        id = id,
        subreddit = "",
        author = "",
        title = url.substringAfter("://").substringBefore('?'),
        score = 0,
        commentCount = 0,
        ageLabel = "",
        url = url,
        mediaItems = listOf(item),
    )
}
