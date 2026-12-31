package pt.aguiarvieira.filum.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

/** One side of a swipe: what it shows and what it does. */
class SwipeAction(
    val icon: ImageVector,
    val label: String,
    val container: Color,
    val content: Color,
    val onSwipe: () -> Unit,
)

/**
 * Swipe a row sideways to act on it without opening anything: past the threshold it ticks (haptic),
 * and on release it runs the action and springs back. Nothing is ever dismissed.
 * With no actions it is just [content].
 */
@Composable
fun SwipeActions(
    startToEnd: SwipeAction?,
    endToStart: SwipeAction?,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (startToEnd == null && endToStart == null) {
        Box(modifier) { content() }
        return
    }
    val haptics = LocalHapticFeedback.current
    val start by rememberUpdatedState(startToEnd)
    val end by rememberUpdatedState(endToStart)
    @Suppress("DEPRECATION")
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> start?.onSwipe?.invoke()
                SwipeToDismissBoxValue.EndToStart -> end?.onSwipe?.invoke()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // Refuse the dismissal so the row springs back into place.
            false
        },
        positionalThreshold = { it * 0.3f },
    )
    LaunchedEffect(state.targetValue) {
        if (state.targetValue != SwipeToDismissBoxValue.Settled) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = startToEnd != null,
        enableDismissFromEndToStart = endToStart != null,
        backgroundContent = {
            val action = when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> startToEnd
                SwipeToDismissBoxValue.EndToStart -> endToStart
                SwipeToDismissBoxValue.Settled -> null
            }
            if (action != null) {
                val armed = state.targetValue != SwipeToDismissBoxValue.Settled
                val progress = state.progress.coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (armed) action.container else MaterialTheme.colorScheme.surfaceContainerHighest, shape)
                        .padding(horizontal = 24.dp),
                    contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    Icon(
                        action.icon,
                        contentDescription = action.label,
                        tint = if (armed) action.content else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                val scale = if (armed) 1.2f else 0.6f + 0.6f * progress
                                scaleX = scale
                                scaleY = scale
                            },
                    )
                }
            }
        },
    ) { content() }
}
