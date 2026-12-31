package pt.aguiarvieira.filum.ui.media

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil3.compose.AsyncImage
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.VideoFormat
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.ui.compose.material3.Player as PlayerUi

/**
 * One video page. The player exists while the page is composed (current page ± 1) and plays only
 * while [isActive]. GIF-like clips loop silently without controls.
 */
@Composable
fun VideoPlayer(
    video: MediaItem.Video,
    isActive: Boolean,
    showControls: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(video.url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(
                ExoMediaItem.Builder()
                    .setUri(video.url)
                    .apply {
                        when (video.format) {
                            VideoFormat.Hls -> setMimeType(MimeTypes.APPLICATION_M3U8)
                            VideoFormat.Dash -> setMimeType(MimeTypes.APPLICATION_MPD)
                            VideoFormat.Progressive -> Unit
                        }
                    }
                    .build(),
            )
            repeatMode = Player.REPEAT_MODE_ONE
            if (video.isGif) {
                volume = 0f
            } else {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    /* handleAudioFocus = */ true,
                )
            }
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player, isActive) {
        player.playWhenReady = isActive
        if (!isActive) player.seekTo(0)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (isActive) player.play() }

    PlayerUi(
        player = player,
        modifier = modifier,
        // TextureView: animates and clips correctly inside shared-element / dismiss transforms.
        surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        contentScale = ContentScale.Fit,
        // Until the first frame, show the (already cached) preview instead of a black shutter.
        shutter = {
            AsyncImage(
                model = video.previewUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        },
        showControls = showControls && !video.isGif,
        topControls = null,
    )
}
