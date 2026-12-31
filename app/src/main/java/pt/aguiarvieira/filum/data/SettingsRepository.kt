package pt.aguiarvieira.filum.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pt.aguiarvieira.filum.model.FeedLayout

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class ContentFilters(val blurNsfw: Boolean = true, val blurSpoilers: Boolean = true)

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark") }

/** How the app looks: light/dark, pure black, wallpaper colours, image-coloured cards. */
data class Appearance(
    val themeMode: ThemeMode = ThemeMode.System,
    val pureBlack: Boolean = false,
    val dynamicColor: Boolean = true,
    val imageColors: Boolean = true,
)

/** Non-secret user preferences. */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsDataStore

    private val blurNsfwKey = booleanPreferencesKey("blur_nsfw")
    private val blurSpoilersKey = booleanPreferencesKey("blur_spoilers")
    private val defaultLayoutKey = stringPreferencesKey("layout_default")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val pureBlackKey = booleanPreferencesKey("pure_black")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val imageColorsKey = booleanPreferencesKey("image_colors")

    val appearance: Flow<Appearance> = store.data
        .map { prefs ->
            Appearance(
                themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[themeModeKey] } ?: ThemeMode.System,
                pureBlack = prefs[pureBlackKey] ?: false,
                dynamicColor = prefs[dynamicColorKey] ?: true,
                imageColors = prefs[imageColorsKey] ?: true,
            )
        }
        .distinctUntilChanged()

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[themeModeKey] = mode.name }
    suspend fun setPureBlack(value: Boolean) = store.edit { it[pureBlackKey] = value }
    suspend fun setDynamicColor(value: Boolean) = store.edit { it[dynamicColorKey] = value }
    suspend fun setImageColors(value: Boolean) = store.edit { it[imageColorsKey] = value }

    private fun layoutKey(feedId: String) = stringPreferencesKey("layout:$feedId")

    val contentFilters: Flow<ContentFilters> = store.data
        .map { ContentFilters(it[blurNsfwKey] ?: true, it[blurSpoilersKey] ?: true) }
        .distinctUntilChanged()

    /** Layout remembered for this feed, falling back to the last layout chosen anywhere. */
    fun layoutFor(feedId: String): Flow<FeedLayout> = store.data
        .map { prefs -> (prefs[layoutKey(feedId)] ?: prefs[defaultLayoutKey]).toLayout() }
        .distinctUntilChanged()

    suspend fun setLayout(feedId: String, layout: FeedLayout) {
        store.edit {
            it[layoutKey(feedId)] = layout.name
            it[defaultLayoutKey] = layout.name
        }
    }

    suspend fun setBlurNsfw(value: Boolean) = store.edit { it[blurNsfwKey] = value }
    suspend fun setBlurSpoilers(value: Boolean) = store.edit { it[blurSpoilersKey] = value }

    private fun String?.toLayout(): FeedLayout =
        FeedLayout.entries.firstOrNull { it.name == this } ?: FeedLayout.Card
}
