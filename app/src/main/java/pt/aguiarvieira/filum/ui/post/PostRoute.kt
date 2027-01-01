package pt.aguiarvieira.filum.ui.post

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import pt.aguiarvieira.filum.ui.actions.commentModActions
import pt.aguiarvieira.filum.ui.actions.removedBy
import androidx.compose.material.icons.rounded.Shield
import pt.aguiarvieira.filum.ui.actions.ConfirmBlockDialog
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.theme.ImageSeeds
import pt.aguiarvieira.filum.ui.theme.PostImageTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.aguiarvieira.filum.data.CommentTree
import pt.aguiarvieira.filum.data.media.MediaActions
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.model.applying
import pt.aguiarvieira.filum.navigation.ComposeKey
import pt.aguiarvieira.filum.navigation.ComposeMode
import pt.aguiarvieira.filum.ui.actions.ActionSheet
import pt.aguiarvieira.filum.ui.actions.ConfirmDeleteDialog
import pt.aguiarvieira.filum.ui.actions.PostMenu
import pt.aguiarvieira.filum.ui.actions.ReportDialog
import pt.aguiarvieira.filum.ui.actions.SheetAction
import pt.aguiarvieira.filum.ui.actions.SaveToggle
import pt.aguiarvieira.filum.ui.actions.VoteButtons
import pt.aguiarvieira.filum.ui.actions.copyText
import pt.aguiarvieira.filum.ui.actions.shareText

private const val CONTEXT_EXCERPT = 600

@Composable
fun PostRoute(
    postId: String,
    focusCommentId: String?,
    onBack: () -> Unit,
    onOpenSubreddit: (String) -> Unit,
    onOpenThread: (postId: String, commentId: String?) -> Unit,
    useContainerTransform: Boolean,
    onOpenMedia: (Post) -> Unit,
    onCompose: (ComposeKey) -> Unit,
    /** Shared key of the row this post grew out of, when it isn't the post's own card. */
    containerKey: String? = null,
) {
    val container = LocalAppContainer.current
    val interactions = container.interactions
    val vm = viewModel(key = "post:$postId:${focusCommentId.orEmpty()}") {
        PostViewModel(postId, focusCommentId, container.posts, interactions, container.messenger)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val overrides by interactions.overrides.collectAsStateWithLifecycle()
    val moderated by container.communities.moderated.collectAsStateWithLifecycle()
    val hidden by interactions.hidden.collectAsStateWithLifecycle()
    val auth by container.auth.state.collectAsStateWithLifecycle(initialValue = null)
    val username = auth?.username
    var showPostMenu by rememberSaveable { mutableStateOf(false) }
    var menuCommentId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }

    val loaded = state.post
    if (loaded == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (state.error != null) Text(state.error.orEmpty()) else LoadingIndicator(Modifier.size(64.dp))
        }
        return
    }
    val post = loaded.applying(overrides[loaded.fullname])

    fun reply(target: CommentNode.Item?) {
        onCompose(
            if (target == null) {
                ComposeKey(
                    mode = ComposeMode.Reply,
                    postId = post.id,
                    targetFullname = post.fullname,
                    contextAuthor = post.author,
                    contextText = (post.body ?: post.title).take(CONTEXT_EXCERPT),
                    morphFrom = SharedKeys.replyFab(post.id),
                )
            } else {
                ComposeKey(
                    mode = ComposeMode.Reply,
                    postId = post.id,
                    targetFullname = target.fullname,
                    contextAuthor = target.author,
                    contextText = target.body.take(CONTEXT_EXCERPT),
                    parentDepth = target.depth,
                    // The composer grows out of the comment being answered.
                    morphFrom = SharedKeys.comment(target.id),
                )
            },
        )
    }

    // Back first closes a comment's action bar, then leaves.
    BackHandler(enabled = state.selectedCommentId != null) { vm.selectComment(null) }

    // Same image colours as the card it grew from (cached, so no fade on the way in). Blurred posts
    // only take them once they've been seen unblurred in a feed.
    val themed = !(post.isNsfw || post.isSpoiler) || post.media?.url?.let { ImageSeeds.cached(it) } != null
    PostImageTheme(post.media, enabled = themed) {
    PostDetailScreen(
        post = post,
        rows = state.rows,
        sort = state.sort,
        loadingMore = state.loadingMore,
        error = state.error,
        isFocusedThread = focusCommentId != null,
        useContainerTransform = useContainerTransform,
        containerKey = containerKey,
        onBack = onBack,
        onRetry = { vm.load() },
        onSortChange = vm::setSort,
        onToggleCollapse = vm::toggleCollapse,
        onLoadMore = vm::loadMore,
        onContinueThread = { more: CommentNode.More ->
            // Reddit's "continue this thread" points at the parent comment.
            onOpenThread(postId, more.parentFullname.removePrefix("t1_"))
        },
        onViewAllComments = { onOpenThread(postId, null) },
        onOpenSubreddit = onOpenSubreddit,
        onOpenMedia = onOpenMedia,
        onVote = { interactions.votePost(post, it) },
        onSave = { interactions.setPostSaved(post, it) },
        onReply = { reply(null) },
        onMore = { showPostMenu = true },
        selectedCommentId = state.selectedCommentId,
        commentActions = remember(vm, post.canReply, post.canVote) {
            CommentActions(
                onSelect = { vm.selectComment(it.id) },
                onVote = vm::voteComment,
                onReply = { reply(it) },
                onSave = vm::saveComment,
                onMore = { menuCommentId = it.id },
                canReply = post.canReply,
                canVote = post.canVote,
            )
        },
    )
    }

    if (showPostMenu) {
        PostMenu(
            post = post,
            username = username,
            isHidden = post.fullname in hidden,
            onDismiss = { showPostMenu = false },
            onEdit = {
                container.drafts.seed("${ComposeMode.EditPost}:${it.fullname}", it.body.orEmpty())
                onCompose(ComposeKey(ComposeMode.EditPost, it.id, it.fullname))
            },
            onOpenSubreddit = onOpenSubreddit,
        )
    }

    val menuComment = menuCommentId?.let { id -> state.tree?.let { CommentTree.find(it, id) } }
    if (menuComment != null) {
        CommentMenu(
            post = post,
            comment = menuComment,
            isMine = username != null && username.equals(menuComment.author, ignoreCase = true),
            onDismiss = { menuCommentId = null },
            onVote = { vm.voteComment(menuComment, it) },
            onSave = { vm.saveComment(menuComment, it) },
            onReply = { reply(menuComment) },
            onEdit = {
                container.drafts.seed("${ComposeMode.EditComment}:${menuComment.fullname}", menuComment.body)
                onCompose(ComposeKey(ComposeMode.EditComment, post.id, menuComment.fullname))
            },
            onDelete = { vm.deleteComment(menuComment) },
            onBlock = if (username != null) ({ interactions.launchReporting { interactions.blockUser(menuComment.author) } }) else null,
            modActions = if (username != null && post.subreddit.lowercase() in moderated) {
                { openRemoval ->
                    commentModActions(menuComment, username, container.api, onRemove = openRemoval) { done, change, call ->
                        vm.moderateComment(menuComment, done, change, call)
                    }
                }
            } else {
                null
            },
            onRemove = { r ->
                vm.moderateComment(menuComment, "Removed", { it.copy(mod = it.mod.removedBy(username, spam = false)) }) {
                    container.moderation.remove(menuComment.fullname, r.reason, r.message, r.notice, r.note)
                }
            },
            onBan = { name, days, reason, message, note ->
                interactions.launchReporting {
                    interactions.moderate { container.moderation.ban(post.subreddit, name, days, reason, message, note) }
                    container.messenger.show("Banned u/$name from r/${post.subreddit}")
                }
            },
        )
    }
}

private enum class CommentMenuStage { Sheet, Report, Delete, Block, Mod, Ban, Remove, Done }

@Composable
private fun CommentMenu(
    post: Post,
    comment: CommentNode.Item,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onVote: (Vote) -> Unit,
    onSave: (Boolean) -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onBlock: (() -> Unit)? = null,
    /** Set when the user moderates the subreddit; given the callback that opens the removal dialog. */
    modActions: ((openRemoval: () -> Unit) -> List<SheetAction>)? = null,
    onRemove: (pt.aguiarvieira.filum.ui.mod.Removal) -> Unit = {},
    onBan: (name: String, days: Int?, reason: String?, message: String?, note: String?) -> Unit = { _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    var stage by remember { mutableStateOf(CommentMenuStage.Sheet) }
    LaunchedEffect(stage) { if (stage == CommentMenuStage.Done) onDismiss() }
    val link = MediaActions.permalink(post).trimEnd('/') + "/${comment.id}/"
    val deleted = comment.author == "[deleted]"
    when (stage) {
        CommentMenuStage.Sheet -> ActionSheet(
            title = "u/${comment.author}",
            onDismiss = { stage = CommentMenuStage.Done },
            header = {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VoteButtons(vote = comment.vote, score = comment.score, scoreHidden = comment.scoreHidden, onVote = onVote, enabled = post.canVote)
                    SaveToggle(saved = comment.isSaved, onSavedChange = onSave)
                }
            },
            actions = buildList {
                if (modActions != null) add(SheetAction("Moderate", Icons.Rounded.Shield) { stage = CommentMenuStage.Mod })
                if (!deleted && post.canReply && !comment.isLocked) add(SheetAction("Reply", Icons.AutoMirrored.Rounded.Reply, onClick = onReply))
                add(SheetAction("Share", Icons.Rounded.Share) { shareText(context, post.title, link) })
                add(SheetAction("Copy link", Icons.Rounded.Link) { copyText(context, "Link", link) })
                add(SheetAction("Copy text", Icons.Rounded.ContentCopy) { copyText(context, "Comment", comment.body) })
                if (isMine && !deleted) {
                    add(SheetAction("Edit", Icons.Rounded.Edit, onClick = onEdit))
                    add(SheetAction("Delete", Icons.Rounded.Delete, destructive = true) { stage = CommentMenuStage.Delete })
                } else if (!deleted) {
                    add(SheetAction("Report", Icons.Outlined.Flag, destructive = true) { stage = CommentMenuStage.Report })
                    if (onBlock != null) {
                        add(SheetAction("Block u/${comment.author}", Icons.Rounded.Block, destructive = true) { stage = CommentMenuStage.Block })
                    }
                }
            },
        )
        CommentMenuStage.Report -> ReportDialog(
            fullname = comment.fullname,
            subreddit = post.subreddit,
            isComment = true,
            onDismiss = { stage = CommentMenuStage.Done },
        )
        CommentMenuStage.Delete -> ConfirmDeleteDialog(
            what = "comment",
            onConfirm = onDelete,
            onDismiss = { stage = CommentMenuStage.Done },
        )
        CommentMenuStage.Mod -> ActionSheet(
            title = "Moderate u/${comment.author}'s comment",
            onDismiss = { stage = CommentMenuStage.Done },
            actions = modActions?.invoke { stage = CommentMenuStage.Remove }.orEmpty() +
                listOfNotNull(
                    SheetAction("Ban u/${comment.author}…", Icons.Rounded.Block, destructive = true) { stage = CommentMenuStage.Ban }
                        .takeIf { !deleted && !isMine },
                ),
        )
        CommentMenuStage.Remove -> pt.aguiarvieira.filum.ui.mod.RemovalDialog(
            subreddit = post.subreddit,
            what = "comment",
            onDismiss = { stage = CommentMenuStage.Done },
            onRemove = onRemove,
        )
        CommentMenuStage.Ban -> pt.aguiarvieira.filum.ui.mod.BanDialog(
            subreddit = post.subreddit,
            initialName = comment.author,
            onDismiss = { stage = CommentMenuStage.Done },
            onBan = { name, days, reason, message, note -> onBan(name, days, reason, message, note) },
        )
        CommentMenuStage.Block -> ConfirmBlockDialog(
            name = comment.author,
            onConfirm = { onBlock?.invoke() },
            onDismiss = { stage = CommentMenuStage.Done },
        )
        CommentMenuStage.Done -> Unit
    }
}
