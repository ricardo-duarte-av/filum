package pt.aguiarvieira.filum.data.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Environment
import android.provider.MediaStore
import android.util.Xml
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/**
 * Saves Reddit-hosted videos with their sound. v.redd.it keeps audio in a separate DASH track, so
 * the video-only fallback MP4 and the best audio track from the DASH manifest are downloaded and
 * muxed into one MP4 on the device (MediaMuxer, no re-encoding), written to Movies/Filum.
 */
class VideoDownloader(private val context: Context, private val http: HttpClient) {

    /** Returns true if the saved file has sound. */
    suspend fun saveWithAudio(videoUrl: String, dashManifestUrl: String, fileName: String): Boolean = withContext(Dispatchers.IO) {
        val cache = File(context.cacheDir, "downloads").apply { mkdirs() }
        val video = File.createTempFile("video", ".mp4", cache)
        val audio = File.createTempFile("audio", ".mp4", cache)
        try {
            fetch(videoUrl, video)
            val audioUrl = runCatching { audioTrackUrl(dashManifestUrl) }.getOrNull()
            val hasAudio = audioUrl != null && runCatching { fetch(audioUrl, audio) }.isSuccess
            writeToMovies(fileName) { fd ->
                mux(video, audio.takeIf { hasAudio }, fd)
            }
            hasAudio
        } finally {
            video.delete()
            audio.delete()
        }
    }

    private suspend fun fetch(url: String, into: File) {
        http.prepareGet(url).execute { response ->
            if (!response.status.isSuccess()) throw IOException("HTTP ${response.status.value} for $url")
            response.bodyAsChannel().toInputStream().use { input -> into.outputStream().use { input.copyTo(it) } }
        }
    }

    /** The highest-bandwidth audio representation in the manifest, resolved against its URL. */
    private suspend fun audioTrackUrl(manifestUrl: String): String? {
        val response = http.get(manifestUrl)
        if (!response.status.isSuccess()) return null
        val parser = Xml.newPullParser().apply { setInput(response.bodyAsText().reader()) }
        var inAudioSet = false
        var bandwidth = 0L
        var best: Pair<Long, String>? = null
        var readingBaseUrl = false
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "AdaptationSet" -> inAudioSet = parser.getAttributeValue(null, "contentType") == "audio" ||
                        parser.getAttributeValue(null, "mimeType")?.startsWith("audio") == true
                    "Representation" -> {
                        if (parser.getAttributeValue(null, "mimeType")?.startsWith("audio") == true) inAudioSet = true
                        bandwidth = parser.getAttributeValue(null, "bandwidth")?.toLongOrNull() ?: 0L
                    }
                    "BaseURL" -> readingBaseUrl = inAudioSet
                }
                XmlPullParser.TEXT -> if (readingBaseUrl) {
                    val url = parser.text.trim()
                    if (url.isNotEmpty() && (best == null || bandwidth > best.first)) best = bandwidth to url
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "BaseURL" -> readingBaseUrl = false
                    "AdaptationSet" -> inAudioSet = false
                }
            }
        }
        val relative = best?.second ?: return null
        return if (relative.startsWith("http")) relative else manifestUrl.substringBefore('?').substringBeforeLast('/') + "/" + relative
    }

    /** A pending MediaStore entry that only becomes visible once [write] succeeds. */
    private fun writeToMovies(fileName: String, write: (java.io.FileDescriptor) -> Unit) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Filum")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: throw IOException("Couldn't create $fileName")
        try {
            resolver.openFileDescriptor(uri, "rw")!!.use { write(it.fileDescriptor) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** Copies the video track of [video] and the audio track of [audio] into one MP4, interleaved by time. */
    private fun mux(video: File, audio: File?, out: java.io.FileDescriptor) {
        val muxer = MediaMuxer(out, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val sources = buildList {
            add(Source(video.path, "video/"))
            if (audio != null) runCatching { Source(audio.path, "audio/") }.getOrNull()?.let(::add)
        }
        try {
            sources.forEach { it.outTrack = muxer.addTrack(it.format) }
            muxer.start()
            val buffer = ByteBuffer.allocate(sources.maxOf { it.maxSampleSize })
            val info = MediaCodec.BufferInfo()
            while (true) {
                // Always write the source whose next sample is earliest.
                val next = sources.filter { it.extractor.sampleTime >= 0 }.minByOrNull { it.extractor.sampleTime } ?: break
                val ex = next.extractor
                info.size = ex.readSampleData(buffer, 0)
                if (info.size < 0) break
                info.offset = 0
                info.presentationTimeUs = ex.sampleTime
                info.flags = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                muxer.writeSampleData(next.outTrack, buffer, info)
                ex.advance()
            }
            muxer.stop()
        } finally {
            muxer.release()
            sources.forEach { it.extractor.release() }
        }
    }

    private class Source(path: String, mimePrefix: String) {
        val extractor = MediaExtractor().apply { setDataSource(path) }
        val format: MediaFormat
        var outTrack = -1
        val maxSampleSize: Int

        init {
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith(mimePrefix) == true
            } ?: run {
                extractor.release()
                throw IOException("No $mimePrefix track in $path")
            }
            extractor.selectTrack(track)
            format = extractor.getTrackFormat(track)
            maxSampleSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(MIN_BUFFER)
            } else {
                MAX_BUFFER
            }
        }
    }

    private companion object {
        const val MIN_BUFFER = 256 * 1024
        const val MAX_BUFFER = 4 * 1024 * 1024
    }
}
