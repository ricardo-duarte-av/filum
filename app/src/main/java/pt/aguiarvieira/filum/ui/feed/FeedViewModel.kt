package pt.aguiarvieira.filum.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import androidx.paging.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.ContentFilters
import pt.aguiarvieira.filum.data.FeedPagingSource
import pt.aguiarvieira.filum.data.PostRepository
import pt.aguiarvieira.filum.data.SettingsRepository
import pt.aguiarvieira.filum.data.reddit.FeedSort
import pt.aguiarvieira.filum.data.reddit.TimeRange
import pt.aguiarvieira.filum.model.FeedLayout
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.model.Post

data class SortSelection(val sort: FeedSort, val time: TimeRange? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel(
    val feed: FeedTarget,
    private val repository: PostRepository,
    private val settings: SettingsRepository,
    hidden: Flow<Set<String>> = kotlinx.coroutines.flow.flowOf(emptySet()),
) : ViewModel() {

    private val _sort = MutableStateFlow(SortSelection(if (feed is FeedTarget.Home) FeedSort.Best else FeedSort.Hot))
    val sort: StateFlow<SortSelection> = _sort.asStateFlow()

    val posts: Flow<PagingData<Post>> = _sort
        .flatMapLatest { selection ->
            Pager(
                config = PagingConfig(
                    pageSize = PAGE_SIZE,
                    initialLoadSize = PAGE_SIZE,
                    prefetchDistance = PAGE_SIZE / 2,
                    enablePlaceholders = false,
                ),
                pagingSourceFactory = {
                    FeedPagingSource { after, limit ->
                        repository.feedPage(feed.subreddit, selection.sort, selection.time, after, limit)
                    }
                },
            ).flow
        }
        .cachedIn(viewModelScope)
        // Hidden / deleted posts drop out without refetching the feed.
        .combine(hidden) { data, hiddenNames -> if (hiddenNames.isEmpty()) data else data.filter { it.fullname !in hiddenNames } }

    /** Null until the remembered layout has been read (avoids a layout flash on open). */
    val layout: StateFlow<FeedLayout?> = settings.layoutFor(feed.id)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val filters: StateFlow<ContentFilters> = settings.contentFilters
        .stateIn(viewModelScope, SharingStarted.Eagerly, ContentFilters())

    fun setSort(sort: FeedSort, time: TimeRange?) {
        _sort.value = SortSelection(sort, if (sort.hasTimeRange) time ?: TimeRange.Day else null)
    }

    fun setLayout(layout: FeedLayout) {
        viewModelScope.launch { settings.setLayout(feed.id, layout) }
    }

    private companion object {
        const val PAGE_SIZE = 25
    }
}
