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
import pt.aguiarvieira.filum.sample.SamplePosts
import pt.aguiarvieira.filum.ui.feed.FeedScreen
import pt.aguiarvieira.filum.ui.motion.ContainerTransformDestination
import pt.aguiarvieira.filum.ui.motion.Destination
import pt.aguiarvieira.filum.ui.motion.LocalSharedTransitionScope
import pt.aguiarvieira.filum.ui.post.PostDetailScreen

@Composable
fun FilumNavHost() {
    val backStack = rememberNavBackStack(FeedRoute())
    val density = LocalDensity.current
    val scrim = HorizontalSharedAxisNavigationTransitions.scrimColor

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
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
                    entry<FeedRoute> { route ->
                        Destination {
                            FeedScreen(
                                subreddit = route.subreddit,
                                posts = SamplePosts.all,
                                onOpenPost = { post -> backStack.add(PostRoute(post.id)) },
                            )
                        }
                    }
                    entry<PostRoute>(metadata = ContainerTransformDestination.metadata) { route ->
                        Destination {
                            PostDetailScreen(
                                post = SamplePosts.byId(route.postId),
                                onBack = { backStack.removeLastOrNull() },
                            )
                        }
                    }
                },
            )
        }
    }
}
