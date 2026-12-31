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
import androidx.compose.material3.Icon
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
    accountName: String? = null,
    onOpenAccount: (() -> Unit)? = null,
    /** Root feeds get a feed picker in the title; pushed feeds get a back arrow. */
    onSelectFeed: ((FeedTarget) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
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
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    if (onSelectFeed != null) FeedPicker(feed, onSelectFeed) else Text(feed.title)
                },
                subtitle = {
                    Text(if (sort.hasTimeRange) "${sort.label} · ${(time ?: TimeRange.Day).label}" else sort.label)
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    FeedLayoutSwitcher(layout, onSelect = onLayoutChange)
                    IconButton(onClick = { showSort = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                    }
                    if (onOpenAccount != null) AccountButton(accountName, onOpenAccount)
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
                modifier = Modifier.fillMaxSize(),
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
                        FeedLayout.List -> PostListLayout(posts, contentPadding, actions, listState)
                        FeedLayout.Card -> PostCardLayout(posts, contentPadding, actions, cardState)
                        FeedLayout.Gallery -> PostGalleryLayout(posts, contentPadding, actions, gridState)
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

/** Title that opens Home / Popular / All / "Go to subreddit". */
@Composable
private fun FeedPicker(feed: FeedTarget, onSelect: (FeedTarget) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var askSubreddit by rememberSaveable { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable { open = true },
        ) {
            Text(feed.title)
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Choose feed")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(
                Triple(FeedTarget.Home, Icons.Rounded.Home, "Home"),
                Triple(FeedTarget.Popular, Icons.AutoMirrored.Rounded.TrendingUp, "Popular"),
                Triple(FeedTarget.All, Icons.Rounded.Public, "All"),
            ).forEach { (target, icon, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { Icon(icon, contentDescription = null) },
                    onClick = {
                        open = false
                        onSelect(target)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Go to subreddit…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                onClick = {
                    open = false
                    askSubreddit = true
                },
            )
        }
    }
    if (askSubreddit) {
        GoToSubredditDialog(
            onDismiss = { askSubreddit = false },
            onGo = { name ->
                askSubreddit = false
                onSelect(FeedTarget.Subreddit(name))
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
private fun AccountButton(accountName: String?, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        if (accountName == null) {
            Icon(Icons.Rounded.AccountCircle, contentDescription = "Account")
        } else {
            Surface(
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(accountName.take(1).uppercase(), style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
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
