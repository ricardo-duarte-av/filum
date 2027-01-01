package pt.aguiarvieira.filum.ui.post

import pt.aguiarvieira.filum.ui.common.readableWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import pt.aguiarvieira.filum.ui.common.ModDetails
import pt.aguiarvieira.filum.data.media.MediaActions
import pt.aguiarvieira.filum.ui.markdown.openInCustomTab
import pt.aguiarvieira.filum.ui.markdown.RedditLink
import pt.aguiarvieira.filum.ui.markdown.LocalRedditLinkHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Surface
import androidx.compose.ui.text.style.TextOverflow
import pt.aguiarvieira.filum.model.MediaItem
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.data.CommentRow
import pt.aguiarvieira.filum.data.reddit.CommentSort
import pt.aguiarvieira.filum.data.rowKey
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.ui.actions.SaveToggle
import pt.aguiarvieira.filum.ui.actions.VoteButtons
import pt.aguiarvieira.filum.ui.feed.MediaPreview
import pt.aguiarvieira.filum.ui.feed.PostMetaLine
import pt.aguiarvieira.filum.ui.feed.PostStats
import pt.aguiarvieira.filum.ui.feed.formatCount
import pt.aguiarvieira.filum.ui.markdown.RedditMarkdown
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform

@Composable
fun PostDetailScreen(
    post: Post,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    rows: List<CommentRow>? = null,
    sort: CommentSort? = null,
    loadingMore: Set<String> = emptySet(),
    error: String? = null,
    isFocusedThread: Boolean = false,
    /** Set when this screen is the far end of the post card's container transform. */
    useContainerTransform: Boolean = true,
    /** Overrides the shared key the screen grows out of (rows in profiles and the inbox). */
    containerKey: String? = null,
    onRetry: () -> Unit = {},
    onSortChange: (CommentSort) -> Unit = {},
    onToggleCollapse: (String) -> Unit = {},
    onLoadMore: (CommentNode.More) -> Unit = {},
    onContinueThread: (CommentNode.More) -> Unit = {},
    onViewAllComments: () -> Unit = {},
    onOpenSubreddit: ((String) -> Unit)? = null,
    onOpenMedia: ((Post) -> Unit)? = null,
    onVote: (Vote) -> Unit = {},
    onSave: (Boolean) -> Unit = {},
    onReply: () -> Unit = {},
    onMore: () -> Unit = {},
    selectedCommentId: String? = null,
    commentActions: CommentActions? = null,
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val motion = MaterialTheme.motionScheme
    Scaffold(
        modifier = modifier
            .then(
                if (useContainerTransform) {
                    Modifier.containerTransform(containerKey ?: SharedKeys.postContainer(post.id), MaterialTheme.shapes.large)
                } else {
                    Modifier
                },
            )
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("r/${post.subreddit}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { CommentSortMenu(sort, onSortChange) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.readableWidth(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 112.dp,
                ),
            ) {
                item(key = "header", contentType = "header") {
                    PostHeader(post, onOpenSubreddit, onOpenMedia)
                }
                item(key = "comments-title", contentType = "title") {
                    Column {
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "${formatCount(post.commentCount)} comments",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                modifier = Modifier.weight(1f),
                            )
                            sort?.let {
                                Text(it.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (isFocusedThread) {
                    item(key = "focus-banner", contentType = "banner") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Row(
                                Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Single comment thread", style = MaterialTheme.typography.labelLargeEmphasized, modifier = Modifier.weight(1f))
                                TextButton(onClick = onViewAllComments) { Text("View all comments") }
                            }
                        }
                    }
                }
                when {
                    error != null -> item(key = "comments-error", contentType = "status") {
                        Column(
                            Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(error, style = MaterialTheme.typography.bodyLarge)
                            OutlinedButton(onClick = onRetry) { Text("Retry") }
                        }
                    }
                    rows == null -> item(key = "comments-loading", contentType = "status") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            LoadingIndicator(Modifier.size(48.dp))
                        }
                    }
                    rows.isEmpty() -> item(key = "comments-empty", contentType = "status") {
                        Text(
                            "No comments yet",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                        )
                    }
                    else -> items(rows, key = { it.key }, contentType = { if (it.node is CommentNode.More) "more" else "comment" }) { row ->
                        val itemModifier = Modifier.animateItem(
                            fadeInSpec = motion.defaultEffectsSpec(),
                            placementSpec = motion.defaultSpatialSpec(),
                            fadeOutSpec = motion.fastEffectsSpec(),
                        )
                        when (val node = row.node) {
                            is CommentNode.Item -> CommentItem(
                                row = row,
                                onToggleCollapse = onToggleCollapse,
                                modifier = itemModifier,
                                selected = node.id == selectedCommentId,
                                actions = commentActions,
                            )
                            is CommentNode.More -> MoreItem(
                                more = node,
                                loading = rowKey(node) in loadingMore,
                                onLoadMore = onLoadMore,
                                onContinueThread = onContinueThread,
                                modifier = itemModifier,
                            )
                        }
                    }
                }
            }
            // M3 Expressive floating toolbar with the primary action (reply) as its FAB.
            val toolbarModifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
            if (!post.canReply) {
                // Locked or archived: no reply button.
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    modifier = toolbarModifier,
                ) {
                    VoteButtons(vote = post.vote, score = post.score, onVote = onVote, enabled = post.canVote)
                    SaveToggle(saved = post.isSaved, onSavedChange = onSave)
                    IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, contentDescription = "More actions") }
                }
            } else HorizontalFloatingToolbar(
                expanded = true,
                floatingActionButton = {
                    FloatingToolbarDefaults.VibrantFloatingActionButton(
                        onClick = onReply,
                        // Grows into the reply composer.
                        modifier = Modifier.containerTransform(SharedKeys.replyFab(post.id), FloatingActionButtonDefaults.shape),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = "Reply to post")
                    }
                },
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                modifier = toolbarModifier,
            ) {
                VoteButtons(vote = post.vote, score = post.score, onVote = onVote)
                SaveToggle(saved = post.isSaved, onSavedChange = onSave)
                IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, contentDescription = "More actions") }
            }
        }
    }
}

@Composable
private fun PostHeader(post: Post, onOpenSubreddit: ((String) -> Unit)?, onOpenMedia: ((Post) -> Unit)?) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PostMetaLine(post, onOpenSubreddit = onOpenSubreddit)
        Text(post.title, style = MaterialTheme.typography.headlineSmallEmphasized)
        post.media?.let {
            MediaPreview(
                media = it,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large),
                onClick = onOpenMedia?.takeIf { post.mediaItems.isNotEmpty() }?.let { open -> { open(post) } },
                sharedKey = SharedKeys.postMedia(post.id, "detail"),
            )
        }
        post.crosspostSubreddit?.let { from ->
            val openLink = LocalRedditLinkHandler.current
            NoticeRow(
                icon = Icons.Rounded.Repeat,
                text = "Crossposted from r/$from",
                action = "Open original",
                onClick = post.crosspostId?.let { id -> { openLink(RedditLink.Post(id)) } },
            )
        }
        ModDetails(post.mod, Modifier.fillMaxWidth())
        when {
            post.isArchived -> NoticeRow(Icons.Rounded.Inventory2, "Archived: no new votes or comments")
            post.isLocked -> NoticeRow(Icons.Rounded.Lock, "Locked: no new comments")
        }
        (post.mediaItems.singleOrNull() as? MediaItem.External)?.let { link ->
            LinkRow(url = link.url, domain = post.domain, onClick = onOpenMedia?.let { open -> { open(post) } })
        }
        post.body?.let { RedditMarkdown(it, style = MaterialTheme.typography.bodyLarge, media = post.bodyMedia) }
        post.poll?.let { poll ->
            val context = LocalContext.current
            PollCard(poll, onVoteOnReddit = { openInCustomTab(context, MediaActions.permalink(post)) })
        }
        PostStats(post)
    }
}

/** A one-line note under the title (crosspost, locked, archived), optionally with an action. */
@Composable
private fun NoticeRow(icon: ImageVector, text: String, action: String? = null, onClick: (() -> Unit)? = null) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (action != null && onClick != null) {
                Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** The post's link (YouTube, an article…): tapping it opens the owning app or a browser. */
@Composable
private fun LinkRow(url: String, domain: String?, onClick: (() -> Unit)?) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                domain?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open link", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CommentSortMenu(current: CommentSort?, onSelect: (CommentSort) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort comments")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CommentSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(sort.label) },
                    trailingIcon = { if (sort == current) Icon(Icons.Rounded.Check, contentDescription = "Selected") },
                    onClick = {
                        open = false
                        onSelect(sort)
                    },
                )
            }
        }
    }
}
