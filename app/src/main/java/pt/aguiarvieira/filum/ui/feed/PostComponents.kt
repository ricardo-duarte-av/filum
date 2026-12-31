package pt.aguiarvieira.filum.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.PostMedia

fun formatCount(n: Int): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000f).replace(".0M", "M")
    n >= 10_000 -> "${n / 1_000}k"
    n >= 1_000 -> "%.1fk".format(n / 1_000f).replace(".0k", "k")
    else -> n.toString()
}

/** "r/sub · u/author · 4h" line. */
@Composable
fun PostMetaLine(post: Post, modifier: Modifier = Modifier, showAuthor: Boolean = true) {
    val text = buildString {
        append("r/").append(post.subreddit)
        if (showAuthor) append(" · u/").append(post.author)
        append(" · ").append(post.ageLabel)
    }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun PostStats(post: Post, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatChip(icon = { Icon(Icons.Rounded.ArrowUpward, null, Modifier.size(16.dp)) }, text = formatCount(post.score))
        StatChip(icon = { Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(16.dp)) }, text = formatCount(post.commentCount))
        post.flair?.let { FlairPill(it) }
    }
}

@Composable
private fun StatChip(icon: @Composable () -> Unit, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        icon()
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FlairPill(text: String) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/**
 * Media preview: the post's placeholder tone (gradient) underneath, the remote image on top once
 * Coil has it. Sample data has no URL, so screenshots show the deterministic placeholder art.
 */
@Composable
fun MediaPreview(
    media: PostMedia,
    modifier: Modifier = Modifier,
    keepAspect: Boolean = true,
) {
    val base = Color(media.placeholderArgb)
    Box(
        modifier = modifier
            .then(if (keepAspect) Modifier.aspectRatio(media.aspectRatio) else Modifier)
            .background(
                Brush.linearGradient(
                    listOf(base, base.copy(alpha = 0.55f).compositeOver(Color.Black)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        media.url?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (media.isVideo) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = Color.Black.copy(alpha = 0.45f),
                contentColor = Color.White,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Video", modifier = Modifier.padding(10.dp).size(28.dp))
            }
        }
        if (media.galleryCount > 1) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                shape = MaterialTheme.shapes.small,
                color = Color.Black.copy(alpha = 0.5f),
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text("${media.galleryCount}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f,
    )
}

@Composable
fun Thumbnail(media: PostMedia, modifier: Modifier = Modifier) {
    MediaPreview(
        media = media,
        keepAspect = false,
        modifier = modifier.size(72.dp).clip(MaterialTheme.shapes.medium),
    )
}
