package pt.aguiarvieira.filum.ui.post

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.aguiarvieira.filum.di.LocalAppContainer

@Composable
fun PostRoute(postId: String, onBack: () -> Unit, onOpenSubreddit: (String) -> Unit = {}) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "post:$postId") { PostViewModel(postId, container.posts) }
    val state by vm.state.collectAsStateWithLifecycle()
    val post = state.post
    if (post == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }
    } else {
        PostDetailScreen(
            post = post,
            comments = state.comments,
            error = state.error,
            onRetry = vm::load,
            onBack = onBack,
            onOpenSubreddit = onOpenSubreddit,
        )
    }
}
