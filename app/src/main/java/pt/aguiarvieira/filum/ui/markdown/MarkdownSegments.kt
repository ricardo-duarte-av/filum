package pt.aguiarvieira.filum.ui.markdown

import pt.aguiarvieira.filum.model.InlineMedia

/** Markdown split around embedded media, which Filum renders itself (the renderer drops them). */
sealed interface MarkdownSegment {
    data class Text(val markdown: String) : MarkdownSegment
    data class Media(val media: InlineMedia, val alt: String) : MarkdownSegment
}

object MarkdownSegments {
    /** `![alt](target)` where target is a media id (`abc`, `giphy|abc`, `emote|t5_x|1`) or an image URL. */
    private val imageTag = Regex("""!\[([^\]]*)]\(([^)\s]+)\)""")

    /** A line holding only a reddit-hosted image URL (how image comments often arrive). */
    private val bareImageLine = Regex("""(?m)^[ \t]*(https://(?:preview|i)\.redd\.it/[^\s)]+)[ \t]*$""")

    fun split(markdown: String, media: Map<String, InlineMedia>): List<MarkdownSegment> {
        data class Hit(val range: IntRange, val segment: MarkdownSegment.Media)

        val hits = buildList {
            imageTag.findAll(markdown).forEach { m ->
                resolve(m.groupValues[2], media)?.let { add(Hit(m.range, MarkdownSegment.Media(it, m.groupValues[1]))) }
            }
            bareImageLine.findAll(markdown).forEach { m ->
                val url = m.groupValues[1]
                resolve(url, media)?.let { add(Hit(m.groups[1]!!.range, MarkdownSegment.Media(it, ""))) }
            }
        }.sortedBy { it.range.first }

        if (hits.isEmpty()) return listOf(MarkdownSegment.Text(markdown))
        val out = mutableListOf<MarkdownSegment>()
        var last = 0
        for (hit in hits) {
            if (hit.range.first < last) continue
            markdown.substring(last, hit.range.first).takeIf { it.isNotBlank() }?.let { out += MarkdownSegment.Text(it.trim('\n')) }
            out += hit.segment
            last = hit.range.last + 1
        }
        markdown.substring(last).takeIf { it.isNotBlank() }?.let { out += MarkdownSegment.Text(it.trim('\n')) }
        return out
    }

    private fun resolve(target: String, media: Map<String, InlineMedia>): InlineMedia? {
        media[target]?.let { return it }
        if (target.startsWith("giphy|")) {
            // Reddit marks many giphy embeds "invalid" in media_metadata; giphy still serves the id.
            val id = target.split('|').getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
            return InlineMedia("https://i.giphy.com/media/$id/giphy.gif", isAnimated = true)
        }
        if (target.startsWith("https://") && isRedditImageHost(target)) {
            val id = target.substringAfterLast('/').substringBefore('?').substringBefore('.')
            return media[id] ?: InlineMedia(target, isAnimated = target.contains(".gif"))
        }
        return null
    }

    private fun isRedditImageHost(url: String) =
        url.startsWith("https://preview.redd.it/") || url.startsWith("https://i.redd.it/")
}
