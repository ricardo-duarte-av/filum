package pt.aguiarvieira.filum.ui.feed

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.model.FeedLayout
import pt.aguiarvieira.filum.model.Post

/** What the feed has to show. */
sealed interface FeedContent {
    data object Loading : FeedContent
    data class Error(val message: String) : FeedContent
    data class Posts(val posts: List<Post>, val isRefreshing: Boolean = false) : FeedContent
}

@Composable
fun FeedScreen(
    subreddit: String?,
    content: FeedContent,
    onOpenPost: (Post) -> Unit,
    modifier: Modifier = Modifier,
    sortLabel: String = "Best",
    accountName: String? = null,
    onOpenAccount: () -> Unit = {},
    onRefresh: () -> Unit = {},
    initialLayout: FeedLayout = FeedLayout.Card,
) {
    var layout by rememberSaveable { mutableStateOf(initialLayout) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val motion = MaterialTheme.motionScheme

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(subreddit?.let { "r/$it" } ?: "Home") },
                subtitle = { Text(sortLabel) },
                actions = {
                    FeedLayoutSwitcher(layout, onSelect = { layout = it })
                    AccountButton(accountName, onOpenAccount)
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val contentPadding = PaddingValues(
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        )
        when (content) {
            FeedContent.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingIndicator(Modifier.size(64.dp))
            }
            is FeedContent.Error -> FeedError(content.message, onRetry = onRefresh, modifier = Modifier.padding(padding))
            is FeedContent.Posts -> PullToRefreshBox(
                isRefreshing = content.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                AnimatedContent(
                    targetState = layout,
                    label = "feed-layout",
                    transitionSpec = {
                        (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f)) togetherWith
                            fadeOut(motion.fastEffectsSpec())
                    },
                ) { current ->
                    when (current) {
                        FeedLayout.List -> PostListLayout(content.posts, contentPadding, onOpenPost)
                        FeedLayout.Card -> PostCardLayout(content.posts, contentPadding, onOpenPost)
                        FeedLayout.Gallery -> PostGalleryLayout(content.posts, contentPadding, onOpenPost)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountButton(accountName: String?, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        if (accountName == null) {
            Icon(Icons.Rounded.AccountCircle, contentDescription = "Account")
        } else {
            Surface(
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        accountName.take(1).uppercase(),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Rounded.CloudOff,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(message, style = MaterialTheme.typography.titleMedium)
        Button(onClick = onRetry) { Text("Retry") }
    }
}

/** Connected button group (M3 Expressive) acting as a single-choice layout switcher. */
@Composable
fun FeedLayoutSwitcher(selected: FeedLayout, onSelect: (FeedLayout) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(
        Triple(FeedLayout.List, Icons.AutoMirrored.Rounded.ViewList, "List"),
        Triple(FeedLayout.Card, Icons.Rounded.ViewAgenda, "Cards"),
        Triple(FeedLayout.Gallery, Icons.Rounded.Dashboard, "Gallery"),
    )
    Row(
        modifier = modifier.padding(end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, (value, icon, label) ->
            LayoutToggle(
                checked = value == selected,
                icon = icon,
                label = label,
                index = index,
                count = options.size,
                onClick = { onSelect(value) },
            )
        }
    }
}

@Composable
private fun LayoutToggle(
    checked: Boolean,
    icon: ImageVector,
    label: String,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        },
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.semantics { role = Role.RadioButton },
    ) {
        Icon(icon, contentDescription = label)
    }
}
