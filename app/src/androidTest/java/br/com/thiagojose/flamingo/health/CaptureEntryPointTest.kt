package br.com.thiagojose.flamingo.health

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.thiagojose.flamingo.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CaptureEntryPointTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Suppress("DEPRECATION")
    private fun activities(action: String, mime: String): List<ActivityInfo> {
        val request = Intent(action).setType(mime).setPackage(context.packageName)
        return context.packageManager.queryIntentActivities(request, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo }
    }

    @Test fun routesOneScreenshotToTheSameDiaryWithoutOpeningAnotherEditor() {
        val screen = activities(Intent.ACTION_SEND, "image/png").single()
        assertEquals(MainActivity::class.java.name, screen.name)
        assertTrue(screen.exported)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, screen.launchMode)
        assertEquals(screen.name, activities(Intent.ACTION_SEND, "image/jpeg").single().name)
    }

    @Test fun doesNotAdvertiseReceivingMultipleImagesDocumentsOrText() {
        assertTrue(activities(Intent.ACTION_SEND_MULTIPLE, "image/png").isEmpty())
        assertTrue(activities(Intent.ACTION_SEND, "application/pdf").isEmpty())
        assertTrue(activities(Intent.ACTION_SEND, "text/plain").isEmpty())
    }
}
