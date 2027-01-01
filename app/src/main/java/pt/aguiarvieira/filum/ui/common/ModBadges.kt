package pt.aguiarvieira.filum.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.ModState

/** Inline moderator status: removed / spam pill, approved tick, report count. Nothing for non-moderators. */
@Composable
fun ModBadges(mod: ModState?) {
    mod ?: return
    val c = MaterialTheme.colorScheme
    when {
        mod.isRemoved -> Surface(shape = MaterialTheme.shapes.extraSmall, color = c.errorContainer, contentColor = c.onErrorContainer) {
            Text(
                if (mod.isSpam) "Spam" else "Removed",
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                style = MaterialTheme.typography.labelSmallEmphasized,
            )
        }
        mod.isApproved -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Approved", tint = c.primary, modifier = Modifier.size(14.dp))
    }
    if (mod.reports.isNotEmpty() && !mod.reportsIgnored) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Flag, contentDescription = null, tint = c.error, modifier = Modifier.size(14.dp))
            Text(
                "${mod.reportCount}",
                style = MaterialTheme.typography.labelMedium,
                color = c.error,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

/** The report reasons and who acted, for the post page and selected comments. */
@Composable
fun ModDetails(mod: ModState?, modifier: Modifier = Modifier) {
    mod ?: return
    val lines = buildList {
        if (mod.isRemoved) add((if (mod.isSpam) "Removed as spam" else "Removed") + (mod.actedBy?.let { " by $it" } ?: ""))
        else if (mod.isApproved) add("Approved" + (mod.actedBy?.let { " by $it" } ?: ""))
        mod.reports.forEach { report ->
            add(
                when {
                    report.by != null -> "Reported by u/${report.by}: ${report.reason}"
                    report.count > 1 -> "${report.count} reports: ${report.reason}"
                    else -> "Reported: ${report.reason}"
                },
            )
        }
        if (mod.reportsIgnored) add("Reports ignored")
    }
    if (lines.isEmpty()) return
    val c = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.medium, color = c.errorContainer.copy(alpha = 0.45f), modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onErrorContainer) }
        }
    }
}
