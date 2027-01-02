package pt.aguiarvieira.filum.data.reddit.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

interface AuthStore {
    val state: Flow<AuthState>
    suspend fun update(transform: (AuthState) -> AuthState): AuthState
}

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

/** Whole [AuthState] is serialized and encrypted as a single DataStore value (excluded from backup). */
class EncryptedAuthStore(
    context: Context,
    private val box: SecretBox,
    private val json: Json,
) : AuthStore {
    private val dataStore = context.applicationContext.authDataStore
    private val key = stringPreferencesKey("state")

    override val state: Flow<AuthState> = dataStore.data.map { decode(it[key]) }

    override suspend fun update(transform: (AuthState) -> AuthState): AuthState {
        var result = AuthState()
        dataStore.edit { prefs ->
            result = transform(decode(prefs[key]))
            prefs[key] = box.encrypt(json.encodeToString(AuthState.serializer(), result))
        }
        return result
    }

    private fun decode(raw: String?): AuthState {
        val plain = raw?.let(box::decrypt) ?: return AuthState()
        return runCatching { json.decodeFromString(AuthState.serializer(), plain) }.getOrDefault(AuthState())
    }
}

/**
 * Uses [default] (a personal build's baked-in client) whenever no client is stored. The first
 * update saves it, so a public build installed over a personal one keeps working.
 */
class DefaultClientAuthStore(private val inner: AuthStore, private val default: ClientCredentials?) : AuthStore {
    private fun AuthState.withDefault() = if (client == null && default != null) copy(client = default) else this

    override val state: Flow<AuthState> = inner.state.map { it.withDefault() }

    override suspend fun update(transform: (AuthState) -> AuthState): AuthState =
        inner.update { transform(it.withDefault()) }.withDefault()
}
