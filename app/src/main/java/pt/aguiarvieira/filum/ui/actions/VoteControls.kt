package pt.aguiarvieira.filum.ui.actions

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.toShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.ui.feed.formatCount

/** Upvote colour: the scheme's primary; downvote: tertiary (not error, a downvote isn't a failure). */
@Composable
fun voteColor(vote: Vote): Color = when (vote) {
    Vote.Up -> MaterialTheme.colorScheme.primary
    Vote.Down -> MaterialTheme.colorScheme.tertiary
    Vote.None -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * Up / score / down. Toggle buttons morph shape when checked (M3 Expressive), and the score rolls up
 * or down with the vote.
 */
@Composable
fun VoteButtons(
    vote: Vote,
    score: Int,
    onVote: (Vote) -> Unit,
    modifier: Modifier = Modifier,
    scoreHidden: Boolean = false,
    compact: Boolean = false,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val buttonSize = if (compact) IconButtonDefaults.extraSmallContainerSize() else IconButtonDefaults.smallContainerSize()
    val iconSize: Dp = if (compact) 18.dp else 20.dp
    val motion = MaterialTheme.motionScheme
    val scoreColor by animateColorAsState(voteColor(vote), MaterialTheme.motionScheme.defaultEffectsSpec(), label = "score-color")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        VoteToggle(
            checked = vote == Vote.Up,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                onVote(if (it) Vote.Up else Vote.None)
            },
            checkedColor = MaterialTheme.colorScheme.primary,
            enabled = enabled,
            size = buttonSize,
        ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = if (vote == Vote.Up) "Remove upvote" else "Upvote", Modifier.size(iconSize)) }
        AnimatedContent(
            targetState = score,
            transitionSpec = {
                val up = targetState > initialState
                (slideInVertically(motion.fastSpatialSpec()) { if (up) it else -it } + fadeIn()) togetherWith
                    (slideOutVertically(motion.fastSpatialSpec()) { if (up) -it else it } + fadeOut())
            },
            label = "score",
            modifier = Modifier.semantics { contentDescription = if (scoreHidden) "Score hidden" else "Score $score" },
        ) { value ->
            Text(
                if (scoreHidden) "–" else formatCount(value),
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelLargeEmphasized,
                color = scoreColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = if (compact) 24.dp else 32.dp),
            )
        }
        VoteToggle(
            checked = vote == Vote.Down,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                onVote(if (it) Vote.Down else Vote.None)
            },
            checkedColor = MaterialTheme.colorScheme.tertiary,
            enabled = enabled,
            size = buttonSize,
        ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = if (vote == Vote.Down) "Remove downvote" else "Downvote", Modifier.size(iconSize)) }
    }
}

@Composable
private fun VoteToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    checkedColor: Color,
    enabled: Boolean,
    size: androidx.compose.ui.unit.DpSize,
    content: @Composable () -> Unit,
) {
    // A burst shape blooms and spins out from behind the arrow each time the vote is cast.
    val burst = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        if (checked && !seen) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        }
        seen = checked
    }
    val burstShape = remember { MaterialShapes.SoftBurst.toShape() }
    Box(contentAlignment = Alignment.Center) {
        if (burst.value < 1f) {
            Box(
                Modifier
                    .size(size)
                    .graphicsLayer {
                        val t = burst.value
                        val scale = 0.5f + 1.1f * t
                        scaleX = scale
                        scaleY = scale
                        rotationZ = 72f * t
                        alpha = 0.55f * (1f - t)
                    }
                    .background(checkedColor, burstShape),
            )
        }
        IconToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            shapes = IconButtonDefaults.toggleableShapes(),
            enabled = enabled,
            colors = IconButtonDefaults.iconToggleButtonColors(
                checkedContainerColor = checkedColor.copy(alpha = 0.16f),
                checkedContentColor = checkedColor,
            ),
            modifier = Modifier.size(size),
            content = content,
        )
    }
}

@Composable
fun SaveToggle(
    saved: Boolean,
    onSavedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    IconToggleButton(
        checked = saved,
        onCheckedChange = onSavedChange,
        shapes = IconButtonDefaults.toggleableShapes(),
        colors = IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = modifier.size(if (compact) IconButtonDefaults.extraSmallContainerSize() else IconButtonDefaults.smallContainerSize()),
    ) {
        Icon(
            if (saved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "Unsave" else "Save",
            modifier = Modifier.size(if (compact) 18.dp else 20.dp),
        )
    }
}
