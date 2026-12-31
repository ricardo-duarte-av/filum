package pt.aguiarvieira.filum.ui.post

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.CommentRow
import pt.aguiarvieira.filum.data.CommentTree
import pt.aguiarvieira.filum.data.PostRepository
import pt.aguiarvieira.filum.data.reddit.CommentSort
import pt.aguiarvieira.filum.data.rowKey
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post

@Immutable
data class PostUiState(
    val post: Post?,
    val tree: List<CommentNode>? = null,
    val rows: List<CommentRow>? = null,
    val sort: CommentSort? = null,
    val collapsed: Set<String> = emptySet(),
    /** Row keys of "more" nodes being expanded. */
    val loadingMore: Set<String> = emptySet(),
    val error: String? = null,
    val focusCommentId: String? = null,
)

class PostViewModel(
    private val postId: String,
    private val focusCommentId: String?,
    private val repository: PostRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(
        PostUiState(post = repository.cached(postId), focusCommentId = focusCommentId),
    )
    val state: StateFlow<PostUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load(sort: CommentSort? = _state.value.sort) {
        loadJob?.cancel()
        _state.update { it.copy(error = null, sort = sort, tree = if (sort != it.sort) null else it.tree, rows = if (sort != it.sort) null else it.rows) }
        loadJob = viewModelScope.launch {
            runCatching { repository.postWithComments(postId, sort, focusCommentId) }
                .onSuccess { result ->
                    _state.update {
                        val effectiveSort = sort ?: CommentSort.fromParam(result.post.suggestedCommentSort) ?: CommentSort.Confidence
                        it.copy(
                            post = result.post,
                            tree = result.comments,
                            rows = CommentTree.flatten(result.comments, it.collapsed),
                            sort = effectiveSort,
                            loadingMore = emptySet(),
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not load comments") } }
        }
    }

    fun setSort(sort: CommentSort) {
        if (sort != _state.value.sort) load(sort)
    }

    fun toggleCollapse(commentId: String) {
        _state.update {
            val collapsed = if (commentId in it.collapsed) it.collapsed - commentId else it.collapsed + commentId
            it.copy(collapsed = collapsed, rows = it.tree?.let { tree -> CommentTree.flatten(tree, collapsed) })
        }
    }

    fun loadMore(more: CommentNode.More) {
        val post = _state.value.post ?: return
        val key = rowKey(more)
        if (key in _state.value.loadingMore) return
        _state.update { it.copy(loadingMore = it.loadingMore + key) }
        viewModelScope.launch {
            runCatching { repository.loadMore(post.fullname, more, _state.value.sort) }
                .onSuccess { replacement ->
                    _state.update {
                        val tree = CommentTree.replaceMore(it.tree.orEmpty(), more, replacement)
                        it.copy(
                            tree = tree,
                            rows = CommentTree.flatten(tree, it.collapsed),
                            loadingMore = it.loadingMore - key,
                        )
                    }
                }
                .onFailure { _state.update { it.copy(loadingMore = it.loadingMore - key) } }
        }
    }
}
