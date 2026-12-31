package pt.aguiarvieira.filum.ui.markdown

/**
 * Turns Reddit-flavoured markdown into GFM the renderer understands:
 * - `r/sub` and `u/user` mentions become links (not inside URLs or existing links),
 * - `>!spoiler!<` becomes a tappable masked link (or emphasis once revealed),
 * - `^word` / `^(some words)` superscripts lose the caret,
 * - `&#x200B;` zero-width filler paragraphs are dropped.
 */
object RedditMarkdownText {
    const val SPOILER_SCHEME = "filum-spoiler"

    private val spoiler = Regex(">!(.+?)!<", RegexOption.DOT_MATCHES_ALL)
    private val mention = Regex("""(?<![\w/\[\]()-])(/?)\b([ru])/([A-Za-z0-9_-]{2,})""")
    private val superParen = Regex("""\^\(([^)]*)\)""")
    private val superWord = Regex("""\^(\S+)""")
    private val codeFence = Regex("(```[\\s\\S]*?```|`[^`\\n]*`)")

    fun prepare(markdown: String, revealSpoilers: Boolean = false): String {
        // Leave code spans/blocks untouched: split on them and only transform the prose parts.
        val out = StringBuilder()
        var last = 0
        for (m in codeFence.findAll(markdown)) {
            out.append(transform(markdown.substring(last, m.range.first), revealSpoilers))
            out.append(m.value)
            last = m.range.last + 1
        }
        out.append(transform(markdown.substring(last), revealSpoilers))
        return out.toString()
    }

    fun hasSpoilers(markdown: String): Boolean = spoiler.containsMatchIn(markdown)

    private fun transform(text: String, revealSpoilers: Boolean): String {
        var s = text.replace("&#x200B;", "").replace("\u200B", "")
        s = spoiler.replace(s) { m ->
            val inner = m.groupValues[1].trim()
            if (revealSpoilers) "_${inner}_" else "[${"▒".repeat(inner.length.coerceIn(3, 24))}]($SPOILER_SCHEME:reveal)"
        }
        s = superParen.replace(s) { it.groupValues[1] }
        s = superWord.replace(s) { it.groupValues[1] }
        s = mention.replace(s) { m ->
            val kind = m.groupValues[2]
            val name = m.groupValues[3]
            "[$kind/$name](https://www.reddit.com/$kind/$name)"
        }
        return s
    }
}
