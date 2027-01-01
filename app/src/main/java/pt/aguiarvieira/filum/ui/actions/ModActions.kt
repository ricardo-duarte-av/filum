package pt.aguiarvieira.filum.ui.actions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.dto.FlairDto
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.ModState
import pt.aguiarvieira.filum.model.Post

fun ModState?.approvedBy(by: String?) =
    (this ?: ModState()).copy(isApproved = true, isRemoved = false, isSpam = false, reports = emptyList(), actedBy = by)

fun ModState?.removedBy(by: String?, spam: Boolean) =
    (this ?: ModState()).copy(isApproved = false, isRemoved = true, isSpam = spam, actedBy = by)

fun ModState?.ignoringReports(ignore: Boolean) = (this ?: ModState()).copy(reportsIgnored = ignore)

/** Everything a moderator can do to [post] from its menu. */
fun postModActions(
    post: Post,
    username: String?,
    interactions: InteractionRepository,
    api: RedditApi,
    onFlair: () -> Unit,
): List<SheetAction> = buildList {
    val id = post.fullname
    val mod = post.mod
    if (mod?.isApproved != true || mod.isRemoved) {
        add(SheetAction("Approve", Icons.Rounded.CheckCircle) {
            interactions.moderatePost(post, "Approved", { it.copy(mod = post.mod.approvedBy(username)) }) { api.approve(id) }
        })
    }
    if (mod?.isRemoved != true) {
        add(SheetAction("Remove", Icons.Rounded.RemoveCircle, destructive = true) {
            interactions.moderatePost(post, "Removed", { it.copy(mod = post.mod.removedBy(username, spam = false)) }) { api.remove(id, spam = false) }
        })
        add(SheetAction("Remove as spam", Icons.Rounded.Report, destructive = true) {
            interactions.moderatePost(post, "Removed as spam", { it.copy(mod = post.mod.removedBy(username, spam = true)) }) { api.remove(id, spam = true) }
        })
    }
    add(
        if (post.isLocked) {
            SheetAction("Unlock comments", Icons.Rounded.LockOpen) {
                interactions.moderatePost(post, "Unlocked", { it.copy(isLocked = false) }) { api.setLocked(id, false) }
            }
        } else {
            SheetAction("Lock comments", Icons.Rounded.Lock) {
                interactions.moderatePost(post, "Locked", { it.copy(isLocked = true) }) { api.setLocked(id, true) }
            }
        },
    )
    add(SheetAction(if (post.isStickied) "Unpin" else "Pin to the top", Icons.Rounded.PushPin) {
        val pin = !post.isStickied
        interactions.moderatePost(post, if (pin) "Pinned" else "Unpinned", { it.copy(isStickied = pin) }) { api.setPostPinned(id, pin) }
    })
    add(SheetAction("Change flair", Icons.Rounded.Sell, onClick = onFlair))
    add(SheetAction(if (post.isNsfw) "Unmark NSFW" else "Mark NSFW", Icons.Rounded.Warning) {
        val on = !post.isNsfw
        interactions.moderatePost(post, null, { it.copy(isNsfw = on) }) { api.setNsfw(id, on) }
    })
    add(SheetAction(if (post.isSpoiler) "Unmark spoiler" else "Mark spoiler", Icons.Rounded.VisibilityOff) {
        val on = !post.isSpoiler
        interactions.moderatePost(post, null, { it.copy(isSpoiler = on) }) { api.setSpoiler(id, on) }
    })
    if (username != null && username.equals(post.author, ignoreCase = true)) {
        add(SheetAction(if (post.isDistinguished) "Remove moderator mark" else "Mark as moderator", Icons.Rounded.Shield) {
            val on = !post.isDistinguished
            interactions.moderatePost(post, null, { it.copy(isDistinguished = on) }) { api.distinguish(id, on) }
        })
    }
    if (mod != null && (mod.reports.isNotEmpty() || mod.reportsIgnored)) {
        add(
            if (mod.reportsIgnored) {
                SheetAction("Stop ignoring reports", Icons.Rounded.Notifications) {
                    interactions.moderatePost(post, null, { it.copy(mod = post.mod.ignoringReports(false)) }) { api.setIgnoreReports(id, false) }
                }
            } else {
                SheetAction("Ignore reports", Icons.Rounded.NotificationsOff) {
                    interactions.moderatePost(post, "Reports ignored", { it.copy(mod = post.mod.ignoringReports(true)) }) { api.setIgnoreReports(id, true) }
                }
            },
        )
    }
}

/**
 * Everything a moderator can do to [comment]. [moderate] applies the change locally, calls Reddit,
 * and rolls back on failure.
 */
fun commentModActions(
    comment: CommentNode.Item,
    username: String?,
    api: RedditApi,
    moderate: (done: String?, change: (CommentNode.Item) -> CommentNode.Item, call: suspend () -> Unit) -> Unit,
): List<SheetAction> = buildList {
    val id = comment.fullname
    val mod = comment.mod
    if (mod?.isApproved != true || mod.isRemoved) {
        add(SheetAction("Approve", Icons.Rounded.CheckCircle) {
            moderate("Approved", { it.copy(mod = it.mod.approvedBy(username)) }) { api.approve(id) }
        })
    }
    if (mod?.isRemoved != true) {
        add(SheetAction("Remove", Icons.Rounded.RemoveCircle, destructive = true) {
            moderate("Removed", { it.copy(mod = it.mod.removedBy(username, spam = false)) }) { api.remove(id, spam = false) }
        })
        add(SheetAction("Remove as spam", Icons.Rounded.Report, destructive = true) {
            moderate("Removed as spam", { it.copy(mod = it.mod.removedBy(username, spam = true)) }) { api.remove(id, spam = true) }
        })
    }
    add(
        if (comment.isLocked) {
            SheetAction("Unlock replies", Icons.Rounded.LockOpen) {
                moderate("Unlocked", { it.copy(isLocked = false) }) { api.setLocked(id, false) }
            }
        } else {
            SheetAction("Lock replies", Icons.Rounded.Lock) {
                moderate("Locked", { it.copy(isLocked = true) }) { api.setLocked(id, true) }
            }
        },
    )
    if (username != null && username.equals(comment.author, ignoreCase = true)) {
        val marked = comment.distinguished == "moderator"
        add(SheetAction(if (marked) "Remove moderator mark" else "Mark as moderator", Icons.Rounded.Shield) {
            moderate(null, { it.copy(distinguished = if (marked) null else "moderator", isStickied = false) }) { api.distinguish(id, !marked) }
        })
        if (comment.depth == 0 && !comment.isStickied) {
            add(SheetAction("Mark as moderator and pin", Icons.Rounded.PushPin) {
                moderate("Pinned", { it.copy(distinguished = "moderator", isStickied = true) }) { api.distinguish(id, on = true, pin = true) }
            })
        }
    }
    if (mod != null && (mod.reports.isNotEmpty() || mod.reportsIgnored)) {
        val ignore = !mod.reportsIgnored
        add(SheetAction(if (ignore) "Ignore reports" else "Stop ignoring reports", if (ignore) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications) {
            moderate(null, { it.copy(mod = it.mod.ignoringReports(ignore)) }) { api.setIgnoreReports(id, ignore) }
        })
    }
}

/** Picks a post flair from the subreddit's templates (moderator-only ones included), or clears it. */
@Composable
fun ModFlairDialog(
    subreddit: String,
    current: String?,
    api: RedditApi,
    onPick: (FlairDto?) -> Unit,
    onDismiss: () -> Unit,
) {
    val flairs by produceState<List<FlairDto>?>(null, subreddit) {
        value = runCatching { api.linkFlairs(subreddit, includeModOnly = true) }.getOrDefault(emptyList())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Flair") },
        text = {
            when {
                flairs == null -> LoadingIndicator(Modifier.size(40.dp))
                flairs.isNullOrEmpty() -> Text("r/$subreddit has no post flairs.")
                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    flairs.orEmpty().forEach { flair ->
                        FilterChip(
                            selected = flair.text == current,
                            onClick = {
                                onDismiss()
                                onPick(flair)
                            },
                            label = { Text(flair.text.ifBlank { "(no text)" }) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        dismissButton = if (current != null) {
            {
                TextButton(onClick = {
                    onDismiss()
                    onPick(null)
                }) { Text("Remove flair") }
            }
        } else {
            null
        },
    )
}
