package br.com.thiagojose.flamingo.updates

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val PRODUCTION_APP_ID = "br.com.thiagojose.flamingo"
private const val SIGNER_SHA256 = "bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88"

internal data class ApkIdentity(
    val packageName: String,
    val version: String,
    val code: Long,
    val targetSdk: Int,
    val development: Boolean,
    val signers: List<String>,
    val permissions: Set<String>,
)

internal fun verifyReplacement(current: ApkIdentity, apk: ApkIdentity, release: Release) {
    requireNotNull(release.sha256)
    require(current.packageName == PRODUCTION_APP_ID && apk.packageName == PRODUCTION_APP_ID)
    require(!current.development && !apk.development)
    require(current.signers.singleOrNull() == SIGNER_SHA256 && current.signers == apk.signers)
    require(apk.version == release.version && release.isNewerThan(current.version))
    require(apk.code > current.code && apk.targetSdk >= current.targetSdk)
    require(current.permissions.containsAll(apk.permissions))
}

/** O arquivo pode ter mudado depois do download. Confira os bytes efetivamente enviados à sessão. */
internal suspend fun copyVerifiedApk(input: InputStream, output: OutputStream, release: Release) {
    val expected = requireNotNull(release.sha256)
    val digest = MessageDigest.getInstance("SHA-256")
    val chunk = ByteArray(64 * 1024)
    var remaining = release.bytes
    while (remaining > 0) {
        currentCoroutineContext().ensureActive()
        val size = input.read(chunk, 0, minOf(chunk.size.toLong(), remaining).toInt())
        require(size > 0)
        output.write(chunk, 0, size)
        digest.update(chunk, 0, size)
        remaining -= size
    }
    currentCoroutineContext().ensureActive()
    require(input.read() == -1 && digest.digest().toHexString() == expected)
}
