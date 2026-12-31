package pt.aguiarvieira.filum.ui.inbox

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material3.Badge
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import pt.aguiarvieira.filum.data.InboxTab
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.InboxMessage
import pt.aguiarvieira.filum.ui.feed.PagingFooter
import pt.aguiarvieira.filum.ui.markdown.RedditMarkdown

@Composable
fun InboxRoute(
    onBack: () -> Unit,
    onOpenComment: (postId: String, commentId: String?, morphFrom: String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onReply: (InboxMessage) -> Unit,
    onNewMessage: () -> Unit,
) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "inbox") { InboxViewModel(container.users, container.messenger) }
    val tab by vm.tab.collectAsStateWithLifecycle()
    val messages = vm.messages.collectAsLazyPagingItems()
    val unread by container.users.unreadCount.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Inbox") },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                    },
                    actions = {
                        if (unread > 0) {
                            IconButton(onClick = vm::markAllRead) { Icon(Icons.Rounded.DoneAll, contentDescription = "Mark all as read") }
                        }
                    },
                )
                PrimaryScrollableTabRow(selectedTabIndex = tab.ordinal, edgePadding = 12.dp) {
                    InboxTab.entries.forEach { t -> Tab(selected = t == tab, onClick = { vm.setTab(t) }, text = { Text(t.label) }) }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("New message") },
                icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = onNewMessage,
                modifier = Modifier.containerTransform(SharedKeys.MESSAGE_FAB, FloatingActionButtonDefaults.extendedFabShape),
            )
        },
    ) { padding ->
        val refresh = messages.loadState.refresh
        PullToRefreshBox(
            isRefreshing = refresh is LoadState.Loading && messages.itemCount > 0,
            onRefresh = messages::refresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when {
                refresh is LoadState.Loading && messages.itemCount == 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(56.dp))
                }
                refresh is LoadState.Error && messages.itemCount == 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(refresh.error.message ?: "Couldn't load the inbox")
                        TextButton(onClick = messages::retry) { Text("Retry") }
                    }
                }
                refresh is LoadState.NotLoading && messages.itemCount == 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Nothing here", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(messages.itemCount, key = messages.itemKey { it.fullname }) { i ->
                        val message = messages[i] ?: return@items
                        MessageRow(
                            message = message,
                            sent = tab == InboxTab.Sent,
                            onClick = {
                                vm.markRead(message)
                                if (message.isComment && message.postId != null) {
                                    onOpenComment(message.postId, message.commentId, SharedKeys.inboxMessage(message.fullname))
                                }
                            },
                            onReply = {
                                vm.markRead(message)
                                onReply(message)
                            },
                            onOpenUser = onOpenUser,
                        )
                    }
                    item(key = "footer") { PagingFooter(messages) }
                }
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: InboxMessage,
    sent: Boolean,
    onClick: () -> Unit,
    onReply: () -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val container by animateColorAsState(
        if (message.isNew) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else Color.Transparent,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "unread",
    )
    Surface(
        onClick = onClick,
        color = container,
        shape = MaterialTheme.shapes.medium,
        // The thread a reply belongs to grows out of this row.
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .containerTransform(SharedKeys.inboxMessage(message.fullname), MaterialTheme.shapes.medium),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    if (message.isComment) Icons.Rounded.Forum else Icons.Rounded.Mail,
                    contentDescription = if (message.isComment) "Comment" else "Message",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                val who = if (sent) message.recipient else message.author
                Text(
                    who?.let { if (sent) "to u/$it" else "u/$it" } ?: "Reddit",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false).then(
                        if (who != null) Modifier.padding(vertical = 2.dp) else Modifier,
                    ),
                )
                Text("· ${message.ageLabel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (message.isNew) Badge()
            }
            Text(
                when {
                    message.isComment && message.type == "username_mention" -> "Mentioned you in r/${message.subreddit} · ${message.postTitle.orEmpty()}"
                    message.isComment && message.type == "post_reply" -> "Replied to your post · ${message.postTitle.orEmpty()}"
                    message.isComment -> "Replied to your comment · ${message.postTitle.orEmpty()}"
                    else -> message.subject
                },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            RedditMarkdown(message.body)
            if (!sent) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onReply) {
                        Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, Modifier.size(18.dp))
                        Text("  Reply")
                    }
                    message.author?.let { author -> TextButton(onClick = { onOpenUser(author) }) { Text("Profile") } }
                }
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
}
