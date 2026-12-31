package pt.aguiarvieira.filum.ui.feed

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.foundation.shape.CircleShape
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import pt.aguiarvieira.filum.data.reddit.FeedSort
import pt.aguiarvieira.filum.data.reddit.TimeRange
import pt.aguiarvieira.filum.model.FeedLayout
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.model.Post

@Composable
fun FeedScreen(
    feed: FeedTarget,
    posts: LazyPagingItems<Post>,
    layout: FeedLayout,
    onLayoutChange: (FeedLayout) -> Unit,
    sort: FeedSort,
    time: TimeRange?,
    onSortChange: (FeedSort, TimeRange?) -> Unit,
    actions: PostActions,
    modifier: Modifier = Modifier,
    /** Root feeds open the navigation drawer; pushed feeds get a back arrow. */
    onOpenDrawer: (() -> Unit)? = null,
    unreadCount: Int = 0,
    onSearch: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    /** Shown above the posts (subreddit banner and Join button). */
    header: (@Composable () -> Unit)? = null,
    /** Logged in: "New post" FAB (into this subreddit when it is one). */
    onSubmit: (() -> Unit)? = null,
) {
    // Single-row bar that hides on scroll down and returns on any scroll up: it's always fully
    // shown at the top of the feed, so pull-to-refresh gets the drag straight away (a collapsing
    // two-row bar fought it for the same gesture).
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val motion = MaterialTheme.motionScheme
    var showSort by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val cardState = rememberLazyListState()
    val gridState = rememberLazyStaggeredGridState()
    val refreshState = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()
    // Tapping the title jumps back to the top of whichever layout is showing, title bar included.
    val scrollToTop: () -> Unit = {
        scope.launch {
            scrollBehavior.state.heightOffset = 0f
            when (layout) {
                FeedLayout.List -> listState.animateScrollToItem(0)
                FeedLayout.Card -> cardState.animateScrollToItem(0)
                FeedLayout.Gallery -> gridState.animateScrollToItem(0)
            }
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        floatingActionButton = {
            if (onSubmit != null) {
                ExtendedFloatingActionButton(
                    text = { Text("New post") },
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = onSubmit,
                    // Shrinks to an icon while the title bar is scrolled away.
                    expanded = scrollBehavior.state.collapsedFraction < 0.5f,
                    // Grows into the new-post screen (and shrinks back into the button on return).
                    modifier = Modifier.containerTransform(SharedKeys.SUBMIT_FAB, FloatingActionButtonDefaults.extendedFabShape),
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        feed.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            onClickLabel = "Scroll to top",
                            onClick = scrollToTop,
                        ),
                    )
                },
                subtitle = {
                    Text(if (sort.hasTimeRange) "${sort.label} · ${(time ?: TimeRange.Day).label}" else sort.label)
                },
                navigationIcon = {
                    when {
                        onBack != null -> IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        onOpenDrawer != null -> IconButton(onClick = onOpenDrawer) {
                            BadgedBox(badge = { if (unreadCount > 0) Badge() }) {
                                Icon(
                                    Icons.Rounded.Menu,
                                    contentDescription = if (unreadCount > 0) "Menu, $unreadCount unread" else "Menu",
                                )
                            }
                        }
                    }
                },
                actions = {
                    FeedLayoutSwitcher(layout, onSelect = onLayoutChange)
                    IconButton(onClick = { showSort = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                    }
                    if (onSearch != null) {
                        IconButton(
                            onClick = onSearch,
                            modifier = Modifier.containerTransform(SharedKeys.searchButton(feed.id), CircleShape),
                        ) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val contentPadding = PaddingValues(
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        )
        val refresh = posts.loadState.refresh
        when {
            refresh is LoadState.Loading && posts.itemCount == 0 ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(64.dp))
                }
            refresh is LoadState.Error && posts.itemCount == 0 ->
                FeedMessage(
                    icon = Icons.Rounded.CloudOff,
                    message = refresh.error.message ?: "Could not load the feed",
                    actionLabel = "Retry",
                    onAction = posts::retry,
                    modifier = Modifier.padding(padding),
                )
            refresh is LoadState.NotLoading && posts.itemCount == 0 ->
                FeedMessage(
                    icon = Icons.Rounded.Search,
                    message = "Nothing here yet",
                    actionLabel = "Refresh",
                    onAction = posts::refresh,
                    modifier = Modifier.padding(padding),
                )
            else -> PullToRefreshBox(
                isRefreshing = refresh is LoadState.Loading,
                onRefresh = posts::refresh,
                state = refreshState,
                modifier = Modifier.fillMaxSize(),
                // Expressive morphing-shape indicator, just below the title bar.
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = refreshState,
                        isRefreshing = refresh is LoadState.Loading,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = padding.calculateTopPadding()),
                    )
                },
            ) {
                AnimatedContent(
                    targetState = layout,
                    label = "feed-layout",
                    transitionSpec = {
                        (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f)) togetherWith
                            fadeOut(motion.fastEffectsSpec())
                    },
                ) { current ->
                    when (current) {
                        FeedLayout.List -> PostListLayout(posts, contentPadding, actions, listState, header)
                        FeedLayout.Card -> PostCardLayout(posts, contentPadding, actions, cardState, header)
                        FeedLayout.Gallery -> PostGalleryLayout(posts, contentPadding, actions, gridState, header)
                    }
                }
            }
        }
    }

    if (showSort) {
        SortSheet(
            current = sort,
            currentTime = time,
            allowBest = feed is FeedTarget.Home,
            onDismiss = { showSort = false },
            onApply = { s, t ->
                showSort = false
                onSortChange(s, t)
            },
        )
    }
}

@Composable
fun GoToSubredditDialog(onDismiss: () -> Unit, onGo: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val parsed = FeedTarget.parseSubredditInput(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to subreddit") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                prefix = { Text("r/") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { parsed?.let(onGo) }),
            )
        },
        confirmButton = {
            Button(onClick = { parsed?.let(onGo) }, enabled = parsed != null) { Text("Go") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FeedMessage(
    icon: ImageVector,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(message, style = MaterialTheme.typography.titleMedium)
        Button(onClick = onAction) { Text(actionLabel) }
    }
}

/** Connected button group (M3 Expressive) acting as a single-choice layout switcher. */
@Composable
fun FeedLayoutSwitcher(selected: FeedLayout, onSelect: (FeedLayout) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(
        Triple(FeedLayout.List, Icons.AutoMirrored.Rounded.ViewList, "List"),
        Triple(FeedLayout.Card, Icons.Rounded.ViewAgenda, "Cards"),
        Triple(FeedLayout.Gallery, Icons.Rounded.Dashboard, "Gallery"),
    )
    Row(
        modifier = modifier.padding(end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, (value, icon, label) ->
            ToggleButton(
                checked = value == selected,
                onCheckedChange = { onSelect(value) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.semantics { role = Role.RadioButton },
            ) {
                Icon(icon, contentDescription = label)
            }
        }
    }
}
