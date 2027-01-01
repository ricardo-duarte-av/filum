package pt.aguiarvieira.filum.ui.user

import pt.aguiarvieira.filum.ui.common.readableWidth
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.containerTransform
import pt.aguiarvieira.filum.ui.motion.sharedText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Mail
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import pt.aguiarvieira.filum.data.ContentFilters
import pt.aguiarvieira.filum.data.ProfileTab
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.ProfileItem
import pt.aguiarvieira.filum.model.UserComment
import pt.aguiarvieira.filum.model.UserProfile
import pt.aguiarvieira.filum.model.applying
import pt.aguiarvieira.filum.ui.common.UserAvatar
import pt.aguiarvieira.filum.ui.feed.PagingFooter
import pt.aguiarvieira.filum.ui.feed.PostActions
import pt.aguiarvieira.filum.ui.feed.PostListRow
import pt.aguiarvieira.filum.ui.feed.formatCount
import pt.aguiarvieira.filum.ui.feed.obscureLabel
import pt.aguiarvieira.filum.ui.markdown.RedditMarkdown

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun UserRoute(
    name: String,
    initialTab: String?,
    onBack: () -> Unit,
    onOpenPost: (Post) -> Unit,
    onOpenComment: (postId: String, commentId: String, morphFrom: String?) -> Unit,
    onOpenMedia: (Post) -> Unit,
    onOpenSubreddit: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onMessage: ((String) -> Unit)?,
    /** Shared key of the "u/name" label this profile was opened from. */
    titleMorphKey: String? = null,
) {
    val container = LocalAppContainer.current
    val auth by container.auth.state.collectAsStateWithLifecycle(initialValue = null)
    val isMe = auth?.username?.equals(name, ignoreCase = true) == true
    val vm = viewModel(key = "user:${name.lowercase()}:$isMe") {
        UserViewModel(name, isMe, ProfileTab.entries.firstOrNull { it.name.equals(initialTab, ignoreCase = true) } ?: ProfileTab.Posts, container.users)
    }
    val profile by vm.profile.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val items = vm.items.collectAsLazyPagingItems()
    val overrides by container.interactions.overrides.collectAsStateWithLifecycle()
    val filters by container.settings.contentFilters.collectAsStateWithLifecycle(initialValue = ContentFilters())
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val actions = PostActions(
        onOpen = onOpenPost,
        onOpenSubreddit = onOpenSubreddit,
        obscureLabel = { obscureLabel(it, filters, revealed = false) },
        onOpenMedia = onOpenMedia,
        current = { it.applying(overrides[it.fullname]) },
        onVote = container.interactions::votePost,
        onSave = container.interactions::setPostSaved,
        // Already on this profile: author taps do nothing.
        onOpenUser = { if (!it.equals(name, ignoreCase = true)) onOpenUser(it) },
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("u/$name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (!isMe && onMessage != null) {
                        IconButton(onClick = { onMessage(name) }) { Icon(Icons.Rounded.Mail, contentDescription = "Send a message") }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().readableWidth(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp)) {
            item(key = "header") { ProfileHeader(name, profile, error, onRetry = vm::loadProfile, nameMorphKey = titleMorphKey) }
            stickyHeader(key = "tabs") {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    PrimaryScrollableTabRow(selectedTabIndex = vm.tabs.indexOf(tab).coerceAtLeast(0), edgePadding = 12.dp) {
                        vm.tabs.forEach { t -> Tab(selected = t == tab, onClick = { vm.setTab(t) }, text = { Text(t.label) }) }
                    }
                }
            }
            val refresh = items.loadState.refresh
            when {
                refresh is LoadState.Loading && items.itemCount == 0 -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(48.dp)) }
                }
                refresh is LoadState.Error && items.itemCount == 0 -> item(key = "error") {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(refresh.error.message ?: "Couldn't load", style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = items::retry) { Text("Retry") }
                    }
                }
                refresh is LoadState.NotLoading && items.itemCount == 0 -> item(key = "empty") {
                    Text(
                        "Nothing here yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(32.dp),
                    )
                }
                else -> {
                    items(items.itemCount, key = items.itemKey { it.key }) { i ->
                        when (val item = items[i]) {
                            is ProfileItem.PostItem -> PostListRow(actions.current(item.post), actions, Modifier.animateItem())
                            is ProfileItem.CommentItem -> UserCommentRow(
                                item.comment,
                                onClick = { onOpenComment(item.comment.postId, item.comment.id, SharedKeys.profileComment(item.comment.fullname)) },
                                onOpenSubreddit,
                                modifier = Modifier.animateItem(),
                            )
                            null -> Unit
                        }
                    }
                    item(key = "footer") { PagingFooter(items) }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(name: String, profile: UserProfile?, error: String?, onRetry: () -> Unit, nameMorphKey: String? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Box(
            Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .height(88.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.tertiaryContainer),
        ) {
            profile?.bannerUrl?.let {
                AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            }
        }
        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            UserAvatar(profile?.iconUrl, name, size = 80.dp, modifier = Modifier.offset(y = (-28).dp))
            Column(Modifier.padding(top = 8.dp)) {
                Text(
                    "u/$name",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // The tapped "u/name" label flies in to become this.
                    modifier = Modifier.sharedText(nameMorphKey),
                )
                when {
                    profile != null -> Text(
                        "${formatCount(profile.totalKarma)} karma" + profile.accountAge.takeIf(String::isNotBlank)?.let { " · Redditor for $it" }.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    error != null -> TextButton(onClick = onRetry) { Text(error) }
                }
            }
        }
        profile?.let { p ->
            if (p.bio.isNotBlank()) {
                Text(p.bio, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp).offset(y = (-12).dp))
            }
            Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                KarmaStat(formatCount(p.linkKarma), "Post karma")
                KarmaStat(formatCount(p.commentKarma), "Comment karma")
            }
        }
    }
}

@Composable
private fun KarmaStat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMediumEmphasized)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A comment outside its thread: which post it's on, then the comment. Tap opens it in context. */
@Composable
fun UserCommentRow(comment: UserComment, onClick: () -> Unit, onOpenSubreddit: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        // Its thread grows out of this row.
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .containerTransform(SharedKeys.profileComment(comment.fullname), MaterialTheme.shapes.medium),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "r/${comment.subreddit}",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { onOpenSubreddit(comment.subreddit) },
                )
                Text(
                    "· ${comment.ageLabel} · ${formatCount(comment.score)} points",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(comment.postTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Box(Modifier.fillMaxWidth().padding(12.dp)) { RedditMarkdown(comment.body, media = comment.media) }
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
