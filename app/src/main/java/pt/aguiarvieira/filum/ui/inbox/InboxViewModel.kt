package pt.aguiarvieira.filum.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.InboxTab
import pt.aguiarvieira.filum.data.Messenger
import pt.aguiarvieira.filum.data.UserRepository
import pt.aguiarvieira.filum.data.listingPager
import pt.aguiarvieira.filum.model.InboxMessage

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModel(
    private val users: UserRepository,
    private val messenger: Messenger,
) : ViewModel() {

    private val _tab = MutableStateFlow(InboxTab.All)
    val tab: StateFlow<InboxTab> = _tab.asStateFlow()

    /** Marked read in this session (the listing still says "new" until it's refetched). */
    private val read = MutableStateFlow<Set<String>>(emptySet())

    private val _refreshSignal = MutableStateFlow(0)

    val messages: Flow<PagingData<InboxMessage>> = combine(_tab, _refreshSignal) { tab, _ -> tab }
        .flatMapLatest { tab ->
            listingPager<InboxMessage>(keyOf = { it.fullname }) { after, limit -> users.inboxPage(tab, after, limit) }.flow
        }
        .cachedIn(viewModelScope)
        .combine(read) { data, readNames -> data.map { if (it.fullname in readNames) it.copy(isNew = false) else it } }

    fun setTab(tab: InboxTab) {
        _tab.value = tab
    }

    fun markRead(message: InboxMessage) {
        if (!message.isNew || message.fullname in read.value) return
        read.value = read.value + message.fullname
        viewModelScope.launch { runCatching { users.markRead(listOf(message)) } }
    }

    fun markAllRead() {
        viewModelScope.launch {
            runCatching { users.markAllRead() }
                .onSuccess {
                    messenger.show("All caught up")
                    _refreshSignal.value++
                }
                .onFailure { messenger.error(it) }
        }
    }
}
