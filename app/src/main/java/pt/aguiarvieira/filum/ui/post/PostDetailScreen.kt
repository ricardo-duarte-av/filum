package pt.aguiarvieira.filum.ui.post

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedButton
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.ui.feed.formatCount
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.feed.MediaPreview
import pt.aguiarvieira.filum.ui.feed.PostMetaLine
import pt.aguiarvieira.filum.ui.feed.PostStats
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform

@Composable
fun PostDetailScreen(
    post: Post,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    comments: List<CommentNode>? = null,
    error: String? = null,
    onRetry: () -> Unit = {},
    onOpenSubreddit: ((String) -> Unit)? = null,
) {
    Scaffold(
        // The whole screen is the far end of the card's container transform.
        modifier = modifier.containerTransform(SharedKeys.postContainer(post.id), MaterialTheme.shapes.large),
        topBar = {
            TopAppBar(
                title = { Text("r/${post.subreddit}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
            ) {
                item(key = "header") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PostMetaLine(post, onOpenSubreddit = onOpenSubreddit)
                        Text(post.title, style = MaterialTheme.typography.headlineSmallEmphasized)
                        post.media?.let {
                            MediaPreview(it, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large))
                        }
                        post.body?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                        PostStats(post)
                    }
                }
                when {
                    error != null -> item(key = "comments-error") {
                        Column(
                            Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(error, style = MaterialTheme.typography.bodyLarge)
                            OutlinedButton(onClick = onRetry) { Text("Retry") }
                        }
                    }
                    comments == null -> item(key = "comments-loading") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            LoadingIndicator(Modifier.size(48.dp))
                        }
                    }
                    else -> {
                        val flat = comments.flatten()
                        items(flat, key = { (if (it is CommentNode.More) "more:" else "c:") + it.id }) { node -> CommentRow(node) }
                    }
                }
            }
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                IconButton(onClick = {}) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Upvote") }
                IconButton(onClick = {}) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Downvote") }
                IconButton(onClick = {}) { Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save") }
                IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = "Reply") }
                IconButton(onClick = {}) { Icon(Icons.Rounded.Share, contentDescription = "Share") }
            }
        }
    }
}

private fun List<CommentNode>.flatten(): List<CommentNode> = buildList {
    fun walk(nodes: List<CommentNode>) {
        nodes.forEach { node ->
            add(node)
            if (node is CommentNode.Item) walk(node.replies)
        }
    }
    walk(this@flatten)
}

/** Minimal thread row for M1. M3 brings collapsing, markdown and "load more". */
@Composable
private fun CommentRow(node: CommentNode) {
    val indent = (node.depth.coerceAtMost(8) * 12).dp
    Row(Modifier.padding(start = 16.dp + indent, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
        if (node.depth > 0) {
            Box(
                Modifier
                    .padding(end = 10.dp)
                    .width(2.dp)
                    .heightIn(min = 24.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall),
            )
        }
        when (node) {
            is CommentNode.Item -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    buildString {
                        append("u/").append(node.author)
                        if (node.isSubmitter) append(" · OP")
                        append(" · ").append(if (node.scoreHidden) "–" else formatCount(node.score))
                        append(" · ").append(node.ageLabel)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (node.isSubmitter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(node.body, style = MaterialTheme.typography.bodyMedium)
            }
            is CommentNode.More -> Text(
                if (node.isContinueThread) "Continue this thread" else "${node.count} more replies",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
