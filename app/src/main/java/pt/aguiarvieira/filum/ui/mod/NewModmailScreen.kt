package pt.aguiarvieira.filum.ui.mod

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.data.ModRepository
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.ui.compose.FormattingBar
import pt.aguiarvieira.filum.ui.compose.MarkdownEditor
import pt.aguiarvieira.filum.ui.compose.WritePreviewSwitch

data class NewModmailState(
    val subreddit: String? = null,
    val hideAuthor: Boolean = true,
    val sending: Boolean = false,
    val error: String? = null,
    /** Set once sent: the new conversation to open. */
    val createdId: String? = null,
)

class NewModmailViewModel(
    subreddit: String?,
    to: String?,
    private val repo: ModRepository,
    private val interactions: InteractionRepository,
) : ViewModel() {
    val to = TextFieldState(to.orEmpty())
    val subject = TextFieldState()
    val body = TextFieldState()

    private val _state = MutableStateFlow(NewModmailState(subreddit = subreddit))
    val state: StateFlow<NewModmailState> = _state.asStateFlow()

    fun setSubreddit(name: String) = _state.update { it.copy(subreddit = name, error = null) }
    fun setHideAuthor(hide: Boolean) = _state.update { it.copy(hideAuthor = hide) }

    fun send() {
        val s = _state.value
        val recipient = to.text.toString().trim().removePrefix("/").removePrefix("u/")
        val error = when {
            s.subreddit == null -> "Pick the subreddit it comes from"
            recipient.isBlank() -> "Who is it for?"
            subject.text.isBlank() -> "Add a subject"
            body.text.isBlank() -> "Write a message"
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(error = error) }
            return
        }
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            var created: String? = null
            runCatching {
                interactions.moderate {
                    created = repo.newModmail(s.subreddit!!, recipient, subject.text.toString().trim(), body.text.toString().trimEnd(), s.hideAuthor)
                        .conversation.id
                }
            }
                .onSuccess { _state.update { it.copy(sending = false, createdId = created) } }
                .onFailure { e -> _state.update { it.copy(sending = false, error = e.message ?: "Couldn't send") } }
        }
    }
}

/** Starts a modmail conversation with a user, from one of the user's subreddits. */
@Composable
fun NewModmailRoute(
    subreddit: String?,
    to: String?,
    onSent: (conversationId: String) -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val moderated by container.communities.moderatedNames.collectAsStateWithLifecycle()
    val vm = viewModel(key = "new-modmail:${subreddit.orEmpty()}:${to.orEmpty()}") {
        NewModmailViewModel(subreddit ?: moderated.singleOrNull(), to, container.moderation, container.interactions)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var preview by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.createdId) {
        state.createdId?.let {
            container.messenger.show("Message sent")
            onSent(it)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New modmail") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, contentDescription = "Close") } },
                actions = {
                    Button(onClick = vm::send, enabled = !state.sending, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(end = 8.dp)) {
                        if (state.sending) LoadingIndicator(Modifier.size(20.dp)) else Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp))
                        Text("  Send")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.imePadding()) {
                Column(Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FormattingBar(vm.body, enabled = !preview && !state.sending, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            var picking by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(state.subreddit?.let { "From r/$it" } ?: "From which subreddit?", Modifier.weight(1f))
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                    moderated.forEach { name ->
                        DropdownMenuItem(
                            text = { Text("r/$name") },
                            onClick = {
                                picking = false
                                vm.setSubreddit(name)
                            },
                        )
                    }
                }
            }
            OutlinedTextField(
                state = vm.to,
                label = { Text("To") },
                prefix = { Text("u/") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                state = vm.subject,
                label = { Text("Subject") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.hideAuthor,
                    onClick = { vm.setHideAuthor(!state.hideAuthor) },
                    label = { Text(state.subreddit?.let { "Send as r/$it" } ?: "Send as the subreddit") },
                )
                Box(Modifier.weight(1f))
                WritePreviewSwitch(preview, onPreviewChange = { preview = it })
            }
            MarkdownEditor(vm.body, preview = preview, label = "Message", enabled = !state.sending)
            AnimatedVisibility(visible = state.error != null) {
                Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
