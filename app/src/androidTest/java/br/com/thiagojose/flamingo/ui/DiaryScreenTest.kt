package br.com.thiagojose.flamingo.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.data.Entry
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.diary.Profile
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiaryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2024, 3, 1)
    private val partial = Entry(
        Measurement(today.minusDays(3), waterKg = 42.0),
        mapOf(Field.WATER_KG to Origin.SAMSUNG),
    )
    private val current = Entry(
        Measurement(today, weightKg = 80.0, fatPercent = 20.0, muscleKg = 32.0, waterKg = 44.0, leanKg = 64.0),
        mapOf(
            Field.WEIGHT_KG to Origin.MANUAL,
            Field.FAT_PERCENT to Origin.SAMSUNG_DIRECT,
            Field.MUSCLE_KG to Origin.SAMSUNG_CSV,
            Field.WATER_KG to Origin.MANUAL,
            Field.LEAN_KG to Origin.BACKUP,
        ),
    )
    private val diary = DiaryState(
        ready = true,
        today = today,
        profile = Profile(started = true, heightCm = 200.0),
        entries = listOf(
            current, weight(1, 80.5), partial, weight(7, 82.0), weight(30, 83.5), weight(90, 86.0),
        ),
    )

    @Test
    fun welcomeRejectsMetersThenAcceptsCentimetersWithADecimalComma() {
        val requests = mutableListOf<Pair<Double?, Boolean>>()
        show { Welcome { height, weigh -> requests += height to weigh } }
        val height = compose.onNodeWithTag("welcome_height")
        val start = compose.onNodeWithTag("welcome_start")
        height.performScrollTo().performTextReplacement("1,75")
        start.performScrollTo().performClick()
        val error = compose.onNodeWithText("Use centímetros", substring = true, useUnmergedTree = true)
        error.assertExists()
        compose.runOnIdle { assertTrue(requests.isEmpty()) }

        height.performScrollTo().performTextReplacement("175,5")
        error.assertDoesNotExist()
        start.performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(175.5 to true), requests) }
    }

    @Test
    fun welcomeCanSkipBothHeightAndFirstWeighing() {
        val requests = mutableListOf<Pair<Double?, Boolean>>()
        show { Welcome { height, weigh -> requests += height to weigh } }
        compose.onNodeWithTag("welcome_skip").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(null to false), requests) }
    }

    @Test
    fun emptyHomeOpensWeighingAndOffersHealthAndReminderSetup() {
        var weighings = 0
        val routes = mutableListOf<Route>()
        show {
            Home(
                diary.copy(entries = emptyList()),
                record = { weighings++ },
                open = { routes += it },
                profile = {},
                bmiInfo = {},
            )
        }
        compose.onNodeWithTag("home_chart").assertDoesNotExist()
        compose.onNodeWithTag("weight_hero").assert(hasText("Registrar peso")).performClick()
        compose.onNodeWithTag("home_reminders").performClick()
        compose.onNodeWithText("Samsung Health").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, weighings)
            assertEquals(listOf(Route.REMINDERS, Route.HEALTH), routes)
        }
    }

    @Test
    fun homeShowsYesterdayComparisonWeeklyAverageAndHeightBasedBmi() {
        val routes = mutableListOf<Route>()
        var bmiDetails = 0
        show {
            Home(diary, record = {}, open = { routes += it }, profile = {}, bmiInfo = { bmiDetails++ })
        }
        compose.onNodeWithTag("weight_hero").assert(hasText("Editar peso")).assert(hasText("-0,5 kg desde ontem"))
        compose.onNodeWithText("IMC").assert(hasText("20,0")).performScrollTo().performClick()
        compose.onNodeWithText("Média · 7 dias").assert(hasText("80,3")).performScrollTo().performClick()
        compose.onNodeWithTag("home_chart").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Composição corporal").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, bmiDetails)
            assertEquals(listOf(Route.HISTORY, Route.BODY), routes)
        }
    }

    @Test
    fun historyChangesCalendarWindowsAndEditsTheSelectedOlderRow() {
        val edits = mutableListOf<LocalDate>()
        show { History(diary) { edits += it } }
        compose.onNodeWithText("30 dias").assertIsSelected()
        compose.onNodeWithText("3 pesagens").assertExists()
        compose.onNodeWithText("7 dias").performClick().assertIsSelected()
        compose.onNodeWithText("2 pesagens").assertExists()
        compose.onNodeWithText("80,3 kg").assertExists()
        compose.onNodeWithText("90 dias").performClick().assertIsSelected()
        compose.onNodeWithText("4 pesagens").assertExists()
        compose.onNodeWithText("Tudo").performClick().assertIsSelected()
        compose.onNodeWithText("5 pesagens").assertExists()

        val old = today.minusDays(90)
        val tag = "record_$old"
        compose.onNodeWithTag("history_list").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).assert(hasText("86,0 kg")).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf(old), edits) }
    }

    @Test
    fun compositionAloneDoesNotCreateAFictitiousWeightInHistory() {
        val edits = mutableListOf<LocalDate>()
        show { History(diary.copy(entries = listOf(partial))) { edits += it } }
        compose.onNodeWithText("Sem peso nesse período").assertExists()
        compose.onNodeWithTag("history_chart").assertDoesNotExist()
        compose.onNodeWithText("Adicionar pesagem").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(today), edits) }
    }

    @Test
    fun homeAndChartDisplayWaterWithoutAWeightOnTheSameDate() {
        val state = diary.copy(entries = listOf(partial))
        var page by mutableStateOf(Route.HOME)
        show {
            if (page == Route.HOME) Home(state, {}, { page = it }, {}, {})
            else Body(state, {}, {})
        }
        compose.onNodeWithText("Composição corporal").assert(hasText("42,0 kg")).performScrollTo().performClick()
        compose.onNodeWithTag("metric_WATER").assertIsSelected()
        compose.onNodeWithText("27/02/2024 · 42,0 kg").assertExists()
    }

    @Test
    fun bodyKeepsSourcesSeparateAndNeverBorrowsWeightFromAnotherDay() {
        val edits = mutableListOf<LocalDate>()
        show { Body(diary, edit = { edits += it }, health = {}) }
        compose.onNodeWithText("horários diferentes", substring = true).assertExists()
        compose.onNodeWithTag("metric_FAT").assertIsSelected().assert(hasText("Samsung Health · direto"))
            .assert(hasText("20,0%")).assert(hasText("16,0 kg"))
        compose.onNodeWithTag("metric_MUSCLE").assert(hasText("CSV Samsung"))
            .assert(hasText("40,0%")).assert(hasText("32,0 kg")).performScrollTo().performClick()
        compose.onNodeWithText("01/03/2024 · 40,0 %").assertExists()
        compose.onNodeWithTag("metric_LEAN").assert(hasText("Cópia do Flamingo")).assert(hasText("80,0%"))
        compose.onNodeWithTag("metric_WATER").assert(hasText("Manual")).assert(hasText("55,0%"))
            .performScrollTo().performClick()
        compose.onNodeWithText("01/03/2024 · 44,0 kg").assertExists()

        val previous = compose.onNodeWithContentDescription("Medição anterior")
        previous.performScrollTo().performClick()
        previous.assertIsNotEnabled()
        compose.onNodeWithText("Sem peso neste dia").assertExists()
        compose.onNodeWithTag("metric_WATER").assert(hasText("Health Connect")).assert(hasText("—"))
            .assert(hasText("42,0 kg"))
        compose.onNodeWithText("27/02/2024 · 42,0 kg").assertExists()
        compose.onNodeWithText("Editar medidas").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(partial.measurement.date), edits) }
    }

    @Test
    fun bodyOffersBothImportAndManualEntryWhenThereIsOnlyWeight() {
        val edits = mutableListOf<LocalDate>()
        var connections = 0
        show {
            Body(
                diary.copy(entries = listOf(weight(0, 80.0))),
                edit = { edits += it },
                health = { connections++ },
            )
        }
        compose.onNodeWithText("Conectar Samsung Health").performScrollTo().performClick()
        compose.onNodeWithText("Preencher manualmente").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, connections)
            assertEquals(listOf(today), edits)
        }
    }

    private fun weight(daysAgo: Long, kg: Double) = Entry(
        Measurement(today.minusDays(daysAgo), weightKg = kg),
        mapOf(Field.WEIGHT_KG to Origin.MANUAL),
    )

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            FlamingoTheme(dark = false) { Surface { content() } }
        }
    }
}
