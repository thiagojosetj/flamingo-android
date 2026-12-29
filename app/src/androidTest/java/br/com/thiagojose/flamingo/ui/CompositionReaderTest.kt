package br.com.thiagojose.flamingo.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.diary.MeasurementDraft
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompositionReaderTest {
    @get:Rule
    val compose = createComposeRule()

    private val date = LocalDate.of(2026, 3, 26)
    private val applied = mutableListOf<Map<Field, String>>()

    @Test
    fun recreatingTheReaderRetainsCorrectionsOnlyUntilDismissal() {
        val generation = mutableStateOf(0)
        compose.setContent {
            FlamingoTheme(dark = false) {
                key(generation.value) {
                    CompositionReader(MeasurementDraft(date), { applied += it }, { generation.value++ })
                }
            }
        }
        val text = compose.onNodeWithTag("composition_text")
        val water = compose.onNodeWithTag("review_WATER_KG")
        text.performScrollTo().performTextReplacement("Água corporal 43 kg")
        water.performScrollTo().performTextReplacement("43,8")
        compose.runOnIdle { generation.value++ }
        compose.onNodeWithTag("review_WATER_KG").performScrollTo().assert(hasText("43,8"))
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithTag("review_WATER_KG").assertDoesNotExist()
        compose.onNodeWithTag("composition_apply").assertIsNotEnabled()
        compose.runOnIdle { assertTrue(applied.isEmpty()) }
    }

    @Test
    fun oneReadSurvivesRecreationAndCancelsWhenTheDialogCloses() {
        val pending = CompletableDeferred<String>()
        val stop = CompletableDeferred<Unit>()
        var attempts = 0
        lateinit var session: ReaderSession
        val generation = mutableStateOf(0)
        compose.setContent {
            FlamingoTheme(dark = false) {
                key(generation.value) {
                    CompositionReader(
                        MeasurementDraft(date), { applied += it }, { generation.value++ },
                        sourcePicker = { session = it },
                    )
                }
            }
        }
        fun read() = session.read {
            attempts++
            try {
                pending.await()
            } finally {
                stop.complete(Unit)
            }
        }
        compose.runOnIdle { read(); generation.value++ }
        compose.onNodeWithTag("composition_text").assertIsNotEnabled()
        compose.runOnIdle { read() }
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitUntil(5_000) { stop.isCompleted }
        compose.onNodeWithTag("composition_text").assertIsEnabled()
        compose.runOnIdle {
            assertEquals(1, attempts)
            assertTrue(applied.isEmpty())
            assertTrue(session.text.isEmpty())
        }
    }

    @Test
    fun reviewsDateAndNewValuesWithoutOverwritingWeight() {
        val draft = MeasurementDraft(date, Measurement(date, weightKg = 72.25))
        compose.setContent {
            FlamingoTheme(dark = false) {
                CompositionReader(draft, { applied += it }, {})
            }
        }
        val confirm = compose.onNodeWithTag("composition_apply")
        confirm.assertIsNotEnabled()
        compose.onNodeWithText("26/03/2026", substring = true).assertExists()
        compose.onNodeWithTag("composition_text").performScrollTo()
            .performTextReplacement("Peso 87 kg\nÁgua corporal 41,75 L\nGordura corporal 20%")
        compose.onNodeWithTag("review_WEIGHT_KG").assertDoesNotExist()
        val water = compose.onNodeWithTag("review_WATER_KG")
        water.performScrollTo().assert(hasText("41,75")).performTextReplacement("75")
        confirm.assertIsNotEnabled()
        water.performScrollTo().performTextReplacement("40.5")
        compose.onNodeWithTag("review_FAT_PERCENT").performScrollTo().performTextReplacement("")
        compose.runOnIdle { assertTrue(applied.isEmpty()) }
        confirm.assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf(mapOf(Field.WATER_KG to "40,5")), applied) }
    }

    @Test
    fun replacingSourceTextDropsOldEditsAndCancelNeverApplies() {
        var dismissed = 0
        compose.setContent {
            FlamingoTheme(dark = true) {
                CompositionReader(
                    draft = MeasurementDraft(date),
                    onApply = { applied += it },
                    onDismiss = { dismissed++ },
                    initialText = "Músculo esquelético 30 kg",
                    sourcePicker = { session ->
                        TextButton(onClick = { session.report(CaptureRead.Result("Músculo esquelético 32 kg")) }) { Text("Outra leitura") }
                    },
                )
            }
        }
        val muscle = compose.onNodeWithTag("review_MUSCLE_KG")
        muscle.performScrollTo().assert(hasText("30")).performTextReplacement("33")
        compose.onNodeWithText("Outra leitura").performScrollTo().performClick()
        muscle.performScrollTo().assert(hasText("32"))
        compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle {
            assertTrue(applied.isEmpty())
            assertEquals(1, dismissed)
        }
    }

    @Test
    fun readingLocksEditsAndSubmissionButKeepsCancelAvailable() {
        lateinit var signal: (CaptureRead) -> Unit
        compose.setContent {
            FlamingoTheme(dark = false) {
                CompositionReader(
                    draft = MeasurementDraft(date),
                    onApply = { applied += it },
                    onDismiss = {},
                    initialText = "Peso 71 kg",
                    sourcePicker = { session -> signal = session::report },
                )
            }
        }
        compose.runOnIdle { signal(CaptureRead.Loading) }
        compose.onNodeWithTag("composition_text").assertIsNotEnabled()
        compose.onNodeWithText("Colar").assertIsNotEnabled()
        compose.onNodeWithTag("review_WEIGHT_KG").assertDoesNotExist()
        compose.onNodeWithTag("composition_apply").assertIsNotEnabled()
        compose.onNodeWithText("Cancelar").assertIsEnabled()
        compose.runOnIdle { signal(CaptureRead.Result("Peso 77 kg")) }
        compose.onNodeWithTag("composition_text").assertIsEnabled()
        compose.onNodeWithTag("review_WEIGHT_KG").assert(hasText("77"))
        compose.onNodeWithTag("composition_apply").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf(mapOf(Field.WEIGHT_KG to "77")), applied) }
    }

    @Test
    fun requiresResolvingAmbiguousTextAndReportsUnusableInput() {
        compose.setContent {
            FlamingoTheme(dark = false) {
                CompositionReader(MeasurementDraft(date), { applied += it }, {})
            }
        }
        val text = compose.onNodeWithTag("composition_text")
        val apply = compose.onNodeWithTag("composition_apply")
        text.performScrollTo().performTextReplacement("Peso 82 kg\nPeso 80 kg\nGordura corporal 20%")
        apply.assertIsNotEnabled()
        compose.onNodeWithText("mais de um valor", substring = true).assertExists()
        text.performScrollTo().performTextReplacement("Variação de peso +0,1 kg")
        apply.assertIsNotEnabled()
        compose.onNodeWithText("Nenhuma medida", substring = true).assertExists()
        text.performScrollTo().performTextReplacement("25/03/2026\nPeso 82 kg")
        apply.assertIsNotEnabled()
        compose.onNodeWithText("outra data", substring = true).assertExists()
        text.performScrollTo().performTextReplacement("Peso 82 kg")
        apply.assertIsEnabled()
        compose.runOnIdle { assertTrue(applied.isEmpty()) }
    }
}
