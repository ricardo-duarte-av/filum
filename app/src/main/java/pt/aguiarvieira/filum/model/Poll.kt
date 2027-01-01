package pt.aguiarvieira.filum.model

import androidx.compose.runtime.Immutable

/** A poll post's options. Reddit's API can't vote in polls; results show once voting ends. */
@Immutable
data class Poll(
    val options: List<PollOption>,
    val totalVotes: Int,
    /** When voting closes, epoch millis. */
    val endsAtMillis: Long?,
    /** The option this account picked, if it voted (on Reddit's site or app). */
    val selectedOptionId: String? = null,
)

@Immutable
data class PollOption(val id: String, val text: String, val votes: Int? = null)
