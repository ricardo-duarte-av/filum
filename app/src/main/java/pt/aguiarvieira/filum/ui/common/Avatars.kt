package pt.aguiarvieira.filum.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/**
 * Round image with a letter fallback. Communities use a circle; people get the Expressive cookie
 * shape so the two read differently at a glance.
 */
@Composable
fun Avatar(
    url: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    shape: Shape = MaterialShapes.Circle.toShape(),
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                name.trimStart('r', 'u', '/').take(1).uppercase(),
                style = if (size >= 64.dp) MaterialTheme.typography.headlineMediumEmphasized else MaterialTheme.typography.labelLargeEmphasized,
            )
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size).clip(shape),
                )
            }
        }
    }
}

@Composable
fun CommunityIcon(url: String?, name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) =
    Avatar(url, name, modifier, size, MaterialShapes.Circle.toShape())

@Composable
fun UserAvatar(url: String?, name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) =
    Avatar(url, name, modifier, size, MaterialShapes.Cookie9Sided.toShape())

/** "1.2M members". */
fun membersLabel(count: Int?): String? = count?.let { "${pt.aguiarvieira.filum.ui.feed.formatCount(it)} members" }
