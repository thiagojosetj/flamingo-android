package br.com.thiagojose.flamingo.health

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

internal sealed interface SharedCapture {
    data class Image(val uri: Uri) : SharedCapture
    data object Invalid : SharedCapture
}

private val imageMime = Regex("""image/(?:\*|[A-Za-z0-9][A-Za-z0-9!#$&^_.+-]{0,126})""")

/** Only inspects the share envelope. The provider can still refuse access when the image is opened. */
internal fun sharedCapture(intent: Intent): SharedCapture? = when (intent.action) {
    Intent.ACTION_SEND_MULTIPLE -> SharedCapture.Invalid
    Intent.ACTION_SEND -> try {
        singleImageUri(intent)?.let { SharedCapture.Image(it) } ?: SharedCapture.Invalid
    } catch (_: RuntimeException) {
        // Unmarshalling untrusted extras may fail before their type can be checked.
        SharedCapture.Invalid
    }
    else -> null
}

private fun singleImageUri(intent: Intent): Uri? {
    if (intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION == 0) return null
    if (!imageMime.matches(intent.type ?: return null)) return null

    val clip = intent.clipData?.let {
        if (it.itemCount != 1) return null
        it.getItemAt(0).uri ?: return null
    }
    // Android can mirror EXTRA_STREAM in ClipData. Neither source may mask a malformed other one.
    val uri = if (intent.hasExtra(Intent.EXTRA_STREAM)) {
        val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: return null
        if (clip != null && stream != clip) return null
        stream
    } else {
        clip ?: return null
    }

    if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) return null
    return uri
}
