package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.ui.chart.Sample
import br.com.thiagojose.flamingo.ui.chart.Timeline
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimelineScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val start = LocalDate.of(2024, 2, 26)
    private val middle = start.plusDays(3)
    private val end = start.plusDays(6)
    private val samples = listOf(Sample(start, 78.25), Sample(middle, 79.1), Sample(end, 78.0))
    private var selected by mutableStateOf<LocalDate?>(null)
    private val changes = mutableListOf<LocalDate>()
    private val chart get() = compose.onNodeWithContentDescription("Gráfico de evolução")

    @Test
    fun lightModeTapSelectsTheClosestMeasurementAndUpdatesTheReading() {
        showChart(dark = false)
        chart.assertIsDisplayed().assert(hasStateDescription("3 de março de 2024, 78,0 quilogramas. Medição 3 de 3."))
        chart.performTouchInput { click(Offset(width * 0.05f, centerY)) }
        chart.assert(hasStateDescription("26 de fevereiro de 2024, 78,25 quilogramas. Medição 1 de 3."))
        compose.runOnIdle { assertEquals(start, selected) }
    }

    @Test
    fun darkModeHorizontalDragVisitsIntermediateMeasurementsBeforeRelease() {
        showChart(dark = true)
        chart.performTouchInput {
            swipe(Offset(width * 0.05f, centerY), Offset(width * 0.95f, centerY), durationMillis = 500)
        }
        compose.runOnIdle {
            assertTrue(middle in changes)
            assertEquals(end, changes.last())
            assertEquals(end, selected)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun accessibilityActionsNavigateOnlyMeasuredDatesAndReadTheCorrectValue() {
        showChart(dark = true)
        chart.performCustomAccessibilityActionWithLabel("Medição anterior")
        chart.assert(hasStateDescription("29 de fevereiro de 2024, 79,1 quilogramas. Medição 2 de 3."))
        chart.performCustomAccessibilityActionWithLabel("Próxima medição")
        chart.performSemanticsAction(SemanticsActions.SetProgress) { move -> assertTrue(move(0f)) }
        compose.runOnIdle { assertEquals(listOf(middle, end, start), changes) }
    }

    @Test
    fun singleSampleCanBeSelectedWithoutOfferingUnavailableNavigation() {
        showChart(dark = false, points = listOf(Sample(middle, 18.5)), unit = "%")
        chart.assert(hasStateDescription("29 de fevereiro de 2024, 18,5 por cento. Medição 1 de 1."))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
        chart.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(middle, selected) }
    }

    @Test
    fun emptyRangeDeclaresItsStateAndNeverCallsSelection() {
        showChart(dark = true, points = emptyList())
        compose.onNodeWithContentDescription("Gráfico sem medições no período")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
            .performTouchInput { click(center) }
        compose.runOnIdle { assertTrue(changes.isEmpty()) }
    }

    @Test
    fun verticalSwipeScrollsTheParentWithoutChangingTheMeasurement() {
        val scroll = ScrollState(0)
        showChart(dark = false, scroll = scroll)
        chart.performTouchInput { swipeUp() }
        compose.runOnIdle {
            assertTrue(scroll.value > 0)
            assertTrue(changes.isEmpty())
        }
    }

    private fun showChart(
        dark: Boolean,
        points: List<Sample> = samples,
        unit: String = "kg",
        scroll: ScrollState = ScrollState(0),
    ) {
        compose.setContent {
            FlamingoTheme(dark = dark) {
                Surface {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(Modifier.size(280.dp, 230.dp).verticalScroll(scroll)) {
                            Timeline(
                                samples = points,
                                start = start,
                                end = end,
                                unit = unit,
                                selected = selected,
                                onSelect = {
                                    changes += it
                                    selected = it
                                },
                                modifier = Modifier.height(150.dp),
                            )
                            Spacer(Modifier.height(400.dp))
                        }
                    }
                }
            }
        }
    }
}
