package br.com.thiagojose.flamingo.updates

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Test

class InstallResultTest {
    @Test fun onlySuccessMarksTheAppCurrentAndOnlyUserActionDefersTheVersion() {
        assertEquals(AutoStatus.CURRENT, installResult(PackageInstaller.STATUS_SUCCESS))
        assertEquals(AutoStatus.NEEDS_CONFIRMATION, installResult(PackageInstaller.STATUS_PENDING_USER_ACTION))
    }

    @Test fun installerFailuresAreDistinctFromFailuresBeforeSubmission() {
        val statuses = listOf(
            PackageInstaller.STATUS_FAILURE,
            PackageInstaller.STATUS_FAILURE_ABORTED,
            PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            PackageInstaller.STATUS_FAILURE_INVALID,
            PackageInstaller.STATUS_FAILURE_STORAGE,
            PackageInstaller.STATUS_FAILURE_TIMEOUT,
            Int.MAX_VALUE,
        )
        for (status in statuses) {
            assertEquals("Android status $status", AutoStatus.INSTALL_FAILED, installResult(status))
        }
    }
}
