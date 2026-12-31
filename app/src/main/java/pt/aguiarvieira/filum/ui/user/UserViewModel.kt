package pt.aguiarvieira.filum.ui.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.ProfileTab
import pt.aguiarvieira.filum.data.UserRepository
import pt.aguiarvieira.filum.data.listingPager
import pt.aguiarvieira.filum.model.ProfileItem
import pt.aguiarvieira.filum.model.UserProfile

@OptIn(ExperimentalCoroutinesApi::class)
class UserViewModel(
    val name: String,
    val isMe: Boolean,
    initialTab: ProfileTab,
    private val users: UserRepository,
) : ViewModel() {

    val tabs: List<ProfileTab> = ProfileTab.entries.filter { isMe || !it.ownOnly }

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _tab = MutableStateFlow(initialTab.takeIf { it in tabs } ?: ProfileTab.Posts)
    val tab: StateFlow<ProfileTab> = _tab.asStateFlow()

    val items: Flow<PagingData<ProfileItem>> = _tab
        .flatMapLatest { tab ->
            listingPager<ProfileItem>(keyOf = { it.key }) { after, limit -> users.profilePage(name, tab, after, limit) }.flow
        }
        .cachedIn(viewModelScope)

    init {
        loadProfile()
    }

    fun loadProfile() {
        _error.value = null
        viewModelScope.launch {
            runCatching { users.profile(name) }
                .onSuccess { _profile.value = it }
                .onFailure { _error.value = it.message ?: "Couldn't load u/$name" }
        }
    }

    fun setTab(tab: ProfileTab) {
        _tab.value = tab
    }
}
