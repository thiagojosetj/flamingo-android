package br.com.thiagojose.flamingo.updates

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

internal fun Context.openDownload(release: Release): Boolean = open(release.downloadUrl)

internal fun Context.openObtainium(): Boolean {
    val link = "obtainium://add/$REPOSITORY"
    return open(link, "dev.imranr.obtainium") || open(link, "dev.imranr.obtainium.fdroid")
}

private fun Context.open(url: String, target: String? = null): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(target))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
