package pt.aguiarvieira.filum.ui.markdown

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.aguiarvieira.filum.model.InlineMedia

class MarkdownSegmentsTest {
    @Test
    fun `giphy embed with invalid metadata falls back to giphy`() {
        // Real body of a GIF-only reply; Reddit's media_metadata for it is {"status":"invalid"}.
        val segments = MarkdownSegments.split("💯 fr fr\n\n![gif](giphy|BdghqxNFV4efm)", emptyMap())
        assertEquals(
            listOf(
                MarkdownSegment.Text("💯 fr fr"),
                MarkdownSegment.Media(InlineMedia("https://i.giphy.com/media/BdghqxNFV4efm/giphy.gif", isAnimated = true), "gif"),
            ),
            segments,
        )
    }

    @Test
    fun `uses media metadata for uploaded images and bare preview urls`() {
        val img = InlineMedia("https://i.redd.it/abc123.png", 800, 600)
        val media = mapOf("abc123" to img)
        assertEquals(
            listOf(MarkdownSegment.Media(img, "img"), MarkdownSegment.Text("caption")),
            MarkdownSegments.split("![img](abc123)\n\ncaption", media),
        )
        assertEquals(
            listOf(MarkdownSegment.Text("look"), MarkdownSegment.Media(img, "")),
            MarkdownSegments.split("look\n\nhttps://preview.redd.it/abc123.png?width=800&format=png", media),
        )
    }

    @Test
    fun `plain text and ordinary links stay one segment`() {
        val text = "see [this](https://example.com/a.png) and ![x](not-a-known-id)"
        assertEquals(listOf(MarkdownSegment.Text(text)), MarkdownSegments.split(text, emptyMap()))
    }
}
