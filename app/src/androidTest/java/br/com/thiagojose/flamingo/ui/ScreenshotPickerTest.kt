package br.com.thiagojose.flamingo.ui

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.diary.MeasurementDraft
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotPickerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cancelPreservesEditsAndAnInvalidPhotoRequiresExplicitRecovery() {
        val applied = mutableListOf<Map<Field, String>>()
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
                    CompositionReader(
                        draft = MeasurementDraft(LocalDate.of(2026, 3, 26)),
                        onApply = { applied += it },
                        onDismiss = {},
                        initialText = "Água corporal 43 kg",
                        sourcePicker = { onText -> ScreenshotPicker(onText) },
                    )
                }
            }
        }
        val pick = compose.onNodeWithTag("composition_pick")
        val water = compose.onNodeWithTag("review_WATER_KG")
        val apply = compose.onNodeWithTag("composition_apply")
        water.performScrollTo().performTextReplacement("40,7")
        pick.performScrollTo().assertIsEnabled().performClick()
        water.assert(hasText("40,7"))
        apply.assertIsEnabled()
        compose.runOnIdle {
            result = Uri.parse("https://example.invalid/nunca-baixar.png")
        }
        pick.performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Não consegui ler", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        apply.assertIsNotEnabled()
        compose.onNodeWithText("Retomar leitura anterior").performScrollTo().performClick()
        water.performScrollTo().assert(hasText("40,7"))
        apply.assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf(mapOf(Field.WATER_KG to "40,7")), applied) }
    }
}
