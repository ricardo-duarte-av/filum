package pt.aguiarvieira.filum.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Info
import pt.aguiarvieira.filum.BuildConfig
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.Appearance
import pt.aguiarvieira.filum.data.ContentFilters
import pt.aguiarvieira.filum.data.ThemeMode
import pt.aguiarvieira.filum.di.LocalAppContainer

@Composable
fun SettingsRoute(onBack: () -> Unit, onAbout: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val settings = container.settings
    val scope = rememberCoroutineScope()
    val appearance by settings.appearance.collectAsStateWithLifecycle(initialValue = Appearance())
    val filters by settings.contentFilters.collectAsStateWithLifecycle(initialValue = ContentFilters())
    SettingsScreen(
        appearance = appearance,
        filters = filters,
        onBack = onBack,
        onThemeMode = { scope.launch { settings.setThemeMode(it) } },
        onPureBlack = { scope.launch { settings.setPureBlack(it) } },
        onDynamicColor = { scope.launch { settings.setDynamicColor(it) } },
        onImageColors = { scope.launch { settings.setImageColors(it) } },
        onBlurNsfw = { scope.launch { settings.setBlurNsfw(it) } },
        onBlurSpoilers = { scope.launch { settings.setBlurSpoilers(it) } },
        onAbout = onAbout,
    )
}

@Composable
fun SettingsScreen(
    appearance: Appearance,
    filters: ContentFilters,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onPureBlack: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onImageColors: (Boolean) -> Unit,
    onBlurNsfw: (Boolean) -> Unit,
    onBlurSpoilers: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onAbout: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                .padding(bottom = 24.dp),
        ) {
            Section("Appearance")
            ThemeModePicker(appearance.themeMode, onThemeMode, Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            SwitchRow(
                title = "Pure black",
                summary = "True black backgrounds in dark theme, for OLED screens",
                icon = Icons.Rounded.Contrast,
                checked = appearance.pureBlack,
                onCheckedChange = onPureBlack,
                enabled = appearance.themeMode != ThemeMode.Light,
            )
            SwitchRow(
                title = "Wallpaper colours",
                summary = "Take the app's colours from your wallpaper",
                icon = Icons.Rounded.Palette,
                checked = appearance.dynamicColor,
                onCheckedChange = onDynamicColor,
            )
            SwitchRow(
                title = "Colour cards from their images",
                summary = "Each post with an image wears that image's colours",
                icon = Icons.Rounded.Image,
                checked = appearance.imageColors,
                onCheckedChange = onImageColors,
            )
            Section("Content")
            SwitchRow(
                title = "Blur NSFW media",
                summary = "Tap a blurred image to reveal it",
                icon = Icons.Rounded.VisibilityOff,
                checked = filters.blurNsfw,
                onCheckedChange = onBlurNsfw,
            )
            SwitchRow(
                title = "Blur spoilers",
                summary = null,
                icon = Icons.Rounded.VisibilityOff,
                checked = filters.blurSpoilers,
                onCheckedChange = onBlurSpoilers,
            )
            Section("Filum")
            ListItem(
                onClick = onAbout,
                leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                supportingContent = { Text("Version ${BuildConfig.VERSION_NAME}, source code, licences") },
            ) { Text("About") }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    summary: String?,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    ListItem(
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        leadingContent = { Icon(icon, contentDescription = null) },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled) },
    ) { Text(title) }
}

/** System / Light / Dark as a connected button group. */
@Composable
private fun ThemeModePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(
        ThemeMode.System to Icons.Rounded.PhoneAndroid,
        ThemeMode.Light to Icons.Rounded.LightMode,
        ThemeMode.Dark to Icons.Rounded.DarkMode,
    )
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, (mode, icon) ->
            ToggleButton(
                checked = mode == selected,
                onCheckedChange = { onSelect(mode) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
            ) {
                Icon(icon, contentDescription = null)
                Text("  ${mode.label}")
            }
        }
    }
}
