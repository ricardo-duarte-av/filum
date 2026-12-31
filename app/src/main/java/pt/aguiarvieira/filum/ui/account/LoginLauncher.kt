package pt.aguiarvieira.filum.ui.account

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuth

/** Opens Reddit's authorize page in a Custom Tab; the redirect lands back in MainActivity. */
suspend fun launchRedditLogin(context: Context, auth: RedditAuth) {
    runCatching { auth.beginLogin() }
        .onSuccess { url ->
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                .build()
                .launchUrl(context, Uri.parse(url))
        }
        .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
}
