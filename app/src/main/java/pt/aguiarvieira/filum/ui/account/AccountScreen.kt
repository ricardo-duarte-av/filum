package pt.aguiarvieira.filum.ui.account

import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material.icons.rounded.VisibilityOff
import pt.aguiarvieira.filum.data.ContentFilters
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.reddit.RateLimit
import pt.aguiarvieira.filum.di.LocalAppContainer

@Composable
fun AccountRoute(onBack: () -> Unit, onChangeClient: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by container.auth.state.collectAsStateWithLifecycle(initialValue = null)
    val rateLimit by container.http.rateLimit.collectAsStateWithLifecycle()
    val filters by container.settings.contentFilters.collectAsStateWithLifecycle(initialValue = ContentFilters())

    AccountScreen(
        username = state?.username,
        clientId = state?.client?.clientId,
        rateLimit = rateLimit,
        onBack = onBack,
        onChangeClient = onChangeClient,
        onLogin = {
            scope.launch {
                runCatching { container.auth.beginLogin() }
                    .onSuccess { url ->
                        CustomTabsIntent.Builder()
                            .setShowTitle(true)
                            .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                            .build()
                            .launchUrl(context, Uri.parse(url))
                    }
                    .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
            }
        },
        onLogout = { scope.launch { container.auth.logout() } },
        filters = filters,
        onBlurNsfwChange = { scope.launch { container.settings.setBlurNsfw(it) } },
        onBlurSpoilersChange = { scope.launch { container.settings.setBlurSpoilers(it) } },
    )
}

@Composable
fun AccountScreen(
    username: String?,
    clientId: String?,
    rateLimit: RateLimit,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onChangeClient: () -> Unit,
    modifier: Modifier = Modifier,
    filters: ContentFilters = ContentFilters(),
    onBlurNsfwChange: (Boolean) -> Unit = {},
    onBlurSpoilersChange: (Boolean) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Account") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    color = if (username != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(112.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            username?.take(1)?.uppercase() ?: "?",
                            style = MaterialTheme.typography.displayMediumEmphasized,
                        )
                    }
                }
                Text(
                    username?.let { "u/$it" } ?: "Not logged in",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Text(
                    if (username != null) "Logged in with Reddit" else "Browsing anonymously",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (username == null) {
                    Button(
                        onClick = onLogin,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(56.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                        Text("  Log in with Reddit", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    OutlinedButton(onClick = onLogout, shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Text("  Log out")
                    }
                }
            }
            ListItem(
                supportingContent = { Text(clientId?.let(::maskClientId) ?: "Not configured") },
                leadingContent = { Icon(Icons.Rounded.Key, contentDescription = null) },
                trailingContent = { OutlinedButton(onClick = onChangeClient) { Text("Change") } },
            ) { Text("Reddit API client") }
            ListItem(
                supportingContent = {
                    Text(
                        rateLimit.remaining?.let { "${it.toInt()} left in this window · ${rateLimit.used} used" }
                            ?: "No requests yet",
                    )
                },
                leadingContent = { Icon(Icons.Rounded.Speed, contentDescription = null) },
            ) { Text("API requests") }
            Text(
                "Content",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 24.dp, top = 16.dp),
            )
            ListItem(
                onClick = { onBlurNsfwChange(!filters.blurNsfw) },
                supportingContent = { Text("Tap a blurred image to reveal it") },
                leadingContent = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                trailingContent = { Switch(checked = filters.blurNsfw, onCheckedChange = onBlurNsfwChange) },
            ) { Text("Blur NSFW media") }
            ListItem(
                onClick = { onBlurSpoilersChange(!filters.blurSpoilers) },
                leadingContent = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                trailingContent = { Switch(checked = filters.blurSpoilers, onCheckedChange = onBlurSpoilersChange) },
            ) { Text("Blur spoilers") }
        }
    }
}

private fun maskClientId(id: String): String =
    if (id.length <= 6) id else id.take(4) + "•".repeat(6) + id.takeLast(2)
