package pt.aguiarvieira.filum.ui.compose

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.navigation.ComposeKey
import pt.aguiarvieira.filum.navigation.ComposeMode
import pt.aguiarvieira.filum.ui.account.launchRedditLogin
import pt.aguiarvieira.filum.ui.markdown.RedditMarkdown

@Composable
fun ComposerRoute(key: ComposeKey, onDone: () -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "compose:${key.draftKey}") { ComposerViewModel(key, container.interactions, container.drafts) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.done) { if (state.done) onDone() }
    ComposerScreen(
        mode = key.mode,
        contextAuthor = key.contextAuthor,
        contextText = key.contextText,
        text = vm.text,
        sending = state.sending,
        error = state.error,
        onSend = vm::send,
        onBack = onBack,
        onLogin = if (state.needsLogin) ({ scope.launch { launchRedditLogin(context, container.auth) } }) else null,
    )
}

@Composable
fun ComposerScreen(
    mode: ComposeMode,
    contextAuthor: String?,
    contextText: String?,
    text: TextFieldState,
    sending: Boolean,
    error: String?,
    onSend: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onLogin: (() -> Unit)? = null,
) {
    var preview by rememberSaveable { mutableStateOf(false) }
    val canSend = !sending && text.text.isNotBlank()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (mode) {
                            ComposeMode.Reply -> "Reply"
                            ComposeMode.EditComment -> "Edit comment"
                            ComposeMode.EditPost -> "Edit post"
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, contentDescription = "Close (draft is kept)") }
                },
                actions = {
                    Button(
                        onClick = onSend,
                        enabled = canSend,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        if (sending) {
                            LoadingIndicator(Modifier.size(20.dp))
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, Modifier.size(18.dp))
                        }
                        Text(if (mode == ComposeMode.Reply) "  Post" else "  Save")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.imePadding()) {
                Column(Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FormattingBar(text, enabled = !preview && !sending, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(EditorPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (contextText != null) ReplyContext(contextAuthor, contextText)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                WritePreviewSwitch(preview, onPreviewChange = { preview = it })
            }
            MarkdownEditor(
                state = text,
                preview = preview,
                label = if (mode == ComposeMode.Reply) "Your reply" else "Text",
                enabled = !sending,
                minHeight = 240.dp,
            )
            AnimatedVisibility(visible = error != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (onLogin != null) TextButton(onClick = onLogin) { Text("Log in") }
                }
            }
        }
    }
}

/** What you're replying to, collapsed to a few lines until tapped. */
@Composable
private fun ReplyContext(author: String?, text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Surface(
        onClick = { expanded = !expanded },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                author?.let { "Replying to u/$it" } ?: "Replying to",
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.primary,
            )
            if (expanded) {
                RedditMarkdown(text, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
