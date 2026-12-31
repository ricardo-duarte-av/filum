package pt.aguiarvieira.filum.ui.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.Post

@Composable
fun FeedRoute(
    subreddit: String?,
    accountName: String?,
    onOpenPost: (Post) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "feed:${subreddit.orEmpty()}") { FeedViewModel(subreddit, container.posts) }
    val content by vm.content.collectAsStateWithLifecycle()
    FeedScreen(
        subreddit = subreddit,
        content = content,
        sortLabel = vm.sort.label,
        accountName = accountName,
        onOpenPost = onOpenPost,
        onOpenAccount = onOpenAccount,
        onRefresh = vm::refresh,
    )
}
