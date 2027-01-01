package pt.aguiarvieira.filum.ui.drawer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.Community
import pt.aguiarvieira.filum.model.CustomFeed
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.model.UserProfile
import pt.aguiarvieira.filum.ui.common.CommunityIcon
import pt.aguiarvieira.filum.ui.common.UserAvatar
import pt.aguiarvieira.filum.ui.feed.formatCount

/** Everything the drawer can open; each callback closes the drawer first. */
data class DrawerActions(
    val onSelectFeed: (FeedTarget) -> Unit,
    val onSearch: () -> Unit,
    val onInbox: () -> Unit,
    val onProfile: () -> Unit,
    val onSaved: () -> Unit,
    val onAccount: () -> Unit,
    val onLogin: () -> Unit,
    val onSettings: () -> Unit = {},
    val onModeration: () -> Unit = {},
)

/**
 * Navigation drawer: account header, the main feeds, inbox / profile / saved, then custom feeds and
 * every subscribed community, filterable (typing a name that isn't subscribed offers "Go to r/…").
 */
@Composable
fun AppDrawer(
    drawerState: DrawerState,
    current: FeedTarget,
    username: String?,
    profile: UserProfile?,
    unreadCount: Int,
    subscriptions: List<Community>?,
    customFeeds: List<CustomFeed>,
    actions: DrawerActions,
    isModerator: Boolean = false,
    modmailUnread: Int = 0,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    val query = filter.trim().removePrefix("r/").removePrefix("/r/")
    val shown = subscriptions?.filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
    val feedsShown = customFeeds.filter { query.isEmpty() || it.displayName.contains(query, ignoreCase = true) }
    val goTo = FeedTarget.parseSubredditInput(query)?.takeIf { name -> shown.orEmpty().none { it.name.equals(name, ignoreCase = true) } }
    val itemPadding = NavigationDrawerItemDefaults.ItemPadding

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    ModalDrawerSheet(drawerState = drawerState) {
        // imePadding: the list ends above the keyboard, so the filter and its results stay visible.
        LazyColumn(Modifier.fillMaxWidth().imePadding(), state = listState) {
            item(key = "header") { DrawerHeader(username, profile, actions.onLogin) }
            item(key = "main") {
                Column {
                    DrawerItem("Home", Icons.Rounded.Home, current == FeedTarget.Home) { actions.onSelectFeed(FeedTarget.Home) }
                    DrawerItem("Popular", Icons.AutoMirrored.Rounded.TrendingUp, current == FeedTarget.Popular) { actions.onSelectFeed(FeedTarget.Popular) }
                    DrawerItem("All", Icons.Rounded.Public, current == FeedTarget.All) { actions.onSelectFeed(FeedTarget.All) }
                    DrawerItem("Search", Icons.Rounded.Search, false, onClick = actions.onSearch)
                    if (username != null) {
                        NavigationDrawerItem(
                            label = { Text("Inbox") },
                            icon = { Icon(Icons.Rounded.Mail, contentDescription = null) },
                            badge = if (unreadCount > 0) ({ Badge { Text(if (unreadCount > 99) "99+" else "$unreadCount") } }) else null,
                            selected = false,
                            onClick = actions.onInbox,
                            modifier = Modifier.padding(itemPadding),
                        )
                        DrawerItem("Profile", Icons.Rounded.Person, false, onClick = actions.onProfile)
                        DrawerItem("Saved", Icons.Rounded.Bookmark, false, onClick = actions.onSaved)
                        if (isModerator) {
                            NavigationDrawerItem(
                                label = { Text("Moderation") },
                                icon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
                                badge = if (modmailUnread > 0) ({ Badge { Text(if (modmailUnread > 99) "99+" else "$modmailUnread") } }) else null,
                                selected = false,
                                onClick = actions.onModeration,
                                modifier = Modifier.padding(itemPadding),
                            )
                        }
                    }
                    DrawerItem("Settings", Icons.Rounded.Settings, false, onClick = actions.onSettings)
                    DrawerItem("Account", Icons.Rounded.AccountCircle, false, onClick = actions.onAccount)
                    HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            item(key = "filter") {
                Column {
                    OutlinedTextField(
                        value = filter,
                        onValueChange = { filter = it },
                        placeholder = { Text(if (subscriptions.isNullOrEmpty()) "Go to r/…" else "Filter or go to r/…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { goTo?.let { actions.onSelectFeed(FeedTarget.Subreddit(it)) } }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            // Focusing it scrolls it to the top, with the matches below it.
                            .onFocusChanged { if (it.isFocused) scope.launch { listState.animateScrollToItem(FILTER_ITEM) } },
                    )
                    goTo?.let { name ->
                        DrawerItem("Go to r/$name", Icons.AutoMirrored.Rounded.TrendingUp, false) { actions.onSelectFeed(FeedTarget.Subreddit(name)) }
                    }
                }
            }
            if (feedsShown.isNotEmpty()) {
                item(key = "feeds-title") { SectionTitle("Custom feeds") }
                items(feedsShown, key = { "multi:" + it.path }) { feed ->
                    val target = FeedTarget.Multi(feed.path, feed.displayName)
                    NavigationDrawerItem(
                        label = { Text(feed.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Rounded.DynamicFeed, contentDescription = null) },
                        badge = { Text("${feed.subreddits.size}", style = MaterialTheme.typography.labelMedium) },
                        selected = current == target,
                        onClick = { actions.onSelectFeed(target) },
                        modifier = Modifier.padding(itemPadding),
                    )
                }
            }
            if (username != null) {
                item(key = "subs-title") { SectionTitle("Communities" + (subscriptions?.let { " · ${it.size}" } ?: "")) }
                when {
                    shown == null -> item(key = "subs-loading") {
                        LoadingIndicator(Modifier.padding(24.dp).size(40.dp))
                    }
                    else -> items(shown, key = { "sub:" + it.name.lowercase() }) { community ->
                        val target = FeedTarget.Subreddit(community.name)
                        NavigationDrawerItem(
                            label = { Text("r/${community.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            icon = { CommunityIcon(community.iconUrl, community.name, size = 28.dp) },
                            selected = current is FeedTarget.Subreddit && current.name.equals(community.name, ignoreCase = true),
                            onClick = { actions.onSelectFeed(target) },
                            modifier = Modifier.padding(itemPadding),
                        )
                    }
                }
            }
            item(key = "bottom") { androidx.compose.foundation.layout.Spacer(Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun DrawerHeader(username: String?, profile: UserProfile?, onLogin: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = 28.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (username == null) {
            Text("Filum", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text("Browsing anonymously", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onLogin, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                Text("  Log in with Reddit")
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                UserAvatar(profile?.iconUrl, username, size = 56.dp)
                Column {
                    Text("u/$username", style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    profile?.let {
                        Text(
                            "${formatCount(it.totalKarma)} karma" + (it.accountAge.takeIf(String::isNotBlank)?.let { age -> " · $age" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun DrawerItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { Icon(icon, contentDescription = null) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
    )
}

/** Index of the filter field's item: after the header and the main entries. */
private const val FILTER_ITEM = 2
