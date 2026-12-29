package br.com.thiagojose.flamingo.updates

import android.Manifest
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Retorna a sessão enviada ao Android. A instalação ou eventual confirmação chegam por [status]. */
@RequiresApi(Build.VERSION_CODES.S)
@RequiresPermission(Manifest.permission.REQUEST_INSTALL_PACKAGES)
internal suspend fun installOwnRelease(
    context: Context,
    file: File,
    release: Release,
    status: IntentSender,
    canCommit: () -> Boolean,
): Int = withContext(Dispatchers.IO) {
    check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    val app = context.applicationContext
    require(app.packageName == PRODUCTION_APP_ID)
    val manager = app.packageManager
    fun allowed() = canCommit() && manager.canRequestPackageInstalls()
    ensureActive()
    check(allowed())
    val apk = file.canonicalFile
    require(apk.toPath().startsWith(app.dataDir.canonicalFile.toPath()))
    require(apk.isFile && apk.length() == release.bytes && release.sha256 != null)
    verifyReplacement(manager.installedIdentity(PRODUCTION_APP_ID), manager.archiveIdentity(apk), release)

    val installer = manager.packageInstaller
    val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(PRODUCTION_APP_ID)
        setSize(release.bytes)
        setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
        if (Build.VERSION.SDK_INT >= 33) setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
    }
    submitOwnSession(
        allowed = ::allowed,
        create = { installer.createSession(params) },
        open = installer::openSession,
        abandon = installer::abandonSession,
        write = { session ->
            apk.inputStream().use { input ->
                session.openWrite("base.apk", 0L, release.bytes).use { output ->
                    copyVerifiedApk(input, output, release)
                    session.fsync(output)
                }
            }
        },
        commit = { session -> session.commit(status) },
    )
}
