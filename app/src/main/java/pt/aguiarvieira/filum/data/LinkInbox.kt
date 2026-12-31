package pt.aguiarvieira.filum.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Links handed to Filum by other apps (reddit.com, redd.it, redgifs…). Held until the navigation host
 * is up (setup may still be on screen), then taken once.
 */
class LinkInbox {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    fun offer(url: String) {
        _pending.value = url
    }

    fun take(): String? = _pending.value.also { _pending.value = null }
}
