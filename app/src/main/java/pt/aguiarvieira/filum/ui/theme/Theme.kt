package pt.aguiarvieira.filum.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** M3 Expressive shape scale: generous, rounded containers. */
val FilumShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Default M3 type scale, which includes the Expressive "emphasized" variants. */
val FilumTypography = Typography()

/**
 * Filum theme. Always uses [MotionScheme.expressive]: spring-based (physics) motion where spatial
 * specs overshoot slightly and effects specs are critically damped. Every transition in the app
 * pulls its specs from `MaterialTheme.motionScheme` so motion stays consistent and interruptible.
 */
@Composable
fun FilumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    /** Dark theme on true black (OLED): backgrounds and surfaces go to #000. */
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = when {
        dynamicColor && darkTheme -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        darkTheme -> FilumDarkColors
        else -> FilumLightColors
    }
    val colorScheme = if (darkTheme && pureBlack) base.toPureBlack() else base
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = FilumShapes,
        typography = FilumTypography,
        content = content,
    )
}

/** True black backgrounds; containers stay a few steps above so cards and sheets still read. */
fun ColorScheme.toPureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = surfaceContainerLowest,
    surfaceContainer = surfaceContainerLow,
    surfaceContainerHigh = surfaceContainer,
    surfaceContainerHighest = surfaceContainerHigh,
)

/** Whether cards take their colours from their images (a setting). */
val LocalImageColors = staticCompositionLocalOf { true }
