package pt.aguiarvieira.filum.ui.post

import androidx.compose.material.icons.rounded.ArrowUpward
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.ui.common.SwipeAction
import pt.aguiarvieira.filum.ui.common.SwipeActions
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform
import androidx.compose.material.icons.Icons
import pt.aguiarvieira.filum.ui.common.ModDetails
import pt.aguiarvieira.filum.ui.common.ModBadges
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import pt.aguiarvieira.filum.ui.actions.SaveToggle
import pt.aguiarvieira.filum.ui.actions.VoteButtons
import pt.aguiarvieira.filum.ui.actions.voteColor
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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

/** What a comment's action bar can do; null in read-only contexts (screenshots, previews). */
@Immutable
data class CommentActions(
    val onSelect: (CommentNode.Item) -> Unit,
    val onVote: (CommentNode.Item, Vote) -> Unit,
    val onReply: (CommentNode.Item) -> Unit,
    val onSave: (CommentNode.Item, Boolean) -> Unit,
    val onMore: (CommentNode.Item) -> Unit,
    /** False in locked or archived threads. */
    val canReply: Boolean = true,
    /** False in archived threads. */
    val canVote: Boolean = true,
)

/**
 * A comment. Tap opens its action bar (vote, reply, save, more); long-press or tapping the author
 * line collapses the thread under it.
 */
@Composable
fun CommentItem(
    row: CommentRow,
    onToggleCollapse: (String) -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    actions: CommentActions? = null,
) {
    val comment = row.node as? CommentNode.Item ?: return
    val motion = MaterialTheme.motionScheme
    val background by animateColorAsState(
        // Opaque, so a swipe reveals its action behind the comment rather than through it.
        if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        motion.defaultEffectsSpec(),
        label = "comment-selected",
    )
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Threaded(comment.depth, modifier) {
        // Swipe right to upvote, left to reply.
        SwipeActions(
            startToEnd = actions?.takeIf { it.canVote }?.let {
                SwipeAction(
                    icon = Icons.Rounded.ArrowUpward,
                    label = if (comment.vote == Vote.Up) "Remove upvote" else "Upvote",
                    container = colors.primaryContainer,
                    content = colors.onPrimaryContainer,
                ) { it.onVote(comment, if (comment.vote == Vote.Up) Vote.None else Vote.Up) }
            },
            endToStart = actions?.takeIf { it.canReply && !comment.isLocked }?.let {
                SwipeAction(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    label = "Reply",
                    container = colors.secondaryContainer,
                    content = colors.onSecondaryContainer,
                ) { it.onReply(comment) }
            },
            shape = shape,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // The reply composer grows out of this comment.
                .containerTransform(SharedKeys.comment(comment.id), shape)
                .clip(shape)
                .background(background)
                .combinedClickable(
                    onClickLabel = if (actions != null) "Show actions" else "Collapse",
                    onLongClickLabel = "Collapse",
                    onLongClick = { onToggleCollapse(comment.id) },
                    onClick = { if (actions != null && !row.isCollapsed) actions.onSelect(comment) else onToggleCollapse(comment.id) },
                )
                .semantics { stateDescription = if (row.isCollapsed) "Collapsed" else "Expanded" }
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CommentHeader(comment, row, onClick = { onToggleCollapse(comment.id) })
            AnimatedVisibility(
                visible = !row.isCollapsed,
                enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                RedditMarkdown(comment.body, media = comment.media)
            }
            if (actions != null) {
                AnimatedVisibility(
                    visible = selected && !row.isCollapsed,
                    enter = expandVertically(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                    exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ModDetails(comment.mod)
                        CommentActionBar(comment, actions)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CommentActionBar(comment: CommentNode.Item, actions: CommentActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        VoteButtons(
            vote = comment.vote,
            score = comment.score,
            scoreHidden = comment.scoreHidden,
            onVote = { actions.onVote(comment, it) },
            compact = true,
            enabled = actions.canVote,
        )
        Spacer(Modifier.weight(1f))
        if (actions.canReply && !comment.isLocked) {
            IconButton(onClick = { actions.onReply(comment) }, modifier = Modifier.size(IconButtonDefaults.extraSmallContainerSize())) {
                Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = "Reply", Modifier.size(18.dp))
            }
        }
        SaveToggle(saved = comment.isSaved, onSavedChange = { actions.onSave(comment, it) }, compact = true)
        IconButton(onClick = { actions.onMore(comment) }, modifier = Modifier.size(IconButtonDefaults.extraSmallContainerSize())) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CommentHeader(comment: CommentNode.Item, row: CommentRow, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.clickable(onClickLabel = if (row.isCollapsed) "Expand" else "Collapse", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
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
        if (comment.isLocked) Icon(Icons.Rounded.Lock, "Replies locked", Modifier.size(14.dp), tint = c.tertiary)
        ModBadges(comment.mod)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = voteColor(comment.vote),
            )
            Text(
                if (comment.scoreHidden) "–" else formatCount(comment.score),
                style = MaterialTheme.typography.labelMedium,
                color = if (comment.vote == Vote.None) c.onSurfaceVariant else voteColor(comment.vote),
            )
        }
        Text(
            "· ${comment.ageLabel}" + if (comment.isEdited) " · edited" else "",
            style = MaterialTheme.typography.labelMedium,
            color = c.onSurfaceVariant,
            maxLines = 1,
        )
        if (comment.isSaved) Icon(Icons.Rounded.Bookmark, "Saved", Modifier.size(14.dp), tint = c.secondary)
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
