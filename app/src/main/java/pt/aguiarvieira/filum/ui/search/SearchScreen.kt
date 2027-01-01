package pt.aguiarvieira.filum.ui.search

import pt.aguiarvieira.filum.ui.common.readableWidth
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import pt.aguiarvieira.filum.data.ContentFilters
import pt.aguiarvieira.filum.data.reddit.SearchSort
import pt.aguiarvieira.filum.data.reddit.TimeRange
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.applying
import pt.aguiarvieira.filum.ui.common.CommunityIcon
import pt.aguiarvieira.filum.ui.common.UserAvatar
import pt.aguiarvieira.filum.ui.common.membersLabel
import pt.aguiarvieira.filum.ui.feed.PagingFooter
import pt.aguiarvieira.filum.ui.feed.PostActions
import pt.aguiarvieira.filum.ui.feed.PostListRow
import pt.aguiarvieira.filum.ui.feed.formatCount
import pt.aguiarvieira.filum.ui.feed.obscureLabel

@Composable
fun SearchRoute(
    initialQuery: String,
    subreddit: String?,
    onBack: () -> Unit,
    onOpenPost: (Post) -> Unit,
    onOpenMedia: (Post) -> Unit,
    onOpenSubreddit: (String) -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "search:${subreddit.orEmpty()}:$initialQuery") {
        SearchViewModel(initialQuery, subreddit, container.api, container.posts, container.communities)
    }
    val submitted by vm.submitted.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val time by vm.time.collectAsStateWithLifecycle()
    val overrides by container.interactions.overrides.collectAsStateWithLifecycle()
    val filters by container.settings.contentFilters.collectAsStateWithLifecycle(initialValue = ContentFilters())
    val postResults = vm.postResults.collectAsLazyPagingItems()
    val communityResults = vm.communityResults.collectAsLazyPagingItems()
    val userResults = vm.userResults.collectAsLazyPagingItems()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initialQuery.isBlank()) focus.requestFocus() }
    // Back first clears what's typed (and its results), then leaves.
    BackHandler(enabled = vm.query.text.isNotEmpty()) {
        vm.query.clearText()
        vm.submit()
    }

    val actions = PostActions(
        onOpen = onOpenPost,
        onOpenSubreddit = onOpenSubreddit,
        obscureLabel = { obscureLabel(it, filters, revealed = false) },
        onOpenMedia = onOpenMedia,
        current = { it.applying(overrides[it.fullname]) },
        onVote = container.interactions::votePost,
        onSave = container.interactions::setPostSaved,
        onOpenUser = onOpenUser,
    )

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                    },
                    title = {
                        TextField(
                            state = vm.query,
                            placeholder = { Text(if (subreddit != null) "Search r/$subreddit" else "Search Reddit") },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            onKeyboardAction = { vm.submit() },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    },
                    actions = {
                        if (vm.query.text.isNotEmpty()) {
                            IconButton(onClick = {
                                vm.query.clearText()
                                focus.requestFocus()
                            }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") }
                        }
                        IconButton(onClick = vm::submit) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                    },
                )
                if (subreddit == null) {
                    PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                        SearchTab.entries.forEach { t ->
                            Tab(selected = tab == t, onClick = { vm.setTab(t) }, text = { Text(t.label) })
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (submitted.isBlank()) {
                Hint(if (subreddit != null) "Search posts in r/$subreddit" else "Search posts, communities and people")
                return@Box
            }
            when (tab) {
                SearchTab.Posts -> Column {
                    SortChips(sort, time, vm::setSort, vm::setTime)
                    PagedList(postResults, empty = "No posts match \"$submitted\"") {
                        items(postResults.itemCount, key = postResults.itemKey { it.id }) { i ->
                            postResults[i]?.let { PostListRow(actions.current(it), actions, Modifier.animateItem()) }
                        }
                    }
                }
                SearchTab.Communities -> PagedList(communityResults, empty = "No communities match \"$submitted\"") {
                    items(communityResults.itemCount, key = communityResults.itemKey { it.name.lowercase() }) { i ->
                        val c = communityResults[i] ?: return@items
                        ListItem(
                            onClick = { onOpenSubreddit(c.name) },
                            leadingContent = { CommunityIcon(c.iconUrl, c.name) },
                            supportingContent = {
                                Text(
                                    listOfNotNull(membersLabel(c.subscribers), c.description.takeIf(String::isNotBlank)).joinToString(" · "),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = { if (c.isSubscribed) Text("Joined", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) },
                        ) { Text("r/${c.name}" + if (c.isNsfw) " · NSFW" else "") }
                    }
                }
                SearchTab.Users -> PagedList(userResults, empty = "No people match \"$submitted\"") {
                    items(userResults.itemCount, key = userResults.itemKey { it.name.lowercase() }) { i ->
                        val u = userResults[i] ?: return@items
                        ListItem(
                            onClick = { onOpenUser(u.name) },
                            leadingContent = { UserAvatar(u.iconUrl, u.name) },
                            supportingContent = { Text("${formatCount(u.totalKarma)} karma", maxLines = 1) },
                        ) { Text("u/${u.name}") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortChips(sort: SearchSort, time: TimeRange, onSort: (SearchSort) -> Unit, onTime: (TimeRange) -> Unit) {
    Column {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchSort.entries.forEach { s -> FilterChip(selected = s == sort, onClick = { onSort(s) }, label = { Text(s.label) }) }
        }
        if (sort.hasTimeRange) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeRange.entries.forEach { t -> FilterChip(selected = t == time, onClick = { onTime(t) }, label = { Text(t.label) }) }
            }
        }
    }
}

@Composable
private fun <T : Any> PagedList(
    items: LazyPagingItems<T>,
    empty: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val refresh = items.loadState.refresh
    when {
        refresh is LoadState.Loading && items.itemCount == 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator(Modifier.size(56.dp))
        }
        refresh is LoadState.Error && items.itemCount == 0 -> Hint(refresh.error.message ?: "Search failed")
        refresh is LoadState.NotLoading && items.itemCount == 0 -> Hint(empty)
        else -> LazyColumn(Modifier.fillMaxSize().readableWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
            content()
            item(key = "footer") { PagingFooter(items) }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
