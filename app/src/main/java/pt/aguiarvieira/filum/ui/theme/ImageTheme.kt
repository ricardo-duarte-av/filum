package pt.aguiarvieira.filum.ui.theme

import android.content.Context
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.score.Score
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pt.aguiarvieira.filum.model.PostMedia

/**
 * Seed colours picked from post images the way Android picks a wallpaper's: quantise (Celebi),
 * then score for a colour that makes a good Material source. Cached per image URL; 0 marks
 * "no usable colour" so we don't retry.
 */
object ImageSeeds {
    private const val NONE = 0
    private val cache = LruCache<String, Int>(400)

    /** Null = not computed yet. */
    fun cached(url: String): Int? = cache.get(url)

    suspend fun load(context: Context, url: String): Int? {
        cache.get(url)?.let { return it.takeIf { it != NONE } }
        val seed = runCatching {
            val request = ImageRequest.Builder(context)
                .data(url)
                // Tiny software bitmap: enough for colour, cheap to read back.
                .size(Size(112, 112))
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
            withContext(Dispatchers.Default) {
                val bitmap = result.image.toBitmap()
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                Score.score(QuantizerCelebi.quantize(pixels, 128), desired = 1, fallbackColorArgb = null).firstOrNull()
            }
        }.getOrNull()
        cache.put(url, seed ?: NONE)
        return seed
    }
}

private val dynamicColors = MaterialDynamicColors()

/** A full Material colour scheme (tonal spot, like system dynamic colour) from one seed. */
fun colorSchemeFromSeed(seed: Int, dark: Boolean, base: ColorScheme): ColorScheme {
    val scheme = SchemeTonalSpot(Hct.fromInt(seed), isDark = dark, contrastLevel = 0.0)
    val colors = dynamicColors
    val themed = base.copy(
        primary = Color(colors.primary().getArgb(scheme)),
        onPrimary = Color(colors.onPrimary().getArgb(scheme)),
        primaryContainer = Color(colors.primaryContainer().getArgb(scheme)),
        onPrimaryContainer = Color(colors.onPrimaryContainer().getArgb(scheme)),
        inversePrimary = Color(colors.inversePrimary().getArgb(scheme)),
        secondary = Color(colors.secondary().getArgb(scheme)),
        onSecondary = Color(colors.onSecondary().getArgb(scheme)),
        secondaryContainer = Color(colors.secondaryContainer().getArgb(scheme)),
        onSecondaryContainer = Color(colors.onSecondaryContainer().getArgb(scheme)),
        tertiary = Color(colors.tertiary().getArgb(scheme)),
        onTertiary = Color(colors.onTertiary().getArgb(scheme)),
        tertiaryContainer = Color(colors.tertiaryContainer().getArgb(scheme)),
        onTertiaryContainer = Color(colors.onTertiaryContainer().getArgb(scheme)),
        background = Color(colors.background().getArgb(scheme)),
        onBackground = Color(colors.onBackground().getArgb(scheme)),
        surface = Color(colors.surface().getArgb(scheme)),
        onSurface = Color(colors.onSurface().getArgb(scheme)),
        surfaceVariant = Color(colors.surfaceVariant().getArgb(scheme)),
        onSurfaceVariant = Color(colors.onSurfaceVariant().getArgb(scheme)),
        surfaceTint = Color(colors.surfaceTint().getArgb(scheme)),
        inverseSurface = Color(colors.inverseSurface().getArgb(scheme)),
        inverseOnSurface = Color(colors.inverseOnSurface().getArgb(scheme)),
        error = Color(colors.error().getArgb(scheme)),
        onError = Color(colors.onError().getArgb(scheme)),
        errorContainer = Color(colors.errorContainer().getArgb(scheme)),
        onErrorContainer = Color(colors.onErrorContainer().getArgb(scheme)),
        outline = Color(colors.outline().getArgb(scheme)),
        outlineVariant = Color(colors.outlineVariant().getArgb(scheme)),
        scrim = Color(colors.scrim().getArgb(scheme)),
        surfaceBright = Color(colors.surfaceBright().getArgb(scheme)),
        surfaceDim = Color(colors.surfaceDim().getArgb(scheme)),
        surfaceContainer = Color(colors.surfaceContainer().getArgb(scheme)),
        surfaceContainerHigh = Color(colors.surfaceContainerHigh().getArgb(scheme)),
        surfaceContainerHighest = Color(colors.surfaceContainerHighest().getArgb(scheme)),
        surfaceContainerLow = Color(colors.surfaceContainerLow().getArgb(scheme)),
        surfaceContainerLowest = Color(colors.surfaceContainerLowest().getArgb(scheme)),
        primaryFixed = Color(colors.primaryFixed().getArgb(scheme)),
        primaryFixedDim = Color(colors.primaryFixedDim().getArgb(scheme)),
        onPrimaryFixed = Color(colors.onPrimaryFixed().getArgb(scheme)),
        onPrimaryFixedVariant = Color(colors.onPrimaryFixedVariant().getArgb(scheme)),
        secondaryFixed = Color(colors.secondaryFixed().getArgb(scheme)),
        secondaryFixedDim = Color(colors.secondaryFixedDim().getArgb(scheme)),
        onSecondaryFixed = Color(colors.onSecondaryFixed().getArgb(scheme)),
        onSecondaryFixedVariant = Color(colors.onSecondaryFixedVariant().getArgb(scheme)),
        tertiaryFixed = Color(colors.tertiaryFixed().getArgb(scheme)),
        tertiaryFixedDim = Color(colors.tertiaryFixedDim().getArgb(scheme)),
        onTertiaryFixed = Color(colors.onTertiaryFixed().getArgb(scheme)),
        onTertiaryFixedVariant = Color(colors.onTertiaryFixedVariant().getArgb(scheme)),
    )
    // Keep a pure-black background black; the image tints the containers on top of it.
    return if (base.background == Color.Black) themed.toPureBlack() else themed
}

fun lerp(from: ColorScheme, to: ColorScheme, fraction: Float): ColorScheme = from.copy(
    primary = lerp(from.primary, to.primary, fraction),
    onPrimary = lerp(from.onPrimary, to.onPrimary, fraction),
    primaryContainer = lerp(from.primaryContainer, to.primaryContainer, fraction),
    onPrimaryContainer = lerp(from.onPrimaryContainer, to.onPrimaryContainer, fraction),
    inversePrimary = lerp(from.inversePrimary, to.inversePrimary, fraction),
    secondary = lerp(from.secondary, to.secondary, fraction),
    onSecondary = lerp(from.onSecondary, to.onSecondary, fraction),
    secondaryContainer = lerp(from.secondaryContainer, to.secondaryContainer, fraction),
    onSecondaryContainer = lerp(from.onSecondaryContainer, to.onSecondaryContainer, fraction),
    tertiary = lerp(from.tertiary, to.tertiary, fraction),
    onTertiary = lerp(from.onTertiary, to.onTertiary, fraction),
    tertiaryContainer = lerp(from.tertiaryContainer, to.tertiaryContainer, fraction),
    onTertiaryContainer = lerp(from.onTertiaryContainer, to.onTertiaryContainer, fraction),
    background = lerp(from.background, to.background, fraction),
    onBackground = lerp(from.onBackground, to.onBackground, fraction),
    surface = lerp(from.surface, to.surface, fraction),
    onSurface = lerp(from.onSurface, to.onSurface, fraction),
    surfaceVariant = lerp(from.surfaceVariant, to.surfaceVariant, fraction),
    onSurfaceVariant = lerp(from.onSurfaceVariant, to.onSurfaceVariant, fraction),
    surfaceTint = lerp(from.surfaceTint, to.surfaceTint, fraction),
    inverseSurface = lerp(from.inverseSurface, to.inverseSurface, fraction),
    inverseOnSurface = lerp(from.inverseOnSurface, to.inverseOnSurface, fraction),
    error = lerp(from.error, to.error, fraction),
    onError = lerp(from.onError, to.onError, fraction),
    errorContainer = lerp(from.errorContainer, to.errorContainer, fraction),
    onErrorContainer = lerp(from.onErrorContainer, to.onErrorContainer, fraction),
    outline = lerp(from.outline, to.outline, fraction),
    outlineVariant = lerp(from.outlineVariant, to.outlineVariant, fraction),
    scrim = lerp(from.scrim, to.scrim, fraction),
    surfaceBright = lerp(from.surfaceBright, to.surfaceBright, fraction),
    surfaceDim = lerp(from.surfaceDim, to.surfaceDim, fraction),
    surfaceContainer = lerp(from.surfaceContainer, to.surfaceContainer, fraction),
    surfaceContainerHigh = lerp(from.surfaceContainerHigh, to.surfaceContainerHigh, fraction),
    surfaceContainerHighest = lerp(from.surfaceContainerHighest, to.surfaceContainerHighest, fraction),
    surfaceContainerLow = lerp(from.surfaceContainerLow, to.surfaceContainerLow, fraction),
    surfaceContainerLowest = lerp(from.surfaceContainerLowest, to.surfaceContainerLowest, fraction),
    primaryFixed = lerp(from.primaryFixed, to.primaryFixed, fraction),
    primaryFixedDim = lerp(from.primaryFixedDim, to.primaryFixedDim, fraction),
    onPrimaryFixed = lerp(from.onPrimaryFixed, to.onPrimaryFixed, fraction),
    onPrimaryFixedVariant = lerp(from.onPrimaryFixedVariant, to.onPrimaryFixedVariant, fraction),
    secondaryFixed = lerp(from.secondaryFixed, to.secondaryFixed, fraction),
    secondaryFixedDim = lerp(from.secondaryFixedDim, to.secondaryFixedDim, fraction),
    onSecondaryFixed = lerp(from.onSecondaryFixed, to.onSecondaryFixed, fraction),
    onSecondaryFixedVariant = lerp(from.onSecondaryFixedVariant, to.onSecondaryFixedVariant, fraction),
    tertiaryFixed = lerp(from.tertiaryFixed, to.tertiaryFixed, fraction),
    tertiaryFixedDim = lerp(from.tertiaryFixedDim, to.tertiaryFixedDim, fraction),
    onTertiaryFixed = lerp(from.onTertiaryFixed, to.onTertiaryFixed, fraction),
    onTertiaryFixedVariant = lerp(from.onTertiaryFixedVariant, to.onTertiaryFixedVariant, fraction),
)

/**
 * Themes [content] from the post's image: once the seed colour is known the colour scheme fades
 * from the app theme to the image's own. Images already seen apply at once, without the fade, so
 * scrolling back doesn't replay it. Sample art (no URL) seeds from its placeholder colour.
 */
@Composable
fun PostImageTheme(media: PostMedia?, enabled: Boolean = true, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val url = media?.url
    val placeholderSeed = if (media != null && url == null) media.placeholderArgb.toInt() else null
    if (!enabled || !LocalImageColors.current || (url == null && placeholderSeed == null)) {
        content()
        return
    }
    val context = LocalContext.current
    val dark = base.surface.luminance() < 0.5f
    val initial = remember(url) { placeholderSeed ?: url?.let(ImageSeeds::cached) }
    var seed by remember(url) { mutableStateOf(initial?.takeIf { it != 0 }) }
    val fade = remember(url) { Animatable(if (initial != null) 1f else 0f) }
    val effects = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(url) {
        if (seed == null && initial == null && url != null) {
            seed = ImageSeeds.load(context, url)
            if (seed != null) fade.animateTo(1f, effects)
        }
    }
    val target = remember(seed, dark, base) { seed?.let { colorSchemeFromSeed(it, dark, base) } }
    val scheme = when {
        target == null -> base
        fade.value >= 1f -> target
        else -> lerp(base, target, fade.value)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
