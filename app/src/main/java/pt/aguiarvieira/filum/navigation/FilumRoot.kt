package pt.aguiarvieira.filum.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.ui.setup.ClientSetupRoute

private enum class RootState { Loading, NeedsClient, Ready }

/** First run: ask for the user's Reddit API client. Afterwards: the app. */
@Composable
fun FilumRoot() {
    val auth = LocalAppContainer.current.auth
    val state by auth.state.collectAsStateWithLifecycle(initialValue = null)
    val root = when {
        state == null -> RootState.Loading
        state?.client == null -> RootState.NeedsClient
        else -> RootState.Ready
    }
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = root,
        label = "root",
        transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
    ) { current ->
        when (current) {
            RootState.Loading -> Unit
            RootState.NeedsClient -> ClientSetupRoute()
            // Keyed by account: logging in/out starts a fresh back stack, so feeds (and their
            // ViewModels/pagers) are reloaded with the new token instead of serving stale pages.
            RootState.Ready -> key(state?.username) { FilumNavHost(accountName = state?.username) }
        }
    }
}
