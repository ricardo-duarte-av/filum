package pt.aguiarvieira.filum.ui.post

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.PostRepository
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post

data class PostUiState(
    val post: Post?,
    val comments: List<CommentNode>? = null,
    val error: String? = null,
)

class PostViewModel(
    private val postId: String,
    private val repository: PostRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PostUiState(post = repository.cached(postId)))
    val state: StateFlow<PostUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(error = null)
            runCatching { repository.postWithComments(postId) }
                .onSuccess { _state.value = PostUiState(it.post, it.comments) }
                .onFailure { _state.value = _state.value.copy(error = it.message ?: "Could not load comments") }
        }
    }
}
