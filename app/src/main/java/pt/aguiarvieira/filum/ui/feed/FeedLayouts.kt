package pt.aguiarvieira.filum.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform

/** Compact, dense rows with a trailing thumbnail. */
@Composable
fun PostListLayout(posts: List<Post>, contentPadding: PaddingValues, onOpenPost: (Post) -> Unit) {
    LazyColumn(contentPadding = contentPadding) {
        items(posts, key = { it.id }) { post ->
            val shape = MaterialTheme.shapes.medium
            Surface(
                onClick = { onOpenPost(post) },
                shape = shape,
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .containerTransform(SharedKeys.postContainer(post.id), shape),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PostMetaLine(post, showAuthor = false)
                        Text(
                            post.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PostStats(post)
                    }
                    post.media?.let { Thumbnail(it) }
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Full-width elevated cards with large media. */
@Composable
fun PostCardLayout(posts: List<Post>, contentPadding: PaddingValues, onOpenPost: (Post) -> Unit) {
    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(posts, key = { it.id }) { post ->
            val shape = MaterialTheme.shapes.large
            ElevatedCard(
                onClick = { onOpenPost(post) },
                shape = shape,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .containerTransform(SharedKeys.postContainer(post.id), shape),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PostMetaLine(post)
                    Text(post.title, style = MaterialTheme.typography.titleLargeEmphasized)
                    post.body?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                post.media?.let { media ->
                    MediaPreview(
                        media = media.copy(aspectRatio = media.aspectRatio.coerceIn(0.8f, 2f)),
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium),
                    )
                }
                PostStats(post, Modifier.padding(16.dp))
            }
        }
    }
}

/** Media-first staggered grid; text posts become typographic tiles. */
@Composable
fun PostGalleryLayout(posts: List<Post>, contentPadding: PaddingValues, onOpenPost: (Post) -> Unit) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(160.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalItemSpacing = 8.dp,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        items(posts, key = { it.id }) { post ->
            val shape = MaterialTheme.shapes.large
            Surface(
                onClick = { onOpenPost(post) },
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.containerTransform(SharedKeys.postContainer(post.id), shape),
            ) {
                val media = post.media
                if (media != null) {
                    MediaPreview(media = media, modifier = Modifier.fillMaxWidth())
                } else {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PostMetaLine(post, showAuthor = false)
                        Text(
                            post.title,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
