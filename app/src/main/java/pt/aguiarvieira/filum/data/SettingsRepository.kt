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

/** Non-secret user preferences. */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsDataStore

    private val blurNsfwKey = booleanPreferencesKey("blur_nsfw")
    private val blurSpoilersKey = booleanPreferencesKey("blur_spoilers")
    private val defaultLayoutKey = stringPreferencesKey("layout_default")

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
