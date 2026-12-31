package pt.aguiarvieira.filum.ui.motion

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.MutableContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.TransformOrigin
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent

/** Material's predictive back easing: quick response, long settle. */
private val PredictiveBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/**
 * How far the shared bounds travel towards the origin while the finger is still down. The rest of
 * the way runs when the gesture commits, on the expressive spatial spring.
 */
private const val GestureSeekFraction = 0.6f

/**
 * Navigation 3 doesn't seek the pop transition during a back gesture: it *defers* it and applies a
 * [MutableContentTransform] driven by the gesture. Shared elements only follow that gesture when
 * the transform sets [MutableContentTransform.sharedElementProgress] and the elements opt in with
 * DeferredTransitionBehavior.SeekToTarget (see containerTransform / sharedMedia).
 *
 * The screen itself also shrinks a little towards the swipe edge. That's what you see when there's no
 * matching element to morph into (say the card scrolled away); when there is one, the element
 * detaches from the screen and morphs back towards its card instead.
 */
private fun containerBackGesture(backEvent: () -> NavigationEvent, fadeOutScreen: Boolean): MutableContentTransform =
    MutableContentTransform {
        val progress = { PredictiveBackEasing.transform(backEvent().progress) }
        sharedElementProgress { progress() * GestureSeekFraction }
        initialContentTransform {
            val p = progress()
            scale = 1f - 0.1f * p
            transformOrigin = TransformOrigin(if (backEvent().swipeEdge == NavigationEvent.EDGE_RIGHT) 0.1f else 0.9f, 0.5f)
            if (fadeOutScreen) alpha = 1f - p
        }
    }

/**
 * Per-destination transition metadata for destinations reached through a container transform.
 *
 * The default (app-wide) navigation motion is Material's horizontal shared axis, with the
 * system-matching predictive back gesture (see FilumNavHost). Destinations that open *from* a
 * container (post card -> post, thumbnail -> viewer) turn off the screen-level motion, so only the
 * container transform animates. Keeping the outgoing screen until the transition finishes leaves the
 * feed visible underneath while the card grows. Pop runs the same shared bounds in reverse; the back
 * gesture previews it (see [containerBackGesture]).
 */
object ContainerTransformDestination {
    val metadata: Map<String, Any> =
        NavDisplay.transitionSpec {
            (EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished)
        } + NavDisplay.popTransitionSpec {
            (EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished)
                .apply { targetContentZIndex = -1f }
        } + NavDisplay.predictivePopTransformSpec { backEvent ->
            containerBackGesture(backEvent, fadeOutScreen = false)
        }
}

/**
 * The media viewer: the backdrop fades while the tapped preview morphs into the full-size media
 * (shared element). Popping reverses it over the screen underneath, which stays put; during the
 * back gesture the backdrop fades with the finger while the media heads back to its thumbnail.
 */
object MediaViewerDestination {
    val metadata: Map<String, Any> =
        NavDisplay.transitionSpec {
            (fadeIn(tween(220)) togetherWith ExitTransition.KeepUntilTransitionsFinished)
        } + NavDisplay.popTransitionSpec {
            (EnterTransition.None togetherWith fadeOut(tween(200)))
                .apply { targetContentZIndex = -1f }
        } + NavDisplay.predictivePopTransformSpec { backEvent ->
            containerBackGesture(backEvent, fadeOutScreen = true)
        }
}
