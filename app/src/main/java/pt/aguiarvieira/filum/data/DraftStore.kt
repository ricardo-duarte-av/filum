package pt.aguiarvieira.filum.data

import java.util.concurrent.ConcurrentHashMap

/**
 * Unsent text per composer target, so backing out of a reply (or the app being recreated) never
 * throws text away. Kept in memory for the life of the process.
 */
class DraftStore {
    private val drafts = ConcurrentHashMap<String, String>()

    operator fun get(key: String): String? = drafts[key]

    operator fun set(key: String, text: String) {
        if (text.isBlank()) drafts.remove(key) else drafts[key] = text
    }

    /** Starts an edit from the current text unless there's already an unsent edit. */
    fun seed(key: String, text: String) {
        drafts.putIfAbsent(key, text)
    }

    fun clear(key: String) {
        drafts.remove(key)
    }
}
