package pt.aguiarvieira.filum.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.BuildConfig
import pt.aguiarvieira.filum.R
import pt.aguiarvieira.filum.ui.common.readableWidth
import pt.aguiarvieira.filum.ui.markdown.openInCustomTab

private const val REPO = "https://github.com/ricardo-duarte-av/filum"

/** A third-party library shipped in the app, with its licence. */
data class Library(val name: String, val by: String, val licence: String, val url: String)

val Libraries = listOf(
    Library("Jetpack Compose & Material 3", "Google / AOSP", "Apache-2.0", "https://developer.android.com/jetpack/compose"),
    Library("AndroidX (Navigation 3, Paging, Lifecycle, DataStore, Browser, Core)", "Google / AOSP", "Apache-2.0", "https://developer.android.com/jetpack/androidx"),
    Library("Media3 ExoPlayer", "Google / AOSP", "Apache-2.0", "https://github.com/androidx/media"),
    Library("Kotlin, kotlinx.coroutines, kotlinx.serialization", "JetBrains", "Apache-2.0", "https://kotlinlang.org"),
    Library("Ktor", "JetBrains", "Apache-2.0", "https://ktor.io"),
    Library("OkHttp", "Square", "Apache-2.0", "https://square.github.io/okhttp/"),
    Library("Coil", "Coil contributors", "Apache-2.0", "https://coil-kt.github.io/coil/"),
    Library("Telephoto", "Saket Narayan", "Apache-2.0", "https://github.com/saket/telephoto"),
    Library("Multiplatform Markdown Renderer", "Mike Penz", "Apache-2.0", "https://github.com/mikepenz/multiplatform-markdown-renderer"),
    Library("intellij-markdown", "JetBrains", "Apache-2.0", "https://github.com/JetBrains/markdown"),
    Library("MaterialKolor material-color-utilities", "Jordon de Hoog (port of Google's library)", "MIT / Apache-2.0", "https://github.com/jordond/MaterialKolor"),
)

@Composable
fun AboutRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    AboutScreen(onBack = onBack, onOpen = { openInCustomTab(context, it) })
}

@Composable
fun AboutScreen(onBack: () -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("About") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .readableWidth()
                .padding(bottom = 24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            ) {
                AppMark()
                Text("Filum", style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.padding(top = 12.dp))
                Text(
                    "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "A Material 3 Expressive client for Reddit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            ListItem(
                onClick = { onOpen(REPO) },
                leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                supportingContent = { Text("github.com/ricardo-duarte-av/filum") },
            ) { Text("Source code") }
            ListItem(
                onClick = { onOpen("$REPO/issues") },
                leadingContent = { Icon(Icons.Rounded.BugReport, contentDescription = null) },
                supportingContent = { Text("Bugs and ideas on GitHub") },
            ) { Text("Report an issue") }
            ListItem(
                onClick = { onOpen("$REPO/blob/main/LICENSE") },
                leadingContent = { Icon(Icons.Rounded.Gavel, contentDescription = null) },
                supportingContent = { Text("Free software: GNU General Public License v3.0") },
            ) { Text("Licence") }
            ListItem(
                leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                supportingContent = { Text("Filum is not made, endorsed or supported by Reddit. Reddit is a trademark of Reddit, Inc.") },
            ) { Text("Unofficial app") }

            Text(
                "Open-source libraries",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp),
            )
            Libraries.forEach { lib ->
                ListItem(
                    onClick = { onOpen(lib.url) },
                    supportingContent = { Text("${lib.by} · ${lib.licence}") },
                ) { Text(lib.name) }
            }
            ListItem(
                onClick = { onOpen("https://www.apache.org/licenses/LICENSE-2.0") },
                supportingContent = { Text("Full text of the licence most of these use") },
            ) { Text("Apache License 2.0") }
        }
    }
}

/** The launcher icon, drawn in-app: thread bubble on the brand gradient, in an expressive cookie shape. */
@Composable
private fun AppMark() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(112.dp)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(Brush.linearGradient(listOf(Color(0xFFC4582E), Color(0xFF7A2A12)))),
    ) {
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(168.dp))
    }
}
