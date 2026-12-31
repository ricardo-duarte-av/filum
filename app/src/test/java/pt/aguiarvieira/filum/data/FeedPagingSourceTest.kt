package pt.aguiarvieira.filum.data

import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.testing.TestPager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.filum.data.reddit.FeedPage
import pt.aguiarvieira.filum.model.Post

class FeedPagingSourceTest {
    private fun post(id: String) = Post(id = id, subreddit = "s", author = "a", title = id, score = 0, commentCount = 0, ageLabel = "1h")

    @Test
    fun `pages by after cursor and drops duplicates across pages`() = runTest {
        val pages = mapOf(
            null to FeedPage(listOf(post("a"), post("b")), after = "t3_b"),
            "t3_b" to FeedPage(listOf(post("b"), post("c")), after = null),
        )
        val pager = TestPager(PagingConfig(pageSize = 2, enablePlaceholders = false), FeedPagingSource { after, _ -> pages.getValue(after) })

        val first = pager.refresh() as PagingSource.LoadResult.Page
        assertEquals(listOf("a", "b"), first.data.map { it.id })
        assertEquals("t3_b", first.nextKey)

        val second = pager.append() as PagingSource.LoadResult.Page
        assertEquals(listOf("c"), second.data.map { it.id })
        assertNull(second.nextKey)
    }

    @Test
    fun `errors surface as LoadResult Error`() = runTest {
        val pager = TestPager(PagingConfig(pageSize = 2), FeedPagingSource { _, _ -> error("boom") })
        assertTrue(pager.refresh() is PagingSource.LoadResult.Error)
    }

    @Test
    fun `stops when the cursor does not advance`() = runTest {
        val pager = TestPager(
            PagingConfig(pageSize = 2),
            FeedPagingSource { after, _ -> FeedPage(listOf(post("x${after.orEmpty()}")), after = "same") },
        )
        pager.refresh()
        val next = pager.append() as PagingSource.LoadResult.Page
        assertNull(next.nextKey)
    }
}
