package pt.aguiarvieira.filum.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.dto.Kinds
import pt.aguiarvieira.filum.data.reddit.dto.MultiDto
import pt.aguiarvieira.filum.data.reddit.toCommunities
import pt.aguiarvieira.filum.data.reddit.toCommunity
import pt.aguiarvieira.filum.data.reddit.toCustomFeed
import pt.aguiarvieira.filum.data.reddit.toProfiles
import pt.aguiarvieira.filum.model.Community
import pt.aguiarvieira.filum.model.CustomFeed
import pt.aguiarvieira.filum.model.UserProfile
import java.util.concurrent.ConcurrentHashMap

/** Subscriptions, custom feeds, subreddit details and joining / leaving. */
class CommunityRepository(
    private val api: RedditApi,
    private val json: Json,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val _subscriptions = MutableStateFlow<List<Community>?>(null)

    /** Null until loaded; sorted by name. Empty when logged out. */
    val subscriptions: StateFlow<List<Community>?> = _subscriptions.asStateFlow()

    private val _moderated = MutableStateFlow<Set<String>>(emptySet())

    /** Lower-case names of the subreddits the user moderates. */
    val moderated: StateFlow<Set<String>> = _moderated.asStateFlow()

    fun isModerator(subreddit: String): Boolean = subreddit.lowercase() in _moderated.value

    private val _moderatedNames = MutableStateFlow<List<String>>(emptyList())

    /** The subreddits the user moderates, as Reddit spells them, sorted. */
    val moderatedNames: StateFlow<List<String>> = _moderatedNames.asStateFlow()

    private val _customFeeds = MutableStateFlow<List<CustomFeed>>(emptyList())
    val customFeeds: StateFlow<List<CustomFeed>> = _customFeeds.asStateFlow()

    private val about = ConcurrentHashMap<String, Community>()
    private val refreshLock = Mutex()

    /** Reloads every subscribed community (100 per page) and custom feed. */
    suspend fun refresh(loggedIn: Boolean) = refreshLock.withLock {
        if (!loggedIn) {
            _moderated.value = emptySet()
            _moderatedNames.value = emptyList()
            _subscriptions.value = emptyList()
            _customFeeds.value = emptyList()
            return@withLock
        }
        val all = mutableListOf<Community>()
        var after: String? = null
        var pages = 0
        do {
            val listing = api.mySubreddits(after)
            all += listing.data.children.toCommunities(json)
            after = listing.data.after
            pages++
        } while (after != null && pages < MAX_PAGES)
        all.forEach { about[it.name.lowercase()] = it.copy(isSubscribed = true) }
        _subscriptions.value = all.map { it.copy(isSubscribed = true) }.sortedBy { it.name.lowercase() }
        val modNames = runCatching {
            val names = mutableListOf<String>()
            var modAfter: String? = null
            var modPages = 0
            do {
                val listing = api.moderatedSubreddits(modAfter)
                listing.data.children.toCommunities(json).forEach { names += it.name }
                modAfter = listing.data.after
                modPages++
            } while (modAfter != null && modPages < MAX_PAGES)
            names.sortedBy { it.lowercase() }
        }.getOrDefault(_moderatedNames.value)
        _moderatedNames.value = modNames
        _moderated.value = modNames.map { it.lowercase() }.toSet()
        _customFeeds.value = runCatching {
            api.myMultis()
                .filter { it.kind == "LabeledMulti" }
                .mapNotNull { runCatching { json.decodeFromJsonElement(MultiDto.serializer(), it.data).toCustomFeed() }.getOrNull() }
                .sortedBy { it.displayName.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun cachedAbout(name: String): Community? = about[name.lowercase()]

    suspend fun about(name: String): Community {
        val community = api.subredditAbout(name).toCommunity()
        about[name.lowercase()] = community
        return community
    }

    /** Optimistic: the drawer and headers change at once and go back if Reddit refuses. */
    suspend fun setSubscribed(community: Community, subscribed: Boolean) {
        val before = _subscriptions.value
        apply(community, subscribed)
        try {
            api.setSubscribed(community.name, subscribed)
        } catch (e: Throwable) {
            _subscriptions.value = before
            about[community.name.lowercase()] = community
            throw e
        }
    }

    private fun apply(community: Community, subscribed: Boolean) {
        val updated = community.copy(
            isSubscribed = subscribed,
            subscribers = community.subscribers?.let { if (subscribed) it + 1 else (it - 1).coerceAtLeast(0) },
        )
        about[community.name.lowercase()] = updated
        _subscriptions.update { list ->
            val rest = list.orEmpty().filterNot { it.name.equals(community.name, ignoreCase = true) }
            (if (subscribed) rest + updated else rest).sortedBy { it.name.lowercase() }
        }
    }

    suspend fun searchCommunities(query: String, after: String?, limit: Int): Page<Community> {
        val listing = api.searchSubreddits(query, after, limit)
        val subscribed = _subscriptions.value.orEmpty().map { it.name.lowercase() }.toSet()
        val items = listing.data.children.toCommunities(json)
            .map { if (it.name.lowercase() in subscribed) it.copy(isSubscribed = true) else it }
        items.forEach { about.putIfAbsent(it.name.lowercase(), it) }
        return Page(items, listing.data.after)
    }

    suspend fun searchUsers(query: String, after: String?, limit: Int): Page<UserProfile> {
        val listing = api.searchUsers(query, after, limit)
        return Page(listing.data.children.filter { it.kind == Kinds.ACCOUNT }.toProfiles(json, nowEpochSec()), listing.data.after)
    }

    private companion object {
        const val MAX_PAGES = 10
    }
}
