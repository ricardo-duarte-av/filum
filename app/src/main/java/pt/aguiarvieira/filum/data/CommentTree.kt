package pt.aguiarvieira.filum.data

import androidx.compose.runtime.Immutable
import pt.aguiarvieira.filum.model.CommentNode

/** A visible row of the flattened thread. */
@Immutable
data class CommentRow(
    val node: CommentNode,
    val isCollapsed: Boolean = false,
    /** Comments hidden under a collapsed item (approximate when "more" nodes are involved). */
    val hiddenCount: Int = 0,
) {
    val key: String get() = rowKey(node)
}

fun rowKey(node: CommentNode): String = when (node) {
    is CommentNode.Item -> "c:${node.id}"
    is CommentNode.More -> "m:${node.parentFullname}:${node.id}"
}

object CommentTree {

    /** Depth-first, skipping the children of collapsed comments. */
    fun flatten(roots: List<CommentNode>, collapsed: Set<String>): List<CommentRow> = buildList {
        fun walk(nodes: List<CommentNode>) {
            for (node in nodes) {
                if (node is CommentNode.Item && node.id in collapsed) {
                    add(CommentRow(node, isCollapsed = true, hiddenCount = countDescendants(node)))
                } else {
                    add(CommentRow(node))
                    if (node is CommentNode.Item) walk(node.replies)
                }
            }
        }
        walk(roots)
    }

    fun countDescendants(item: CommentNode.Item): Int = item.replies.sumOf { child ->
        when (child) {
            is CommentNode.Item -> 1 + countDescendants(child)
            is CommentNode.More -> child.count
        }
    }

    /**
     * Rebuilds a flat `morechildren` result into subtrees, using each node's parent fullname.
     * Nodes whose parent isn't in the batch are roots (they replace the "more" node).
     */
    fun assemble(flat: List<CommentNode>): List<CommentNode> {
        val byParent = flat.groupBy { parentOf(it) }
        val names = flat.mapNotNull { (it as? CommentNode.Item)?.fullname }.toSet()
        fun build(node: CommentNode): CommentNode = when (node) {
            is CommentNode.Item -> node.copy(
                replies = node.replies + byParent[node.fullname].orEmpty().map(::build),
            )
            is CommentNode.More -> node
        }
        return flat.filter { parentOf(it) !in names }.map(::build)
    }

    /** Replaces the "more" node identified by [more] with [replacement], wherever it is. */
    fun replaceMore(
        roots: List<CommentNode>,
        more: CommentNode.More,
        replacement: List<CommentNode>,
    ): List<CommentNode> {
        val target = rowKey(more)
        fun transform(nodes: List<CommentNode>): List<CommentNode> = nodes.flatMap { node ->
            when {
                node is CommentNode.More && rowKey(node) == target -> replacement
                node is CommentNode.Item && node.replies.isNotEmpty() -> listOf(node.copy(replies = transform(node.replies)))
                else -> listOf(node)
            }
        }
        return transform(roots)
    }

    /** Applies [transform] to the comment whose fullname matches, wherever it is. */
    fun updateItem(
        roots: List<CommentNode>,
        fullname: String,
        transform: (CommentNode.Item) -> CommentNode.Item,
    ): List<CommentNode> {
        var found = false
        fun walk(nodes: List<CommentNode>): List<CommentNode> = nodes.map { node ->
            when {
                found || node !is CommentNode.Item -> node
                node.fullname == fullname -> {
                    found = true
                    transform(node)
                }
                node.replies.isEmpty() -> node
                else -> node.copy(replies = walk(node.replies))
            }
        }
        return walk(roots)
    }

    /**
     * Puts a new reply first under its parent: top level when [parentFullname] is the post, or
     * under that comment, one level deeper. Returns null when the parent isn't loaded.
     */
    fun insertReply(
        roots: List<CommentNode>,
        postFullname: String,
        parentFullname: String,
        reply: CommentNode.Item,
    ): List<CommentNode>? {
        if (parentFullname == postFullname) return listOf(reply.copy(depth = 0)) + roots
        var inserted = false
        val updated = updateItem(roots, parentFullname) { parent ->
            inserted = true
            parent.copy(replies = listOf(reply.copy(depth = parent.depth + 1)) + parent.replies)
        }
        return updated.takeIf { inserted }
    }

    /** First comment in [roots] (depth-first) whose id matches. */
    fun find(roots: List<CommentNode>, id: String): CommentNode.Item? {
        for (node in roots) {
            if (node !is CommentNode.Item) continue
            if (node.id == id) return node
            find(node.replies, id)?.let { return it }
        }
        return null
    }

    private fun parentOf(node: CommentNode): String = when (node) {
        is CommentNode.Item -> node.parentFullname
        is CommentNode.More -> node.parentFullname
    }
}
