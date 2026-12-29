package br.com.thiagojose.flamingo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.diary.DiaryState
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

    private fun show() {
        compose.setContent {
            FlamingoTheme(dark = true) {
                UpdatesScreen(
                    state, onCheck = { state = state.copy(checking = true) },
                    onAutomatic = { state = state.copy(automatic = it) },
                    onDownload = { download = it.downloadUrl; true },
                    onObtainium = { false }, onBack = {},
                )
            }
        }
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
