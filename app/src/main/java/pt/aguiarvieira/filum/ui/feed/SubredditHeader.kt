package pt.aguiarvieira.filum.ui.feed

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import pt.aguiarvieira.filum.model.Community
import pt.aguiarvieira.filum.ui.common.CommunityIcon
import pt.aguiarvieira.filum.ui.common.membersLabel

/** Banner, icon, name, members and Join / Joined for a subreddit feed. */
@Composable
fun SubredditHeader(
    community: Community,
    onToggleSubscribe: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    /** Set when the user moderates this subreddit: opens the moderator workspace. */
    onModTools: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Box(
            Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .height(96.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            community.bannerUrl?.let {
                AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            }
        }
        // Icon overlaps the banner; Join sits opposite it. Text goes underneath so nothing wraps into it.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(52.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            CommunityIcon(
                community.iconUrl,
                community.name,
                size = 72.dp,
                // Taller than the row: let it overflow upwards onto the banner.
                modifier = Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true),
            )
            Box(Modifier.weight(1f))
            onModTools?.let { open ->
                FilledTonalButton(onClick = open, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(end = 8.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null)
                    Text("  Mod tools")
                }
            }
            if (onToggleSubscribe != null) {
                AnimatedContent(targetState = community.isSubscribed, label = "join") { joined ->
                    if (joined) {
                        OutlinedButton(onClick = { onToggleSubscribe(false) }, shapes = ButtonDefaults.shapes()) {
                            Icon(Icons.Rounded.Check, contentDescription = null)
                            Text("  Joined")
                        }
                    } else {
                        Button(onClick = { onToggleSubscribe(true) }, shapes = ButtonDefaults.shapes()) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text("  Join")
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("r/${community.name}", style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    membersLabel(community.subscribers),
                    community.activeUsers?.takeIf { it > 0 }?.let { "${formatCount(it)} online" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (community.description.isNotBlank()) {
                Text(
                    community.description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
