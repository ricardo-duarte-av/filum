package pt.aguiarvieira.filum.ui.mod

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val BanLengths = listOf<Int?>(null, 1, 3, 7, 30)

private fun String.cleanName() = trim().removePrefix("/").removePrefix("u/").removePrefix("/u/")

/** Ban a user: length, the reason moderators see, a message to the user, and a private note. */
@Composable
fun BanDialog(
    subreddit: String,
    initialName: String,
    onDismiss: () -> Unit,
    onBan: (name: String, days: Int?, reason: String?, message: String?, note: String?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var days by rememberSaveable { mutableStateOf<Int?>(null) }
    var reason by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ban from r/$subreddit") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Username") },
                    prefix = { Text("u/") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Length", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BanLengths.forEach { length ->
                        FilterChip(
                            selected = days == length,
                            onClick = { days = length },
                            label = { Text(length?.let { if (it == 1) "1 day" else "$it days" } ?: "Permanent") },
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(100) },
                    label = { Text("Reason (moderators see this)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message to the user (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Private note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.cleanName().isNotEmpty(),
                onClick = {
                    onDismiss()
                    onBan(name.cleanName(), days, reason.ifBlank { null }, message.ifBlank { null }, note.ifBlank { null })
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text("Ban") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Mute a user in modmail (Reddit mutes for 3 days by default). */
@Composable
fun MuteDialog(
    subreddit: String,
    initialName: String,
    onDismiss: () -> Unit,
    onMute: (name: String, note: String?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mute in r/$subreddit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("They won't be able to send modmail to r/$subreddit for a while.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Username") },
                    prefix = { Text("u/") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Private note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.cleanName().isNotEmpty(),
                onClick = {
                    onDismiss()
                    onMute(name.cleanName(), note.ifBlank { null })
                },
            ) { Text("Mute") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
