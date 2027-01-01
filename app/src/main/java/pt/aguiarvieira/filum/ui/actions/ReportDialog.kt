package pt.aguiarvieira.filum.ui.actions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.reddit.ReportReason
import pt.aguiarvieira.filum.di.LocalAppContainer

private const val OTHER = "\u0000other"

/** Report a post or comment for one of the subreddit's rules, a site rule, or free text. */
@Composable
fun ReportDialog(
    fullname: String,
    subreddit: String,
    isComment: Boolean,
    onDismiss: () -> Unit,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val reasons by produceState<List<ReportReason>?>(initialValue = null, subreddit) {
        value = runCatching { container.api.rules(subreddit) }
            .map { response ->
                val kind = if (isComment) "comment" else "link"
                response.rules
                    .filter { it.kind == "all" || it.kind == kind }
                    .map { ReportReason.Rule(it.violationReason?.takeIf(String::isNotBlank) ?: it.shortName) } +
                    response.siteRules.map { ReportReason.Site(it) }
            }
            .getOrElse { listOf(ReportReason.Site("Spam")) }
    }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var other by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    val reason: ReportReason? = when (selected) {
        null -> null
        OTHER -> other.trim().takeIf { it.isNotEmpty() }?.let { ReportReason.Other(it) }
        else -> reasons?.firstOrNull { it.text == selected }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isComment) "Report comment" else "Report post") },
        text = {
            val list = reasons
            if (list == null) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(40.dp))
                }
            } else {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "Reports go to the moderators of r/$subreddit, or to Reddit for site rules.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    (list.map { it.text } + OTHER).distinct().forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(selected = selected == option, role = Role.RadioButton) { selected = option }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(selected = selected == option, onClick = null)
                            Text(if (option == OTHER) "Something else" else option, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (selected == OTHER) {
                        OutlinedTextField(
                            value = other,
                            onValueChange = { other = it.take(100) },
                            label = { Text("What's wrong?") },
                            supportingText = { Text("${other.length}/100") },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = reason != null && !sending,
                onClick = {
                    val chosen = reason ?: return@Button
                    sending = true
                    scope.launch {
                        runCatching { container.interactions.report(fullname, subreddit, chosen) }
                            .onSuccess {
                                container.messenger.show("Reported. Thanks for letting the mods know")
                                onDismiss()
                            }
                            .onFailure {
                                sending = false
                                container.messenger.error(it)
                            }
                    }
                },
            ) { Text("Report") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDeleteDialog(what: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete $what?") },
        text = { Text("This can't be undone.") },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmBlockDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Block u/$name?") },
        text = {
            Text(
                "You won't see their posts, comments or messages, and they can't reply to you. " +
                    "You can unblock them in Reddit's settings.",
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text("Block") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
