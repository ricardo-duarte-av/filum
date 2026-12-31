package pt.aguiarvieira.filum.ui.theme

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
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && darkTheme -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        darkTheme -> FilumDarkColors
        else -> FilumLightColors
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = FilumShapes,
        typography = FilumTypography,
        content = content,
    )
}
