package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

enum class VideoFormat { Hls, Dash, Progressive }

enum class MediaHost { Redgifs, Streamable }

/** Something the media viewer can show. Sizes are 0 when unknown. */
@Immutable
sealed interface MediaItem {
    /** Already-loaded low-res image used as a placeholder (and the shared-element frame). */
    val previewUrl: String?
    val width: Int
    val height: Int
    val caption: String?

    val aspectRatio: Float? get() = if (width > 0 && height > 0) width.toFloat() / height else null

    data class Image(
        val url: String,
        override val previewUrl: String? = null,
        override val width: Int = 0,
        override val height: Int = 0,
        override val caption: String? = null,
        val isAnimated: Boolean = false,
    ) : MediaItem

    data class Video(
        val url: String,
        val format: VideoFormat,
        override val previewUrl: String? = null,
        override val width: Int = 0,
        override val height: Int = 0,
        override val caption: String? = null,
        /** Looping, silent clip (Reddit "GIF", imgur gifv): no audio, no seek bar. */
        val isGif: Boolean = false,
        /** A single-file MP4 to download (Reddit's fallback has no audio track). */
        val downloadUrl: String? = null,
        val downloadHasAudio: Boolean = true,
        /** DASH manifest holding the separate audio track to mux into [downloadUrl] (v.redd.it). */
        val dashManifestUrl: String? = null,
    ) : MediaItem

    /** A video on a host that needs an API call to find the file. */
    data class Resolvable(
        val host: MediaHost,
        val id: String,
        val pageUrl: String,
        override val previewUrl: String? = null,
        override val width: Int = 0,
        override val height: Int = 0,
        override val caption: String? = null,
    ) : MediaItem

    /** Opens in the browser (YouTube, articles). */
    data class External(
        val url: String,
        override val previewUrl: String? = null,
        override val width: Int = 0,
        override val height: Int = 0,
        override val caption: String? = null,
    ) : MediaItem
}
