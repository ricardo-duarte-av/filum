package pt.aguiarvieira.filum.ui.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import pt.aguiarvieira.filum.model.applying
import pt.aguiarvieira.filum.ui.actions.PostMenu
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
    onEditPost: (Post) -> Unit = {},
    onSubmit: (() -> Unit)? = null,
) {
    val container = LocalAppContainer.current
    val interactions = container.interactions
    val vm = viewModel(key = "feed:${feed.id}:${accountName.orEmpty()}") {
        FeedViewModel(feed, container.posts, container.settings, interactions.hidden)
    }
    val overrides by interactions.overrides.collectAsStateWithLifecycle()
    var menuPostId by rememberSaveable { mutableStateOf<String?>(null) }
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
            current = { post -> post.applying(overrides[post.fullname]) },
            onVote = interactions::votePost,
            onSave = interactions::setPostSaved,
            onMenu = { post -> menuPostId = post.id },
        ),
        onSubmit = onSubmit,
        accountName = accountName,
        onOpenAccount = onOpenAccount,
        onSelectFeed = onSelectFeed,
        onBack = onBack,
    )

    val menuPost = menuPostId?.let { container.posts.cached(it) }?.let { it.applying(overrides[it.fullname]) }
    if (menuPost != null) {
        PostMenu(
            post = menuPost,
            username = accountName,
            onDismiss = { menuPostId = null },
            onEdit = onEditPost,
            onOpenSubreddit = { name -> if (!name.equals(feed.subreddit, ignoreCase = true)) onOpenSubreddit(name) },
        )
    }
}

fun obscureLabel(post: Post, filters: ContentFilters, revealed: Boolean): String? = when {
    revealed -> null
    post.isNsfw && filters.blurNsfw -> "NSFW"
    post.isSpoiler && filters.blurSpoilers -> "Spoiler"
    else -> null
}
