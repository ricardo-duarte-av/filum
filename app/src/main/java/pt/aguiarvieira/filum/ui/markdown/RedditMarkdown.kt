package pt.aguiarvieira.filum.ui.markdown

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.fillMaxWidth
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
