package pt.aguiarvieira.filum.ui.motion

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.navigation3.ui.NavDisplay

/**
 * Per-destination transition metadata for destinations reached through a container transform.
 *
 * The default (app-wide) navigation motion is Material's horizontal shared axis, with the
 * system-matching predictive back gesture (see FilumNavHost). Destinations that open *from* a
 * container (post card -> post, thumbnail -> viewer) disable the screen-level motion, so only the
 * container transform animates. Keeping the outgoing screen until the transition finishes leaves the
 * feed visible underneath while the card grows. On pop and predictive back the same shared bounds
 * run in reverse, scrubbed by the back gesture.
 */
object ContainerTransformDestination {
    val metadata: Map<String, Any> =
        NavDisplay.transitionSpec {
            (EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished)
        } + NavDisplay.popTransitionSpec {
            (EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished)
                .apply { targetContentZIndex = -1f }
        } + NavDisplay.predictivePopTransitionSpec { _ ->
            (EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished)
                .apply { targetContentZIndex = -1f }
        }
}
