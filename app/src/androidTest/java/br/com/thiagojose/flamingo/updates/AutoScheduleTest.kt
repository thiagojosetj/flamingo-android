package br.com.thiagojose.flamingo.updates

import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutoScheduleTest {
    private val app: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun requiresAnUnmeteredNetworkAndAnIdleDeviceAndSurvivesRestart() {
        val info = autoUpdateJob(app)
        assertTrue(requireNotNull(info.requiredNetwork).hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
        assertEquals(Duration.ofHours(6).toMillis(), info.intervalMillis)
        assertTrue(info.isRequireDeviceIdle)
        assertTrue(info.isPersisted)
        assertTrue(info.isPeriodic)
        assertEquals(UpdateJobService::class.java.name, info.service.className)
        assertTrue(info.extras.isEmpty)
    }

    @Test fun onlyAndroidMayBindAndTheInstallResultHasNoPublicEntryPoint() {
        val pm = app.packageManager
        val service = pm.getServiceInfo(ComponentName(app, UpdateJobService::class.java), 0)
        assertEquals("android.permission.BIND_JOB_SERVICE", service.permission)
        val receiver = pm.getReceiverInfo(ComponentName(app, InstallResultReceiver::class.java), 0)
        assertFalse(receiver.exported)
    }

    @Test fun developmentBuildNeverStartsInstallationOrSchedulesAnUpdate() {
        val scheduler = requireNotNull(app.getSystemService(JobScheduler::class.java))
        val updates = AutoUpdates.get(app)
        assertFalse(updates.state.value.supported)
        updates.enable(true)
        updates.refresh()
        assertFalse(updates.state.value.enabled)
        assertNull(scheduler.getPendingJob(autoUpdateJob(app).id))
    }
}
