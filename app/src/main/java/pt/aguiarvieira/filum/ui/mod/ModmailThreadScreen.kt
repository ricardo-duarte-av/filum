package pt.aguiarvieira.filum.ui.mod

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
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
import pt.aguiarvieira.filum.data.Messenger
import pt.aguiarvieira.filum.data.ModRepository
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.ModmailMessage
import pt.aguiarvieira.filum.model.ModmailThread
import pt.aguiarvieira.filum.ui.markdown.RedditMarkdown

data class ModmailThreadState(
    val thread: ModmailThread? = null,
    val error: String? = null,
    val sending: Boolean = false,
)

class ModmailThreadViewModel(
    private val id: String,
    private val repo: ModRepository,
    private val interactions: InteractionRepository,
    private val messenger: Messenger,
) : ViewModel() {
    private val _state = MutableStateFlow(ModmailThreadState())
    val state: StateFlow<ModmailThreadState> = _state.asStateFlow()

    val reply = TextFieldState()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            runCatching { repo.thread(id) }
                .onSuccess { thread -> _state.update { it.copy(thread = thread) } }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Couldn't load the conversation") } }
        }
    }

    fun send(internal: Boolean, hideAuthor: Boolean) {
        val body = reply.text.toString().trim()
        if (body.isEmpty() || _state.value.sending) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            var updated: ModmailThread? = null
            runCatching { interactions.moderate { updated = repo.reply(id, body, internal, hideAuthor) } }
                .onSuccess {
                    reply.clearText()
                    _state.update { it.copy(sending = false, thread = updated ?: it.thread) }
                    messenger.show(if (internal) "Note added" else "Reply sent")
                }
                .onFailure { e ->
                    _state.update { it.copy(sending = false) }
                    messenger.error(e)
                }
        }
    }

    fun setArchived(archived: Boolean) = change(if (archived) "Archived" else "Moved to In progress") {
        repo.archive(id, archived)
        it.copy(conversation = it.conversation.copy(isArchived = archived))
    }

    fun setHighlighted(highlighted: Boolean) = change(null) {
        repo.highlight(id, highlighted)
        it.copy(conversation = it.conversation.copy(isHighlighted = highlighted))
    }

    private fun change(done: String?, block: suspend (ModmailThread) -> ModmailThread) {
        val current = _state.value.thread ?: return
        viewModelScope.launch {
            var next: ModmailThread? = null
            runCatching { interactions.moderate { next = block(current) } }
                .onSuccess {
                    _state.update { it.copy(thread = next ?: it.thread) }
                    done?.let { messenger.show(it) }
                }
                .onFailure(messenger::error)
        }
    }
}

/** One modmail conversation: messages, private moderator notes, and a reply box. */
@Composable
fun ModmailThreadRoute(
    conversationId: String,
    onBack: () -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val vm = viewModel(key = "modmail:$conversationId") {
        ModmailThreadViewModel(conversationId, container.moderation, container.interactions, container.messenger)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val thread = state.thread
    var internal by rememberSaveable { mutableStateOf(false) }
    var hideAuthor by rememberSaveable { mutableStateOf(true) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(thread?.messages?.size) {
        thread?.messages?.size?.takeIf { it > 0 }?.let { listState.animateScrollToItem(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(thread?.conversation?.subject ?: "Modmail", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        thread?.conversation?.let { c ->
                            Text(
                                "r/${c.subreddit}" + (c.participant?.let { " · u/$it" } ?: ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    thread?.conversation?.let { c ->
                        IconButton(onClick = { vm.setHighlighted(!c.isHighlighted) }) {
                            Icon(
                                if (c.isHighlighted) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (c.isHighlighted) "Remove highlight" else "Highlight",
                            )
                        }
                        IconButton(onClick = { vm.setArchived(!c.isArchived) }) {
                            Icon(
                                if (c.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                contentDescription = if (c.isArchived) "Unarchive" else "Archive",
                            )
                        }
                        if (c.participant != null) {
                            IconButton(onClick = { dialog = "mute" }) { Icon(Icons.Rounded.VolumeOff, contentDescription = "Mute u/${c.participant}") }
                            IconButton(onClick = { dialog = "ban" }) { Icon(Icons.Rounded.Block, contentDescription = "Ban u/${c.participant}") }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (thread != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(
                        Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = internal, onClick = { internal = !internal }, label = { Text("Private note") })
                            if (!internal) {
                                FilterChip(selected = hideAuthor, onClick = { hideAuthor = !hideAuthor }, label = { Text("Reply as r/${thread.conversation.subreddit}") })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                state = vm.reply,
                                placeholder = { Text(if (internal) "Note for moderators" else "Reply") },
                                modifier = Modifier.weight(1f),
                            )
                            FilledIconButton(onClick = { vm.send(internal, hideAuthor && !internal) }, enabled = !state.sending) {
                                if (state.sending) LoadingIndicator(Modifier.size(20.dp)) else Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        when {
            thread == null && state.error != null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.error.orEmpty())
                    TextButton(onClick = vm::load) { Text("Retry") }
                }
            }
            thread == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(56.dp)) }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "user") { ParticipantCard(thread, onOpenUser) }
                items(thread.messages, key = { it.id }) { message -> MessageBubble(message, thread.conversation.subreddit) }
            }
        }
    }

    val participant = thread?.conversation?.participant
    if (participant != null && thread != null) {
        when (dialog) {
            "ban" -> BanDialog(
                subreddit = thread.conversation.subreddit,
                initialName = participant,
                onDismiss = { dialog = null },
                onBan = { name, days, reason, message, note ->
                    container.interactions.launchReporting {
                        container.interactions.moderate { container.moderation.ban(thread.conversation.subreddit, name, days, reason, message, note) }
                        container.messenger.show("Banned u/$name")
                        vm.load()
                    }
                },
            )
            "mute" -> MuteDialog(
                subreddit = thread.conversation.subreddit,
                initialName = participant,
                onDismiss = { dialog = null },
                onMute = { name, note ->
                    container.interactions.launchReporting {
                        container.interactions.moderate { container.moderation.mute(thread.conversation.subreddit, name, note) }
                        container.messenger.show("Muted u/$name")
                        vm.load()
                    }
                },
            )
        }
    }
}

@Composable
private fun ParticipantCard(thread: ModmailThread, onOpenUser: (String) -> Unit) {
    val name = thread.conversation.participant ?: return
    val status = listOfNotNull(
        thread.userAccountAge?.takeIf { it.isNotBlank() }?.let { "account $it old" },
        "banned".takeIf { thread.userBanned },
        "muted".takeIf { thread.userMuted },
    ).joinToString(" · ")
    Surface(
        onClick = { onOpenUser(name) },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text("u/$name", style = MaterialTheme.typography.titleSmall)
            if (status.isNotEmpty()) {
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ModmailMessage, subreddit: String) {
    val c = MaterialTheme.colorScheme
    val fromMods = message.isMod || message.isAdmin
    val color = when {
        message.isInternal -> c.tertiaryContainer
        fromMods -> c.secondaryContainer
        else -> c.surfaceContainerHigh
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = if (fromMods) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(color = color, shape = MaterialTheme.shapes.large, modifier = Modifier.widthIn(max = 560.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    buildString {
                        append("u/${message.author}")
                        if (message.isAuthorHidden) append(" as r/$subreddit")
                        if (message.isInternal) append(" · private note")
                        append(" · ${message.ageLabel}")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceVariant,
                )
                RedditMarkdown(message.body)
            }
        }
    }
}
