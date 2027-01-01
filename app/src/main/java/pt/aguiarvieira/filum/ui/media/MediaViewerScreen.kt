package pt.aguiarvieira.filum.ui.media

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import pt.aguiarvieira.filum.model.SampleScene
import pt.aguiarvieira.filum.ui.feed.SampleArt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.request.ImageRequest
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import pt.aguiarvieira.filum.data.media.MediaActions
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.motion.sharedMedia
import kotlin.math.abs

/**
 * Full-screen, black media viewer: a pager over the post's media (gallery order). Images zoom
 * (pinch / double tap), videos play via Media3. The initial page is the far end of a shared-element
 * transition from the tapped preview; swipe down or back to dismiss.
 */
@Composable
fun MediaViewerScreen(
    post: Post,
    initialIndex: Int,
    sharedKey: String?,
    onBack: () -> Unit,
    resolve: suspend (MediaItem.Resolvable) -> MediaItem.Video,
    onDownload: (MediaItem, Int) -> Unit,
    onShare: (MediaItem) -> Unit,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = post.mediaItems
    val pager = rememberPagerState(initialPage = initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size }
    var chrome by rememberSaveable { mutableStateOf(true) }
    val zoomed = remember { mutableStateMapOf<Int, Boolean>() }
    val currentZoomed = zoomed[pager.currentPage] == true
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme
    val dismissOffset = remember { Animatable(0f) }
    // Resolved third-party videos, so the toolbar can download/share them too.
    val resolved = remember { mutableStateMapOf<Int, MediaItem.Video>() }

    ImmersiveSystemBars(hidden = !chrome)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val progress = (abs(dismissOffset.value) / (heightPx * 0.4f)).coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 1f - 0.85f * progress)),
        )
        HorizontalPager(
            state = pager,
            beyondViewportPageCount = 1,
            userScrollEnabled = !currentZoomed,
            key = { it },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = dismissOffset.value
                    val scale = 1f - 0.15f * progress
                    scaleX = scale
                    scaleY = scale
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    enabled = !currentZoomed,
                    state = rememberDraggableState { delta -> scope.launch { dismissOffset.snapTo(dismissOffset.value + delta) } },
                    onDragStopped = { velocity ->
                        if (abs(dismissOffset.value) > heightPx * 0.15f || abs(velocity) > 2500f) {
                            onBack()
                        } else {
                            dismissOffset.animateTo(0f, motion.fastSpatialSpec())
                        }
                    },
                ),
        ) { page ->
            val item = items[page]
            val frameModifier = if (page == initialIndex && sharedKey != null) Modifier.sharedMedia(sharedKey) else Modifier
            MediaPage(
                item = item,
                post = post,
                isActive = pager.settledPage == page,
                showControls = chrome,
                frameModifier = frameModifier,
                onTap = { chrome = !chrome },
                onZoomChanged = { zoomed[page] = it },
                resolve = resolve,
                onResolved = { resolved[page] = it },
                onOpenExternal = onOpenExternal,
            )
        }

        val current = items.getOrNull(pager.currentPage)
        val actionable = current?.let { resolved[pager.currentPage] ?: it }
        AnimatedVisibility(
            visible = chrome && progress < 0.05f,
            enter = fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { -it / 3 },
            exit = fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { -it / 3 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ViewerTopBar(
                counter = if (items.size > 1) "${pager.currentPage + 1} / ${items.size}" else null,
                canDownload = actionable?.let { MediaActions.downloadUrl(it) } != null,
                onBack = onBack,
                onShare = { actionable?.let(onShare) },
                onDownload = { actionable?.let { onDownload(it, pager.currentPage) } },
                onOpenInBrowser = { onOpenExternal(MediaActions.permalink(post)) },
            )
        }
        AnimatedVisibility(
            visible = chrome && progress < 0.05f,
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ViewerCaption(title = post.title, caption = current?.caption, subreddit = post.subreddit)
        }
    }
}

@Composable
private fun MediaPage(
    item: MediaItem,
    post: Post,
    isActive: Boolean,
    showControls: Boolean,
    frameModifier: Modifier,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    resolve: suspend (MediaItem.Resolvable) -> MediaItem.Video,
    onResolved: (MediaItem.Video) -> Unit,
    onOpenExternal: (String) -> Unit,
) {
    val placeholder = Color(post.media?.placeholderArgb ?: 0xFF222222)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (item) {
            is MediaItem.Image -> ZoomableImagePage(item, placeholder, post.media?.sampleScene, frameModifier, onTap, onZoomChanged)
            is MediaItem.Video -> VideoFrame(item, frameModifier, onTap) {
                VideoPlayer(item, isActive, showControls, Modifier.fillMaxSize())
            }
            is MediaItem.Resolvable -> {
                val result by produceState<Result<MediaItem.Video>?>(null, item) {
                    value = runCatching { resolve(item) }.onSuccess(onResolved)
                }
                val video = result?.getOrNull()
                when {
                    video != null -> VideoFrame(video, frameModifier, onTap) {
                        VideoPlayer(video, isActive, showControls, Modifier.fillMaxSize())
                    }
                    result?.isFailure == true -> PagePlaceholder(item, frameModifier) {
                        Text(result?.exceptionOrNull()?.message ?: "Couldn't load this video", color = Color.White)
                        FilledTonalButton(onClick = { onOpenExternal(item.pageUrl) }) { Text("Open in browser") }
                    }
                    else -> PagePlaceholder(item, frameModifier) { LoadingIndicator(Modifier.size(56.dp)) }
                }
            }
            is MediaItem.External -> PagePlaceholder(item, frameModifier) {
                FilledTonalButton(onClick = { onOpenExternal(item.url) }) { Text("Open link") }
            }
        }
    }
}

/** A box with the media's aspect ratio, centred: the shared-element frame. */
@Composable
private fun MediaFrame(aspectRatio: Float?, modifier: Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val screenRatio = maxWidth / maxHeight
        val ratio = aspectRatio ?: screenRatio
        Box(
            modifier
                .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < screenRatio),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun ZoomableImagePage(
    item: MediaItem.Image,
    placeholder: Color,
    sampleScene: SampleScene?,
    frameModifier: Modifier,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val zoomState = rememberZoomableState(ZoomSpec(maxZoomFactor = 5f))
    val imageState = rememberZoomableImageState(zoomState)
    LaunchedEffect(zoomState) {
        snapshotFlow { (zoomState.zoomFraction ?: 0f) > 0.01f }.collect(onZoomChanged)
    }
    MediaFrame(item.aspectRatio, frameModifier) {
        if (!imageState.isImageDisplayed) {
            Box(Modifier.fillMaxSize().background(placeholder.copy(alpha = 0.35f)))
        }
        if (item.url.isBlank() && sampleScene != null) SampleArt(sampleScene, Modifier.fillMaxSize())
        if (item.url.isNotBlank()) {
            ZoomableAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.url)
                    // Show the feed's cached preview instantly while the full image loads.
                    .placeholderMemoryCacheKey(item.previewUrl)
                    .build(),
                contentDescription = item.caption,
                state = imageState,
                contentScale = ContentScale.Fit,
                clipToBounds = false,
                onClick = { onTap() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun VideoFrame(video: MediaItem.Video, frameModifier: Modifier, onTap: () -> Unit, content: @Composable () -> Unit) {
    MediaFrame(video.aspectRatio, frameModifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap)) {
        content()
    }
}

@Composable
private fun PagePlaceholder(item: MediaItem, frameModifier: Modifier, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        MediaFrame(item.aspectRatio, frameModifier) {
            coil3.compose.AsyncImage(
                model = item.previewUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.5f },
            )
        }
        Column(
            Modifier.align(Alignment.Center).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content() }
    }
}

@Composable
private fun ViewerTopBar(
    counter: String?,
    canDownload: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    val iconColors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, colors = iconColors) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close") }
        Text(
            counter.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = Color.White,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        IconButton(onClick = onShare, colors = iconColors) { Icon(Icons.Rounded.Share, "Share") }
        if (canDownload) {
            IconButton(onClick = onDownload, colors = iconColors) { Icon(Icons.Rounded.Download, "Download") }
        }
        IconButton(onClick = onOpenInBrowser, colors = iconColors) { Icon(Icons.Rounded.OpenInBrowser, "Open on Reddit") }
    }
}

@Composable
private fun ViewerCaption(title: String, caption: String?, subreddit: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        caption?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        Text(
            if (subreddit.isBlank()) title else "r/$subreddit · $title",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.75f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Light-on-dark system bar icons while the viewer is shown; bars hide with the chrome. */
@Composable
private fun ImmersiveSystemBars(hidden: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = view.context.findActivity()?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    DisposableEffect(controller) {
        val lightStatus = controller.isAppearanceLightStatusBars
        val lightNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.isAppearanceLightStatusBars = lightStatus
            controller.isAppearanceLightNavigationBars = lightNav
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(controller, hidden) {
        if (hidden) controller.hide(WindowInsetsCompat.Type.systemBars()) else controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
