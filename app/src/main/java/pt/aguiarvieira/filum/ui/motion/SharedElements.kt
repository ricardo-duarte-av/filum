package pt.aguiarvieira.filum.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.DeferredTransitionBehavior
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/** The app-wide [SharedTransitionScope] (null in previews / screenshot tests). */
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The [AnimatedVisibilityScope] of the current navigation destination (null outside NavDisplay). */
val LocalDestinationScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Wraps a NavDisplay entry so its content can take part in shared element transitions. */
@Composable
fun Destination(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDestinationScope provides LocalNavAnimatedContentScope.current,
        content = content,
    )
}

/** Stable keys for shared elements that cross destinations. */
object SharedKeys {
    fun postContainer(postId: String) = "post-container-$postId"
    /** [origin] tells apart the same post's media in a feed and in its detail screen. */
    fun postMedia(postId: String, origin: String) = "post-media-$origin-$postId"
    /** Buttons that grow into the screen they open. */
    const val SUBMIT_FAB = "fab-submit"
    const val MESSAGE_FAB = "fab-message"
    fun replyFab(postId: String) = "fab-reply-$postId"
    fun searchButton(scope: String?) = "search-button-${scope.orEmpty()}"
    fun comment(commentId: String) = "comment-$commentId"
    fun profileComment(fullname: String) = "profile-comment-$fullname"
    fun inboxMessage(fullname: String) = "inbox-$fullname"
    /** The "r/name" and "u/name" labels on a post, which fly into the feed / profile they open. */
    fun subredditLabel(postId: String) = "subreddit-label-$postId"
    fun authorLabel(postId: String) = "author-label-$postId"
}

/**
 * Feed layouts morphing into one another (List / Card / Gallery) and placeholders morphing into the
 * posts that replace them. Items are matched by their position ("slot") in the feed, inside the
 * AnimatedContent that swaps layouts; [prefix] keeps two feeds' slots apart during navigation.
 */
class LayoutMorph(val scope: AnimatedVisibilityScope, val prefix: String)

val LocalLayoutMorph = staticCompositionLocalOf<LayoutMorph?> { null }

@Composable
fun Modifier.layoutMorph(slot: Int, shape: Shape): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val morph = LocalLayoutMorph.current ?: return this
    val motion = MaterialTheme.motionScheme
    val boundsSpec = motion.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@layoutMorph.sharedBounds(
            sharedContentState = rememberSharedContentState("${morph.prefix}-slot-$slot"),
            animatedVisibilityScope = morph.scope,
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
            boundsTransform = BoundsTransform { _, _ -> boundsSpec },
            // Each side keeps its own layout and is scaled into the moving bounds while they cross-fade;
            // re-measuring a gallery tile at list-row sizes (or the reverse) breaks its content.
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                androidx.compose.ui.layout.ContentScale.FillBounds,
                androidx.compose.ui.Alignment.Center,
            ),
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/** Text that flies to (and scales into) matching text on the next screen; no-op when [key] is null. */
@Composable
fun Modifier.sharedText(key: String?): Modifier {
    if (key == null) return this
    val shared = LocalSharedTransitionScope.current ?: return this
    val destination = LocalDestinationScope.current ?: return this
    val boundsSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@sharedText.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = destination,
            boundsTransform = BoundsTransform { _, _ -> boundsSpec },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(androidx.compose.ui.layout.ContentScale.Fit, androidx.compose.ui.Alignment.CenterStart),
        )
    }
}

/** The destination side of a button -> screen container transform; no-op when [key] is null. */
@Composable
fun Modifier.morphTarget(key: String?): Modifier =
    if (key == null) this else containerTransform(key, androidx.compose.ui.graphics.RectangleShape)

/**
 * Material container transform: the element's bounds morph into the matching element on the next
 * destination using the theme's expressive *spatial* spring, while content cross-fades with the
 * *effects* spring. During a predictive back gesture it seeks back towards its origin with the finger
 * (SeekToTarget + the destination's predictivePopTransformSpec).
 *
 * No-op when there is no shared transition (previews, screenshots).
 */
@Composable
fun Modifier.containerTransform(key: Any, shape: Shape): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val destination = LocalDestinationScope.current ?: return this
    val motion = MaterialTheme.motionScheme
    val boundsSpec = motion.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@containerTransform.sharedBounds(
            // Follow the predictive back gesture back towards the origin (see NavTransitions).
            sharedContentState = rememberSharedContentState(key, SharedContentConfig(DeferredTransitionBehavior.SeekToTarget)),
            animatedVisibilityScope = destination,
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.defaultEffectsSpec()),
            boundsTransform = BoundsTransform { _, _ -> boundsSpec },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/** Shared element (same content on both sides, e.g. a media thumbnail growing into a viewer). */
@Composable
fun Modifier.sharedMedia(key: Any): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val destination = LocalDestinationScope.current ?: return this
    val boundsSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@sharedMedia.sharedElement(
            sharedContentState = rememberSharedContentState(key, SharedContentConfig(DeferredTransitionBehavior.SeekToTarget)),
            animatedVisibilityScope = destination,
            boundsTransform = BoundsTransform { _, _ -> boundsSpec },
        )
    }
}
