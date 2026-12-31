package pt.aguiarvieira.filum.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.PostRepository
import pt.aguiarvieira.filum.data.reddit.FeedSort

/** M1: loads the first page. M2 replaces this with Paging 3. */
class FeedViewModel(
    private val subreddit: String?,
    private val repository: PostRepository,
) : ViewModel() {

    private val _content = MutableStateFlow<FeedContent>(FeedContent.Loading)
    val content: StateFlow<FeedContent> = _content.asStateFlow()

    var sort: FeedSort = if (subreddit == null) FeedSort.Best else FeedSort.Hot
        private set

    private var job: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        job?.cancel()
        val previous = _content.value
        _content.value = if (previous is FeedContent.Posts) previous.copy(isRefreshing = true) else FeedContent.Loading
        job = viewModelScope.launch {
            _content.value = runCatching { repository.feedPage(subreddit, sort) }.fold(
                onSuccess = { FeedContent.Posts(it.posts) },
                onFailure = { FeedContent.Error(it.message ?: "Could not load the feed") },
            )
        }
    }
}
