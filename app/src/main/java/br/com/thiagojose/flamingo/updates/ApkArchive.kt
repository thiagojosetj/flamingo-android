package br.com.thiagojose.flamingo.updates

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import android.os.Build
import java.io.File
import java.security.MessageDigest

private const val IDENTITY_FLAGS = PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_PERMISSIONS

internal fun PackageManager.installedIdentity(packageName: String): ApkIdentity {
    val info = getPackageInfo(packageName, IDENTITY_FLAGS)
    return info.identity(requireNotNull(info.signingInfo))
}

internal fun PackageManager.archiveIdentity(file: File): ApkIdentity {
    val info = requireNotNull(getPackageArchiveInfo(file.absolutePath, IDENTITY_FLAGS))
    require(info.splitNames.isNullOrEmpty())
    // A API 36 também verifica diretamente a assinatura do arquivo, sem carregar recursos do APK.
    val signing = if (Build.VERSION.SDK_INT >= 36) {
        PackageManager.getVerifiedSigningInfo(file.absolutePath, SigningInfo.VERSION_SIGNING_BLOCK_V2)
    } else {
        requireNotNull(info.signingInfo)
    }
    return info.identity(signing)
}

private fun PackageInfo.identity(signing: SigningInfo): ApkIdentity {
    val app = requireNotNull(applicationInfo)
    require(app.minSdkVersion <= Build.VERSION.SDK_INT)
    require(!signing.hasMultipleSigners())
    val certificates = signing.signingCertificateHistory.orEmpty()
    require(certificates.size == 1)
    return ApkIdentity(
        packageName = packageName,
        version = requireNotNull(versionName),
        code = longVersionCode,
        targetSdk = app.targetSdkVersion,
        // Some Android versions omit debuggable flags when parsing an archive before installation.
        development = packageName.endsWith(".debug") || versionName.orEmpty().endsWith("-dev") ||
            app.flags and (ApplicationInfo.FLAG_DEBUGGABLE or ApplicationInfo.FLAG_TEST_ONLY) != 0,
        signers = certificates.map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHexString() },
        permissions = requestedPermissions.orEmpty().toSet(),
    )
}
