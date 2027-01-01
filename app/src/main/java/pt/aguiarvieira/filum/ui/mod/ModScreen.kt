package pt.aguiarvieira.filum.ui.mod

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.ModRelation
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.ModItem
import pt.aguiarvieira.filum.model.ModLogEntry
import pt.aguiarvieira.filum.model.ModmailConversation
import pt.aguiarvieira.filum.model.ModmailFilter
import pt.aguiarvieira.filum.model.RelUser
import pt.aguiarvieira.filum.ui.account.launchRedditLogin
import pt.aguiarvieira.filum.ui.common.ModBadges
import pt.aguiarvieira.filum.ui.common.ModDetails
import pt.aguiarvieira.filum.ui.common.SwipeAction
import pt.aguiarvieira.filum.ui.common.SwipeActions
import pt.aguiarvieira.filum.ui.common.readableWidth
import pt.aguiarvieira.filum.ui.feed.PagingFooter
import pt.aguiarvieira.filum.ui.markdown.LocalRedditLinkHandler
import pt.aguiarvieira.filum.ui.markdown.RedditLink

/**
 * The moderator workspace: queues of posts and comments to act on, modmail, the mod log and
 * banned / muted users, for one subreddit or all the user moderates.
 */
@Composable
fun ModRoute(
    initialSubreddit: String?,
    onBack: () -> Unit,
    onOpenPost: (postId: String, commentId: String?) -> Unit,
    onOpenModmail: (conversationId: String) -> Unit,
    onNewModmail: (subreddit: String?, to: String?) -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "mod:${initialSubreddit.orEmpty()}") {
        ModViewModel(initialSubreddit, container.moderation, container.interactions, container.api, container.auth, container.messenger)
    }
    val subreddit by vm.subreddit.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val needsLogin by vm.needsLogin.collectAsStateWithLifecycle()
    val moderated by container.communities.moderatedNames.collectAsStateWithLifecycle()
    val unreadModmail by container.moderation.unreadModmail.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme

    // Ban / mute dialogs: from a queue item's menu or the Users tab.
    var banTarget by remember { mutableStateOf<BanRequest?>(null) }
    var removing by remember { mutableStateOf<ModItem?>(null) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        var picking by remember { mutableStateOf(false) }
                        Column(
                            Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClickLabel = "Choose subreddit") { picking = true },
                        ) {
                            Text("Moderation")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    subreddit?.let { "r/$it" } ?: "All my subreddits",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                            DropdownMenuItem(
                                text = { Text("All my subreddits") },
                                onClick = {
                                    picking = false
                                    vm.setSubreddit(null)
                                },
                                trailingIcon = if (subreddit == null) ({ Icon(Icons.Rounded.Check, contentDescription = "Selected") }) else null,
                            )
                            moderated.forEach { name ->
                                DropdownMenuItem(
                                    text = { Text("r/$name") },
                                    onClick = {
                                        picking = false
                                        vm.setSubreddit(name)
                                    },
                                    trailingIcon = if (subreddit.equals(name, ignoreCase = true)) ({ Icon(Icons.Rounded.Check, contentDescription = "Selected") }) else null,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                    },
                )
                PrimaryScrollableTabRow(selectedTabIndex = tab.ordinal, edgePadding = 12.dp) {
                    ModTab.entries.forEach { t ->
                        Tab(
                            selected = t == tab,
                            onClick = { vm.setTab(t) },
                            text = {
                                if (t == ModTab.Modmail && unreadModmail > 0) {
                                    BadgedBox(badge = { Badge { Text(if (unreadModmail > 99) "99+" else "$unreadModmail") } }) { Text(t.label) }
                                } else {
                                    Text(t.label)
                                }
                            },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (tab == ModTab.Modmail) {
                ExtendedFloatingActionButton(
                    text = { Text("New message") },
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = { onNewModmail(subreddit, null) },
                )
            }
            if (tab == ModTab.Users && subreddit != null) {
                val relation by vm.relation.collectAsStateWithLifecycle()
                ExtendedFloatingActionButton(
                    text = { Text(if (relation == ModRelation.Banned) "Ban user" else "Mute user") },
                    icon = { Icon(if (relation == ModRelation.Banned) Icons.Rounded.Block else Icons.Rounded.VolumeOff, contentDescription = null) },
                    onClick = { banTarget = BanRequest(subreddit!!, "", mute = relation == ModRelation.Muted) },
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (needsLogin) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null)
                        Text(
                            "Filum needs moderator access. Log in again to grant it.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { scope.launch { launchRedditLogin(context, container.auth) } }) { Text("Log in") }
                    }
                }
            }
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                label = "mod-tab",
                modifier = Modifier.weight(1f),
            ) { current ->
                when {
                    current.queue != null -> QueueTab(
                        vm = vm,
                        empty = when (current) {
                            ModTab.Queue -> "The queue is empty. Nice work."
                            ModTab.Reports -> "No reports."
                            ModTab.Unmoderated -> "Nothing unmoderated."
                            ModTab.Spam -> "Nothing in spam."
                            else -> "No edited posts or comments."
                        },
                        onOpenPost = onOpenPost,
                        onOpenUser = onOpenUser,
                        onBan = { item, author -> banTarget = BanRequest(item.subreddit, author, mute = false) },
                        onRemove = { item -> removing = item },
                        onMessage = { item, author -> onNewModmail(item.subreddit, author) },
                    )
                    current == ModTab.Modmail -> ModmailTab(vm, onOpenModmail)
                    current == ModTab.Log -> LogTab(vm)
                    else -> UsersTab(vm, subreddit, onOpenUser)
                }
            }
        }
    }

    removing?.let { item ->
        RemovalDialog(
            subreddit = item.subreddit,
            what = if (item is ModItem.PostItem) "post" else "comment",
            onDismiss = { removing = null },
            onRemove = { removal -> vm.remove(item, removal) },
        )
    }

    banTarget?.let { request ->
        if (request.mute) {
            MuteDialog(
                subreddit = request.subreddit,
                initialName = request.name,
                onDismiss = { banTarget = null },
                onMute = { name, note -> vm.mute(request.subreddit, name, note) },
            )
        } else {
            BanDialog(
                subreddit = request.subreddit,
                initialName = request.name,
                onDismiss = { banTarget = null },
                onBan = { name, days, reason, message, note -> vm.ban(request.subreddit, name, days, reason, message, note) },
            )
        }
    }
}

private data class BanRequest(val subreddit: String, val name: String, val mute: Boolean)

/** Shared loading / error / empty states around a paged list. */
@Composable
private fun <T : Any> PagedList(
    items: LazyPagingItems<T>,
    empty: String,
    key: (T) -> String,
    header: (@Composable () -> Unit)? = null,
    row: @Composable (T) -> Unit,
) {
    val refresh = items.loadState.refresh
    PullToRefreshBox(
        isRefreshing = refresh is LoadState.Loading && items.itemCount > 0,
        onRefresh = items::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.readableWidth().fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            header?.let { item(key = "header") { it() } }
            when {
                refresh is LoadState.Loading && items.itemCount == 0 -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(56.dp)) }
                }
                refresh is LoadState.Error && items.itemCount == 0 -> item(key = "error") {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(refresh.error.message ?: "Couldn't load this", style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = items::retry) { Text("Retry") }
                    }
                }
                refresh is LoadState.NotLoading && items.itemCount == 0 -> item(key = "empty") {
                    Text(
                        empty,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(48.dp),
                    )
                }
                else -> {
                    items(items.itemCount, key = items.itemKey(key)) { i -> items[i]?.let { row(it) } }
                    item(key = "footer") { PagingFooter(items) }
                }
            }
        }
    }
}

// ---- Queues ----

@Composable
private fun QueueTab(
    vm: ModViewModel,
    empty: String,
    onOpenPost: (String, String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onBan: (ModItem, String) -> Unit,
    onRemove: (ModItem) -> Unit,
    onMessage: (ModItem, String) -> Unit,
) {
    val items = vm.queueItems.collectAsLazyPagingItems()
    PagedList(items, empty, key = { it.key }) { item ->
        QueueRow(
            item = item,
            onOpen = {
                when (item) {
                    is ModItem.PostItem -> onOpenPost(item.post.id, null)
                    is ModItem.CommentItem -> onOpenPost(item.comment.postId, item.comment.id)
                }
            },
            onApprove = { vm.approve(item) },
            onRemove = { spam -> if (spam) vm.remove(item, spam = true) else onRemove(item) },
            onOpenUser = onOpenUser,
            onBan = { author -> onBan(item, author) },
            onMessage = { author -> onMessage(item, author) },
        )
    }
}

@Composable
private fun QueueRow(
    item: ModItem,
    onOpen: () -> Unit,
    onApprove: () -> Unit,
    onRemove: (spam: Boolean) -> Unit,
    onOpenUser: (String) -> Unit,
    onBan: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val author = when (item) {
        is ModItem.PostItem -> item.post.author
        is ModItem.CommentItem -> item.comment.author
    }
    val removed = item.mod?.isRemoved == true
    SwipeActions(
        startToEnd = SwipeAction(Icons.Rounded.CheckCircle, "Approve", c.primaryContainer, c.onPrimaryContainer, onApprove),
        endToStart = if (removed) null else SwipeAction(Icons.Rounded.RemoveCircle, "Remove", c.errorContainer, c.onErrorContainer) { onRemove(false) },
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Surface(onClick = onOpen, shape = MaterialTheme.shapes.large, color = c.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (item is ModItem.PostItem) "Post" else "Comment",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = c.onSecondaryContainer,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .padding(0.dp),
                    )
                    Text("r/${item.subreddit}", style = MaterialTheme.typography.labelMediumEmphasized, color = c.primary)
                    Text(
                        "u/$author",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).clip(MaterialTheme.shapes.small).clickable { onOpenUser(author) },
                    )
                    Text(
                        "· " + when (item) {
                            is ModItem.PostItem -> item.post.ageLabel
                            is ModItem.CommentItem -> item.comment.ageLabel
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceVariant,
                    )
                    ModBadges(item.mod)
                }
                when (item) {
                    is ModItem.PostItem -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.post.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            item.post.body?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                            item.post.domain?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant) }
                        }
                        item.post.media?.url?.let { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(72.dp).clip(MaterialTheme.shapes.medium),
                            )
                        }
                    }
                    is ModItem.CommentItem -> {
                        Text(
                            "on “${item.comment.postTitle}”",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(item.comment.body, style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
                    }
                }
                ModDetails(item.mod, Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onApprove) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Approve", Modifier.padding(start = 6.dp))
                    }
                    if (!removed) {
                        OutlinedButton(onClick = { onRemove(false) }) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Remove", Modifier.padding(start = 6.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More actions") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (!removed) {
                                DropdownMenuItem(
                                    text = { Text("Remove as spam") },
                                    leadingIcon = { Icon(Icons.Rounded.RemoveCircle, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        onRemove(true)
                                    },
                                )
                            }
                            if (author != "[deleted]") {
                                DropdownMenuItem(
                                    text = { Text("Send modmail to u/$author") },
                                    leadingIcon = { Icon(Icons.Rounded.Mail, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        onMessage(author)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Ban u/$author…") },
                                    leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        onBan(author)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- Modmail ----

@Composable
private fun ModmailTab(vm: ModViewModel, onOpen: (String) -> Unit) {
    val filter by vm.modmailFilter.collectAsStateWithLifecycle()
    val conversations = vm.modmail.collectAsLazyPagingItems()
    PagedList(
        items = conversations,
        empty = "No conversations here.",
        key = { it.id },
        header = {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModmailFilter.entries.forEach { f ->
                    FilterChip(selected = f == filter, onClick = { vm.setModmailFilter(f) }, label = { Text(f.label) })
                }
            }
        },
    ) { conversation -> ModmailRow(conversation) { onOpen(conversation.id) } }
}

@Composable
private fun ModmailRow(conversation: ModmailConversation, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ListItem(
        onClick = onClick,
        overlineContent = {
            Text(
                "r/${conversation.subreddit} · ${conversation.ageLabel}" + if (conversation.messageCount > 1) " · ${conversation.messageCount} messages" else "",
                maxLines = 1,
            )
        },
        leadingContent = {
            when {
                conversation.isHighlighted -> Icon(Icons.Rounded.Star, contentDescription = "Highlighted", tint = c.tertiary)
                conversation.isInternal -> Icon(Icons.Rounded.Shield, contentDescription = "Moderators only", tint = c.secondary)
                conversation.isUnread -> Badge()
                else -> Spacer(Modifier.size(24.dp))
            }
        },
        supportingContent = {
            Text(
                listOfNotNull(conversation.lastAuthor?.let { "u/$it:" }, conversation.snippet).joinToString(" "),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(
            conversation.subject,
            fontWeight = if (conversation.isUnread) FontWeight.Bold else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = c.outlineVariant)
}

// ---- Mod log ----

@Composable
private fun LogTab(vm: ModViewModel) {
    val entries = vm.log.collectAsLazyPagingItems()
    val openLink = LocalRedditLinkHandler.current
    PagedList(entries, "No moderator actions yet.", key = { it.id }) { entry ->
        LogRow(entry, onOpen = entry.targetPermalink?.let { link -> { openLink(RedditLink.parse(link)) } })
    }
}

@Composable
private fun LogRow(entry: ModLogEntry, onOpen: (() -> Unit)?) {
    ListItem(
        onClick = { onOpen?.invoke() },
        overlineContent = { Text("u/${entry.moderator} · r/${entry.subreddit} · ${entry.ageLabel}", maxLines = 1) },
        supportingContent = {
            val target = listOfNotNull(entry.targetAuthor?.let { "u/$it" }, entry.targetTitle).joinToString(" · ")
            Text(
                listOfNotNull(entry.details, target.ifBlank { null }).joinToString("\n"),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(humanAction(entry.action), style = MaterialTheme.typography.titleSmall)
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/** "removelink" → "Removed post", and so on for Reddit's action names. */
private fun humanAction(action: String): String = when (action) {
    "removelink" -> "Removed post"
    "removecomment" -> "Removed comment"
    "approvelink" -> "Approved post"
    "approvecomment" -> "Approved comment"
    "spamlink" -> "Marked post as spam"
    "spamcomment" -> "Marked comment as spam"
    "banuser" -> "Banned user"
    "unbanuser" -> "Unbanned user"
    "muteuser" -> "Muted user"
    "unmuteuser" -> "Unmuted user"
    "lock" -> "Locked"
    "unlock" -> "Unlocked"
    "sticky" -> "Pinned"
    "unsticky" -> "Unpinned"
    "distinguish" -> "Distinguished"
    "editflair" -> "Edited flair"
    "marknsfw" -> "Marked NSFW"
    "ignorereports" -> "Ignored reports"
    "unignorereports" -> "Stopped ignoring reports"
    "spoiler" -> "Marked spoiler"
    "unspoiler" -> "Unmarked spoiler"
    "addmoderator" -> "Added moderator"
    "removemoderator" -> "Removed moderator"
    "wikirevise" -> "Edited wiki"
    "editsettings" -> "Edited settings"
    else -> action.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

// ---- Banned and muted users ----

@Composable
private fun UsersTab(vm: ModViewModel, subreddit: String?, onOpenUser: (String) -> Unit) {
    if (subreddit == null) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "Reddit keeps banned and muted users per subreddit. Pick one at the top to see them.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val relation by vm.relation.collectAsStateWithLifecycle()
    val users = vm.relUsers.collectAsLazyPagingItems()
    var confirm by remember { mutableStateOf<RelUser?>(null) }
    PagedList(
        items = users,
        empty = if (relation == ModRelation.Banned) "Nobody is banned from r/$subreddit." else "Nobody is muted in r/$subreddit.",
        key = { it.name },
        header = {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                ModRelation.entries.forEachIndexed { i, r ->
                    SegmentedButton(
                        selected = r == relation,
                        onClick = { vm.setRelation(r) },
                        shape = SegmentedButtonDefaults.itemShape(i, ModRelation.entries.size),
                    ) { Text(r.label) }
                }
            }
        },
    ) { user ->
        ListItem(
            onClick = { onOpenUser(user.name) },
            leadingContent = { Icon(if (relation == ModRelation.Banned) Icons.Rounded.PersonOff else Icons.Rounded.VolumeOff, contentDescription = null) },
            supportingContent = {
                val length = when {
                    relation == ModRelation.Muted -> null
                    user.daysLeft == null -> "Permanent"
                    else -> "${user.daysLeft} days left"
                }
                Text(listOfNotNull(length, "since ${user.ageLabel} ago", user.note).joinToString(" · "), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            trailingContent = {
                TextButton(onClick = { confirm = user }) { Text(if (relation == ModRelation.Banned) "Unban" else "Unmute") }
            },
        ) { Text("u/${user.name}") }
    }
    confirm?.let { user ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (relation == ModRelation.Banned) "Unban u/${user.name}?" else "Unmute u/${user.name}?") },
            confirmButton = {
                Button(onClick = {
                    confirm = null
                    vm.lift(user)
                }) { Text(if (relation == ModRelation.Banned) "Unban" else "Unmute") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}
