package br.com.thiagojose.flamingo.updates

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdatesIntegrationTest {
    private val payload = """
        {
          "tag_name": "v1.2.3", "draft": false, "prerelease": false,
          "author": {"name": "ignored", "more": [1, 2]}, "body": "https://example.org",
          "assets": [
            {"name":"Flamingo.apk", "state":"uploaded", "size":8500000, "digest":null,
             "browser_download_url":"https://github.com/thiagojosetj/flamingo-android/releases/download/v1.2.3/Flamingo.apk"}
          ]
        }
    """.trimIndent()

    @Test
    fun parsesGitHubMetadataAndRejectsDuplicateKeysInvalidTypesAndTrailingJson() {
        val release = parseRelease(payload)
        assertEquals("1.2.3", release.version)
        assertEquals(8_500_000L, release.bytes)
        assertNull(release.sha256)
        for (invalid in listOf(
            payload.replace("\"draft\": false,", ""),
            payload.replace("\"draft\": false", "\"draft\": true, \"draft\": false"),
            payload.replace("false", "\"false\""),
            payload.replace("8500000", "\"8500000\""),
            payload.replace("github.com/", "example.org/"),
            payload + "{}",
        )) {
            assertTrue(runCatching { parseRelease(invalid) }.isFailure)
        }
    }

    @Test
    fun opensOnlyThePinnedApkOrKnownObtainiumPackages() {
        val requests = mutableListOf<Intent>()
        val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun startActivity(intent: Intent) {
                requests.add(intent)
                if (intent.`package` == "dev.imranr.obtainium") throw ActivityNotFoundException()
            }
        }
        assertTrue(context.openDownload(parseRelease(payload)))
        assertEquals(Intent.ACTION_VIEW, requests.single().action)
        assertEquals("https://github.com/thiagojosetj/flamingo-android/releases/download/v1.2.3/Flamingo.apk", requests.single().dataString)
        requests.clear()
        assertTrue(context.openObtainium())
        assertEquals(listOf("dev.imranr.obtainium", "dev.imranr.obtainium.fdroid"), requests.map { it.`package` })
        assertTrue(requests.all { it.dataString == "obtainium://add/https://github.com/thiagojosetj/flamingo-android" })
    }

    @Test
    fun privateSettingsRestoreAnOfferAndEraseAllKeys() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "test-updates-${UUID.randomUUID()}"
        val file = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            val prefs = UpdatePreferences(file)
            val initial = UpdateState("1.1.0")
            assertEquals(initial, prefs.read("1.1.0"))
            prefs.save(initial.copy(automatic = true, lastAttempt = 123L, latest = parseRelease(payload)))
            val restored = UpdatePreferences(file).read("1.1.0")
            assertTrue(restored.automatic)
            assertEquals(123L, restored.lastAttempt)
            assertEquals("1.2.3", restored.available?.version)
            assertNull(prefs.read("1.2.3").available)
            prefs.save(initial)
            assertTrue(file.all.isEmpty())
        } finally {
            context.deleteSharedPreferences(name)
        }
    }
}
