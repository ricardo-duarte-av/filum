package pt.aguiarvieira.filum.ui.mod

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.ALL_MODERATED
import pt.aguiarvieira.filum.data.InteractionRepository
import pt.aguiarvieira.filum.data.Messenger
import pt.aguiarvieira.filum.data.ModRelation
import pt.aguiarvieira.filum.data.ModRepository
import pt.aguiarvieira.filum.data.listingPager
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuth
import pt.aguiarvieira.filum.model.ModItem
import pt.aguiarvieira.filum.model.ModLogEntry
import pt.aguiarvieira.filum.model.ModQueue
import pt.aguiarvieira.filum.model.ModmailConversation
import pt.aguiarvieira.filum.model.ModmailFilter
import pt.aguiarvieira.filum.model.RelUser

/** The workspace's tabs, most used first. [queue] is set for post/comment queues. */
enum class ModTab(val label: String, val queue: ModQueue? = null) {
    Queue("Queue", ModQueue.Queue),
    Modmail("Modmail"),
    Reports("Reports", ModQueue.Reports),
    Unmoderated("Unmoderated", ModQueue.Unmoderated),
    Log("Mod log"),
    Users("Users"),
    Spam("Spam", ModQueue.Spam),
    Edited("Edited", ModQueue.Edited),
}

@OptIn(ExperimentalCoroutinesApi::class)
class ModViewModel(
    initialSubreddit: String?,
    private val repo: ModRepository,
    private val interactions: InteractionRepository,
    private val api: RedditApi,
    private val auth: RedditAuth,
    private val messenger: Messenger,
) : ViewModel() {

    /** Null: every subreddit the user moderates. */
    private val _subreddit = MutableStateFlow(initialSubreddit)
    val subreddit: StateFlow<String?> = _subreddit.asStateFlow()

    private val _tab = MutableStateFlow(ModTab.Queue)
    val tab: StateFlow<ModTab> = _tab.asStateFlow()

    private val _modmailFilter = MutableStateFlow(ModmailFilter.New)
    val modmailFilter: StateFlow<ModmailFilter> = _modmailFilter.asStateFlow()

    private val _relation = MutableStateFlow(ModRelation.Banned)
    val relation: StateFlow<ModRelation> = _relation.asStateFlow()

    /** Items dealt with here, hidden from the queues at once. */
    private val handled = MutableStateFlow<Set<String>>(emptySet())
    private val lifted = MutableStateFlow<Set<String>>(emptySet())

    private val _needsLogin = MutableStateFlow(false)

    /** This login predates the moderator scopes: logging in again grants them. */
    val needsLogin: StateFlow<Boolean> = _needsLogin.asStateFlow()

    val queueItems: Flow<PagingData<ModItem>> = combine(_subreddit, _tab) { sub, tab -> (sub ?: ALL_MODERATED) to (tab.queue ?: ModQueue.Queue) }
        .flatMapLatest { (sub, queue) -> listingPager<ModItem>(keyOf = { it.key }) { after, limit -> repo.queuePage(sub, queue, after, limit) }.flow }
        .cachedIn(viewModelScope)
        .combine(handled) { data, done -> data.filter { it.key !in done } }

    val modmail: Flow<PagingData<ModmailConversation>> = combine(_subreddit, _modmailFilter) { sub, filter -> sub to filter }
        .flatMapLatest { (sub, filter) ->
            listingPager<ModmailConversation>(keyOf = { it.id }) { after, limit -> repo.modmailPage(sub?.let(::listOf), filter, after, limit) }.flow
        }
        .cachedIn(viewModelScope)

    val log: Flow<PagingData<ModLogEntry>> = _subreddit
        .flatMapLatest { sub -> listingPager<ModLogEntry>(keyOf = { it.id }) { after, limit -> repo.logPage(sub ?: ALL_MODERATED, after, limit) }.flow }
        .cachedIn(viewModelScope)

    /** Banned / muted users need one subreddit: Reddit has no combined list. */
    val relUsers: Flow<PagingData<RelUser>> = combine(_subreddit, _relation) { sub, relation -> sub to relation }
        .flatMapLatest { (sub, relation) ->
            if (sub == null) kotlinx.coroutines.flow.flowOf(PagingData.empty())
            else listingPager<RelUser>(keyOf = { it.name }) { after, limit -> repo.relPage(sub, relation, after, limit) }.flow
        }
        .cachedIn(viewModelScope)
        .combine(lifted) { data, gone -> data.filter { it.name !in gone } }

    init {
        viewModelScope.launch { _needsLogin.value = runCatching { !auth.hasModScopes() }.getOrDefault(false) }
        viewModelScope.launch { repo.refreshUnread(true) }
    }

    fun setSubreddit(name: String?) = _subreddit.update { name }
    fun setTab(tab: ModTab) = _tab.update { tab }
    fun setModmailFilter(filter: ModmailFilter) = _modmailFilter.update { filter }
    fun setRelation(relation: ModRelation) = _relation.update { relation }

    fun approve(item: ModItem) = act(item, "Approved") { api.approve(item.fullname) }
    fun remove(item: ModItem, spam: Boolean) = act(item, if (spam) "Removed as spam" else "Removed") { api.remove(item.fullname, spam) }

    /** Removal with a reason and / or a message to the author. */
    fun remove(item: ModItem, removal: Removal) = act(item, "Removed") {
        repo.remove(item.fullname, removal.reason, removal.message, removal.notice, removal.note)
    }

    private fun act(item: ModItem, done: String, call: suspend () -> Unit) {
        handled.update { it + item.key }
        viewModelScope.launch {
            runCatching { interactions.moderate(call) }
                .onSuccess { messenger.show(done) }
                .onFailure { e ->
                    handled.update { it - item.key }
                    messenger.error(e)
                }
        }
    }

    /** Bans [name] in [subreddit]; [days] null = permanent. */
    fun ban(subreddit: String, name: String, days: Int?, reason: String?, message: String?, note: String?) = viewModelScope.launch {
        runCatching { interactions.moderate { repo.ban(subreddit, name, days, reason, message, note) } }
            .onSuccess {
                lifted.update { it - name }
                messenger.show("Banned u/$name from r/$subreddit")
            }
            .onFailure(messenger::error)
    }

    fun mute(subreddit: String, name: String, note: String?) = viewModelScope.launch {
        runCatching { interactions.moderate { repo.mute(subreddit, name, note) } }
            .onSuccess {
                lifted.update { it - name }
                messenger.show("Muted u/$name in r/$subreddit")
            }
            .onFailure(messenger::error)
    }

    fun lift(user: RelUser) {
        val sub = _subreddit.value ?: return
        val relation = _relation.value
        lifted.update { it + user.name }
        viewModelScope.launch {
            runCatching { interactions.moderate { repo.lift(sub, user.name, relation) } }
                .onSuccess { messenger.show(if (relation == ModRelation.Banned) "Unbanned u/${user.name}" else "Unmuted u/${user.name}") }
                .onFailure { e ->
                    lifted.update { it - user.name }
                    messenger.error(e)
                }
        }
    }
}
