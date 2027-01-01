package pt.aguiarvieira.filum.data.media

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.getSystemService
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.FilumApplication
import kotlinx.coroutines.launch

/** Download / share / open helpers for the media viewer. */
object MediaActions {

    /** What would be downloaded for [item], or null when it can't be saved as one file. */
    fun downloadUrl(item: MediaItem): String? = when (item) {
        is MediaItem.Image -> item.url
        is MediaItem.Video -> item.downloadUrl?.takeIf { it.isNotBlank() }
        else -> null
    }

    /** Saves to Pictures/Filum or Movies/Filum through the system download manager (no permission needed). */
    fun download(context: Context, post: Post, item: MediaItem, index: Int) {
        val url = downloadUrl(item) ?: return
        val isVideo = item is MediaItem.Video
        val ext = when {
            isVideo -> "mp4"
            else -> url.substringBefore('?').substringAfterLast('.', "jpg").lowercase().take(4).ifBlank { "jpg" }
        }
        val name = buildString {
            append(post.subreddit.ifBlank { "filum" }).append('_').append(post.id)
            if (post.mediaItems.size > 1) append('_').append(index + 1)
            append('.').append(ext)
        }
        // Reddit videos: fetch the separate audio track and merge it in, on the device.
        if (item is MediaItem.Video && !item.downloadHasAudio && item.dashManifestUrl != null) {
            val container = (context.applicationContext as FilumApplication).container
            val app = context.applicationContext
            Toast.makeText(context, "Downloading…", Toast.LENGTH_SHORT).show()
            container.appScope.launch {
                runCatching { container.videoDownloader.saveWithAudio(url, item.dashManifestUrl, name) }
                    .onSuccess { withSound ->
                        val note = if (withSound) "" else " (no sound track found)"
                        Toast.makeText(app, "Saved to Movies/Filum$note", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(app, "Download failed", Toast.LENGTH_SHORT).show() }
            }
            return
        }
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(post.title.take(80))
            .setDescription("Filum")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(
                if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES,
                "Filum/$name",
            )
        runCatching { context.getSystemService<DownloadManager>()?.enqueue(request) }
            .onSuccess {
                val note = if (item is MediaItem.Video && !item.downloadHasAudio) " (video only, Reddit stores audio separately)" else ""
                Toast.makeText(context, "Downloading…$note", Toast.LENGTH_SHORT).show()
            }
            .onFailure { Toast.makeText(context, "Couldn't start the download", Toast.LENGTH_SHORT).show() }
    }

    fun shareUrl(item: MediaItem): String? = when (item) {
        is MediaItem.Image -> item.url
        is MediaItem.Video -> item.downloadUrl ?: item.url
        is MediaItem.Resolvable -> item.pageUrl
        is MediaItem.External -> item.url
    }

    fun share(context: Context, title: String, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** The post on reddit.com; media opened from a bare link falls back to that link. */
    fun permalink(post: Post): String =
        if (post.permalink.isBlank()) post.url.orEmpty() else "https://www.reddit.com${post.permalink}"
}
