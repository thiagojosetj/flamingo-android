package br.com.thiagojose.flamingo.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseTest {
    private val apk = ReleaseAsset(
        "Flamingo.apk", 10_237_196, "uploaded",
        "https://github.com/thiagojosetj/flamingo-android/releases/download/v1.10.2/Flamingo.apk",
        "sha256:" + "ab".repeat(32),
    )

    @Test
    fun stableReleaseHasOneCanonicalApkAndMayAlsoHaveChecksums() {
        val checksum = apk.copy(name = "SHA256SUMS.txt", digest = null)
        val release = Release.validate("v1.10.2", false, false, listOf(checksum, apk))
        assertEquals("1.10.2", release.version)
        assertEquals("Flamingo.apk", release.fileName)
        assertEquals(apk.url, release.downloadUrl)
        assertEquals(10_237_196L, release.bytes)
        assertEquals("ab".repeat(32), release.sha256)
    }

    @Test
    fun supportsLegacyFileNameOnlyOnFirstRelease() {
        val legacy = apk.copy(
            name = "Flamingo-1.0.0.apk",
            url = "https://github.com/thiagojosetj/flamingo-android/releases/download/v1.0.0/Flamingo-1.0.0.apk",
        )
        val release = Release.validate("v1.0.0", false, false, listOf(legacy))
        assertEquals(legacy.url, release.downloadUrl)
        assertFalse(release.isNewerThan("1.1.0"))
        assertThrows(IllegalArgumentException::class.java) {
            Release.validate("v1.10.2", false, false, listOf(legacy.copy(
                name = "Flamingo-1.10.2.apk", url = legacy.url.replace("1.0.0", "1.10.2"),
            )))
        }
    }

    @Test
    fun comparesEachComponentNumericallyAndNeverOffersAnEqualOrOlderRelease() {
        val release = Release.validate("v1.10.2", false, false, listOf(apk.copy(digest = null)))
        for (version in listOf("0.99.99", "1.9.42", "1.10.1", "1.10.1-dev")) {
            assertTrue(version, release.isNewerThan(version))
        }
        for (version in listOf("1.10.2", "1.10.2-dev", "1.10.10", "1.11.0", "2.0.0")) {
            assertFalse(version, release.isNewerThan(version))
        }
        assertThrows(IllegalArgumentException::class.java) { release.isNewerThan("desconhecida") }
    }

    @Test
    fun rejectsDraftsPreviewsAndNoncanonicalVersionsEvenWithMatchingNames() {
        assertThrows(IllegalArgumentException::class.java) { Release.validate("v1.10.2", true, false, listOf(apk)) }
        assertThrows(IllegalArgumentException::class.java) { Release.validate("v1.10.2", false, true, listOf(apk)) }
        for (tag in listOf("1.10.2", "v01.10.2", "v1.10", "v1.10.2-rc", "v1.2.9999999999999", "v1.10.2/..", "v1.10.2\n")) {
            val fileName = "Flamingo.apk"
            val url = "https://github.com/thiagojosetj/flamingo-android/releases/download/$tag/$fileName"
            assertThrows(tag, IllegalArgumentException::class.java) {
                Release.validate(tag, false, false, listOf(apk.copy(name = fileName, url = url)))
            }
        }
    }

    @Test
    fun rejectsUntrustedOrAmbiguousDownloads() {
        val invalid = listOf(
            emptyList(), listOf(apk, apk.copy(name = "other.APK")), listOf(apk.copy(name = "old.apk")),
            listOf(apk.copy(bytes = 0)), listOf(apk.copy(state = "starter")), listOf(apk.copy(digest = "abc")),
            listOf(apk.copy(url = apk.url.replace("github.com", "github.com.example.org"))),
            listOf(apk.copy(url = apk.url.replace("thiagojosetj", "other"))),
            listOf(apk.copy(url = apk.url + "?redirect=https://example.org")),
            listOf(apk.copy(url = apk.url.replace("https:", "http:"))),
        )
        for (assets in invalid) {
            assertThrows(IllegalArgumentException::class.java) { Release.validate("v1.10.2", false, false, assets) }
        }
    }
}
