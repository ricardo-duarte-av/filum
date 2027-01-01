package pt.aguiarvieira.filum.ui.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import pt.aguiarvieira.filum.data.reddit.SubmitKind

@Composable
fun FeedRoute(
    feed: FeedTarget,
    accountName: String?,
    onOpenPost: (Post) -> Unit,
    onOpenMedia: (Post) -> Unit,
    onOpenSubreddit: (String) -> Unit,
    onOpenDrawer: (() -> Unit)?,
    onSearch: () -> Unit,
    onBack: (() -> Unit)?,
    onOpenUser: (String) -> Unit = {},
    onEditPost: (Post) -> Unit = {},
    onSubmit: ((SubmitKind?) -> Unit)? = null,
    /** Opening a subreddit / profile from a post's label, which flies into the new screen. */
    onOpenSubredditMorph: ((name: String, morphKey: String) -> Unit)? = null,
    onOpenUserMorph: ((name: String, morphKey: String) -> Unit)? = null,
    titleMorphKey: String? = null,
    /** Opens the moderator workspace for a subreddit the user moderates. */
    onModTools: ((String) -> Unit)? = null,
) {
    val container = LocalAppContainer.current
    val moderated by container.communities.moderated.collectAsStateWithLifecycle()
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
    val unread by container.users.unreadCount.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // Subreddit feeds get a header with Join / Joined; the cached copy shows at once.
    val subredditName = (feed as? FeedTarget.Subreddit)?.name?.takeIf { '+' !in it }
    var community by remember(subredditName) { mutableStateOf(subredditName?.let { container.communities.cachedAbout(it) }) }
    LaunchedEffect(subredditName) {
        if (subredditName != null) runCatching { container.communities.about(subredditName) }.onSuccess { community = it }
    }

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
            onOpenUser = onOpenUser,
            onOpenSubredditMorph = onOpenSubredditMorph?.let { open ->
                { name: String, key: String -> if (!name.equals(feed.subreddit, ignoreCase = true)) open(name, key) }
            },
            onOpenUserMorph = onOpenUserMorph,
        ),
        onSubmit = onSubmit,
        titleMorphKey = titleMorphKey,
        onOpenDrawer = onOpenDrawer,
        unreadCount = unread,
        onSearch = onSearch,
        onBack = onBack,
        header = community?.let { current ->
            {
                SubredditHeader(
                    community = current,
                    onToggleSubscribe = if (accountName != null) {
                        { join ->
                            community = current.copy(isSubscribed = join)
                            scope.launch {
                                runCatching { container.communities.setSubscribed(current, join) }
                                    .onSuccess { container.messenger.show(if (join) "Joined r/${current.name}" else "Left r/${current.name}") }
                                    .onFailure {
                                        community = current
                                        container.messenger.error(it)
                                    }
                            }
                        }
                    } else {
                        null
                    },
                    onModTools = onModTools?.takeIf { current.name.lowercase() in moderated }?.let { open -> { open(current.name) } },
                )
            }
        },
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
