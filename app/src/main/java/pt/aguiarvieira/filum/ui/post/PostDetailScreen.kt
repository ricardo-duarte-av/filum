package pt.aguiarvieira.filum.ui.post

import androidx.compose.foundation.layout.Arrangement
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
fun PostDetailScreen(post: Post, onBack: () -> Unit, modifier: Modifier = Modifier) {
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
                        PostMetaLine(post)
                        Text(post.title, style = MaterialTheme.typography.headlineSmallEmphasized)
                        post.media?.let {
                            MediaPreview(it, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large))
                        }
                        post.body?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                        PostStats(post)
                    }
                }
                item(key = "comments-loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        LoadingIndicator(Modifier.size(48.dp))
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
