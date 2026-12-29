package br.com.thiagojose.flamingo.updates

import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.edit
import androidx.core.net.toUri
import br.com.thiagojose.flamingo.health.HAS_SAMSUNG_SDK
import java.time.Duration
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val JOB_ID = 18270
private const val CONSENT = "consent"
private const val STATUS = "status"
private const val VERSION = "version"
private const val DEFERRED = "manual_version"
private const val ATTEMPT = "attempt"
private const val SESSION = "session_id"
private const val SUBMITTED_AT = "submitted_at"
private val staleAfter = Duration.ofMinutes(30).toMillis()

internal fun autoUpdateJob(context: Context): JobInfo =
    JobInfo.Builder(JOB_ID, ComponentName(context, UpdateJobService::class.java))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
        .setRequiresDeviceIdle(true)
        .setPersisted(true)
        .setPeriodic(Duration.ofHours(6).toMillis())
        .build()

/** Shared by the activity, job and private install receiver in the same process. */
internal class AutoUpdates private constructor(private val app: Application) {
    companion object {
        private var instance: AutoUpdates? = null
        @Synchronized fun get(context: Context): AutoUpdates =
            instance ?: AutoUpdates(context.applicationContext as Application).also { instance = it }
    }

    private val prefs = app.getSharedPreferences("self_updates", Context.MODE_PRIVATE)
    private val supported = Build.VERSION.SDK_INT >= 31 && !HAS_SAMSUNG_SDK &&
        app.packageName == PRODUCTION_APP_ID &&
        app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0
    private val scheduler = requireNotNull(app.getSystemService(JobScheduler::class.java))
    private val power = requireNotNull(app.getSystemService(PowerManager::class.java))
    private val holds = AtomicInteger()
    private val mutable = MutableStateFlow(snapshot())
    val state = mutable.asStateFlow()

    // A new opt-in must never revive a request started before revocation.
    val consent: String? get() = if (supported) prefs.getString(CONSENT, null) else null
    val deferred: String? get() = prefs.getString(DEFERRED, null)
    val installed: String get() = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    private val authorized: Boolean get() = supported && try {
        app.packageManager.canRequestPackageInstalls()
    } catch (_: SecurityException) {
        false
    }

    fun hold() { holds.incrementAndGet() }
    fun release() { holds.decrementAndGet() }

    fun canRun(id: String): Boolean = id == consent && authorized && holds.get() == 0 && !power.isInteractive

    private fun snapshot(): AutoUpdateState {
        val code = prefs.getString(STATUS, null)
        val status = AutoStatus.entries.find { it.name == code } ?: AutoStatus.IDLE
        return AutoUpdateState(supported, consent != null, authorized, status, prefs.getString(VERSION, null))
    }

    @Synchronized fun enable(value: Boolean) {
        if (!supported) return
        if (value != (consent != null)) {
            prefs.edit {
                clear()
                if (value) putString(CONSENT, UUID.randomUUID().toString())
            }
        }
        refresh()
    }

    @Synchronized fun refresh() {
        if (!supported) return
        val saved = snapshot()
        val age = System.currentTimeMillis() - prefs.getLong(SUBMITTED_AT, 0)
        if (saved.version != null && saved.version == installed) {
            record(AutoStatus.CURRENT)
        } else if (saved.status == AutoStatus.INSTALLING && age !in 0..staleAfter) {
            // Only an actual request for interaction from Android can defer the same version.
            record(AutoStatus.FAILED)
        } else {
            mutable.value = saved
        }
        try {
            if (!saved.enabled || !saved.authorized) {
                scheduler.cancel(JOB_ID)
            } else if (scheduler.getPendingJob(JOB_ID) == null &&
                scheduler.schedule(autoUpdateJob(app)) != JobScheduler.RESULT_SUCCESS
            ) {
                record(AutoStatus.FAILED)
            }
        } catch (_: RuntimeException) {
            if (saved.enabled) record(AutoStatus.FAILED)
        }
    }

    /** Called only after the user presses the separate button for the system permission. */
    fun openPermission(context: Context): Boolean {
        if (consent == null) return false
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${app.packageName}".toUri())
        return try {
            context.startActivity(intent)
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    @Synchronized fun preparing(id: String) {
        if (id == consent) mutable.value = state.value.copy(status = AutoStatus.CHECKING)
    }

    @Synchronized fun installing(id: String, attempt: String, version: String, session: Int) {
        check(canRun(id))
        record(AutoStatus.INSTALLING, version, attempt, session)
    }

    @Synchronized fun finished(id: String, outcome: Cycle) {
        if (id != consent) return
        when (outcome) {
            Cycle.CURRENT -> record(AutoStatus.CURRENT)
            Cycle.FAILED -> record(AutoStatus.FAILED)
            Cycle.MANUAL -> record(AutoStatus.NEEDS_CONFIRMATION, deferred)
            Cycle.IDLE -> {
                if (prefs.contains(ATTEMPT)) record(AutoStatus.IDLE) else mutable.value = snapshot()
            }
            Cycle.SUBMITTED -> Unit // Wait for the system callback.
        }
    }

    @Synchronized fun received(attempt: String, session: Int, result: AutoStatus) {
        if (consent == null || attempt != prefs.getString(ATTEMPT, null) || session != prefs.getInt(SESSION, -1)) return
        // Refresh can recognize a later manual install. Only NEEDS_CONFIRMATION defers a retry.
        val version = if (result == AutoStatus.CURRENT) null else prefs.getString(VERSION, null)
        record(result, version)
    }

    private fun record(status: AutoStatus, version: String? = null, attempt: String? = null, session: Int? = null) {
        // The final handoff is on Dispatchers.IO. Persist its identifiers before the system can restart us.
        prefs.edit(commit = session != null) {
            putString(STATUS, status.name)
            if (status == AutoStatus.NEEDS_CONFIRMATION) putString(DEFERRED, version)
            if (status == AutoStatus.CURRENT) remove(DEFERRED)
            putString(VERSION, version)
            putString(ATTEMPT, attempt)
            if (session != null) putInt(SESSION, session) else remove(SESSION)
            if (attempt != null) putLong(SUBMITTED_AT, System.currentTimeMillis()) else remove(SUBMITTED_AT)
        }
        mutable.value = snapshot()
    }
}
