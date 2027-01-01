package pt.aguiarvieira.filum.data.reddit.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Reddit "thing": `{ "kind": "t3", "data": {...} }`. Data is decoded lazily by kind. */
@Serializable
data class Thing(val kind: String, val data: JsonObject)

@Serializable
data class Listing(val kind: String = "Listing", val data: ListingData = ListingData())

@Serializable
data class ListingData(
    val after: String? = null,
    val before: String? = null,
    val children: List<Thing> = emptyList(),
)

object Kinds {
    const val COMMENT = "t1"
    const val ACCOUNT = "t2"
    const val LINK = "t3"
    const val MESSAGE = "t4"
    const val SUBREDDIT = "t5"
    const val MORE = "more"
    const val MOD_ACTION = "modaction"
}

/** t3: a post. */
@Serializable
data class LinkDto(
    val id: String,
    val name: String,
    val subreddit: String = "",
    val author: String = "[deleted]",
    val title: String = "",
    val selftext: String = "",
    val score: Int = 0,
    @SerialName("num_comments") val numComments: Int = 0,
    @SerialName("created_utc") val createdUtc: Double = 0.0,
    val domain: String = "",
    val url: String = "",
    val permalink: String = "",
    @SerialName("over_18") val over18: Boolean = false,
    val spoiler: Boolean = false,
    @SerialName("is_video") val isVideo: Boolean = false,
    @SerialName("is_self") val isSelf: Boolean = false,
    @SerialName("is_gallery") val isGallery: Boolean = false,
    @SerialName("link_flair_text") val linkFlairText: String? = null,
    @SerialName("author_flair_text") val authorFlairText: String? = null,
    @SerialName("post_hint") val postHint: String? = null,
    val thumbnail: String? = null,
    val preview: PreviewDto? = null,
    @SerialName("gallery_data") val galleryData: GalleryDataDto? = null,
    @SerialName("media_metadata") val mediaMetadata: Map<String, MediaMetadataDto>? = null,
    val media: MediaDto? = null,
    @SerialName("secure_media") val secureMedia: MediaDto? = null,
    val likes: Boolean? = null,
    val saved: Boolean = false,
    val hidden: Boolean = false,
    val stickied: Boolean = false,
    val locked: Boolean = false,
    val archived: Boolean = false,
    val distinguished: String? = null,
    @SerialName("upvote_ratio") val upvoteRatio: Double = 0.0,
    @SerialName("crosspost_parent") val crosspostParent: String? = null,
    /** The original post of a crosspost; its media lives there, not on the crosspost. */
    @SerialName("crosspost_parent_list") val crosspostParentList: List<LinkDto>? = null,
    @SerialName("poll_data") val pollData: PollDataDto? = null,
    @SerialName("suggested_sort") val suggestedSort: String? = null,
    // Moderator-only fields (absent or empty for everyone else).
    val approved: Boolean = false,
    val removed: Boolean = false,
    val spam: Boolean = false,
    @SerialName("approved_by") val approvedBy: String? = null,
    @SerialName("banned_by") val bannedBy: JsonElement? = null,
    @SerialName("mod_reports") val modReports: JsonArray? = null,
    @SerialName("user_reports") val userReports: JsonArray? = null,
    @SerialName("ignore_reports") val ignoreReports: Boolean = false,
)

@Serializable
data class PollDataDto(
    val options: List<PollOptionDto> = emptyList(),
    @SerialName("total_vote_count") val totalVoteCount: Int = 0,
    @SerialName("voting_end_timestamp") val votingEndTimestamp: Long? = null,
    @SerialName("user_selection") val userSelection: String? = null,
)

@Serializable
data class PollOptionDto(
    val id: String = "",
    val text: String = "",
    @SerialName("vote_count") val voteCount: Int? = null,
)

@Serializable
data class PreviewDto(
    val images: List<PreviewImageDto> = emptyList(),
    val enabled: Boolean = true,
    @SerialName("reddit_video_preview") val redditVideoPreview: RedditVideoDto? = null,
)

@Serializable
data class PreviewImageDto(
    val source: ImageSourceDto? = null,
    val resolutions: List<ImageSourceDto> = emptyList(),
    val variants: JsonObject? = null,
)

@Serializable
data class ImageSourceDto(val url: String = "", val width: Int = 0, val height: Int = 0)

@Serializable
data class GalleryDataDto(val items: List<GalleryItemDto> = emptyList())

@Serializable
data class GalleryItemDto(
    @SerialName("media_id") val mediaId: String,
    val caption: String? = null,
)

/** `media_metadata` entry: `s` = source, `p` = previews; x/y = width/height, u = url. */
@Serializable
data class MediaMetadataDto(
    val status: String? = null,
    val e: String? = null,
    val m: String? = null,
    val s: MediaSourceDto? = null,
    val p: List<MediaSourceDto> = emptyList(),
)

@Serializable
data class MediaSourceDto(
    val x: Int = 0,
    val y: Int = 0,
    val u: String? = null,
    val gif: String? = null,
    val mp4: String? = null,
)

@Serializable
data class MediaDto(@SerialName("reddit_video") val redditVideo: RedditVideoDto? = null)

@Serializable
data class RedditVideoDto(
    @SerialName("hls_url") val hlsUrl: String? = null,
    @SerialName("dash_url") val dashUrl: String? = null,
    @SerialName("fallback_url") val fallbackUrl: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val duration: Int = 0,
    @SerialName("is_gif") val isGif: Boolean = false,
    @SerialName("has_audio") val hasAudio: Boolean = true,
)

/** t1: a comment. `replies` is either `""` or a Listing. */
@Serializable
data class CommentDto(
    val id: String,
    val name: String,
    val author: String = "[deleted]",
    val body: String = "",
    val score: Int = 0,
    @SerialName("created_utc") val createdUtc: Double = 0.0,
    val depth: Int = 0,
    val replies: JsonElement? = null,
    @SerialName("is_submitter") val isSubmitter: Boolean = false,
    @SerialName("author_flair_text") val authorFlairText: String? = null,
    val distinguished: String? = null,
    val likes: Boolean? = null,
    val saved: Boolean = false,
    val collapsed: Boolean = false,
    @SerialName("score_hidden") val scoreHidden: Boolean = false,
    val stickied: Boolean = false,
    @SerialName("parent_id") val parentId: String = "",
    @SerialName("media_metadata") val mediaMetadata: Map<String, MediaMetadataDto>? = null,
    /** `false` or the edit time in epoch seconds. */
    val edited: JsonElement? = null,
    // Set in listings outside a thread (profiles, saved): which post the comment is on.
    @SerialName("link_id") val linkId: String? = null,
    @SerialName("link_title") val linkTitle: String? = null,
    val subreddit: String? = null,
    val permalink: String? = null,
    val locked: Boolean = false,
    // Moderator-only fields (absent or empty for everyone else).
    val approved: Boolean = false,
    val removed: Boolean = false,
    val spam: Boolean = false,
    @SerialName("approved_by") val approvedBy: String? = null,
    @SerialName("banned_by") val bannedBy: JsonElement? = null,
    @SerialName("mod_reports") val modReports: JsonArray? = null,
    @SerialName("user_reports") val userReports: JsonArray? = null,
    @SerialName("ignore_reports") val ignoreReports: Boolean = false,
)

/** "more": collapsed children, loaded via /api/morechildren (or a "continue thread" when count == 0). */
@Serializable
data class MoreDto(
    val id: String,
    val name: String = "",
    val count: Int = 0,
    val depth: Int = 0,
    @SerialName("parent_id") val parentId: String = "",
    val children: List<String> = emptyList(),
)

/** t2 / `api/v1/me`. */
@Serializable
data class AccountDto(
    val id: String = "",
    val name: String,
    @SerialName("icon_img") val iconImg: String? = null,
    @SerialName("total_karma") val totalKarma: Int = 0,
    @SerialName("link_karma") val linkKarma: Int = 0,
    @SerialName("comment_karma") val commentKarma: Int = 0,
    @SerialName("created_utc") val createdUtc: Double = 0.0,
    @SerialName("over_18") val over18: Boolean = false,
    @SerialName("snoovatar_img") val snoovatarImg: String? = null,
    @SerialName("inbox_count") val inboxCount: Int = 0,
    @SerialName("has_mail") val hasMail: Boolean? = null,
    @SerialName("is_suspended") val isSuspended: Boolean = false,
    val subreddit: UserSubredditDto? = null,
)

/** The profile "subreddit" embedded in a t2: bio, banner. */
@Serializable
data class UserSubredditDto(
    val title: String = "",
    @SerialName("public_description") val publicDescription: String = "",
    @SerialName("banner_img") val bannerImg: String? = null,
    @SerialName("icon_img") val iconImg: String? = null,
)

/** t5: a subreddit. */
@Serializable
data class SubredditDto(
    val id: String = "",
    val name: String = "",
    @SerialName("display_name") val displayName: String,
    val title: String = "",
    @SerialName("public_description") val publicDescription: String = "",
    val subscribers: Int? = null,
    @SerialName("icon_img") val iconImg: String? = null,
    @SerialName("community_icon") val communityIcon: String? = null,
    @SerialName("primary_color") val primaryColor: String? = null,
    @SerialName("key_color") val keyColor: String? = null,
    @SerialName("over18") val over18: Boolean = false,
    @SerialName("user_is_subscriber") val userIsSubscriber: Boolean? = null,
    @SerialName("banner_background_image") val bannerBackgroundImage: String? = null,
    @SerialName("banner_img") val bannerImg: String? = null,
    @SerialName("accounts_active") val activeUsers: Int? = null,
    @SerialName("created_utc") val createdUtc: Double = 0.0,
    @SerialName("subreddit_type") val subredditType: String? = null,
)

@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("expires_in") val expiresIn: Long = 3600,
    val scope: String = "",
    @SerialName("refresh_token") val refreshToken: String? = null,
    val error: String? = null,
    val message: String? = null,
)

/** `/api/morechildren?api_type=json` response. */
@Serializable
data class MoreChildrenResponse(val json: MoreChildrenJson = MoreChildrenJson())

@Serializable
data class MoreChildrenJson(
    val errors: List<JsonElement> = emptyList(),
    val data: MoreChildrenData? = null,
)

@Serializable
data class MoreChildrenData(val things: List<Thing> = emptyList())

/** `api/multi/mine` entry data (kind "LabeledMulti"). */
@Serializable
data class MultiDto(
    val name: String,
    @SerialName("display_name") val displayName: String = "",
    val path: String,
    @SerialName("icon_url") val iconUrl: String? = null,
    val subreddits: List<MultiSubredditDto> = emptyList(),
    @SerialName("over_18") val over18: Boolean = false,
)

@Serializable
data class MultiSubredditDto(val name: String)

/** Inbox item: a private message (t4) or a comment reply / mention (t1 with `was_comment`). */
@Serializable
data class MessageDto(
    val id: String,
    val name: String,
    val author: String? = null,
    val dest: String? = null,
    val subject: String = "",
    val body: String = "",
    @SerialName("created_utc") val createdUtc: Double = 0.0,
    val new: Boolean = false,
    @SerialName("was_comment") val wasComment: Boolean = false,
    val context: String? = null,
    @SerialName("link_title") val linkTitle: String? = null,
    val subreddit: String? = null,
    val type: String? = null,
    val distinguished: String? = null,
)

/** `api/media/asset.json`: where and how to upload an image for a post. */
@Serializable
data class MediaLeaseDto(val args: MediaLeaseArgs, val asset: MediaAssetDto? = null)

@Serializable
data class MediaLeaseArgs(val action: String, val fields: List<MediaLeaseField> = emptyList())

@Serializable
data class MediaLeaseField(val name: String, val value: String)

@Serializable
data class MediaAssetDto(
    @SerialName("asset_id") val assetId: String? = null,
    @SerialName("websocket_url") val websocketUrl: String? = null,
)
