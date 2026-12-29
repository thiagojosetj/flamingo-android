package br.com.thiagojose.flamingo.health

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifica o APK instalado, sem abrir o provedor, solicitar acesso ou ler medições. */
@RunWith(AndroidJUnit4::class)
class HealthContractTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun installedManifestAndClientRequestOnlyTheFourHealthReads() {
        val requested = declaredPermissions()
        val expected = setOf(
            "android.permission.health.READ_WEIGHT",
            "android.permission.health.READ_BODY_FAT",
            "android.permission.health.READ_BODY_WATER_MASS",
            "android.permission.health.READ_LEAN_BODY_MASS",
        )
        assertEquals(expected, SamsungHealth(context).permissions)
        assertEquals(expected, requested.filter { it.startsWith("android.permission.health.") }.toSet())
    }

    @Test
    fun updatesUseTheAndroidInstallerWithNoPrivilegedInstallOrStoragePermission() {
        val requested = declaredPermissions()
        // GitHubRequestTest separately checks the destination and headers of the optional GET.
        val nonHealth = requested.filterNot { it.startsWith("android.permission.health.") }.toSet()
        assertEquals(
            setOf(
                Manifest.permission.INTERNET,
                Manifest.permission.ACCESS_NETWORK_STATE,
                Manifest.permission.REQUEST_INSTALL_PACKAGES,
                Manifest.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION,
                Manifest.permission.POST_NOTIFICATIONS,
                Manifest.permission.RECEIVE_BOOT_COMPLETED,
                "${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            ),
            nonHealth,
        )
        assertFalse(Manifest.permission.DELETE_PACKAGES in requested)
        assertFalse(Manifest.permission.INSTALL_PACKAGES in requested)
        assertFalse(Manifest.permission.MANAGE_EXTERNAL_STORAGE in requested)
        assertFalse(Manifest.permission.QUERY_ALL_PACKAGES in requested)
        assertFalse(requested.any { it.startsWith("android.permission.health.WRITE_") })
        assertFalse(requested.any { it.startsWith("android.permission.WRITE_") })
        assertFalse("android.permission.START_VIEW_PERMISSION_USAGE" in requested)
    }

    @Test
    fun legacyRationaleResolvesDirectlyToThePublicPrivacyScreen() {
        val info = resolve(Intent("androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"))
        assertEquals(HealthPrivacyActivity::class.java.name, info.name)
        assertNull(info.targetActivity)
        assertNull(info.permission)
    }

    @Test
    fun healthPermissionsShortcutUsesTheSystemProtectedAliasForTheSameScreen() {
        val intent = Intent("android.intent.action.VIEW_PERMISSION_USAGE")
            .addCategory("android.intent.category.HEALTH_PERMISSIONS")
        val alias = resolve(intent)
        assertEquals("ViewPermissionUsageActivity", requireNotNull(alias.name).substringAfterLast('.'))
        assertEquals(HealthPrivacyActivity::class.java.name, alias.targetActivity)
        assertEquals("android.permission.START_VIEW_PERMISSION_USAGE", alias.permission)
    }

    @Suppress("DEPRECATION") // Sobrecarga compatível também com as APIs 28 a 32.
    private fun declaredPermissions(): Set<String> {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        return info.requestedPermissions.orEmpty().toSet()
    }

    @Suppress("DEPRECATION")
    private fun resolve(intent: Intent): ActivityInfo {
        // Os filtros do Health Connect não exigem CATEGORY_DEFAULT. A busca fica no APK em teste.
        val matches = context.packageManager.queryIntentActivities(intent.setPackage(context.packageName), 0)
        assertEquals("Esperava um único destino para " + intent.action, 1, matches.size)
        val info = requireNotNull(matches.single().activityInfo)
        assertEquals(context.packageName, info.packageName)
        assertTrue(info.enabled)
        assertTrue(info.exported)
        return info
    }
}
