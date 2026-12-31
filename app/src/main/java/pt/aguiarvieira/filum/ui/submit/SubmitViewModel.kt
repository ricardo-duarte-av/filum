package pt.aguiarvieira.filum.ui.submit

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.DraftStore
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.data.LoginRequiredException
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.SubmitKind
import pt.aguiarvieira.filum.data.reddit.dto.FlairDto
import pt.aguiarvieira.filum.model.FeedTarget

data class SubmitUiState(
    val kind: SubmitKind = SubmitKind.Self,
    val flairs: List<FlairDto> = emptyList(),
    val flairsLoading: Boolean = false,
    val flair: FlairDto? = null,
    val nsfw: Boolean = false,
    val spoiler: Boolean = false,
    val sendReplies: Boolean = true,
    val sending: Boolean = false,
    val error: String? = null,
    val needsLogin: Boolean = false,
    /** Set once Reddit accepted the post. */
    val createdPostId: String? = null,
    /** Picked image (content:// URI) for image posts. */
    val imageUri: String? = null,
    /** Image posts don't return an id: the post appears on the profile. */
    val postedImage: Boolean = false,
)

@OptIn(FlowPreview::class)
class SubmitViewModel(
    initialSubreddit: String?,
    private val api: RedditApi,
    private val interactions: InteractionRepository,
    private val drafts: DraftStore,
    private val resolver: android.content.ContentResolver? = null,
) : ViewModel() {

    val subreddit = TextFieldState(initialSubreddit ?: drafts[DRAFT_SUB].orEmpty())
    val title = TextFieldState(drafts[DRAFT_TITLE].orEmpty())
    val body = TextFieldState(drafts[DRAFT_BODY].orEmpty())
    val url = TextFieldState(drafts[DRAFT_URL].orEmpty())

    private val _state = MutableStateFlow(SubmitUiState())
    val state: StateFlow<SubmitUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { snapshotFlow { subreddit.text.toString() }.collect { drafts[DRAFT_SUB] = it } }
        viewModelScope.launch { snapshotFlow { title.text.toString() }.collect { drafts[DRAFT_TITLE] = it } }
        viewModelScope.launch { snapshotFlow { body.text.toString() }.collect { drafts[DRAFT_BODY] = it } }
        viewModelScope.launch { snapshotFlow { url.text.toString() }.collect { drafts[DRAFT_URL] = it } }
        // Post flairs follow the subreddit being typed.
        viewModelScope.launch {
            snapshotFlow { subreddit.text.toString() }
                .map { FeedTarget.parseSubredditInput(it) }
                .distinctUntilChanged()
                .debounce(600)
                .collectLatest { name ->
                    _state.update { it.copy(flairs = emptyList(), flair = null, flairsLoading = name != null) }
                    if (name == null) return@collectLatest
                    val flairs = runCatching { api.linkFlairs(name) }.getOrDefault(emptyList())
                    _state.update { it.copy(flairs = flairs, flairsLoading = false) }
                }
        }
    }

    fun setKind(kind: SubmitKind) = _state.update { it.copy(kind = kind) }
    fun setImage(uri: String?) = _state.update { it.copy(imageUri = uri, error = null) }
    fun setFlair(flair: FlairDto?) = _state.update { it.copy(flair = flair) }
    fun setNsfw(on: Boolean) = _state.update { it.copy(nsfw = on) }
    fun setSpoiler(on: Boolean) = _state.update { it.copy(spoiler = on) }
    fun setSendReplies(on: Boolean) = _state.update { it.copy(sendReplies = on) }

    /** Why the post can't be sent yet, or null when it can. */
    fun validation(): String? {
        val s = _state.value
        return when {
            FeedTarget.parseSubredditInput(subreddit.text.toString()) == null -> "Choose a subreddit"
            title.text.isBlank() -> "Add a title"
            title.text.length > TITLE_MAX -> "Titles are at most $TITLE_MAX characters"
            s.kind == SubmitKind.Link && !url.text.toString().trim().let { it.startsWith("http://") || it.startsWith("https://") } ->
                "Add a link starting with https://"
            s.kind == SubmitKind.Image && s.imageUri == null -> "Pick an image"
            else -> null
        }
    }

    fun send() {
        if (_state.value.sending) return
        validation()?.let { message ->
            _state.update { it.copy(error = message) }
            return
        }
        val s = _state.value
        val name = FeedTarget.parseSubredditInput(subreddit.text.toString()) ?: return
        _state.update { it.copy(sending = true, error = null, needsLogin = false) }
        if (s.kind == SubmitKind.Image) {
            sendImage(name, s)
            return
        }
        viewModelScope.launch {
            runCatching {
                interactions.submit(
                    subreddit = name,
                    kind = s.kind,
                    title = title.text.toString().trim(),
                    body = body.text.toString().trimEnd().takeIf { s.kind == SubmitKind.Self },
                    url = url.text.toString().trim().takeIf { s.kind == SubmitKind.Link },
                    flairId = s.flair?.id,
                    flairText = s.flair?.takeIf { it.textEditable }?.text,
                    nsfw = s.nsfw,
                    spoiler = s.spoiler,
                    sendReplies = s.sendReplies,
                )
            }.onSuccess { created ->
                listOf(DRAFT_SUB, DRAFT_TITLE, DRAFT_BODY, DRAFT_URL).forEach(drafts::clear)
                _state.update { it.copy(sending = false, createdPostId = created.id) }
            }.onFailure { e ->
                _state.update {
                    it.copy(sending = false, error = e.message ?: "Couldn't post", needsLogin = e is LoginRequiredException)
                }
            }
        }
    }

    private fun sendImage(subreddit: String, s: SubmitUiState) {
        val uri = android.net.Uri.parse(s.imageUri ?: return)
        val contentResolver = resolver ?: return
        viewModelScope.launch {
            runCatching {
                val (bytes, mime) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val mime = contentResolver.getType(uri) ?: "image/jpeg"
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Couldn't read the image")
                    bytes to mime
                }
                require(bytes.size <= MAX_IMAGE_BYTES) { "Images must be under 20 MB" }
                val extension = mime.substringAfter('/').replace("jpeg", "jpg").take(4)
                interactions.submitImage(
                    subreddit = subreddit,
                    title = title.text.toString().trim(),
                    image = bytes,
                    fileName = "filum.$extension",
                    mimeType = mime,
                    flairId = s.flair?.id,
                    flairText = s.flair?.takeIf { it.textEditable }?.text,
                    nsfw = s.nsfw,
                    spoiler = s.spoiler,
                    sendReplies = s.sendReplies,
                )
            }.onSuccess {
                listOf(DRAFT_SUB, DRAFT_TITLE, DRAFT_BODY, DRAFT_URL).forEach(drafts::clear)
                _state.update { it.copy(sending = false, postedImage = true) }
            }.onFailure { e ->
                _state.update {
                    it.copy(sending = false, error = e.message ?: "Couldn't post", needsLogin = e is LoginRequiredException)
                }
            }
        }
    }

    companion object {
        const val TITLE_MAX = 300
        private const val MAX_IMAGE_BYTES = 20 * 1024 * 1024
        private const val DRAFT_SUB = "submit:subreddit"
        private const val DRAFT_TITLE = "submit:title"
        private const val DRAFT_BODY = "submit:body"
        private const val DRAFT_URL = "submit:url"
    }
}
