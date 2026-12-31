package pt.aguiarvieira.filum.ui.post

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.data.CommentRow
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.ui.feed.formatCount
import pt.aguiarvieira.filum.ui.markdown.RedditMarkdown

private const val MAX_INDENT_LEVELS = 8

/** Thread guide colour per depth: cycles through the scheme's accent roles. */
@Composable
private fun depthColor(depth: Int): Color {
    val c = MaterialTheme.colorScheme
    val palette = listOf(c.primary, c.tertiary, c.secondary, c.error, c.primary.copy(alpha = 0.6f), c.tertiary.copy(alpha = 0.6f))
    return palette[(depth - 1).mod(palette.size)]
}

@Composable
private fun Threaded(depth: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val indent = (depth.coerceAtMost(MAX_INDENT_LEVELS) * 12).dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(start = 12.dp + indent, end = 12.dp),
    ) {
        if (depth > 0) {
            Box(
                Modifier
                    .padding(vertical = 6.dp)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(depthColor(depth), RoundedCornerShape(50)),
            )
        }
        Box(Modifier.weight(1f).padding(start = if (depth > 0) 10.dp else 4.dp)) { content() }
    }
}

@Composable
fun CommentItem(
    row: CommentRow,
    onToggleCollapse: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val comment = row.node as? CommentNode.Item ?: return
    Threaded(comment.depth, modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleCollapse(comment.id) }
                .semantics { stateDescription = if (row.isCollapsed) "Collapsed" else "Expanded" }
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CommentHeader(comment, row)
            AnimatedVisibility(
                visible = !row.isCollapsed,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                RedditMarkdown(comment.body, media = comment.media)
            }
        }
    }
}

@Composable
private fun CommentHeader(comment: CommentNode.Item, row: CommentRow) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            comment.author,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = when {
                comment.distinguished == "admin" -> c.error
                comment.distinguished == "moderator" -> c.tertiary
                comment.isSubmitter -> c.primary
                else -> c.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (comment.isSubmitter) Badge("OP", c.primaryContainer, c.onPrimaryContainer)
        when (comment.distinguished) {
            "moderator" -> Badge("MOD", c.tertiaryContainer, c.onTertiaryContainer)
            "admin" -> Badge("ADMIN", c.errorContainer, c.onErrorContainer)
        }
        comment.flair?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (comment.isStickied) Icon(Icons.Rounded.PushPin, "Pinned", Modifier.size(14.dp), tint = c.tertiary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = when (comment.vote) {
                    Vote.Up -> c.primary
                    Vote.Down -> c.error
                    Vote.None -> c.onSurfaceVariant
                },
            )
            Text(
                if (comment.scoreHidden) "–" else formatCount(comment.score),
                style = MaterialTheme.typography.labelMedium,
                color = c.onSurfaceVariant,
            )
        }
        Text("· ${comment.ageLabel}", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        if (row.isCollapsed && row.hiddenCount > 0) {
            Badge("+${row.hiddenCount}", c.secondaryContainer, c.onSecondaryContainer)
        }
    }
}

@Composable
private fun Badge(text: String, container: Color, content: Color) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = container, contentColor = content) {
        Text(text, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmallEmphasized)
    }
}

/** "Load N more replies" / "Continue this thread". */
@Composable
fun MoreItem(
    more: CommentNode.More,
    loading: Boolean,
    onLoadMore: (CommentNode.More) -> Unit,
    onContinueThread: (CommentNode.More) -> Unit,
    modifier: Modifier = Modifier,
) {
    Threaded(more.depth, modifier) {
        Surface(
            onClick = { if (more.isContinueThread) onContinueThread(more) else onLoadMore(more) },
            enabled = !loading,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    loading -> LoadingIndicator(Modifier.size(20.dp))
                    more.isContinueThread -> Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp))
                    else -> Icon(Icons.Rounded.ExpandMore, null, Modifier.size(18.dp))
                }
                Text(
                    when {
                        more.isContinueThread -> "Continue this thread"
                        more.count == 1 -> "1 more reply"
                        else -> "${formatCount(more.count.coerceAtLeast(more.childIds.size))} more replies"
                    },
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}
