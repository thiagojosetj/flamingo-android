package br.com.thiagojose.flamingo.updates

import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkVerificationTest {
    private val certificate = "bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88"
    private val sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val release = Release("1.10.0", 3, sha256)
    private val installed = ApkIdentity(
        "br.com.thiagojose.flamingo", "1.9.6", 9, 37, false, listOf(certificate),
        setOf("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
    )
    private val candidate = installed.copy(version = "1.10.0", code = 10)

    @Test
    fun acceptsTheProductionUpdateEvenIfItDropsAnExistingPermission() {
        verifyReplacement(installed, candidate, release)
        verifyReplacement(installed, candidate.copy(permissions = setOf("android.permission.INTERNET")), release)
    }

    @Test
    fun neitherASharedUnknownKeyNorAnExtraOrAbsentSignerIsTrusted() {
        for (signers in listOf(emptyList(), listOf("0".repeat(64)), listOf(certificate, "a".repeat(64)))) {
            val other = installed.copy(signers = signers)
            val apk = candidate.copy(signers = signers)
            rejects(other, apk)
            rejects(installed, apk)
            rejects(other, candidate)
        }
    }

    @Test
    fun rejectsOtherPackagesDevelopmentBuildsAndAdditionalPermissions() {
        val other = "br.com.thiagojose.flamingo.debug"
        rejects(installed.copy(packageName = other), candidate.copy(packageName = other))
        rejects(installed.copy(packageName = other), candidate)
        rejects(installed, candidate.copy(packageName = other))
        rejects(installed.copy(development = true), candidate)
        rejects(installed, candidate.copy(development = true))
        rejects(installed, candidate.copy(permissions = setOf("android.permission.CAMERA")))
        rejects(installed, candidate.copy(targetSdk = 36))
    }

    @Test
    fun bothVersionsMustIncreaseAndTheVersionNameMustMatchTheRelease() {
        rejects(installed, candidate.copy(code = 9))
        rejects(installed, candidate.copy(code = 8))
        rejects(installed.copy(version = "1.10.0"), candidate)
        rejects(installed.copy(version = "2.0.0"), candidate)
        rejects(installed, candidate.copy(version = "1.10.1"))
        rejects(installed, candidate, Release("1.10.0", 3, null))
    }

    @Test
    fun rehashesAllChunksBeforeAcceptingThePayload() = runBlocking {
        val bytes = ByteArray(131_073)
        val large = Release("2.0.0", 131_073, "d281209cc72d47b090175b22621840d9eb8267d09cc05dc122bfaa759a82830f")
        val output = ByteArrayOutputStream()
        copyVerifiedApk(bytes.inputStream(), output, large)
        assertArrayEquals(bytes, output.toByteArray())
    }

    @Test
    fun failsOnTruncationTrailingBytesAndEqualSizeSubstitution() {
        for (bytes in listOf("", "ab", "abcd", "abd")) {
            val output = ByteArrayOutputStream()
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { copyVerifiedApk(bytes.byteInputStream(), output, release) }
            }
            assertTrue(output.size() <= 3)
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { copyVerifiedApk("abc".byteInputStream(), ByteArrayOutputStream(), Release("1.10.0", 3, null)) }
        }
    }

    @Test
    fun cancellationStopsCopyBeforeAnyBytesAreWritten() {
        val output = ByteArrayOutputStream()
        assertThrows(CancellationException::class.java) {
            runBlocking {
                cancel()
                copyVerifiedApk("abc".byteInputStream(), output, release)
            }
        }
        assertTrue(output.size() == 0)
    }

    private fun rejects(current: ApkIdentity, apk: ApkIdentity, published: Release = release) {
        assertThrows(IllegalArgumentException::class.java) { verifyReplacement(current, apk, published) }
    }
}
