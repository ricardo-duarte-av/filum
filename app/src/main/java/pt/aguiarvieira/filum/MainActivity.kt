package pt.aguiarvieira.filum

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.navigation.FilumRoot
import pt.aguiarvieira.filum.ui.theme.FilumTheme

class MainActivity : ComponentActivity() {

    private val container get() = (application as FilumApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        WindowCompat.enableEdgeToEdge(window)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                FilumTheme {
                    FilumRoot()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data?.toString() ?: return
        if (container.auth.isRedirect(uri)) {
            handleOAuthRedirect(intent)
        } else if (uri.startsWith("http://") || uri.startsWith("https://")) {
            // reddit.com / redd.it / redgifs links opened from other apps.
            container.links.offer(uri)
        }
    }

    /** `pt.aguiarvieira.filum://oauth?...` coming back from the Custom Tab. */
    private fun handleOAuthRedirect(intent: Intent?) {
        val uri = intent?.data?.toString() ?: return
        if (!container.auth.isRedirect(uri)) return
        lifecycleScope.launch {
            val message = runCatching { container.auth.completeLogin(uri) }
                .fold({ "Logged in as u/$it" }, { it.message ?: "Login failed" })
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
        }
    }
}
