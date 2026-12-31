package pt.aguiarvieira.filum.ui.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import pt.aguiarvieira.filum.data.CommunityRepository
import pt.aguiarvieira.filum.data.Page
import pt.aguiarvieira.filum.data.PostRepository
import pt.aguiarvieira.filum.data.listingPager
import pt.aguiarvieira.filum.data.reddit.RedditApi
import pt.aguiarvieira.filum.data.reddit.SearchSort
import pt.aguiarvieira.filum.data.reddit.TimeRange
import pt.aguiarvieira.filum.model.Community
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.UserProfile

enum class SearchTab(val label: String) { Posts("Posts"), Communities("Communities"), Users("Users") }

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    initialQuery: String,
    /** Restricts post search to one subreddit (and hides the other tabs). */
    val subreddit: String?,
    private val api: RedditApi,
    private val posts: PostRepository,
    private val communities: CommunityRepository,
) : ViewModel() {

    val query = TextFieldState(initialQuery)

    private val _submitted = MutableStateFlow(initialQuery.trim())
    val submitted: StateFlow<String> = _submitted.asStateFlow()

    private val _tab = MutableStateFlow(SearchTab.Posts)
    val tab: StateFlow<SearchTab> = _tab.asStateFlow()

    private val _sort = MutableStateFlow(SearchSort.Relevance)
    val sort: StateFlow<SearchSort> = _sort.asStateFlow()

    private val _time = MutableStateFlow(TimeRange.All)
    val time: StateFlow<TimeRange> = _time.asStateFlow()

    fun submit() {
        _submitted.value = query.text.toString().trim()
    }

    fun setTab(tab: SearchTab) {
        _tab.value = tab
    }

    fun setSort(sort: SearchSort) {
        _sort.value = sort
    }

    fun setTime(time: TimeRange) {
        _time.value = time
    }

    val postResults: Flow<PagingData<Post>> = combine(_submitted, _sort, _time, ::Triple)
        .flatMapLatest { (q, sort, time) ->
            if (q.isBlank()) {
                flowOf(PagingData.empty())
            } else {
                listingPager<Post>(keyOf = { it.id }) { after, limit ->
                    val page = posts.toPosts(api.searchPosts(q, subreddit, sort, time, after, limit))
                    Page(page.posts, page.after)
                }.flow
            }
        }
        .cachedIn(viewModelScope)

    val communityResults: Flow<PagingData<Community>> = _submitted
        .flatMapLatest { q ->
            if (q.isBlank() || subreddit != null) {
                flowOf(PagingData.empty())
            } else {
                listingPager<Community>(keyOf = { it.name.lowercase() }) { after, limit -> communities.searchCommunities(q, after, limit) }.flow
            }
        }
        .cachedIn(viewModelScope)

    val userResults: Flow<PagingData<UserProfile>> = _submitted
        .flatMapLatest { q ->
            if (q.isBlank() || subreddit != null) {
                flowOf(PagingData.empty())
            } else {
                listingPager<UserProfile>(keyOf = { it.name.lowercase() }) { after, limit -> communities.searchUsers(q, after, limit) }.flow
            }
        }
        .cachedIn(viewModelScope)
}
