package pt.aguiarvieira.filum.ui.account

import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.provider.Settings
import androidx.core.content.getSystemService

/** How many of the link domains Filum declares the user has allowed it to open. */
data class LinkHandlingStatus(val enabled: Int, val total: Int) {
    val allEnabled: Boolean get() = total > 0 && enabled == total
}

object LinkHandling {
    fun status(context: Context): LinkHandlingStatus? {
        val manager = context.getSystemService<DomainVerificationManager>() ?: return null
        val state = runCatching { manager.getDomainVerificationUserState(context.packageName) }.getOrNull() ?: return null
        val hosts = state.hostToStateMap
        val enabled = hosts.count { (_, value) ->
            value == DomainVerificationUserState.DOMAIN_STATE_SELECTED ||
                value == DomainVerificationUserState.DOMAIN_STATE_VERIFIED
        }
        return LinkHandlingStatus(enabled, hosts.size)
    }

    /** System "Open by default" page for Filum, where the user ticks the supported links. */
    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
