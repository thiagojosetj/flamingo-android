package br.com.thiagojose.flamingo.health

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Parcel
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedCaptureTest {
    // No provider exists for these synthetic URIs. Recognition must never open the image.
    private val image = Uri.parse("content://example.invalid/images/42")
    private val other = Uri.parse("content://example.invalid/images/43")

    @Test
    fun unrelatedLaunchesAreIgnoredEvenWithAStream() {
        assertNull(sharedCapture(Intent(Intent.ACTION_MAIN)))
        assertNull(sharedCapture(send().setAction(Intent.ACTION_VIEW).putExtra(Intent.EXTRA_STREAM, image)))
    }

    @Test
    fun acceptsOneStreamAfterAndroidUnparcelsTheIntent() {
        val intent = send().putExtra(Intent.EXTRA_STREAM, image)
        assertEquals(SharedCapture.Image(image), sharedCapture(roundTrip(intent)))
    }

    @Test
    fun acceptsASingleClipWithoutAStreamOrContentLookup() {
        val intent = send("image/*").apply { clipData = ClipData.newRawUri(null, image) }
        assertEquals(SharedCapture.Image(image), sharedCapture(roundTrip(intent)))
    }

    @Test
    fun acceptsMatchingRepresentationsAndIgnoresAnOptionalCaption() {
        val intent = send("image/jpeg").putExtra(Intent.EXTRA_STREAM, image).apply {
            clipData = ClipData.newRawUri(null, image)
            putExtra(Intent.EXTRA_TEXT, "Legenda")
        }
        assertEquals(SharedCapture.Image(image), sharedCapture(roundTrip(intent)))
    }

    @Test
    fun rejectsConflictingUrisAndClipsWithoutAnUri() {
        val intent = send().putExtra(Intent.EXTRA_STREAM, image)
        intent.clipData = ClipData.newRawUri(null, other)
        assertInvalid(intent)
        intent.clipData = ClipData.newPlainText(null, image.toString())
        assertInvalid(intent)
    }

    @Test
    fun rejectsBatchesEvenIfTheSenderUsesTheSingleShareActionOrRepeatsAnImage() {
        assertInvalid(send().setAction(Intent.ACTION_SEND_MULTIPLE)
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(image)))
        val intent = send().putExtra(Intent.EXTRA_STREAM, image)
        intent.clipData = ClipData.newRawUri(null, image).apply { addItem(ClipData.Item(image)) }
        assertInvalid(intent)
    }

    @Test
    fun aValidClipCannotHideAMalformedStream() {
        val intent = send().apply { clipData = ClipData.newRawUri(null, image) }
        assertInvalid(intent.putExtra(Intent.EXTRA_STREAM, null as Uri?))
        assertInvalid(intent.putExtra(Intent.EXTRA_STREAM, image.toString()))
        assertInvalid(intent.putExtra(Intent.EXTRA_STREAM, Intent(Intent.ACTION_VIEW)))
        assertInvalid(intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(image, other)))
    }

    @Test
    fun requiresAnImageTypeAndExplicitReadGrant() {
        for (type in listOf(null, "*/*", "text/plain", "image/", "image/png/other", "image/ bad")) {
            assertInvalid(send(type).putExtra(Intent.EXTRA_STREAM, image))
        }
        val intent = send().putExtra(Intent.EXTRA_STREAM, image)
        assertInvalid(intent.setFlags(0))
        assertInvalid(intent.setFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
    }

    @Test
    fun rejectsMissingStreamsAndOtherUriSources() {
        assertInvalid(send())
        assertInvalid(send().setDataAndType(image, "image/png"))
        assertInvalid(send().putExtra(Intent.EXTRA_TEXT, image.toString()))
    }

    @Test
    fun requiresContentSchemeAndAuthorityForEitherRepresentation() {
        for (value in listOf("file:///image.png", "https://example.invalid/a", "content:42", "content:///42", "content://%20/42")) {
            val uri = Uri.parse(value)
            assertInvalid(send().putExtra(Intent.EXTRA_STREAM, uri))
            assertInvalid(send().apply { clipData = ClipData.newRawUri(null, uri) })
        }
    }

    private fun send(type: String? = "image/png") = Intent(Intent.ACTION_SEND)
        .setType(type)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    private fun assertInvalid(intent: Intent) {
        assertEquals(SharedCapture.Invalid, sharedCapture(roundTrip(intent)))
    }

    private fun roundTrip(intent: Intent): Intent {
        val parcel = Parcel.obtain()
        try {
            intent.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            return Intent.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
    }
}
