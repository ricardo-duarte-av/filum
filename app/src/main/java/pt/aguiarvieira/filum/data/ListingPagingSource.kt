package pt.aguiarvieira.filum.data

import androidx.paging.PagingSource
import androidx.paging.PagingState

/** One page of a Reddit listing: items and the `after` cursor. */
data class Page<T>(val items: List<T>, val after: String?)

/**
 * Any cursor-paged Reddit listing (search, profiles, inbox). Drops items already seen, because
 * listings shift while paging and lazy-list keys must stay unique.
 */
class ListingPagingSource<T : Any>(
    private val keyOf: (T) -> String,
    private val loadPage: suspend (after: String?, limit: Int) -> Page<T>,
) : PagingSource<String, T>() {

    private val seen = HashSet<String>()

    override suspend fun load(params: LoadParams<String>): LoadResult<String, T> = try {
        val page = loadPage(params.key, params.loadSize.coerceIn(1, 100))
        LoadResult.Page(
            data = page.items.filter { seen.add(keyOf(it)) },
            prevKey = null,
            nextKey = page.after?.takeIf { it != params.key && page.items.isNotEmpty() },
        )
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        LoadResult.Error(e)
    }

    override fun getRefreshKey(state: PagingState<String, T>): String? = null
}

fun <T : Any> listingPager(
    keyOf: (T) -> String,
    pageSize: Int = 25,
    loadPage: suspend (after: String?, limit: Int) -> Page<T>,
) = androidx.paging.Pager(
    config = androidx.paging.PagingConfig(pageSize = pageSize, initialLoadSize = pageSize, prefetchDistance = pageSize / 2, enablePlaceholders = false),
    pagingSourceFactory = { ListingPagingSource(keyOf, loadPage) },
)
