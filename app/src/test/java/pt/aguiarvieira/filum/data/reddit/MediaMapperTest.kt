package pt.aguiarvieira.filum.data.reddit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.filum.data.media.MediaResolver
import pt.aguiarvieira.filum.data.reddit.dto.LinkDto
import pt.aguiarvieira.filum.model.MediaHost
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.VideoFormat

class MediaMapperTest {
    private fun link(fields: String): LinkDto =
        RedditJson.decodeFromString(LinkDto.serializer(), """{"id":"x","name":"t3_x",$fields}""")

    private val preview = """"preview":{"enabled":true,"images":[{"source":{"url":"https://preview.redd.it/full.jpg","width":2000,"height":1000},
        "resolutions":[{"url":"https://preview.redd.it/640.jpg","width":640,"height":320},{"url":"https://preview.redd.it/1080.jpg","width":1080,"height":540}],
        "variants":{"gif":{"source":{"url":"https://preview.redd.it/a.gif","width":400,"height":200}},
                    "mp4":{"source":{"url":"https://preview.redd.it/a.mp4","width":400,"height":200}}}}]}"""

    private val staticPreview = """"preview":{"enabled":true,"images":[{"source":{"url":"https://preview.redd.it/full.jpg","width":2000,"height":1000},"resolutions":[]}]}"""

    @Test
    fun `gallery items keep order, captions and full-size sources`() {
        val items = link(
            """"is_gallery":true,"url":"https://www.reddit.com/gallery/x",
            "gallery_data":{"items":[{"media_id":"b","caption":"second"},{"media_id":"a"}]},
            "media_metadata":{
              "a":{"status":"valid","e":"Image","s":{"x":800,"y":600,"u":"https://i.redd.it/a.jpg"},"p":[{"x":320,"y":240,"u":"https://preview.redd.it/a320.jpg"}]},
              "b":{"status":"valid","e":"AnimatedImage","s":{"x":400,"y":400,"gif":"https://i.redd.it/b.gif","mp4":"https://i.redd.it/b.mp4"},"p":[]}}""",
        ).toMediaItems()
        assertEquals(2, items.size)
        val first = items[0] as MediaItem.Video
        assertEquals("https://i.redd.it/b.mp4", first.url)
        assertTrue(first.isGif)
        assertEquals("second", first.caption)
        assertEquals(MediaItem.Image("https://i.redd.it/a.jpg", "https://preview.redd.it/a320.jpg", 800, 600), items[1])
    }

    @Test
    fun `reddit video prefers hls and downloads the fallback`() {
        val item = link(
            """"is_video":true,"url":"https://v.redd.it/abc",$preview,
            "secure_media":{"reddit_video":{"hls_url":"https://v.redd.it/abc/HLSPlaylist.m3u8","fallback_url":"https://v.redd.it/abc/CMAF_720.mp4","width":1280,"height":720,"has_audio":true}}""",
        ).toMediaItems().single() as MediaItem.Video
        assertEquals(VideoFormat.Hls, item.format)
        assertEquals("https://v.redd.it/abc/CMAF_720.mp4", item.downloadUrl)
        assertEquals(false, item.downloadHasAudio)
        assertEquals("https://preview.redd.it/1080.jpg", item.previewUrl)
    }

    @Test
    fun `gifs play as reddit's mp4 variant`() {
        val item = link(""""url":"https://i.redd.it/a.gif","post_hint":"image",$preview""").toMediaItems().single() as MediaItem.Video
        assertEquals("https://preview.redd.it/a.mp4", item.url)
        assertTrue(item.isGif)
    }

    @Test
    fun `images use the original i_redd_it file`() {
        val item = link(""""url":"https://i.redd.it/photo.jpg","post_hint":"image",$staticPreview""").toMediaItems().single() as MediaItem.Image
        assertEquals("https://i.redd.it/photo.jpg", item.url)
        assertEquals(2000, item.width)
    }

    @Test
    fun `third-party hosts`() {
        assertEquals(
            MediaItem.Video("https://i.imgur.com/abc.mp4", VideoFormat.Progressive, isGif = true, downloadUrl = "https://i.imgur.com/abc.mp4"),
            link(""""url":"https://i.imgur.com/abc.gifv"""").toMediaItems().single(),
        )
        val redgifs = link(""""url":"https://www.redgifs.com/watch/SomeGif"""").toMediaItems().single() as MediaItem.Resolvable
        assertEquals(MediaHost.Redgifs to "somegif", redgifs.host to redgifs.id)
        val streamable = link(""""url":"https://streamable.com/moo"""").toMediaItems().single() as MediaItem.Resolvable
        assertEquals(MediaHost.Streamable to "moo", streamable.host to streamable.id)
        assertTrue(link(""""url":"https://www.youtube.com/watch?v=1","post_hint":"rich:video"""").toMediaItems().single() is MediaItem.External)
        assertTrue(link(""""is_self":true,"url":"https://www.reddit.com/r/x/comments/x/"""").toMediaItems().isEmpty())
    }

    @Test
    fun `normalizes streamable urls`() {
        assertEquals("https://cdn.streamable.com/v.mp4", MediaResolver.normalizeStreamableUrl("https:https://cdn.streamable.com/v.mp4"))
        assertEquals("https://cdn.streamable.com/v.mp4", MediaResolver.normalizeStreamableUrl("//cdn.streamable.com/v.mp4"))
    }
}
