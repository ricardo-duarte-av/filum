package pt.aguiarvieira.filum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import pt.aguiarvieira.filum.navigation.FilumNavHost
import pt.aguiarvieira.filum.ui.theme.FilumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        WindowCompat.enableEdgeToEdge(window)
        super.onCreate(savedInstanceState)
        setContent {
            FilumTheme {
                FilumNavHost()
            }
        }
    }
}
