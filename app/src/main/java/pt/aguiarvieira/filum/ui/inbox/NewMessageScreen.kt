package pt.aguiarvieira.filum.ui.inbox

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.DraftStore
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.ui.compose.FormattingBar
import pt.aguiarvieira.filum.ui.compose.MarkdownEditor
import pt.aguiarvieira.filum.ui.compose.WritePreviewSwitch

data class NewMessageState(val sending: Boolean = false, val error: String? = null, val sent: Boolean = false)

class NewMessageViewModel(
    to: String?,
    subject: String?,
    private val interactions: InteractionRepository,
    private val drafts: DraftStore,
) : ViewModel() {
    private val draftKey = "message:${to.orEmpty().lowercase()}"
    val to = TextFieldState(to.orEmpty())
    val subject = TextFieldState(subject.orEmpty())
    val body = TextFieldState(drafts[draftKey].orEmpty())

    private val _state = MutableStateFlow(NewMessageState())
    val state: StateFlow<NewMessageState> = _state.asStateFlow()

    init {
        viewModelScope.launch { snapshotFlow { body.text.toString() }.collect { drafts[draftKey] = it } }
    }

    fun send() {
        val recipient = to.text.toString().trim().removePrefix("/").removePrefix("u/")
        when {
            recipient.isBlank() -> _state.value = _state.value.copy(error = "Who is it for?")
            subject.text.isBlank() -> _state.value = _state.value.copy(error = "Add a subject")
            body.text.isBlank() -> _state.value = _state.value.copy(error = "Write a message")
            else -> {
                _state.value = NewMessageState(sending = true)
                viewModelScope.launch {
                    runCatching { interactions.sendMessage(recipient, subject.text.toString().trim(), body.text.toString().trimEnd()) }
                        .onSuccess {
                            drafts.clear(draftKey)
                            _state.value = NewMessageState(sent = true)
                        }
                        .onFailure { _state.value = NewMessageState(error = it.message ?: "Couldn't send") }
                }
            }
        }
    }
}

@Composable
fun NewMessageRoute(to: String?, subject: String?, onDone: () -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "message:${to.orEmpty()}") { NewMessageViewModel(to, subject, container.interactions, container.drafts) }
    val state by vm.state.collectAsStateWithLifecycle()
    var preview by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.sent) {
        if (state.sent) {
            container.messenger.show("Message sent")
            onDone()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New message") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, contentDescription = "Close (draft is kept)") } },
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                WritePreviewSwitch(preview, onPreviewChange = { preview = it })
            }
            MarkdownEditor(vm.body, preview = preview, label = "Message", enabled = !state.sending)
            AnimatedVisibility(visible = state.error != null) {
                Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
