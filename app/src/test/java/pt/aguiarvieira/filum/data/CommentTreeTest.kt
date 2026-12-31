package pt.aguiarvieira.filum.data

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Vote

class CommentTreeTest {
    private fun c(id: String, parent: String, depth: Int, vararg replies: CommentNode) = CommentNode.Item(
        id = id, depth = depth, fullname = "t1_$id", parentFullname = parent, author = "a", body = id,
        score = 1, scoreHidden = false, ageLabel = "1h", isSubmitter = false, distinguished = null,
        flair = null, vote = Vote.None, isStickied = false, replies = replies.toList(),
    )

    private fun more(id: String, parent: String, depth: Int, count: Int, vararg children: String) =
        CommentNode.More(id = id, depth = depth, parentFullname = parent, count = count, childIds = children.toList())

    private val tree = listOf(
        c("a", "t3_p", 0, c("b", "t1_a", 1, c("c", "t1_b", 2)), more("x", "t1_a", 1, 5, "x", "y")),
        c("d", "t3_p", 0),
    )

    @Test
    fun `flattens depth-first and hides collapsed children`() {
        assertEquals(listOf("a", "b", "c", "x", "d"), CommentTree.flatten(tree, emptySet()).map { it.node.id })
        val collapsed = CommentTree.flatten(tree, setOf("a"))
        assertEquals(listOf("a", "d"), collapsed.map { it.node.id })
        assertEquals(2 + 5, collapsed[0].hiddenCount)
        assertEquals(true, collapsed[0].isCollapsed)
    }

    @Test
    fun `assembles flat morechildren results and replaces the more node`() {
        val flat = listOf(c("x", "t1_a", 1), c("z", "t1_x", 2), c("y", "t1_a", 1))
        val assembled = CommentTree.assemble(flat)
        assertEquals(listOf("x", "y"), assembled.map { it.id })
        assertEquals(listOf("z"), (assembled[0] as CommentNode.Item).replies.map { it.id })

        val target = (tree[0] as CommentNode.Item).replies[1] as CommentNode.More
        val merged = CommentTree.replaceMore(tree, target, assembled)
        assertEquals(listOf("a", "b", "c", "x", "z", "y", "d"), CommentTree.flatten(merged, emptySet()).map { it.node.id })
    }

    @Test
    fun `finds nested comments`() {
        assertEquals("c", CommentTree.find(tree, "c")?.id)
    }
}
