package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

/** A report on a post or comment, as moderators see it. [by] is set for reports by other moderators. */
@Immutable
data class ModReport(val reason: String, val count: Int = 1, val by: String? = null)

/** Moderator view of a post or comment: only filled in for subreddits the user moderates. */
@Immutable
data class ModState(
    val isApproved: Boolean = false,
    val isRemoved: Boolean = false,
    val isSpam: Boolean = false,
    val reports: List<ModReport> = emptyList(),
    val reportsIgnored: Boolean = false,
    /** Who approved or removed it, when Reddit says. */
    val actedBy: String? = null,
) {
    val reportCount: Int get() = reports.sumOf { it.count }
}
