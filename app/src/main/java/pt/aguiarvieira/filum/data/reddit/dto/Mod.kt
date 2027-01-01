package pt.aguiarvieira.filum.data.reddit.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `modaction` things from `r/{sub}/about/log`. */
@Serializable
data class ModActionDto(
    val id: String = "",
    val mod: String = "",
    val action: String = "",
    val details: String? = null,
    val description: String? = null,
    @SerialName("target_author") val targetAuthor: String? = null,
    @SerialName("target_title") val targetTitle: String? = null,
    @SerialName("target_body") val targetBody: String? = null,
    @SerialName("target_permalink") val targetPermalink: String? = null,
    val subreddit: String = "",
    @SerialName("created_utc") val createdUtc: Double = 0.0,
)

/** `r/{sub}/about/banned` and `about/muted` answer a UserList, not a Listing of things. */
@Serializable
data class RelUserListDto(val data: RelUserListData = RelUserListData())

@Serializable
data class RelUserListData(val children: List<RelUserDto> = emptyList(), val after: String? = null)

@Serializable
data class RelUserDto(
    val name: String = "",
    val id: String = "",
    @SerialName("rel_id") val relId: String? = null,
    val date: Double = 0.0,
    val note: String? = null,
    @SerialName("days_left") val daysLeft: Int? = null,
)

// ---- New modmail (api/mod/conversations) ----

@Serializable
data class ModmailListDto(
    val conversations: Map<String, ModmailConversationDto> = emptyMap(),
    val conversationIds: List<String> = emptyList(),
    val messages: Map<String, ModmailMessageDto> = emptyMap(),
)

@Serializable
data class ModmailThreadDto(
    val conversation: ModmailConversationDto,
    val messages: Map<String, ModmailMessageDto> = emptyMap(),
    val user: ModmailUserDto? = null,
)

@Serializable
data class ModmailConversationDto(
    val id: String,
    val subject: String = "",
    val owner: ModmailOwnerDto? = null,
    val participant: ModmailAuthorDto? = null,
    val authors: List<ModmailAuthorDto> = emptyList(),
    val lastUpdated: String? = null,
    val lastUnread: String? = null,
    val isHighlighted: Boolean = false,
    val isInternal: Boolean = false,
    val numMessages: Int = 0,
    /** 0 new, 1 in progress, 2 archived (and other values for appeals, filtered…). */
    val state: Int = 0,
    val objIds: List<ModmailObjIdDto> = emptyList(),
)

@Serializable
data class ModmailOwnerDto(val displayName: String = "", val type: String = "")

@Serializable
data class ModmailAuthorDto(
    val name: String = "",
    val isMod: Boolean = false,
    val isAdmin: Boolean = false,
    val isOp: Boolean = false,
    val isHidden: Boolean = false,
    val isDeleted: Boolean = false,
)

@Serializable
data class ModmailObjIdDto(val id: String, val key: String = "")

@Serializable
data class ModmailMessageDto(
    val id: String,
    val bodyMarkdown: String = "",
    val author: ModmailAuthorDto? = null,
    val date: String? = null,
    val isInternal: Boolean = false,
)

@Serializable
data class ModmailUserDto(
    val name: String = "",
    val created: String? = null,
    val banStatus: ModmailBanStatusDto? = null,
    val muteStatus: ModmailMuteStatusDto? = null,
)

@Serializable
data class ModmailBanStatusDto(val isBanned: Boolean = false, val isPermanent: Boolean = false, val reason: String? = null, val endDate: String? = null)

@Serializable
data class ModmailMuteStatusDto(val isMuted: Boolean = false, val reason: String? = null, val endDate: String? = null)

/** `api/v1/{sub}/removal_reasons`: reasons keyed by id, plus their order. */
@Serializable
data class RemovalReasonsDto(
    val data: Map<String, RemovalReasonDto> = emptyMap(),
    val order: List<String> = emptyList(),
)

@Serializable
data class RemovalReasonDto(val id: String = "", val title: String = "", val message: String = "")
