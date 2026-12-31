package pt.aguiarvieira.filum.ui.compose

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.DraftStore
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.data.LoginRequiredException
import pt.aguiarvieira.filum.navigation.ComposeKey
import pt.aguiarvieira.filum.navigation.ComposeMode

data class ComposerUiState(
    val sending: Boolean = false,
    val error: String? = null,
    val needsLogin: Boolean = false,
    val done: Boolean = false,
)

class ComposerViewModel(
    private val key: ComposeKey,
    private val interactions: InteractionRepository,
    private val drafts: DraftStore,
) : ViewModel() {

    val text = TextFieldState(drafts[key.draftKey].orEmpty())

    private val _state = MutableStateFlow(ComposerUiState())
    val state: StateFlow<ComposerUiState> = _state.asStateFlow()

    init {
        // Every keystroke lands in the draft store: backing out never loses text.
        viewModelScope.launch {
            snapshotFlow { text.text.toString() }.collect { drafts[key.draftKey] = it }
        }
    }

    fun send() {
        val markdown = text.text.toString().trimEnd()
        if (markdown.isBlank() || _state.value.sending) return
        _state.update { it.copy(sending = true, error = null, needsLogin = false) }
        viewModelScope.launch {
            runCatching {
                when (key.mode) {
                    ComposeMode.Reply -> interactions.reply(key.postId, key.targetFullname, markdown)
                    ComposeMode.EditComment -> interactions.editComment(key.targetFullname, markdown)
                    ComposeMode.EditPost -> interactions.editPost(key.targetFullname, markdown)
                }
            }.onSuccess {
                drafts.clear(key.draftKey)
                _state.update { it.copy(sending = false, done = true) }
            }.onFailure { e ->
                _state.update {
                    it.copy(sending = false, error = e.message ?: "Couldn't send", needsLogin = e is LoginRequiredException)
                }
            }
        }
    }
}
