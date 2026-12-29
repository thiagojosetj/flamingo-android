package br.com.thiagojose.flamingo.updates

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext

internal class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private companion object {
        val windows = UpdateWindows()
    }

    val checks = windows.get {
        val prefs = UpdatePreferences(app.getSharedPreferences("updates", Context.MODE_PRIVATE))
        val installed = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
        // No activity or activity-specific scope is retained by the process-wide coordinator.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        UpdateChecks(prefs.read(installed), scope, prefs::save, System::currentTimeMillis) {
            val json = latestReleaseJson()
            withContext(Dispatchers.IO) { parseRelease(json) }
        }
    }

    val auto = AutoUpdates.get(app)

    fun resume() {
        auto.refresh()
        windows.resume()
    }

    fun clear() {
        auto.enable(false)
        checks.clear()
    }

    fun pause() = windows.pause()
}

internal class UpdatePreferences(private val prefs: SharedPreferences) {
    fun read(installed: String): UpdateState {
        val latest = prefs.getString("version", null)?.let { version ->
            runCatching {
                Release(version, prefs.getLong("bytes", 0), prefs.getString("sha256", null))
            }.getOrNull()
        }
        return UpdateState(
            installed = installed,
            automatic = prefs.getBoolean("automatic", false),
            lastAttempt = prefs.getLong("attempt", 0).takeIf { it > 0 },
            latest = latest,
        )
    }

    fun save(state: UpdateState) {
        prefs.edit {
            clear()
            if (state.automatic) putBoolean("automatic", true)
            state.lastAttempt?.let { putLong("attempt", it) }
            state.latest?.let {
                putString("version", it.version)
                putLong("bytes", it.bytes)
                putString("sha256", it.sha256)
            }
        }
    }
}
