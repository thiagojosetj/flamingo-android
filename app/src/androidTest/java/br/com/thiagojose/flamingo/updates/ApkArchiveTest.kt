package br.com.thiagojose.flamingo.updates

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Lê apenas o APK do próprio teste. Nenhuma sessão é aberta e nenhum arquivo é instalado. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class ApkArchiveTest {
    @Test
    fun readsArchiveSignersWithoutLoadingResourcesAndRejectsTheDebugPackage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.packageManager
        val archive = manager.archiveIdentity(File(context.applicationInfo.sourceDir))
        val current = manager.installedIdentity(context.packageName)
        assertEquals(context.packageName, archive.packageName)
        assertEquals(current.version, archive.version)
        assertEquals(current.code, archive.code)
        assertEquals(current.signers, archive.signers)
        assertEquals(64, archive.signers.single().length)
        assertTrue("android.permission.INTERNET" in archive.permissions)
        assertTrue(current.development)
        assertTrue(archive.packageName.endsWith(".debug"))
        assertTrue(archive.version.endsWith("-dev"))
        assertTrue(archive.development)
        assertThrows(IllegalArgumentException::class.java) {
            verifyReplacement(current, archive.copy(code = current.code + 1, version = "99.0.0"), Release("99.0.0", 1, "a".repeat(64)))
        }
    }
}
