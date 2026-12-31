package pt.aguiarvieira.filum.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.ui.account.AccountRoute
import pt.aguiarvieira.filum.ui.feed.FeedRoute
import pt.aguiarvieira.filum.ui.motion.ContainerTransformDestination
import pt.aguiarvieira.filum.ui.motion.Destination
import pt.aguiarvieira.filum.ui.motion.LocalSharedTransitionScope
import pt.aguiarvieira.filum.ui.post.PostRoute
import pt.aguiarvieira.filum.ui.setup.ClientSetupRoute

@Composable
fun FilumNavHost(accountName: String?) {
    val backStack = rememberNavBackStack(FeedKey())
    val density = LocalDensity.current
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

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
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
                    entry<PostKey>(metadata = ContainerTransformDestination.metadata) { key ->
                        Destination { PostRoute(postId = key.postId, onBack = pop, onOpenSubreddit = openSubreddit) }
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
