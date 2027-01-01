package pt.aguiarvieira.filum.data.reddit

import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.model.ModState
import pt.aguiarvieira.filum.model.ModReport
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import pt.aguiarvieira.filum.data.reddit.dto.CommentDto
import pt.aguiarvieira.filum.data.reddit.dto.Kinds
import pt.aguiarvieira.filum.data.reddit.dto.LinkDto
import pt.aguiarvieira.filum.data.reddit.dto.Listing
import pt.aguiarvieira.filum.data.reddit.dto.MediaMetadataDto
import pt.aguiarvieira.filum.data.reddit.dto.MoreDto
import pt.aguiarvieira.filum.data.reddit.dto.PollDataDto
import pt.aguiarvieira.filum.data.reddit.dto.Thing
import pt.aguiarvieira.filum.model.CommentNode
import pt.aguiarvieira.filum.model.InlineMedia
import pt.aguiarvieira.filum.model.Poll
import pt.aguiarvieira.filum.model.PollOption
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.PostMedia
import pt.aguiarvieira.filum.model.Vote

/** Placeholder tones for media while it loads, picked deterministically per post. */
private val PlaceholderTones = longArrayOf(
    0xFF5E7C6B, 0xFF8C6E5A, 0xFF3A3F7A, 0xFF6B4A33, 0xFFD08A3E, 0xFF4F6D7A, 0xFF7A4F6D, 0xFF5A6B3A,
)

private fun toneFor(id: String): Long = PlaceholderTones[(id.hashCode() and 0x7fffffff) % PlaceholderTones.size]

fun ageLabel(createdUtc: Double, nowEpochSec: Long): String {
    val s = (nowEpochSec - createdUtc.toLong()).coerceAtLeast(0)
    return when {
        s < 60 -> "now"
        s < 3_600 -> "${s / 60}m"
        s < 86_400 -> "${s / 3_600}h"
        s < 30L * 86_400 -> "${s / 86_400}d"
        s < 365L * 86_400 -> "${s / (30L * 86_400)}mo"
        else -> "${s / (365L * 86_400)}y"
    }
}

private fun Boolean?.toVote(): Vote = when (this) {
    true -> Vote.Up
    false -> Vote.Down
    null -> Vote.None
}

/** Best-effort media extraction: gallery > reddit video > preview image. */
fun LinkDto.toMedia(): PostMedia? {
    val tone = toneFor(id)

    if (isGallery) {
        val items = galleryData?.items.orEmpty()
        val first = items.firstOrNull()?.let { mediaMetadata?.get(it.mediaId) }
        val src = first?.p?.lastOrNull { it.x <= PREFERRED_WIDTH } ?: first?.s
        if (src != null && src.x > 0 && src.y > 0) {
            return PostMedia(
                url = src.u ?: src.gif,
                aspectRatio = src.x.toFloat() / src.y,
                placeholderArgb = tone,
                galleryCount = items.size,
            )
        }
    }

    val video = (secureMedia ?: media)?.redditVideo ?: preview?.redditVideoPreview
    val image = preview?.images?.firstOrNull()
    val imageSrc = image?.resolutions?.lastOrNull { it.width <= PREFERRED_WIDTH } ?: image?.source

    if (video != null && video.width > 0 && video.height > 0) {
        return PostMedia(
            url = imageSrc?.url,
            aspectRatio = video.width.toFloat() / video.height,
            placeholderArgb = tone,
            isVideo = true,
            videoUrl = video.hlsUrl ?: video.dashUrl ?: video.fallbackUrl,
        )
    }

    // Reddit disables the preview of link posts (YouTube, articles) but still serves the image.
    if (imageSrc != null && imageSrc.width > 0 && imageSrc.height > 0 && (preview?.enabled != false || !isSelf)) {
        val source = image?.source
        val ratio = if (source != null && source.width > 0 && source.height > 0) {
            source.width.toFloat() / source.height
        } else {
            imageSrc.width.toFloat() / imageSrc.height
        }
        return PostMedia(
            url = imageSrc.url,
            aspectRatio = ratio,
            placeholderArgb = tone,
            isVideo = postHint == "rich:video",
        )
    }
    return null
}

fun LinkDto.toPost(nowEpochSec: Long): Post {
    // A crosspost carries little of its own: the media, text and poll are on the original.
    val original = crosspostParentList?.firstOrNull()
    val source = original ?: this
    val text = selftext.ifBlank { original?.selftext.orEmpty() }
    return Post(
        id = id,
        fullname = name,
        subreddit = subreddit,
        author = author,
        title = title,
        body = text.takeIf { it.isNotBlank() },
        score = score,
        commentCount = numComments,
        ageLabel = ageLabel(createdUtc, nowEpochSec),
        domain = source.domain.takeIf { it.isNotBlank() && !source.isSelf },
        flair = linkFlairText?.takeIf { it.isNotBlank() },
        media = source.toMedia(),
        isNsfw = over18 || original?.over18 == true,
        isSpoiler = spoiler || original?.spoiler == true,
        permalink = permalink,
        url = if (original != null) original.url.takeIf { !original.isSelf } else url.takeIf { !isSelf },
        isStickied = stickied,
        vote = likes.toVote(),
        isSaved = saved,
        suggestedCommentSort = suggestedSort?.takeIf { it.isNotBlank() },
        bodyMedia = if (text.isNotBlank()) source.mediaMetadata.toInlineMedia() else emptyMap(),
        mediaItems = source.toMediaItems(),
        isLocked = locked,
        isArchived = archived,
        crosspostSubreddit = original?.subreddit,
        crosspostId = original?.id,
        poll = (pollData ?: original?.pollData)?.toPoll(),
        isDistinguished = distinguished == "moderator",
        mod = modState(approved, removed, spam, approvedBy, bannedBy, modReports, userReports, ignoreReports),
    )
}

/**
 * Reddit only sends `approved_by`, `banned_by` and the report lists to moderators, so their presence
 * is what marks a moderator view. `user_reports` entries are `[reason, count, …]`, `mod_reports`
 * entries `[reason, moderator]`.
 */
internal fun modState(
    approved: Boolean,
    removed: Boolean,
    spam: Boolean,
    approvedBy: String?,
    bannedBy: JsonElement?,
    modReports: JsonArray?,
    userReports: JsonArray?,
    ignoreReports: Boolean,
): ModState? {
    val remover = (bannedBy as? JsonPrimitive)?.takeIf { it !is JsonNull }?.let { if (it.isString) it.content else "Reddit" }
    val isModView = approved || removed || spam || approvedBy != null || remover != null ||
        !modReports.isNullOrEmpty() || !userReports.isNullOrEmpty() || ignoreReports
    if (!isModView) return null
    val reports = buildList {
        userReports.orEmpty().forEach { entry ->
            val parts = entry as? JsonArray ?: return@forEach
            val reason = (parts.getOrNull(0) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: "No reason given"
            val count = (parts.getOrNull(1) as? JsonPrimitive)?.content?.toIntOrNull() ?: 1
            add(ModReport(reason, count))
        }
        modReports.orEmpty().forEach { entry ->
            val parts = entry as? JsonArray ?: return@forEach
            val reason = (parts.getOrNull(0) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: "No reason given"
            val by = (parts.getOrNull(1) as? JsonPrimitive)?.takeIf { it.isString }?.content
            add(ModReport(reason, 1, by))
        }
    }
    return ModState(
        isApproved = approved,
        isRemoved = removed || spam,
        isSpam = spam,
        reports = reports,
        reportsIgnored = ignoreReports,
        actedBy = approvedBy ?: remover,
    )
}

private fun PollDataDto.toPoll(): Poll? = options.takeIf { it.isNotEmpty() }?.let { list ->
    Poll(
        options = list.map { PollOption(it.id, it.text, it.voteCount) },
        totalVotes = totalVoteCount,
        endsAtMillis = votingEndTimestamp,
        selectedOptionId = userSelection,
    )
}

/** Valid `media_metadata` entries, as embeddable media (animated ones prefer the GIF rendition). */
internal fun Map<String, MediaMetadataDto>?.toInlineMedia(): Map<String, InlineMedia> =
    orEmpty().mapNotNull { (key, meta) ->
        if (meta.status != null && meta.status != "valid") return@mapNotNull null
        val source = meta.s ?: return@mapNotNull null
        val url = source.gif ?: source.u ?: meta.p.lastOrNull()?.u ?: return@mapNotNull null
        key to InlineMedia(
            url = url,
            width = source.x,
            height = source.y,
            isAnimated = source.gif != null || meta.e == "AnimatedImage",
            isEmote = key.startsWith("emote|"),
        )
    }.toMap()

data class FeedPage(val posts: List<Post>, val after: String?)

fun Listing.toFeedPage(json: Json, nowEpochSec: Long): FeedPage = FeedPage(
    posts = data.children
        .filter { it.kind == Kinds.LINK }
        .mapNotNull { runCatching { json.decodeFromJsonElement(LinkDto.serializer(), it.data) }.getOrNull() }
        .map { it.toPost(nowEpochSec) },
    after = data.after,
)

/** Parses the comment listing (second element of `/comments/{id}`) into a tree. */
fun Listing.toCommentTree(json: Json, nowEpochSec: Long): List<CommentNode> =
    data.children.toCommentNodes(json, nowEpochSec)

/** Comment / more things to nodes; nested `replies` listings become children. */
fun List<Thing>.toCommentNodes(json: Json, nowEpochSec: Long): List<CommentNode> =
    mapNotNull { thing ->
        when (thing.kind) {
            Kinds.COMMENT -> runCatching { json.decodeFromJsonElement(CommentDto.serializer(), thing.data) }
                .getOrNull()
                ?.toNode(json, nowEpochSec)
            Kinds.MORE -> runCatching { json.decodeFromJsonElement(MoreDto.serializer(), thing.data) }
                .getOrNull()
                ?.toNode()
            else -> null
        }
    }

private fun CommentDto.toNode(json: Json, nowEpochSec: Long): CommentNode.Item {
    val repliesListing = (replies as? JsonObject)?.let {
        runCatching { json.decodeFromJsonElement(Listing.serializer(), it) }.getOrNull()
    }
    return CommentNode.Item(
        id = id,
        depth = depth,
        fullname = name,
        parentFullname = parentId,
        author = author,
        body = body,
        score = score,
        scoreHidden = scoreHidden,
        ageLabel = ageLabel(createdUtc, nowEpochSec),
        isSubmitter = isSubmitter,
        distinguished = distinguished,
        flair = authorFlairText?.takeIf { it.isNotBlank() },
        vote = likes.toVote(),
        isStickied = stickied,
        isEdited = edited.isEdited(),
        isSaved = saved,
        media = mediaMetadata.toInlineMedia(),
        isLocked = locked,
        mod = modState(approved, removed, spam, approvedBy, bannedBy, modReports, userReports, ignoreReports),
        replies = repliesListing?.toCommentTree(json, nowEpochSec).orEmpty(),
    )
}

/** Reddit's `edited` is `false` or a timestamp. */
private fun kotlinx.serialization.json.JsonElement?.isEdited(): Boolean {
    val primitive = this as? kotlinx.serialization.json.JsonPrimitive ?: return false
    return primitive.content != "false" && primitive.content != "0"
}

private fun MoreDto.toNode() = CommentNode.More(
    id = id,
    depth = depth,
    parentFullname = parentId,
    count = count,
    childIds = children,
)

private const val PREFERRED_WIDTH = 1080
