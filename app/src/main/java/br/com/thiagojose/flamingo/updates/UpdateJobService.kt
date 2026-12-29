package br.com.thiagojose.flamingo.updates

import android.app.job.JobParameters
import android.app.job.JobService
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import java.io.File
import java.net.URL
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class UpdateJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        val network = params.network ?: return false
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return false
        // The default route can be metered even while a qualifying network is available.
        val open: (URL) -> HttpsURLConnection = { url ->
            check(connectivity.getNetworkCapabilities(network)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true)
            network.openConnection(url) as HttpsURLConnection
        }
        val auto = AutoUpdates.get(this)
        val id = auto.consent ?: return false
        auto.refresh()
        if (!auto.canRun(id) || auto.state.value.status == AutoStatus.INSTALLING) return false
        work = scope.launch {
            var result = Cycle.IDLE
            var submitted = false
            auto.preparing(id)
            try {
                result = withContext(Dispatchers.IO) {
                    // The previous process may have died during the transfer to PackageInstaller.
                    val installer = packageManager.packageInstaller
                    for (session in installer.mySessions) {
                        if (!session.isCommitted && session.appPackageName == packageName) {
                            installer.abandonSession(session.sessionId)
                        }
                    }
                    updateCycle(auto.installed, auto.deferred, { auto.canRun(id) }, fetch = {
                        withTimeoutOrNull(20_000) { parseRelease(latestReleaseJson(open)) } ?: throw ReleaseUnavailable()
                    }) { release ->
                        val app = applicationContext
                        val folder = File(app.cacheDir, "flamingo-update")
                        check(folder.isDirectory || folder.mkdirs())
                        // A killed process can leave a partial file. This directory is used only by this job.
                        folder.listFiles()?.filter { it.isFile }?.forEach { it.delete() }
                        ApkDownload(open = open).withFile(folder, release) { apk ->
                            val attempt = UUID.randomUUID().toString()
                            val status = installCallback(app, attempt)
                            try {
                                installOwnRelease(
                                    app, apk, release, status.intentSender,
                                    prepared = { session -> auto.installing(id, attempt, release.version, session) },
                                    canCommit = { auto.canRun(id) },
                                )
                                submitted = true
                            } finally {
                                if (!submitted) status.cancel()
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                result = Cycle.FAILED
            } finally {
                auto.finished(id, if (submitted) Cycle.SUBMITTED else result)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return false // Keep the existing periodic schedule. No immediate retry loop.
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
