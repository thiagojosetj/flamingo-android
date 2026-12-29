package br.com.thiagojose.flamingo.ui

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotPickerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aCancelledPickerPreservesThePreviewAndAnInvalidPhotoClearsIt() {
        val texts = mutableListOf<String>()
        var result: Uri? = null
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    dispatchResult(requestCode, result)
                }
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                FlamingoTheme(dark = false) {
                    ScreenshotPicker { texts += it }
                }
            }
        }
        val pick = compose.onNodeWithTag("composition_pick")
        pick.assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(emptyList<String>(), texts)
            result = Uri.parse("https://example.invalid/nunca-baixar.png")
        }
        pick.performClick()
        compose.waitUntil(5_000) { texts.isNotEmpty() }
        compose.onNodeWithText("Não consegui ler", substring = true).assertExists()
        compose.runOnIdle { assertEquals(listOf(""), texts) }
    }
}
