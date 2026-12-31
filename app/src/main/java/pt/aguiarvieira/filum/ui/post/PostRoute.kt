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
import pt.aguiarvieira.filum.model.CommentNode

@Composable
fun PostRoute(
    postId: String,
    focusCommentId: String?,
    onBack: () -> Unit,
    onOpenSubreddit: (String) -> Unit,
    onOpenThread: (postId: String, commentId: String?) -> Unit,
    useContainerTransform: Boolean,
    onOpenMedia: (pt.aguiarvieira.filum.model.Post) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "post:$postId:${focusCommentId.orEmpty()}") {
        PostViewModel(postId, focusCommentId, container.posts)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val post = state.post
    if (post == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (state.error != null) {
                androidx.compose.material3.Text(state.error.orEmpty())
            } else {
                LoadingIndicator(Modifier.size(64.dp))
            }
        }
        return
    }
    PostDetailScreen(
        post = post,
        rows = state.rows,
        sort = state.sort,
        loadingMore = state.loadingMore,
        error = state.error,
        isFocusedThread = focusCommentId != null,
        useContainerTransform = useContainerTransform,
        onBack = onBack,
        onRetry = { vm.load() },
        onSortChange = vm::setSort,
        onToggleCollapse = vm::toggleCollapse,
        onLoadMore = vm::loadMore,
        onContinueThread = { more: CommentNode.More ->
            // Reddit's "continue this thread" points at the parent comment.
            onOpenThread(postId, more.parentFullname.removePrefix("t1_"))
        },
        onViewAllComments = { onOpenThread(postId, null) },
        onOpenSubreddit = onOpenSubreddit,
        onOpenMedia = onOpenMedia,
    )
}
