package br.com.thiagojose.flamingo.updates

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.net.toUri

private const val ACTION = "br.com.thiagojose.flamingo.UPDATE_RESULT"

internal fun installResult(status: Int): AutoStatus = when (status) {
    PackageInstaller.STATUS_SUCCESS -> AutoStatus.CURRENT
    PackageInstaller.STATUS_PENDING_USER_ACTION -> AutoStatus.NEEDS_CONFIRMATION
    else -> AutoStatus.INSTALL_FAILED
}

@RequiresApi(31)
internal fun installCallback(context: Context, attempt: String): PendingIntent {
    val result = Intent(context, InstallResultReceiver::class.java)
        .setAction(ACTION)
        .setData("flamingo-install://result/$attempt".toUri())
    // PackageInstaller supplies the status extras. The target, action and attempt are fixed.
    return PendingIntent.getBroadcast(context, 0, result, PendingIntent.FLAG_MUTABLE)
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updates = AutoUpdates.get(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> updates.refresh()
            ACTION -> {
                if (Build.VERSION.SDK_INT < 31) return
                val attempt = intent.data?.lastPathSegment ?: return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                val result = installResult(status)
                // Never open the confirmation activity in the background or repeat the same download.
                val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
                updates.received(attempt, id, result)
                // Revoking consent also clears the attempt. Its pending system session still needs cleanup.
                if (result == AutoStatus.NEEDS_CONFIRMATION) {
                    val installer = context.packageManager.packageInstaller
                    try {
                        val ours = installer.mySessions.any { it.sessionId == id && it.appPackageName == context.packageName }
                        if (ours) installer.abandonSession(id)
                    } catch (_: RuntimeException) {
                        // The session may already have expired.
                    }
                }
                installCallback(context, attempt).cancel()
            }
        }
    }
}
