package br.com.thiagojose.flamingo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.updates.AutoStatus
import br.com.thiagojose.flamingo.updates.AutoUpdateState
import br.com.thiagojose.flamingo.updates.Release
import br.com.thiagojose.flamingo.updates.UpdateError
import br.com.thiagojose.flamingo.updates.UpdateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdatesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val release = Release("1.10.0", 8_500_000, null)
    private var state by mutableStateOf(UpdateState("1.2.0"))
    private var download: String? = null
    private var autoUpdate by mutableStateOf(AutoUpdateState())
    private val choices = mutableListOf<Boolean>()
    private var permissionRequests = 0

    private fun show() {
        compose.setContent {
            FlamingoTheme(dark = true) {
                UpdatesScreen(
                    state, onCheck = { state = state.copy(checking = true) },
                    onAutomatic = { state = state.copy(automatic = it) },
                    onDownload = { download = it.downloadUrl; true },
                    onObtainium = { false }, onBack = {},
                    autoUpdate = autoUpdate,
                    onAutoUpdate = { enabled ->
                        choices.add(enabled)
                        autoUpdate = autoUpdate.copy(enabled = enabled)
                    },
                    onAuthorizeInstall = { permissionRequests++ },
                )
            }
        }
    }

    @Test
    fun unsupportedDevicesKeepManualChecksAndTheOptionalExternalUpdater() {
        show()
        compose.onNodeWithTag("updates_auto_install").assertDoesNotExist()
        compose.onNodeWithTag("updates_authorize_install").assertDoesNotExist()
        compose.onNodeWithTag("updates_check").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("updates_obtainium").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun installingNeedsConsentAndOpeningAndroidSettingsIsASeparateAction() {
        autoUpdate = AutoUpdateState(supported = true)
        show()
        val install = compose.onNodeWithTag("updates_auto_install")
        val authorize = compose.onNodeWithTag("updates_authorize_install")
        install.performScrollTo().assertIsOff().performClick()
        compose.onNodeWithText("rede não tarifada", substring = true).assertExists()
        compose.onNodeWithText("Instalar apps desconhecidos", substring = true).assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        install.assertIsOff()
        authorize.assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyList<Boolean>(), choices) }

        install.performScrollTo().performClick()
        compose.onNodeWithTag("dialog_confirm").performClick()
        install.assertIsOn()
        compose.onNodeWithTag("updates_automatic").assertIsOff()
        compose.runOnIdle {
            assertEquals(listOf(true), choices)
            assertEquals(0, permissionRequests)
            assertNull(download)
        }
        authorize.performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, permissionRequests) }
        install.performScrollTo().performClick().assertIsOff()
        authorize.assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(true, false), choices) }
    }

    @Test
    fun alreadyAuthorizedDeviceStillAsksBeforeEnablingAndCanDisableDuringInstallation() {
        autoUpdate = AutoUpdateState(supported = true, authorized = true)
        state = state.copy(automatic = true)
        show()
        val install = compose.onNodeWithTag("updates_auto_install")
        install.performScrollTo().performClick()
        compose.onNodeWithTag("dialog_confirm").performClick()
        compose.onNodeWithTag("updates_authorize_install").assertDoesNotExist()
        val status = compose.onNodeWithTag("updates_auto_status")
        for ((phase, description) in listOf(
            AutoStatus.IDLE to "Aguardando",
            AutoStatus.CHECKING to "Verificando",
            AutoStatus.CURRENT to "Verificação automática concluída",
            AutoStatus.FAILED to "Não foi possível",
            AutoStatus.INSTALLING to "1.10.0",
        )) {
            compose.runOnIdle { autoUpdate = autoUpdate.copy(status = phase, version = "1.10.0") }
            status.performScrollTo().assert(hasText(description, substring = true))
        }
        install.performScrollTo().performClick().assertIsOff()
        status.assertDoesNotExist()
        compose.onNodeWithTag("updates_automatic").assertIsOn()
        compose.runOnIdle {
            assertEquals(listOf(true, false), choices)
            assertEquals(0, permissionRequests)
        }
    }

    @Test
    fun aPreviousAutomaticCheckDoesNotContradictANewReleaseOrAnOfflineCheck() {
        autoUpdate = AutoUpdateState(true, true, true, AutoStatus.CURRENT)
        show()
        val status = compose.onNodeWithTag("updates_auto_status")
        val downloadButton = compose.onNodeWithTag("updates_download")
        val stale = compose.onNodeWithText("O Flamingo está atualizado.")

        compose.runOnIdle { state = state.copy(latest = release) }
        compose.onNodeWithText("Versão ${release.version} disponível").assertExists()
        downloadButton.assertExists()
        stale.assertDoesNotExist()
        status.performScrollTo().assert(hasText("ocioso", substring = true))

        compose.runOnIdle { state = state.copy(latest = null, checking = true) }
        compose.onNodeWithText("Consultando o GitHub…").assertExists()
        downloadButton.assertDoesNotExist()
        stale.assertDoesNotExist()
        compose.runOnIdle { state = state.copy(checking = false, error = UpdateError.NETWORK) }
        compose.onNodeWithTag("updates_error").assertExists()
        downloadButton.assertDoesNotExist()
        stale.assertDoesNotExist()
        compose.onNodeWithTag("updates_auto_install").assertIsOn()
        compose.runOnIdle {
            assertNull(download)
            assertEquals(0, permissionRequests)
            assertEquals(emptyList<Boolean>(), choices)
        }
    }

    @Test
    fun aCachedManualResultDoesNotHideANewerInstallationOrItsRecoveryAction() {
        state = state.copy(latest = Release(state.installed, release.bytes, null))
        autoUpdate = AutoUpdateState(true, true, true, AutoStatus.CURRENT)
        show()
        val current = compose.onNodeWithText("Seu app está atualizado")
        val status = compose.onNodeWithTag("updates_auto_status")
        current.assertExists()
        for (phase in listOf(AutoStatus.CHECKING, AutoStatus.FAILED)) {
            compose.runOnIdle { autoUpdate = autoUpdate.copy(status = phase) }
            current.assertDoesNotExist()
            status.performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("updates_download").assertDoesNotExist()
        }
        for ((phase, message) in listOf(
            AutoStatus.INSTALLING to "Instalando a atualização ${release.version}",
            AutoStatus.INSTALL_FAILED to "Instalação interrompida",
            AutoStatus.NEEDS_CONFIRMATION to "Verificar agora",
        )) {
            compose.runOnIdle { autoUpdate = autoUpdate.copy(status = phase, version = release.version) }
            current.assertDoesNotExist()
            status.performScrollTo().assert(hasText(message, substring = true))
            compose.onNodeWithTag("updates_download").assertDoesNotExist()
        }

        compose.runOnIdle { state = state.copy(latest = null, error = UpdateError.NETWORK) }
        compose.onNodeWithTag("updates_check").assert(hasText("Tentar novamente"))
        status.performScrollTo().assert(hasText("Tentar novamente", substring = true))
        compose.runOnIdle {
            assertNull(download)
            assertEquals(0, permissionRequests)
            assertEquals(emptyList<Boolean>(), choices)
        }
    }

    @Test
    fun interruptedInstallationShowsAndroidGuidanceWithoutStartingAnotherAttempt() {
        autoUpdate = AutoUpdateState(true, true, true, AutoStatus.INSTALL_FAILED, release.version)
        show()
        val status = compose.onNodeWithTag("updates_auto_status")
        status.performScrollTo().assertIsDisplayed()
            .assert(hasText("Instalação interrompida ou recusada", substring = true))
            .assert(hasText("avisos do Android", substring = true))
            .assert(hasText("manualmente se o aparelho permitir", substring = true))
        compose.runOnIdle { autoUpdate = autoUpdate.copy(authorized = false) }
        status.performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("updates_authorize_install").assertExists()
        compose.runOnIdle {
            assertEquals(0, permissionRequests)
            assertNull(download)
            assertEquals(emptyList<Boolean>(), choices)
        }
    }

    @Test
    fun confirmationRequiredGuidesToTheManualPathWithoutTriggeringADownload() {
        autoUpdate = AutoUpdateState(true, true, true, AutoStatus.NEEDS_CONFIRMATION, "1.10.0")
        show()
        compose.onNodeWithTag("updates_auto_status").performScrollTo()
            .assert(hasText("Verificar agora", substring = true))
            .assert(hasText("Baixar APK", substring = true))
        compose.onNodeWithTag("updates_check").performScrollTo().performClick()
        compose.runOnIdle { state = state.copy(checking = false, latest = release) }
        compose.runOnIdle {
            assertEquals(0, permissionRequests)
            assertNull(download)
        }
        compose.onNodeWithTag("updates_download").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(release.downloadUrl, download) }
    }

    @Test
    fun manualAndAutomaticChecksAreIndependentAndAnOfflineCheckCanBeRetried() {
        show()
        val auto = compose.onNodeWithTag("updates_automatic")
        val check = compose.onNodeWithTag("updates_check")
        auto.assertIsOff()
        check.performScrollTo().performClick().assertIsNotEnabled()
        auto.assertIsOff()
        compose.runOnIdle { state = state.copy(checking = false, error = UpdateError.NETWORK) }
        compose.onNodeWithTag("updates_error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("updates_download").assertDoesNotExist()
        auto.performScrollTo().performClick().assertIsOn()
        check.performScrollTo().performClick().assertIsNotEnabled()
        compose.runOnIdle { assertNull(download) }
    }

    @Test
    fun showsTheExactFileBeforeOpeningItAndExplainsMissingObtainium() {
        state = state.copy(latest = release)
        show()
        compose.onNodeWithText("Flamingo.apk", substring = true).assertExists()
        compose.onNodeWithText("8,5 MB", substring = true).assertExists()
        compose.onNodeWithTag("updates_download").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("https://github.com/thiagojosetj/flamingo-android/releases/download/v1.10.0/Flamingo.apk", download)
            state = state.copy(installed = "1.10.0")
        }
        compose.onNodeWithTag("updates_download").assertDoesNotExist()
        compose.onNodeWithTag("updates_obtainium").performScrollTo().performClick()
        compose.onNodeWithTag("updates_obtainium_missing").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun failedAndroidHandoffShowsTheSameTrustedLinkForCopying() {
        state = state.copy(latest = release)
        compose.setContent {
            FlamingoTheme(dark = false) {
                UpdatesScreen(state, {}, {}, { false }, { false }, {})
            }
        }
        compose.onNodeWithText(release.downloadUrl).assertDoesNotExist()
        compose.onNodeWithTag("updates_download").performScrollTo().performClick()
        compose.onNodeWithText(release.downloadUrl).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeOpensTheReviewPageWithoutDownloadingAnything() {
        var destination: Route? = null
        compose.setContent {
            FlamingoTheme(dark = false) {
                Home(DiaryState(), {}, { destination = it }, {}, {}, updateVersion = state.available?.version)
            }
        }
        compose.onNodeWithTag("home_update").assertDoesNotExist()
        compose.runOnIdle { state = state.copy(latest = release) }
        compose.onNodeWithTag("home_update").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(Route.UPDATES, destination) }
    }
}
