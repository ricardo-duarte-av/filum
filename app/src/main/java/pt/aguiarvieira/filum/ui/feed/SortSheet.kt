package pt.aguiarvieira.filum.ui.feed

import pt.aguiarvieira.filum.model.FeedLayout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.data.reddit.FeedSort
import pt.aguiarvieira.filum.data.reddit.TimeRange

private fun FeedSort.icon(): ImageVector = when (this) {
    FeedSort.Best -> Icons.Rounded.AutoAwesome
    FeedSort.Hot -> Icons.Rounded.LocalFireDepartment
    FeedSort.New -> Icons.Rounded.NewReleases
    FeedSort.Top -> Icons.Rounded.EmojiEvents
    FeedSort.Rising -> Icons.AutoMirrored.Rounded.TrendingUp
    FeedSort.Controversial -> Icons.Rounded.Bolt
}

/** Sort picker. Top / Controversial reveal a time-range chip row before applying. */
@Composable
fun SortSheet(
    layout: FeedLayout? = null,
    onLayoutChange: (FeedLayout) -> Unit = {},
    current: FeedSort,
    currentTime: TimeRange?,
    allowBest: Boolean,
    onDismiss: () -> Unit,
    onApply: (FeedSort, TimeRange?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pending by remember { mutableStateOf(current) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            if (layout != null) {
                Text(
                    "Layout",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                FeedLayoutSwitcher(
                    selected = layout,
                    onSelect = onLayoutChange,
                    showLabels = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(16.dp))
            }
            Text(
                "Sort posts",
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            FeedSort.entries.filter { allowBest || it != FeedSort.Best }.forEach { sort ->
                ListItem(
                    onClick = {
                        if (sort.hasTimeRange) pending = sort else onApply(sort, null)
                    },
                    leadingContent = { Icon(sort.icon(), contentDescription = null) },
                    trailingContent = {
                        if (sort == pending) Icon(Icons.Rounded.Check, contentDescription = "Selected")
                    },
                ) { Text(sort.label) }
            }
            AnimatedVisibility(visible = pending.hasTimeRange) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${pending.label} of", style = MaterialTheme.typography.titleSmallEmphasized)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeRange.entries.forEach { range ->
                            FilterChip(
                                selected = pending == current && range == (currentTime ?: TimeRange.Day),
                                onClick = { onApply(pending, range) },
                                label = { Text(range.label) },
                            )
                        }
                    }
                }
            }
        }
    }
}
