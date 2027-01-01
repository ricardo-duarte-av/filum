package pt.aguiarvieira.filum.ui.markdown

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import io.ktor.http.Url

private const val TAG = "FilumLinks"

/** Hosts whose links Filum claims itself: handing them to Android would just reopen Filum. */
private val ownHosts = RedditLink.redditHosts + setOf(
    "redd.it", "v.redd.it", "i.redd.it", "preview.redd.it", "redgifs.com", "www.redgifs.com", "v3.redgifs.com",
)

/**
 * Opens a web link outside Filum.
 * - Links Filum handles itself (reddit.com, redd.it, redgifs) always go to a browser, so "Open in
 *   browser" leaves the app instead of looping back into it.
 * - Other links go to the app that owns them when one is installed (YouTube, for instance), and
 *   otherwise to a browser's Custom Tab.
 */
fun openInCustomTab(context: Context, url: String) {
    val uri = Uri.parse(url)
    val host = runCatching { Url(url).host.lowercase() }.getOrDefault("")
    if (host !in ownHosts && openInNativeApp(context, uri)) return

    val browser = browserPackage(context)
    val opened = runCatching {
        val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
        browser?.let { tab.intent.setPackage(it) }
        tab.launchUrl(context, uri)
    }.onFailure { Log.w(TAG, "Custom Tab failed for $url", it) }.isSuccess
    if (opened) return

    // No browser found: let Android offer whatever can open it.
    runCatching {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), null))
    }.onFailure {
        Log.w(TAG, "Nothing can open $url", it)
        Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
    }
}

/** An installed app other than a browser (and other than Filum) that claims the link. */
private fun openInNativeApp(context: Context, uri: Uri): Boolean = try {
    context.startActivity(
        Intent(Intent.ACTION_VIEW, uri)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER),
    )
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (e: RuntimeException) {
    Log.w(TAG, "Native app launch failed for $uri", e)
    false
}

/** The default browser if there is one, else one that supports Custom Tabs, else any browser. */
private fun browserPackage(context: Context): String? {
    val pm = context.packageManager
    val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
    val browsers = pm.queryIntentActivities(probe, PackageManager.MATCH_ALL)
        .map { it.activityInfo.packageName }
        .filter { it != context.packageName }
        .distinct()
    if (browsers.isEmpty()) return null
    val default = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    if (default != null && default in browsers) return default
    return CustomTabsClient.getPackageName(context, browsers, true) ?: browsers.first()
}
