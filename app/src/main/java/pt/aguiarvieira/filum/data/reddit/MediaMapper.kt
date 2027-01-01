package pt.aguiarvieira.filum.data.reddit

import io.ktor.http.Url
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import pt.aguiarvieira.filum.data.reddit.dto.LinkDto
import pt.aguiarvieira.filum.data.reddit.dto.PreviewImageDto
import pt.aguiarvieira.filum.data.reddit.dto.RedditVideoDto
import pt.aguiarvieira.filum.model.MediaHost
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.VideoFormat

private const val PREVIEW_WIDTH = 1080
private val variantJson = Json { ignoreUnknownKeys = true }

/** Full-size media for the viewer, resolved from the post's url, preview, gallery and video data. */
fun LinkDto.toMediaItems(): List<MediaItem> {
    if (isSelf) return emptyList()
    gallery()?.let { return it }

    val image = preview?.images?.firstOrNull()
    val previewUrl = image?.previewUrl()
    val source = image?.source
    val w = source?.width ?: 0
    val h = source?.height ?: 0

    (secureMedia ?: media)?.redditVideo?.let { return listOf(it.toItem(previewUrl)) }

    val host = runCatching { Url(url).host.lowercase().removePrefix("www.") }.getOrDefault("")
    val path = runCatching { Url(url).segments.filter { it.isNotBlank() } }.getOrDefault(emptyList())
    val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase()

    when {
        host.endsWith("redgifs.com") && path.isNotEmpty() ->
            return listOf(MediaItem.Resolvable(MediaHost.Redgifs, path.last().lowercase(), url, previewUrl, w, h))
        host == "streamable.com" && path.isNotEmpty() ->
            return listOf(MediaItem.Resolvable(MediaHost.Streamable, path.last(), url, previewUrl, w, h))
        host == "i.imgur.com" && (ext == "gifv" || ext == "mp4") ->
            return listOf(
                MediaItem.Video(
                    url = url.substringBeforeLast('.') + ".mp4",
                    format = VideoFormat.Progressive,
                    previewUrl = previewUrl, width = w, height = h, isGif = true,
                    downloadUrl = url.substringBeforeLast('.') + ".mp4",
                ),
            )
    }

    // GIFs (i.redd.it, imgur .gif, …): Reddit transcodes them to MP4, which is much lighter.
    if (ext == "gif" || image?.variant("gif") != null) {
        image?.variant("mp4")?.source?.takeIf { it.url.isNotBlank() }?.let { mp4 ->
            return listOf(
                MediaItem.Video(mp4.url, VideoFormat.Progressive, previewUrl, mp4.width, mp4.height, isGif = true, downloadUrl = mp4.url),
            )
        }
        if (ext == "gif") return listOf(MediaItem.Image(url, previewUrl, w, h, isAnimated = true))
    }

    preview?.redditVideoPreview?.let { return listOf(it.toItem(previewUrl)) }

    return when {
        postHint == "image" || ext in setOf("jpg", "jpeg", "png", "webp") -> {
            // i.redd.it / i.imgur.com links are the original; otherwise Reddit's source preview.
            val full = if (host == "i.redd.it" || host == "i.imgur.com") url else source?.url ?: url
            listOf(MediaItem.Image(full, previewUrl, w, h))
        }
        url.isNotBlank() && !url.startsWith("/") -> listOf(MediaItem.External(url, previewUrl, w, h))
        else -> emptyList()
    }
}

private fun LinkDto.gallery(): List<MediaItem>? {
    if (!isGallery) return null
    val meta = mediaMetadata ?: return null
    val items = galleryData?.items.orEmpty().mapNotNull { item ->
        val m = meta[item.mediaId] ?: return@mapNotNull null
        if (m.status != null && m.status != "valid") return@mapNotNull null
        val s = m.s ?: return@mapNotNull null
        val preview = m.p.lastOrNull { it.x <= PREVIEW_WIDTH }?.u ?: m.p.lastOrNull()?.u
        val caption = item.caption?.takeIf { it.isNotBlank() }
        when {
            s.mp4 != null -> MediaItem.Video(s.mp4, VideoFormat.Progressive, preview, s.x, s.y, caption, isGif = true, downloadUrl = s.mp4)
            s.gif != null -> MediaItem.Image(s.gif, preview, s.x, s.y, caption, isAnimated = true)
            s.u != null -> MediaItem.Image(s.u, preview, s.x, s.y, caption)
            else -> null
        }
    }
    return items.takeIf { it.isNotEmpty() }
}

private fun RedditVideoDto.toItem(previewUrl: String?): MediaItem.Video {
    val (stream, format) = when {
        hlsUrl != null -> hlsUrl to VideoFormat.Hls
        dashUrl != null -> dashUrl to VideoFormat.Dash
        else -> (fallbackUrl ?: "") to VideoFormat.Progressive
    }
    return MediaItem.Video(
        url = stream,
        format = format,
        previewUrl = previewUrl,
        width = width,
        height = height,
        isGif = isGif,
        downloadUrl = fallbackUrl,
        // fallback_url is video-only; audio is a separate DASH track.
        downloadHasAudio = isGif || !hasAudio,
        dashManifestUrl = dashUrl.takeIf { !isGif && hasAudio },
    )
}

private fun PreviewImageDto.previewUrl(): String? =
    (resolutions.lastOrNull { it.width <= PREVIEW_WIDTH } ?: source)?.url?.takeIf { it.isNotBlank() }

private fun PreviewImageDto.variant(name: String): PreviewImageDto? =
    (variants?.get(name) as? JsonObject)?.let {
        runCatching { variantJson.decodeFromJsonElement(PreviewImageDto.serializer(), it) }.getOrNull()
    }

