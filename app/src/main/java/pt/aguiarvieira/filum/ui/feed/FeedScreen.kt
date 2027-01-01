package pt.aguiarvieira.filum.ui.feed

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import pt.aguiarvieira.filum.ui.motion.LocalDestinationScope
import androidx.compose.animation.EnterExitState
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.vector.ImageVector
import pt.aguiarvieira.filum.data.reddit.SubmitKind
import pt.aguiarvieira.filum.ui.common.FeedSkeleton
import pt.aguiarvieira.filum.ui.motion.LayoutMorph
import pt.aguiarvieira.filum.ui.motion.LocalLayoutMorph
import pt.aguiarvieira.filum.ui.motion.sharedText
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
import androidx.compose.material.icons.rounded.Videocam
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
    /** Logged in: "New post" FAB menu (text / image / link, into this subreddit when it is one). */
    onSubmit: ((SubmitKind?) -> Unit)? = null,
    /** Shared key of the label this feed was opened from; it flies into the title. */
    titleMorphKey: String? = null,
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
    // While the refresh indicator is pulled out, scrolling belongs to it: otherwise pushing it back up
    // slowly collapses the top bar first, which shifts the list under the finger.
    val barScroll = remember(scrollBehavior, refreshState) {
        val bar = scrollBehavior.nestedScrollConnection
        object : NestedScrollConnection {
            private val pulling get() = refreshState.distanceFraction > 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource) =
                if (pulling) Offset.Zero else bar.onPreScroll(available, source)
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
                if (pulling) Offset.Zero else bar.onPostScroll(consumed, available, source)
            override suspend fun onPreFling(available: Velocity) =
                if (pulling) Velocity.Zero else bar.onPreFling(available)
            override suspend fun onPostFling(consumed: Velocity, available: Velocity) =
                if (pulling) Velocity.Zero else bar.onPostFling(consumed, available)
        }
    }
    val scope = rememberCoroutineScope()
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = fabExpanded) { fabExpanded = false }
    // Keep the same posts in view when switching layouts, so they can morph into each other.
    val changeLayout: (FeedLayout) -> Unit = { target ->
        if (target != layout) {
            val index = when (layout) {
                FeedLayout.List -> listState.firstVisibleItemIndex
                FeedLayout.Card -> cardState.firstVisibleItemIndex
                FeedLayout.Gallery -> gridState.firstVisibleItemIndex
            }
            when (target) {
                FeedLayout.List -> listState.requestScrollToItem(index)
                FeedLayout.Card -> cardState.requestScrollToItem(index)
                FeedLayout.Gallery -> gridState.requestScrollToItem(index)
            }
            onLayoutChange(target)
        }
    }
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
        modifier = modifier.nestedScroll(barScroll),
        floatingActionButton = {
            if (onSubmit != null) {
                FloatingActionButtonMenu(
                    expanded = fabExpanded,
                    button = {
                        ToggleFloatingActionButton(
                            checked = fabExpanded,
                            onCheckedChange = { fabExpanded = it },
                            // The new-post screen grows out of this button (and shrinks back into it).
                            modifier = Modifier.containerTransform(SharedKeys.SUBMIT_FAB, RoundedCornerShape(16.dp)),
                        ) {
                            val progress = checkedProgress
                            Icon(
                                if (progress > 0.5f) Icons.Rounded.Close else Icons.Rounded.Edit,
                                contentDescription = if (fabExpanded) "Close" else "New post",
                                modifier = with(ToggleFloatingActionButtonDefaults) { Modifier.animateIcon({ checkedProgress }) },
                            )
                        }
                    },
                ) {
                    listOf(
                        Triple(SubmitKind.Self, Icons.AutoMirrored.Rounded.Notes, "Text"),
                        Triple(SubmitKind.Image, Icons.Rounded.Image, "Image"),
                        Triple(SubmitKind.Video, Icons.Rounded.Videocam, "Video"),
                        Triple(SubmitKind.Link, Icons.Rounded.Link, "Link"),
                    ).forEach { (kind, icon, label) ->
                        FloatingActionButtonMenuItem(
                            onClick = {
                                fabExpanded = false
                                onSubmit(kind)
                            },
                            text = { Text(label) },
                            icon = { Icon(icon, contentDescription = null) },
                        )
                    }
                }
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        feed.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.sharedText(titleMorphKey).clickable(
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
                    // One "view" button (layout + sort) leaves the title room to breathe.
                    IconButton(onClick = { showSort = true }) {
                        Icon(layout.icon(), contentDescription = "View: ${layout.label()}, sorted by ${sort.label}")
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
        val stage = when {
            refresh is LoadState.Loading && posts.itemCount == 0 -> FeedStage.Loading
            refresh is LoadState.Error && posts.itemCount == 0 -> FeedStage.Error
            refresh is LoadState.NotLoading && posts.itemCount == 0 -> FeedStage.Empty
            else -> FeedStage.Ready
        }
        Box(Modifier.fillMaxSize()) {
            // Placeholders morph into the posts that replace them, and posts morph between layouts:
            // both are shared bounds matched by slot inside this AnimatedContent (see layoutMorph).
            AnimatedContent(
                targetState = stage to layout,
                label = "feed-content",
                transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
            ) { (current, currentLayout) ->
                // The layout on its way out drops its screen-to-screen shared elements: the incoming
                // layout has the same keys, and two visible copies of one key fight over its bounds.
                val leaving = transition.targetState != EnterExitState.Visible
                CompositionLocalProvider(
                    LocalLayoutMorph provides LayoutMorph(this, "feed-${feed.id}"),
                    LocalDestinationScope provides if (leaving) null else LocalDestinationScope.current,
                ) {
                    when (current) {
                        FeedStage.Loading -> FeedSkeleton(currentLayout, contentPadding)
                        FeedStage.Error -> FeedMessage(
                            icon = Icons.Rounded.CloudOff,
                            message = (posts.loadState.refresh as? LoadState.Error)?.error?.message ?: "Could not load the feed",
                            actionLabel = "Retry",
                            onAction = posts::retry,
                            modifier = Modifier.padding(padding),
                        )
                        FeedStage.Empty -> FeedMessage(
                            icon = Icons.Rounded.Search,
                            message = "Nothing here yet",
                            actionLabel = "Refresh",
                            onAction = posts::refresh,
                            modifier = Modifier.padding(padding),
                        )
                        FeedStage.Ready -> PullToRefreshBox(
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
                            when (currentLayout) {
                                FeedLayout.List -> PostListLayout(posts, contentPadding, actions, listState, header)
                                FeedLayout.Card -> PostCardLayout(posts, contentPadding, actions, cardState, header)
                                FeedLayout.Gallery -> PostGalleryLayout(posts, contentPadding, actions, gridState, header)
                            }
                        }
                    }
                }
            }
            // Scrim behind the open new-post menu; tapping it closes the menu.
            AnimatedVisibility(visible = fabExpanded, enter = fadeIn(motion.defaultEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec())) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                        .clickable(interactionSource = null, indication = null, onClickLabel = "Close menu") { fabExpanded = false },
                )
            }
        }
    }

    if (showSort) {
        SortSheet(
            layout = layout,
            onLayoutChange = {
                showSort = false
                changeLayout(it)
            },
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
fun FeedLayoutSwitcher(
    selected: FeedLayout,
    onSelect: (FeedLayout) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = false,
) {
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
                contentPadding = PaddingValues(horizontal = if (showLabels) 16.dp else 10.dp),
                modifier = Modifier
                    .then(if (showLabels) Modifier.weight(1f) else Modifier)
                    .semantics { role = Role.RadioButton },
            ) {
                Icon(icon, contentDescription = if (showLabels) null else label)
                if (showLabels) Text("  $label")
            }
        }
    }
}

private enum class FeedStage { Loading, Error, Empty, Ready }

fun FeedLayout.icon(): ImageVector = when (this) {
    FeedLayout.List -> Icons.AutoMirrored.Rounded.ViewList
    FeedLayout.Card -> Icons.Rounded.ViewAgenda
    FeedLayout.Gallery -> Icons.Rounded.Dashboard
}

fun FeedLayout.label(): String = when (this) {
    FeedLayout.List -> "List"
    FeedLayout.Card -> "Cards"
    FeedLayout.Gallery -> "Gallery"
}
