package pt.aguiarvieira.filum.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import pt.aguiarvieira.filum.data.reddit.FeedPage
import pt.aguiarvieira.filum.model.Post

/**
 * Reddit listings page with an opaque `after` cursor. Listings can shift while paging (new posts,
 * re-ranking), which makes the same post appear twice; duplicates are dropped so lazy-list keys stay
 * unique.
 */
class FeedPagingSource(
    private val loadPage: suspend (after: String?, limit: Int) -> FeedPage,
) : PagingSource<String, Post>() {

    private val seen = HashSet<String>()

    override suspend fun load(params: LoadParams<String>): LoadResult<String, Post> = try {
        val page = loadPage(params.key, params.loadSize.coerceIn(1, 100))
        val fresh = page.posts.filter { seen.add(it.id) }
        LoadResult.Page(
            data = fresh,
            prevKey = null,
            nextKey = page.after?.takeIf { it != params.key && page.posts.isNotEmpty() },
        )
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        LoadResult.Error(e)
    }

    /** Cursor-based and append-only: always refresh from the top. */
    override fun getRefreshKey(state: PagingState<String, Post>): String? = null
}
