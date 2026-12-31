package pt.aguiarvieira.filum.ui.feed

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform
import pt.aguiarvieira.filum.ui.theme.PostImageTheme

/** Compact, dense rows with a trailing thumbnail. */
@Composable
fun PostListLayout(
    posts: LazyPagingItems<Post>,
    contentPadding: PaddingValues,
    actions: PostActions,
    state: LazyListState = rememberLazyListState(),
    header: (@Composable () -> Unit)? = null,
) {
    LazyColumn(state = state, contentPadding = contentPadding) {
        header?.let { item(key = "header", contentType = "header") { it() } }
        items(count = posts.itemCount, key = posts.itemKey { it.id }, contentType = { "post" }) { index ->
            val post = posts[index]?.let(actions.current) ?: return@items
            PostListRow(post, actions, Modifier.animateItem())
        }
        item(key = "footer", contentType = "footer") { PagingFooter(posts) }
    }
}

/** One compact row of the List layout (also used by search results and profiles). */
@Composable
fun PostListRow(post: Post, actions: PostActions, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.medium
    // One root so lazy lists can animate the row (and its divider) in, out and around.
    Column(modifier) {
    Surface(
        shape = shape,
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .containerTransform(SharedKeys.postContainer(post.id), shape)
            .clip(shape)
            .postClicks(post, actions),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PostMetaLine(post, onOpenSubreddit = actions.onOpenSubreddit, onOpenUser = actions.onOpenUser)
                Text(
                    post.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                FeedPostActions(post, actions)
            }
            post.media?.let {
                Thumbnail(
                    it,
                    obscured = actions.obscureLabel(post) != null,
                    onClick = actions.mediaClick(post),
                    sharedKey = SharedKeys.postMedia(post.id, "feed"),
                )
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Full-width elevated cards with large media. */
@Composable
fun PostCardLayout(
    posts: LazyPagingItems<Post>,
    contentPadding: PaddingValues,
    actions: PostActions,
    state: LazyListState = rememberLazyListState(),
    header: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        header?.let { item(key = "header", contentType = "header") { it() } }
        items(count = posts.itemCount, key = posts.itemKey { it.id }, contentType = { "post" }) { index ->
            val post = posts[index]?.let(actions.current) ?: return@items
            // Each card takes its colours from its image (fading in once they're known).
            PostImageTheme(post.media, enabled = actions.obscureLabel(post) == null) {
                val shape = MaterialTheme.shapes.large
                ElevatedCard(
                    shape = shape,
                    // A step up from the default so the image's tint reads on the card itself.
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier
                        .animateItem()
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .containerTransform(SharedKeys.postContainer(post.id), shape)
                        .clip(shape)
                        .postClicks(post, actions),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PostMetaLine(post, onOpenSubreddit = actions.onOpenSubreddit, onOpenUser = actions.onOpenUser)
                        Text(post.title, style = MaterialTheme.typography.titleLargeEmphasized)
                        post.body?.takeIf { !post.isSpoiler || actions.obscureLabel(post) == null }?.let {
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
                            obscureLabel = actions.obscureLabel(post),
                            onReveal = { actions.onReveal(post) },
                            onClick = actions.mediaClick(post),
                            sharedKey = SharedKeys.postMedia(post.id, "feed"),
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium),
                        )
                    }
                    FeedPostActions(post, actions, Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), expanded = true)
                }
            }
        }
        item(key = "footer", contentType = "footer") { PagingFooter(posts) }
    }
}

/** Media-first staggered grid; text posts become typographic tiles. */
@Composable
fun PostGalleryLayout(
    posts: LazyPagingItems<Post>,
    contentPadding: PaddingValues,
    actions: PostActions,
    state: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    header: (@Composable () -> Unit)? = null,
) {
    LazyVerticalStaggeredGrid(
        state = state,
        columns = StaggeredGridCells.Adaptive(160.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalItemSpacing = 8.dp,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        header?.let { item(key = "header", span = StaggeredGridItemSpan.FullLine, contentType = "header") { it() } }
        items(count = posts.itemCount, key = posts.itemKey { it.id }, contentType = { "post" }) { index ->
            val post = posts[index]?.let(actions.current) ?: return@items
            PostImageTheme(post.media, enabled = actions.obscureLabel(post) == null) {
                val shape = MaterialTheme.shapes.large
                Surface(
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .animateItem()
                        .containerTransform(SharedKeys.postContainer(post.id), shape)
                        .clip(shape)
                        .postClicks(post, actions),
                ) {
                    val media = post.media
                    if (media != null) {
                        MediaPreview(
                            media = media.copy(aspectRatio = media.aspectRatio.coerceIn(0.5f, 2f)),
                            obscureLabel = actions.obscureLabel(post),
                            onReveal = { actions.onReveal(post) },
                            modifier = Modifier.fillMaxWidth(),
                        )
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
        item(key = "footer", span = StaggeredGridItemSpan.FullLine, contentType = "footer") { PagingFooter(posts) }
    }
}

/** Tap opens the post; long-press opens its action sheet (when the feed has one). */
@Composable
private fun Modifier.postClicks(post: Post, actions: PostActions): Modifier {
    val haptics = LocalHapticFeedback.current
    val menu = actions.onMenu
    return combinedClickable(
        onClickLabel = "Open post",
        onLongClickLabel = if (menu != null) "Post actions" else null,
        onLongClick = menu?.let { open ->
            {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                open(post)
            }
        },
        onClick = { actions.onOpen(post) },
    )
}

/** Append-state footer: expressive loading indicator, retry, or end of feed. */
@Composable
fun PagingFooter(posts: LazyPagingItems<*>) {
    val append = posts.loadState.append
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        when {
            append is LoadState.Loading -> LoadingIndicator(Modifier.size(48.dp))
            append is LoadState.Error -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(append.error.message ?: "Couldn't load more", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = posts::retry) { Text("Retry") }
            }
            append.endOfPaginationReached && posts.itemCount > 0 -> Text(
                "You've reached the end",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
