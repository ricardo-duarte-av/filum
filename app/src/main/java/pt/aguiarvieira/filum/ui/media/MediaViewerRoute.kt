package pt.aguiarvieira.filum.ui.media

import pt.aguiarvieira.filum.ui.theme.PostImageTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import pt.aguiarvieira.filum.data.media.MediaActions
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.ui.markdown.openInCustomTab
import pt.aguiarvieira.filum.ui.motion.SharedKeys

@Composable
fun MediaViewerRoute(postId: String, index: Int, origin: String?, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val post = container.posts.cached(postId)
    if (post == null || post.mediaItems.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("This media is no longer available", color = Color.White)
        }
        return
    }
    // Controls take the image's own colours (already known from the card it came from).
    PostImageTheme(post.media) {
        MediaViewerScreen(
            post = post,
            initialIndex = index,
            sharedKey = origin?.let { SharedKeys.postMedia(postId, it) },
            onBack = onBack,
            resolve = container.media::resolve,
            onDownload = { item, i -> MediaActions.download(context, post, item, i) },
            onShare = { item -> MediaActions.share(context, post.title, MediaActions.shareUrl(item) ?: MediaActions.permalink(post)) },
            onOpenExternal = { url -> openInCustomTab(context, url) },
        )
    }
}
