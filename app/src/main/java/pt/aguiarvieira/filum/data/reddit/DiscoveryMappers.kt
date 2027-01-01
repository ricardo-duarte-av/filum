package pt.aguiarvieira.filum.data.reddit

import kotlinx.serialization.json.Json
import pt.aguiarvieira.filum.data.reddit.dto.AccountDto
import pt.aguiarvieira.filum.data.reddit.dto.CommentDto
import pt.aguiarvieira.filum.data.reddit.dto.Kinds
import pt.aguiarvieira.filum.data.reddit.dto.LinkDto
import pt.aguiarvieira.filum.data.reddit.dto.MessageDto
import pt.aguiarvieira.filum.data.reddit.dto.MultiDto
import pt.aguiarvieira.filum.data.reddit.dto.SubredditDto
import pt.aguiarvieira.filum.data.reddit.dto.Thing
import pt.aguiarvieira.filum.model.Community
import pt.aguiarvieira.filum.model.CustomFeed
import pt.aguiarvieira.filum.model.InboxMessage
import pt.aguiarvieira.filum.model.ProfileItem
import pt.aguiarvieira.filum.model.UserComment
import pt.aguiarvieira.filum.model.UserProfile
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.ui.markdown.RedditLink

/** Reddit image URLs come with `?width=…&s=…`; empty strings mean "none". */
private fun String?.imageUrl(): String? = this?.takeIf { it.isNotBlank() && it.startsWith("http") }

fun SubredditDto.toCommunity(): Community = Community(
    name = displayName,
    title = title,
    description = publicDescription,
    iconUrl = communityIcon.imageUrl() ?: iconImg.imageUrl(),
    bannerUrl = bannerBackgroundImage.imageUrl() ?: bannerImg.imageUrl(),
    subscribers = subscribers,
    activeUsers = activeUsers,
    isSubscribed = userIsSubscriber == true,
    isNsfw = over18,
)

fun MultiDto.toCustomFeed(): CustomFeed = CustomFeed(
    name = name,
    displayName = displayName.ifBlank { name },
    path = path,
    iconUrl = iconUrl.imageUrl(),
    subreddits = subreddits.map { it.name },
)

/** "3y", "5mo", "12d": how long ago an epoch-seconds time was. */
fun accountAgeLabel(createdUtc: Double, nowEpochSec: Long): String = ageLabel(createdUtc, nowEpochSec)

fun AccountDto.toProfile(nowEpochSec: Long): UserProfile = UserProfile(
    name = name,
    iconUrl = snoovatarImg.imageUrl() ?: iconImg.imageUrl() ?: subreddit?.iconImg.imageUrl(),
    bannerUrl = subreddit?.bannerImg.imageUrl(),
    bio = subreddit?.publicDescription.orEmpty(),
    totalKarma = totalKarma.takeIf { it > 0 } ?: (linkKarma + commentKarma),
    linkKarma = linkKarma,
    commentKarma = commentKarma,
    accountAge = if (createdUtc > 0) accountAgeLabel(createdUtc, nowEpochSec) else "",
    isSuspended = isSuspended,
)

private fun Boolean?.vote(): Vote = when (this) {
    true -> Vote.Up
    false -> Vote.Down
    null -> Vote.None
}

fun CommentDto.toUserComment(nowEpochSec: Long): UserComment = UserComment(
    id = id,
    fullname = name,
    postId = linkId?.removePrefix("t3_").orEmpty(),
    postTitle = linkTitle.orEmpty(),
    subreddit = subreddit.orEmpty(),
    author = author,
    body = body,
    score = score,
    vote = likes.vote(),
    ageLabel = ageLabel(createdUtc, nowEpochSec),
    isSaved = saved,
    media = mediaMetadata.toInlineMedia(),
    mod = modState(approved, removed, spam, approvedBy, bannedBy, modReports, userReports, ignoreReports),
)

/** Mixed t3 / t1 listings (profile overview, saved, upvoted). */
fun List<Thing>.toProfileItems(json: Json, nowEpochSec: Long): List<ProfileItem> = mapNotNull { thing ->
    runCatching {
        when (thing.kind) {
            Kinds.LINK -> ProfileItem.PostItem(json.decodeFromJsonElement(LinkDto.serializer(), thing.data).toPost(nowEpochSec))
            Kinds.COMMENT -> ProfileItem.CommentItem(json.decodeFromJsonElement(CommentDto.serializer(), thing.data).toUserComment(nowEpochSec))
            else -> null
        }
    }.getOrNull()
}

fun List<Thing>.toCommunities(json: Json): List<Community> = mapNotNull { thing ->
    if (thing.kind != Kinds.SUBREDDIT) return@mapNotNull null
    runCatching { json.decodeFromJsonElement(SubredditDto.serializer(), thing.data).toCommunity() }.getOrNull()
}

fun List<Thing>.toProfiles(json: Json, nowEpochSec: Long): List<UserProfile> = mapNotNull { thing ->
    if (thing.kind != Kinds.ACCOUNT) return@mapNotNull null
    runCatching { json.decodeFromJsonElement(AccountDto.serializer(), thing.data).toProfile(nowEpochSec) }.getOrNull()
}

fun MessageDto.toInboxMessage(nowEpochSec: Long): InboxMessage {
    // Comment replies carry a context permalink: /r/sub/comments/<post>/<slug>/<comment>/?context=3
    val target = context?.takeIf { it.isNotBlank() }
        ?.let { if (it.startsWith("/")) "https://www.reddit.com$it" else it }
        ?.let { RedditLink.parse(it) } as? RedditLink.Post
    return InboxMessage(
        id = id,
        fullname = name,
        author = author,
        recipient = dest,
        subject = subject,
        body = body,
        ageLabel = ageLabel(createdUtc, nowEpochSec),
        isNew = new,
        isComment = wasComment,
        postId = target?.postId,
        commentId = target?.commentId,
        postTitle = linkTitle,
        subreddit = subreddit,
        type = type,
    )
}

fun List<Thing>.toInboxMessages(json: Json, nowEpochSec: Long): List<InboxMessage> = mapNotNull { thing ->
    if (thing.kind != Kinds.MESSAGE && thing.kind != Kinds.COMMENT) return@mapNotNull null
    runCatching { json.decodeFromJsonElement(MessageDto.serializer(), thing.data).toInboxMessage(nowEpochSec) }.getOrNull()
}
