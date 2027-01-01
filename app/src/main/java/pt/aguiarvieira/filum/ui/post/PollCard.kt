package pt.aguiarvieira.filum.ui.post

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.Poll
import pt.aguiarvieira.filum.ui.feed.formatCount

/**
 * A poll's options, with result bars once Reddit shares the counts (after voting ends, or after
 * this account voted). Reddit's API has no way to vote, so voting opens the post on Reddit.
 */
@Composable
fun PollCard(poll: Poll, onVoteOnReddit: () -> Unit, modifier: Modifier = Modifier) {
    val now = System.currentTimeMillis()
    val open = poll.endsAtMillis == null || poll.endsAtMillis > now
    val showResults = poll.options.any { it.votes != null }
    val max = poll.options.maxOf { it.votes ?: 0 }.coerceAtLeast(1)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Poll, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(
                    buildString {
                        append("${formatCount(poll.totalVotes)} votes · ")
                        append(if (open) "closes in ${remaining(poll.endsAtMillis, now)}" else "voting closed")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            poll.options.forEach { option ->
                val picked = option.id == poll.selectedOptionId
                val fraction = if (showResults) (option.votes ?: 0).toFloat() / max else 0f
                val barColor = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    if (showResults) {
                        Box(Modifier.matchParentSize()) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceAtLeast(0.02f)).background(barColor))
                        }
                    }
                    Row(
                        Modifier.align(Alignment.CenterStart).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (picked) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Your vote", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            option.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        option.votes?.let {
                            Text(formatCount(it), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (open && poll.selectedOptionId == null) {
                TextButton(onClick = onVoteOnReddit, modifier = Modifier.align(Alignment.End)) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Vote on Reddit", Modifier.padding(start = 8.dp))
                }
            } else if (!showResults) {
                Text(
                    "Results show once voting closes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun remaining(endsAt: Long?, now: Long): String {
    if (endsAt == null) return "a while"
    val minutes = ((endsAt - now) / 60_000).coerceAtLeast(1)
    return when {
        minutes < 60 -> "${minutes}m"
        minutes < 48 * 60 -> "${minutes / 60}h"
        else -> "${minutes / (24 * 60)}d"
    }
}
