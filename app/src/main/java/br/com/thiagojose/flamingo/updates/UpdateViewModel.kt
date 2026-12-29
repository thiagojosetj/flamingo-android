package br.com.thiagojose.flamingo.updates

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = UpdatePreferences(app.getSharedPreferences("updates", Context.MODE_PRIVATE))
    private val installed = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    val checks = UpdateChecks(prefs.read(installed), viewModelScope, prefs::save, System::currentTimeMillis) {
        withContext(Dispatchers.IO) { parseRelease(latestReleaseJson()) }
    }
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
