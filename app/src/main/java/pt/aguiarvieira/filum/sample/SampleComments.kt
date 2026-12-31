package pt.aguiarvieira.filum.sample

import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.Vote

/** Deterministic comment thread for previews and screenshots. */
object SampleComments {
    private fun c(
        id: String,
        parent: String,
        depth: Int,
        author: String,
        body: String,
        score: Int,
        op: Boolean = false,
        distinguished: String? = null,
        vote: Vote = Vote.None,
        replies: List<CommentNode> = emptyList(),
    ) = CommentNode.Item(
        id = id, depth = depth, fullname = "t1_$id", parentFullname = parent, author = author, body = body,
        score = score, scoreHidden = false, ageLabel = "${depth + 2}h", isSubmitter = op,
        distinguished = distinguished, flair = null, vote = vote, isStickied = distinguished == "moderator",
        replies = replies,
    )

    val thread: List<CommentNode> = listOf(
        c(
            "m1", "t3_s1", 0, "AutoModerator",
            "Please keep discussion **on topic**. See the [rules](https://www.reddit.com/r/androiddev/wiki/rules).",
            1, distinguished = "moderator",
        ),
        c(
            "c1", "t3_s1", 0, "spring_physics",
            "The motion scheme is the best part. Springs that keep velocity make predictive back feel *native*.",
            842, vote = Vote.Up,
            replies = listOf(
                c(
                    "c2", "t1_c1", 1, "compose_fan",
                    "Agreed! Shared bounds plus seekable transitions is chef's kiss. Also check r/JetpackCompose.",
                    311, op = true,
                    replies = listOf(
                        c("c3", "t1_c2", 2, "nitpicker", "Spoiler for the next release: >!shape morphing everywhere!<", 57),
                        CommentNode.More("_", 3, "t1_c3", 0, emptyList()),
                    ),
                ),
                CommentNode.More("c9", 1, "t1_c1", 14, listOf("c9", "c10")),
            ),
        ),
        c(
            "c4", "t3_s1", 0, "old_timer",
            "> Here's a rundown of migrating\n\nWould love a part 2 covering `ButtonGroup` overflow.",
            128,
            replies = listOf(c("c5", "t1_c4", 1, "someone", "Seconded.", 12)),
        ),
    )

    /** Ids collapsed in the screenshot so the "+N" badge shows. */
    val collapsed = setOf("c4")
}
