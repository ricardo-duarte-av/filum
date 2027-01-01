package pt.aguiarvieira.filum.ui.mod

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.RemovalNotice
import pt.aguiarvieira.filum.model.RemovalReason

/** What the moderator chose when removing: all optional but the notice. */
data class Removal(val reason: RemovalReason?, val message: String?, val notice: RemovalNotice, val note: String?)

/**
 * Remove with one of the subreddit's removal reasons: its text fills the message, which can be
 * edited, and the moderator picks how (or whether) the author hears about it.
 */
@Composable
fun RemovalDialog(
    subreddit: String,
    what: String,
    onDismiss: () -> Unit,
    onRemove: (Removal) -> Unit,
) {
    val container = LocalAppContainer.current
    val reasons by produceState<List<RemovalReason>?>(null, subreddit) {
        value = runCatching { container.moderation.removalReasons(subreddit) }.getOrDefault(emptyList())
    }
    var reasonId by rememberSaveable { mutableStateOf<String?>(null) }
    var message by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf(RemovalNotice.CommentAsSubreddit) }
    var note by rememberSaveable { mutableStateOf("") }
    val reason = reasons?.firstOrNull { it.id == reasonId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove $what") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Reason", style = MaterialTheme.typography.labelLarge)
                when {
                    reasons == null -> LoadingIndicator(Modifier.size(32.dp))
                    reasons.isNullOrEmpty() -> Text(
                        "r/$subreddit has no saved removal reasons. You can still write a message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = reasonId == null, onClick = { reasonId = null }, label = { Text("None") })
                        reasons.orEmpty().forEach { r ->
                            FilterChip(
                                selected = r.id == reasonId,
                                onClick = {
                                    reasonId = r.id
                                    message = r.message
                                },
                                label = { Text(r.title) },
                            )
                        }
                    }
                }
                Text("Tell the author", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RemovalNotice.entries.forEach { n ->
                        FilterChip(selected = n == notice, onClick = { notice = n }, label = { Text(n.label) })
                    }
                }
                if (notice != RemovalNotice.Silent) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (reason != null) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(100) },
                        label = { Text("Note for moderators (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onRemove(
                        Removal(
                            reason = reason,
                            message = message.takeIf { notice != RemovalNotice.Silent && it.isNotBlank() },
                            notice = notice,
                            note = note.ifBlank { null },
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text("Remove") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
