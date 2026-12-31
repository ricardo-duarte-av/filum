package pt.aguiarvieira.filum.ui.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import pt.aguiarvieira.filum.data.ContentFilters
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.model.Post

@Composable
fun FeedRoute(
    feed: FeedTarget,
    accountName: String?,
    onOpenPost: (Post) -> Unit,
    onOpenMedia: (Post) -> Unit,
    onOpenSubreddit: (String) -> Unit,
    onOpenAccount: (() -> Unit)?,
    onSelectFeed: ((FeedTarget) -> Unit)?,
    onBack: (() -> Unit)?,
) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "feed:${feed.id}:${accountName.orEmpty()}") { FeedViewModel(feed, container.posts, container.settings) }
    val posts = vm.posts.collectAsLazyPagingItems()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val revealed = remember { mutableStateSetOf<String>() }

    val currentLayout = layout ?: return
    FeedScreen(
        feed = feed,
        posts = posts,
        layout = currentLayout,
        onLayoutChange = vm::setLayout,
        sort = sort.sort,
        time = sort.time,
        onSortChange = vm::setSort,
        actions = PostActions(
            onOpen = onOpenPost,
            onOpenSubreddit = { name ->
                // Don't stack the subreddit you're already in.
                if (!name.equals(feed.subreddit, ignoreCase = true)) onOpenSubreddit(name)
            },
            obscureLabel = { post -> obscureLabel(post, filters, post.id in revealed) },
            onReveal = { post -> revealed += post.id },
            onOpenMedia = onOpenMedia,
        ),
        accountName = accountName,
        onOpenAccount = onOpenAccount,
        onSelectFeed = onSelectFeed,
        onBack = onBack,
    )
}

fun obscureLabel(post: Post, filters: ContentFilters, revealed: Boolean): String? = when {
    revealed -> null
    post.isNsfw && filters.blurNsfw -> "NSFW"
    post.isSpoiler && filters.blurSpoilers -> "Spoiler"
    else -> null
}
