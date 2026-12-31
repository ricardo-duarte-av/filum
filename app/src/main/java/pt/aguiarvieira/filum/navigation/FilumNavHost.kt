package pt.aguiarvieira.filum.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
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
                        Destination {
                            FeedRoute(
                                subreddit = key.subreddit,
                                accountName = accountName,
                                onOpenPost = { post -> backStack.add(PostKey(post.id)) },
                                onOpenAccount = { backStack.add(AccountKey) },
                            )
                        }
                    }
                    entry<PostKey>(metadata = ContainerTransformDestination.metadata) { key ->
                        Destination { PostRoute(postId = key.postId, onBack = pop) }
                    }
                    entry<AccountKey> {
                        Destination {
                            AccountRoute(onBack = pop, onChangeClient = { backStack.add(ClientSetupKey) })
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
