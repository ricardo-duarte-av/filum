package pt.aguiarvieira.filum.ui.actions

import pt.aguiarvieira.filum.ui.theme.ImageSeeds
import pt.aguiarvieira.filum.ui.theme.PostImageTheme
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import pt.aguiarvieira.filum.data.media.MediaActions
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.markdown.openInCustomTab

private enum class MenuStage { Sheet, Report, Delete, Block, Mod, Flair, Ban, Remove, Done }

/**
 * Everything you can do with a post, as a bottom sheet (long-press in feeds, overflow in the post
 * screen). Report and delete continue in a dialog; [onDismiss] runs once the whole flow is over.
 */
@Composable
fun PostMenu(
    post: Post,
    username: String?,
    onDismiss: () -> Unit,
    onEdit: (Post) -> Unit,
    onOpenSubreddit: ((String) -> Unit)? = null,
    /** After a successful delete (the post screen closes itself). */
    onDeleted: () -> Unit = {},
    isHidden: Boolean = false,
) {
    // The sheet and its dialogs wear the post's image colours, like its card.
    PostImageTheme(post.media, enabled = !(post.isNsfw || post.isSpoiler) || post.media?.url?.let { ImageSeeds.cached(it) } != null) {
        PostMenuContent(post, username, onDismiss, onEdit, onOpenSubreddit, onDeleted, isHidden)
    }
}

@Composable
private fun PostMenuContent(
    post: Post,
    username: String?,
    onDismiss: () -> Unit,
    onEdit: (Post) -> Unit,
    onOpenSubreddit: ((String) -> Unit)?,
    onDeleted: () -> Unit,
    isHidden: Boolean,
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val interactions = container.interactions
    var stage by remember { mutableStateOf(MenuStage.Sheet) }
    LaunchedEffect(stage) { if (stage == MenuStage.Done) onDismiss() }
    val isMine = username != null && username.equals(post.author, ignoreCase = true)
    val link = MediaActions.permalink(post)
    val moderated by container.communities.moderated.collectAsStateWithLifecycle()
    val isMod = username != null && post.subreddit.lowercase() in moderated

    when (stage) {
        MenuStage.Sheet -> ActionSheet(
            title = post.title,
            onDismiss = { stage = MenuStage.Done },
            header = {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VoteButtons(vote = post.vote, score = post.score, onVote = { interactions.votePost(post, it) }, enabled = post.canVote)
                    SaveToggle(saved = post.isSaved, onSavedChange = { interactions.setPostSaved(post, it) })
                }
            },
            actions = buildList {
                if (isMod) add(SheetAction("Moderate", Icons.Rounded.Shield) { stage = MenuStage.Mod })
                onOpenSubreddit?.let { open ->
                    add(SheetAction("Go to r/${post.subreddit}", Icons.Rounded.Forum) { open(post.subreddit) })
                }
                add(SheetAction("Share", Icons.Rounded.Share) { shareText(context, post.title, link) })
                add(SheetAction("Copy link", Icons.Rounded.ContentCopy) { copyText(context, "Link", link) })
                add(SheetAction("Open in browser", Icons.AutoMirrored.Rounded.OpenInNew) { openInCustomTab(context, link) })
                add(
                    if (isHidden) {
                        SheetAction("Unhide", Icons.Rounded.Visibility) { interactions.setPostHidden(post, hidden = false) }
                    } else {
                        SheetAction("Hide", Icons.Rounded.VisibilityOff) { interactions.setPostHidden(post, hidden = true) }
                    },
                )
                if (isMine && post.url == null) add(SheetAction("Edit", Icons.Rounded.Edit) { onEdit(post) })
                if (isMine) {
                    add(SheetAction("Delete", Icons.Rounded.Delete, destructive = true) { stage = MenuStage.Delete })
                } else {
                    add(SheetAction("Report", Icons.Outlined.Flag, destructive = true) { stage = MenuStage.Report })
                    if (username != null && post.author != "[deleted]") {
                        add(SheetAction("Block u/${post.author}", Icons.Rounded.Block, destructive = true) { stage = MenuStage.Block })
                    }
                }
            },
        )
        MenuStage.Mod -> ActionSheet(
            title = "Moderate r/${post.subreddit}",
            onDismiss = { stage = MenuStage.Done },
            actions = postModActions(post, username, interactions, container.api, onRemove = { stage = MenuStage.Remove }) { stage = MenuStage.Flair } +
                listOfNotNull(
                    SheetAction("Ban u/${post.author}…", Icons.Rounded.Block, destructive = true) { stage = MenuStage.Ban }
                        .takeIf { post.author != "[deleted]" && !post.author.equals(username, ignoreCase = true) },
                ),
        )
        MenuStage.Remove -> pt.aguiarvieira.filum.ui.mod.RemovalDialog(
            subreddit = post.subreddit,
            what = "post",
            onDismiss = { stage = MenuStage.Done },
            onRemove = { r ->
                interactions.moderatePost(post, "Removed", { it.copy(mod = post.mod.removedBy(username, spam = false)) }) {
                    container.moderation.remove(post.fullname, r.reason, r.message, r.notice, r.note)
                }
            },
        )
        MenuStage.Ban -> pt.aguiarvieira.filum.ui.mod.BanDialog(
            subreddit = post.subreddit,
            initialName = post.author,
            onDismiss = { stage = MenuStage.Done },
            onBan = { name, days, reason, message, note ->
                interactions.launchReporting {
                    interactions.moderate { container.moderation.ban(post.subreddit, name, days, reason, message, note) }
                    container.messenger.show("Banned u/$name from r/${post.subreddit}")
                }
            },
        )
        MenuStage.Flair -> ModFlairDialog(
            subreddit = post.subreddit,
            current = post.flair,
            api = container.api,
            onDismiss = { stage = MenuStage.Done },
            onPick = { flair ->
                interactions.moderatePost(post, if (flair == null) "Flair removed" else "Flair changed", { it.copy(flair = flair?.text ?: "") }) {
                    container.api.setPostFlair(post.subreddit, post.fullname, flair?.id, flair?.text?.takeIf { flair.textEditable })
                }
            },
        )
        MenuStage.Block -> ConfirmBlockDialog(
            name = post.author,
            onDismiss = { stage = MenuStage.Done },
            onConfirm = {
                interactions.launchReporting {
                    interactions.blockUser(post.author)
                    interactions.setPostHidden(post, hidden = true)
                }
            },
        )
        MenuStage.Report -> ReportDialog(
            fullname = post.fullname,
            subreddit = post.subreddit,
            isComment = false,
            onDismiss = { stage = MenuStage.Done },
        )
        MenuStage.Delete -> ConfirmDeleteDialog(
            what = "post",
            onDismiss = { stage = MenuStage.Done },
            onConfirm = {
                // App scope: this menu leaves the composition as soon as the dialog closes.
                interactions.launchReporting {
                    interactions.deletePost(post)
                    container.messenger.show("Post deleted")
                    onDeleted()
                }
            },
        )
        MenuStage.Done -> Unit
    }
}

fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, null))
}

fun copyText(context: Context, label: String, text: String) {
    context.getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText(label, text))
}
