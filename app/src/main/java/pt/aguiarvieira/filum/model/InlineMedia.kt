package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

/** An image/GIF/emote embedded in a comment or self-text (Reddit's `media_metadata`). */
@Immutable
data class InlineMedia(
    val url: String,
    val width: Int = 0,
    val height: Int = 0,
    val isAnimated: Boolean = false,
    val isEmote: Boolean = false,
) {
    val aspectRatio: Float? get() = if (width > 0 && height > 0) width.toFloat() / height else null
}
