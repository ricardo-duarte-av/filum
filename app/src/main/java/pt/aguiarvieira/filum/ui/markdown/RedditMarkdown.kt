package pt.aguiarvieira.filum.ui.markdown

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import pt.aguiarvieira.filum.model.InlineMedia
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.rememberMarkdownState

/** Where in-app links go. Provided by the navigation host. */
val LocalRedditLinkHandler = staticCompositionLocalOf<(RedditLink) -> Unit> { {} }

fun openInCustomTab(context: Context, url: String) {
    runCatching {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(url))
    }
}

/**
 * Reddit markdown with Material 3 styling. Parsed synchronously so rows in a lazy list don't flash.
 * Spoilers render masked until tapped; reddit links open in-app, others in a Custom Tab.
 */
@Composable
fun RedditMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    media: Map<String, InlineMedia> = emptyMap(),
) {
    val segments = remember(markdown, media) { MarkdownSegments.split(markdown, media) }
    val single = segments.singleOrNull() as? MarkdownSegment.Text
    if (single != null) {
        MarkdownText(single.markdown, modifier, style)
        return
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.Text -> MarkdownText(segment.markdown, Modifier, style)
                is MarkdownSegment.Media -> InlineMediaImage(segment.media, segment.alt)
            }
        }
    }
}

@Composable
private fun InlineMediaImage(media: InlineMedia, alt: String) {
    val context = LocalContext.current
    var failed by remember(media.url) { mutableStateOf(false) }
    if (failed) {
        Surface(
            onClick = { openInCustomTab(context, media.url) },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Text(
                if (media.isAnimated) "GIF unavailable · open" else "Image unavailable · open",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        return
    }
    val sizing = when {
        media.isEmote -> Modifier.size(32.dp)
        else -> Modifier
            .widthIn(max = 300.dp)
            .heightIn(max = 360.dp)
            .then(media.aspectRatio?.let { Modifier.aspectRatio(it) } ?: Modifier.heightIn(min = 96.dp))
    }
    AsyncImage(
        model = ImageRequest.Builder(context).data(media.url).crossfade(true).build(),
        contentDescription = alt.takeIf { it.isNotBlank() && it != "gif" && it != "img" } ?: if (media.isAnimated) "GIF" else "Image",
        contentScale = ContentScale.Fit,
        alignment = Alignment.CenterStart,
        onError = { failed = true },
        modifier = sizing
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}

@Composable
private fun MarkdownText(
    markdown: String,
    modifier: Modifier,
    style: TextStyle,
) {
    val context = LocalContext.current
    val onRedditLink = LocalRedditLinkHandler.current
    var revealed by rememberSaveable(markdown) { mutableStateOf(false) }
    val prepared = remember(markdown, revealed) { RedditMarkdownText.prepare(markdown, revealed) }

    val uriHandler = remember(onRedditLink, context) {
        object : UriHandler {
            override fun openUri(uri: String) {
                if (uri.startsWith(RedditMarkdownText.SPOILER_SCHEME)) {
                    revealed = true
                    return
                }
                when (val link = RedditLink.parse(uri)) {
                    is RedditLink.External -> openInCustomTab(context, link.url)
                    else -> onRedditLink(link)
                }
            }
        }
    }
    val state = rememberMarkdownState(prepared, immediate = true)
    val linkColor = MaterialTheme.colorScheme.primary
    CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides uriHandler) {
        Markdown(
            markdownState = state,
            modifier = modifier.fillMaxWidth(),
            colors = markdownColor(text = MaterialTheme.colorScheme.onSurface),
            typography = markdownTypography(
                h1 = MaterialTheme.typography.headlineSmallEmphasized,
                h2 = MaterialTheme.typography.titleLargeEmphasized,
                h3 = MaterialTheme.typography.titleMediumEmphasized,
                h4 = MaterialTheme.typography.titleMedium,
                h5 = MaterialTheme.typography.titleSmall,
                h6 = MaterialTheme.typography.titleSmall,
                text = style,
                paragraph = style,
                ordered = style,
                bullet = style,
                list = style,
                quote = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                textLink = TextLinkStyles(style = SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold)),
            ),
        )
    }
}
