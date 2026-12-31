package pt.aguiarvieira.filum.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.ui.account.AccountRoute
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.feed.FeedRoute
import pt.aguiarvieira.filum.ui.media.MediaViewerRoute
import pt.aguiarvieira.filum.ui.motion.MediaViewerDestination
import pt.aguiarvieira.filum.ui.markdown.LocalRedditLinkHandler
import pt.aguiarvieira.filum.ui.markdown.RedditLink
import pt.aguiarvieira.filum.ui.markdown.openInCustomTab
import pt.aguiarvieira.filum.ui.motion.ContainerTransformDestination
import pt.aguiarvieira.filum.ui.motion.Destination
import pt.aguiarvieira.filum.ui.motion.LocalSharedTransitionScope
import pt.aguiarvieira.filum.ui.post.PostRoute
import pt.aguiarvieira.filum.ui.setup.ClientSetupRoute

@Composable
fun FilumNavHost(accountName: String?) {
    val backStack = rememberNavBackStack(FeedKey())
    val density = LocalDensity.current
    val context = LocalContext.current
    val scrim = HorizontalSharedAxisNavigationTransitions.scrimColor
    val pop: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }
    // Keys must be unique in the back stack: re-opening something already open brings it to the top
    // (or pops back to it when it's the root).
    val navigate: (NavKey) -> Unit = { key ->
        when (val index = backStack.indexOf(key)) {
            -1 -> backStack.add(key)
            0 -> while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
            backStack.lastIndex -> Unit
            else -> {
                backStack.removeAt(index)
                backStack.add(key)
            }
        }
    }
    val openSubreddit: (String) -> Unit = { name -> navigate(FeedKey(name)) }
    val replaceRoot: (NavKey) -> Unit = { key ->
        backStack.removeAll { it == key }
        if (backStack.isEmpty()) backStack.add(key) else backStack[0] = key
    }

    val linkHandler: (RedditLink) -> Unit = { link ->
        when (link) {
            is RedditLink.Subreddit -> openSubreddit(link.name)
            is RedditLink.Post -> navigate(PostKey(link.postId, link.commentId))
            is RedditLink.User -> openInCustomTab(context, "https://www.reddit.com/user/${link.name}")
            is RedditLink.External -> openInCustomTab(context, link.url)
        }
    }

    val openMedia: (Post, String) -> Unit = { post, origin ->
        when (val first = post.mediaItems.firstOrNull()) {
            null -> navigate(PostKey(post.id))
            // Links (articles, YouTube, other reddit posts) skip the viewer.
            is MediaItem.External -> linkHandler(RedditLink.parse(first.url))
            else -> navigate(MediaKey(post.id, 0, origin))
        }
    }

    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
            LocalRedditLinkHandler provides linkHandler,
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = pop,
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                sharedTransitionScope = this,
                // Material 3 horizontal shared axis, matching the system's cross-activity motion.
                transitionSpec = { HorizontalSharedAxisNavigationTransitions.forwardTransform() },
                popTransitionSpec = { HorizontalSharedAxisNavigationTransitions.backwardTransform() },
                // Gesture phase of predictive back: scale + edge pivot + scrim, as the system does.
                predictivePopTransformSpec = { backEvent ->
                    HorizontalSharedAxisNavigationTransitions.predictiveBackTransform(
                        backEvent = backEvent,
                        density = density,
                        scrimColor = scrim,
                    )
                },
                entryProvider = entryProvider {
                    entry<FeedKey> { key ->
                        val isRoot = backStack.firstOrNull() == key
                        Destination {
                            FeedRoute(
                                feed = FeedTarget.of(key.subreddit),
                                accountName = accountName,
                                onOpenPost = { post -> navigate(PostKey(post.id)) },
                                onOpenMedia = { post -> openMedia(post, "feed") },
                                onOpenSubreddit = openSubreddit,
                                onOpenAccount = if (isRoot) ({ navigate(AccountKey) }) else null,
                                onSelectFeed = if (isRoot) {
                                    { target ->
                                        when (target) {
                                            // Home / Popular / All are top-level: swap the root feed.
                                            is FeedTarget.Subreddit -> openSubreddit(target.name)
                                            else -> replaceRoot(FeedKey(target.subreddit))
                                        }
                                    }
                                } else {
                                    null
                                },
                                onBack = if (isRoot) null else pop,
                            )
                        }
                    }
                    entry<PostKey>(
                        // Posts opened from a card morph out of it; focused threads use shared axis.
                        metadata = { key: PostKey -> if (key.focusCommentId == null) ContainerTransformDestination.metadata else emptyMap() },
                    ) { key ->
                        Destination {
                            PostRoute(
                                postId = key.postId,
                                focusCommentId = key.focusCommentId,
                                onBack = pop,
                                onOpenSubreddit = openSubreddit,
                                onOpenThread = { postId, commentId -> navigate(PostKey(postId, commentId)) },
                                useContainerTransform = key.focusCommentId == null,
                                onOpenMedia = { post -> openMedia(post, "detail") },
                            )
                        }
                    }
                    entry<MediaKey>(metadata = MediaViewerDestination.metadata) { key ->
                        Destination {
                            MediaViewerRoute(postId = key.postId, index = key.index, origin = key.origin, onBack = pop)
                        }
                    }
                    entry<AccountKey> {
                        Destination {
                            AccountRoute(onBack = pop, onChangeClient = { navigate(ClientSetupKey) })
                        }
                    }
                    entry<ClientSetupKey> {
                        Destination { ClientSetupRoute(onDone = pop, onBack = pop) }
                    }
                },
            )
        }
    }
}
