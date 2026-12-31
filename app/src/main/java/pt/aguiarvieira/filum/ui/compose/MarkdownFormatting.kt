package pt.aguiarvieira.filum.ui.compose

/** Result of a formatting action: the new text and the selection to put back. */
data class Formatted(val text: String, val selectionStart: Int, val selectionEnd: Int)

/** Reddit-flavoured markdown editing helpers (pure, so they're unit-tested). */
object MarkdownFormatting {

    /**
     * Wraps the selection in [prefix]/[suffix] (bold, italic, spoiler…). With nothing selected,
     * inserts [placeholder] wrapped and selects it so typing replaces it. Wrapping an already wrapped
     * selection unwraps it.
     */
    fun wrap(text: String, start: Int, end: Int, prefix: String, suffix: String = prefix, placeholder: String = "text"): Formatted {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val before = text.substring(0, s)
        val after = text.substring(e)
        if (before.endsWith(prefix) && after.startsWith(suffix)) {
            val unwrapped = before.dropLast(prefix.length) + text.substring(s, e) + after.drop(suffix.length)
            return Formatted(unwrapped, s - prefix.length, e - prefix.length)
        }
        val inner = if (s == e) placeholder else text.substring(s, e)
        val result = before + prefix + inner + suffix + after
        return Formatted(result, s + prefix.length, s + prefix.length + inner.length)
    }

    /** `[selection](https://)` with the URL part selected. */
    fun link(text: String, start: Int, end: Int): Formatted {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val label = if (s == e) "link text" else text.substring(s, e)
        val url = "https://"
        val inserted = "[$label]($url)"
        val result = text.substring(0, s) + inserted + text.substring(e)
        val urlStart = s + label.length + 3
        return Formatted(result, urlStart, urlStart + url.length)
    }

    /**
     * Toggles [marker] (`> `, `* `, `    `) at the start of every line touched by the selection.
     * Lines that all have it lose it; otherwise every line gets it.
     */
    fun linePrefix(text: String, start: Int, end: Int, marker: String): Formatted {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val lineStart = text.lastIndexOf('\n', (s - 1).coerceAtLeast(0)).let { if (s == 0 || it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', e).let { if (it < 0) text.length else it }
        val lines = text.substring(lineStart, lineEnd).split('\n')
        val remove = lines.all { it.startsWith(marker) }
        val changed = lines.map { if (remove) it.removePrefix(marker) else marker + it }
        val block = changed.joinToString("\n")
        val result = text.substring(0, lineStart) + block + text.substring(lineEnd)
        val delta = if (remove) -marker.length else marker.length
        val newStart = (s + delta).coerceIn(lineStart, lineStart + block.length)
        return Formatted(result, newStart, (e + delta * lines.size).coerceIn(newStart, lineStart + block.length))
    }

    /** Inline code for a single-line selection, a fenced block when it spans lines. */
    fun code(text: String, start: Int, end: Int): Formatted {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        return if (text.substring(s, e).contains('\n')) {
            linePrefix(text, s, e, "    ")
        } else {
            wrap(text, s, e, "`", placeholder = "code")
        }
    }
}
