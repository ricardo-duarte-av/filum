package pt.aguiarvieira.filum.ui.feed

import pt.aguiarvieira.filum.ui.motion.sharedText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import pt.aguiarvieira.filum.ui.common.ModBadges
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.ui.actions.SaveToggle
import pt.aguiarvieira.filum.ui.actions.VoteButtons
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import pt.aguiarvieira.filum.model.PostMedia
import pt.aguiarvieira.filum.ui.motion.sharedMedia

fun formatCount(n: Int): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000f).replace(".0M", "M")
    n >= 10_000 -> "${n / 1_000}k"
    n >= 1_000 -> "%.1fk".format(n / 1_000f).replace(".0k", "k")
    else -> n.toString()
}

/** Callbacks shared by every feed layout. [obscureLabel] returns "NSFW"/"Spoiler" while hidden. */
@Immutable
data class PostActions(
    val onOpen: (Post) -> Unit = {},
    val onOpenSubreddit: (String) -> Unit = {},
    val obscureLabel: (Post) -> String? = { null },
    val onReveal: (Post) -> Unit = {},
    /** Opens the post's media full screen (or its link); null = tapping media opens the post. */
    val onOpenMedia: ((Post) -> Unit)? = null,
    /** Applies local votes / saves on top of the paged data. */
    val current: (Post) -> Post = { it },
    /** Null = read-only (screenshots): no vote buttons, no menu. */
    val onVote: ((Post, Vote) -> Unit)? = null,
    val onSave: ((Post, Boolean) -> Unit)? = null,
    /** Long-press / overflow: the post's action sheet. */
    val onMenu: ((Post) -> Unit)? = null,
    val onOpenUser: ((String) -> Unit)? = null,
    /** Like [onOpenSubreddit] / [onOpenUser], plus the shared key of the label that was tapped. */
    val onOpenSubredditMorph: ((name: String, morphKey: String) -> Unit)? = null,
    val onOpenUserMorph: ((name: String, morphKey: String) -> Unit)? = null,
) {
    fun mediaClick(post: Post): (() -> Unit)? =
        onOpenMedia?.takeIf { post.mediaItems.isNotEmpty() }?.let { open -> { open(post) } }
}

/** "r/sub · u/author · 4h" line, with a tappable subreddit and NSFW / spoiler / pinned tags. */
@Composable
fun PostMetaLine(
    post: Post,
    modifier: Modifier = Modifier,
    showAuthor: Boolean = true,
    onOpenSubreddit: ((String) -> Unit)? = null,
    onOpenUser: ((String) -> Unit)? = null,
    /** Shared keys of the labels, so they fly into the screen they open. */
    subredditMorphKey: String? = null,
    authorMorphKey: String? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val style = MaterialTheme.typography.labelMedium
        Text(
            text = "r/${post.subreddit}",
            style = MaterialTheme.typography.labelMediumEmphasized,
            color = if (onOpenSubreddit != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = if (onOpenSubreddit != null) {
                Modifier
                    .sharedText(subredditMorphKey)
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onOpenSubreddit(post.subreddit) }
                    .padding(vertical = 2.dp)
            } else {
                Modifier
            },
        )
        val canOpenUser = onOpenUser != null && showAuthor && post.author.isNotBlank() && post.author != "[deleted]"
        Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically) {
            if (showAuthor && post.author.isNotBlank()) {
                Text("by ", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                // Its own Text, so the name alone can fly into the profile it opens.
                Text(
                    "u/${post.author}",
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .then(
                            if (canOpenUser) {
                                Modifier
                                    .sharedText(authorMorphKey)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(onClickLabel = "Open u/${post.author}") { onOpenUser?.invoke(post.author) }
                            } else {
                                Modifier
                            },
                        ),
                )
                Text(" · ", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(post.ageLabel, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (post.isStickied) {
            Icon(
                Icons.Rounded.PushPin,
                contentDescription = "Pinned",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp),
            )
        }
        if (post.isDistinguished) {
            Icon(Icons.Rounded.Shield, contentDescription = "Moderator post", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
        }
        ModBadges(post.mod)
        if (post.isLocked) {
            Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
        }
        if (post.isArchived) {
            Icon(Icons.Rounded.Inventory2, contentDescription = "Archived", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }
        if (post.crosspostSubreddit != null) {
            Icon(
                Icons.Rounded.Repeat,
                contentDescription = "Crossposted from r/${post.crosspostSubreddit}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
        if (post.poll != null) TagPill("Poll", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        if (post.isNsfw) TagPill("NSFW", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        if (post.isSpoiler) TagPill("Spoiler", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun TagPill(text: String, container: Color, content: Color) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = container, contentColor = content) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            style = MaterialTheme.typography.labelSmallEmphasized,
        )
    }
}

/**
 * Feed footer: vote buttons, comment count and flair, plus save / more on cards. Falls back to the
 * read-only [PostStats] when the feed has no vote handler.
 */
@Composable
fun FeedPostActions(post: Post, actions: PostActions, modifier: Modifier = Modifier, expanded: Boolean = false) {
    val onVote = actions.onVote
    if (onVote == null) {
        PostStats(post, modifier)
        return
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VoteButtons(vote = post.vote, score = post.score, onVote = { onVote(post, it) }, compact = !expanded, enabled = post.canVote)
        StatChip(icon = { Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(16.dp)) }, text = formatCount(post.commentCount))
        // The flair takes the free space (ellipsized), pushing save / more to the end.
        Box(Modifier.weight(1f)) { post.flair?.let { FlairPill(it) } }
        if (expanded) {
            actions.onSave?.let { save -> SaveToggle(saved = post.isSaved, onSavedChange = { save(post, it) }) }
            actions.onMenu?.let { menu ->
                IconButton(onClick = { menu(post) }, modifier = Modifier.size(IconButtonDefaults.smallContainerSize())) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", Modifier.size(20.dp))
                }
            }
        } else if (post.isSaved) {
            Icon(Icons.Rounded.Bookmark, "Saved", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
fun PostStats(post: Post, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatChip(icon = { Icon(Icons.Rounded.ArrowUpward, null, Modifier.size(16.dp)) }, text = formatCount(post.score))
        StatChip(icon = { Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(16.dp)) }, text = formatCount(post.commentCount))
        post.flair?.let { FlairPill(it) }
    }
}

@Composable
private fun StatChip(icon: @Composable () -> Unit, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        icon()
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FlairPill(text: String) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Media preview: the post's placeholder tone (gradient) underneath, the remote image on top once
 * Coil has it. Sample data has no URL, so screenshots show the deterministic placeholder art.
 */
@Composable
fun MediaPreview(
    media: PostMedia,
    modifier: Modifier = Modifier,
    keepAspect: Boolean = true,
    obscureLabel: String? = null,
    onReveal: () -> Unit = {},
    /** Opens the media viewer; ignored while obscured (the overlay reveals instead). */
    onClick: (() -> Unit)? = null,
    /** Shared-element key matching the viewer's frame. */
    sharedKey: String? = null,
) {
    val motion = MaterialTheme.motionScheme
    val blur by animateDpAsState(
        targetValue = if (obscureLabel != null) 40.dp else 0.dp,
        animationSpec = motion.slowEffectsSpec(),
        label = "media-blur",
    )
    val base = Color(media.placeholderArgb)
    Box(
        modifier = modifier
            .then(if (keepAspect) Modifier.aspectRatio(media.aspectRatio) else Modifier)
            .then(if (sharedKey != null && obscureLabel == null) Modifier.sharedMedia(sharedKey) else Modifier)
            .then(if (onClick != null && obscureLabel == null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(
                Brush.linearGradient(
                    listOf(base, base.copy(alpha = 0.55f).compositeOver(Color.Black)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        media.sampleScene?.let { scene ->
            SampleArt(scene, Modifier.matchParentSize().then(if (blur > 0.dp) Modifier.blur(blur) else Modifier))
        }
        media.url?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().then(if (blur > 0.dp) Modifier.blur(blur) else Modifier),
            )
        }
        AnimatedVisibility(
            visible = obscureLabel != null,
            enter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.fastSpatialSpec()),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec()),
        ) {
            Surface(
                onClick = onReveal,
                shape = MaterialTheme.shapes.extraLarge,
                color = Color.Black.copy(alpha = 0.55f),
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("${obscureLabel.orEmpty()} · tap to show", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
        if (media.isVideo && obscureLabel == null) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = Color.Black.copy(alpha = 0.45f),
                contentColor = Color.White,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Video", modifier = Modifier.padding(10.dp).size(28.dp))
            }
        }
        if (media.galleryCount > 1) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                shape = MaterialTheme.shapes.small,
                color = Color.Black.copy(alpha = 0.5f),
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text("${media.galleryCount}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f,
    )
}

@Composable
fun Thumbnail(
    media: PostMedia,
    modifier: Modifier = Modifier,
    obscured: Boolean = false,
    onClick: (() -> Unit)? = null,
    sharedKey: String? = null,
) {
    Box(modifier.size(72.dp).clip(MaterialTheme.shapes.medium)) {
        MediaPreview(
            media = media,
            keepAspect = false,
            onClick = onClick.takeIf { !obscured },
            sharedKey = sharedKey.takeIf { !obscured },
            modifier = Modifier.matchParentSize().then(if (obscured) Modifier.blur(16.dp) else Modifier),
        )
        if (obscured) {
            Icon(
                Icons.Rounded.VisibilityOff,
                contentDescription = "Hidden",
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(20.dp),
            )
        }
    }
}
