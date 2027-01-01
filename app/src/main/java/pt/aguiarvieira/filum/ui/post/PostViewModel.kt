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
import pt.aguiarvieira.filum.data.ContentEvent
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.data.Messenger
import pt.aguiarvieira.filum.data.PostRepository
import pt.aguiarvieira.filum.data.reddit.CommentSort
import pt.aguiarvieira.filum.data.rowKey
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.model.scoreWith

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
    /** Comment whose inline action bar is open. */
    val selectedCommentId: String? = null,
    /** The post was deleted from here: the screen closes. */
    val deleted: Boolean = false,
)

class PostViewModel(
    private val postId: String,
    private val focusCommentId: String?,
    private val repository: PostRepository,
    private val interactions: InteractionRepository,
    private val messenger: Messenger,
) : ViewModel() {

    private val _state = MutableStateFlow(
        PostUiState(post = repository.cached(postId), focusCommentId = focusCommentId),
    )
    val state: StateFlow<PostUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { interactions.events.collect(::onEvent) }
    }

    private fun onEvent(event: ContentEvent) {
        when (event) {
            is ContentEvent.CommentAdded -> if (event.postId == postId) {
                _state.update { s ->
                    val post = s.post ?: return@update s
                    val tree = CommentTree.insertReply(s.tree.orEmpty(), post.fullname, event.parentFullname, event.comment)
                        ?: return@update s
                    val parentId = event.parentFullname.removePrefix("t1_")
                    val collapsed = s.collapsed - parentId
                    s.copy(
                        post = post.copy(commentCount = post.commentCount + 1),
                        tree = tree,
                        collapsed = collapsed,
                        rows = CommentTree.flatten(tree, collapsed),
                    )
                }
            }
            is ContentEvent.CommentEdited -> updateComment(event.comment.fullname) {
                it.copy(body = event.comment.body, media = event.comment.media, isEdited = true)
            }
            is ContentEvent.CommentDeleted -> updateComment(event.fullname) {
                it.copy(author = "[deleted]", body = "[deleted]", media = emptyMap(), vote = Vote.None)
            }
            is ContentEvent.PostEdited -> if (event.post.id == postId) _state.update { it.copy(post = event.post) }
            is ContentEvent.PostDeleted -> if (event.postId == postId) _state.update { it.copy(deleted = true) }
        }
    }

    private fun updateComment(fullname: String, transform: (CommentNode.Item) -> CommentNode.Item) {
        _state.update { s ->
            val tree = CommentTree.updateItem(s.tree ?: return@update s, fullname, transform)
            s.copy(tree = tree, rows = CommentTree.flatten(tree, s.collapsed))
        }
    }

    fun selectComment(commentId: String?) {
        _state.update { it.copy(selectedCommentId = if (it.selectedCommentId == commentId) null else commentId) }
    }

    /** Optimistic: the tree changes at once and goes back if Reddit refuses. */
    fun voteComment(comment: CommentNode.Item, vote: Vote) {
        updateComment(comment.fullname) { it.copy(vote = vote, score = scoreWith(it.score, it.vote, vote)) }
        viewModelScope.launch {
            runCatching { interactions.voteComment(comment.fullname, vote) }.onFailure { e ->
                updateComment(comment.fullname) { it.copy(vote = comment.vote, score = comment.score) }
                messenger.error(e)
            }
        }
    }

    fun saveComment(comment: CommentNode.Item, saved: Boolean) {
        updateComment(comment.fullname) { it.copy(isSaved = saved) }
        viewModelScope.launch {
            runCatching { interactions.setCommentSaved(comment.fullname, saved) }
                .onSuccess { messenger.show(if (saved) "Comment saved" else "Removed from saved") }
                .onFailure { e ->
                    updateComment(comment.fullname) { it.copy(isSaved = comment.isSaved) }
                    messenger.error(e)
                }
        }
    }

    /** A moderator action: shows [change] at once, calls Reddit, and rolls back if it refuses. */
    fun moderateComment(
        comment: CommentNode.Item,
        done: String?,
        change: (CommentNode.Item) -> CommentNode.Item,
        call: suspend () -> Unit,
    ) {
        updateComment(comment.fullname, change)
        viewModelScope.launch {
            runCatching { interactions.moderateComment(call) }
                .onSuccess { done?.let { messenger.show(it) } }
                .onFailure { e ->
                    updateComment(comment.fullname) {
                        it.copy(mod = comment.mod, isLocked = comment.isLocked, distinguished = comment.distinguished, isStickied = comment.isStickied)
                    }
                    messenger.error(e)
                }
        }
    }

    fun deleteComment(comment: CommentNode.Item) {
        interactions.launchReporting {
            interactions.deleteComment(comment.fullname)
            messenger.show("Comment deleted")
        }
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
