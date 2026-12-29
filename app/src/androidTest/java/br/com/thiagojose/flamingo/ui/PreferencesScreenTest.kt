package br.com.thiagojose.flamingo.ui

import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.TimePicker
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.data.Entry
import br.com.thiagojose.flamingo.data.ImportReport
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.diary.Access
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.diary.FileKind
import br.com.thiagojose.flamingo.diary.ImportPreview
import br.com.thiagojose.flamingo.diary.Task
import br.com.thiagojose.flamingo.health.HealthAvailability
import br.com.thiagojose.flamingo.reminders.Reminder
import br.com.thiagojose.flamingo.reminders.ReminderKind
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** As telas recebem apenas dados sintéticos e callbacks locais, sem abrir o diário ou os provedores. */
@RunWith(AndroidJUnit4::class)
class PreferencesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2024, 3, 1)
    private var state by mutableStateOf(
        DiaryState(
            ready = true, today = today, canNotify = true,
            reminders = ReminderKind.entries.map { Reminder(it) },
        ),
    )
    private val calls = mutableListOf<String>()
    private val actions = PlatformActions(
        connect = { calls += "connect" },
        healthSettings = { calls += "healthSettings" },
        installHealth = { calls += "installHealth" },
        samsung = { calls += "samsung" },
        notificationSettings = { calls += "notificationSettings" },
        schedule = { calls += "schedule"; updateReminder(it) },
        test = { calls += "test" },
        choose = { calls += "choose:${it.name}" },
        export = { calls += "export" },
    )

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun editDinnerInTheNative24HourPickerWithoutEnablingIt() {
        showReminders()
        val clock = compose.onNodeWithTag("reminder_time_dinner")
        clock.performScrollTo().assert(hasText("19:00")).performClick()
        // O seletor nativo não pertence à árvore semântica do Compose.
        compose.runOnIdle {
            val picker = WindowInspector.getGlobalWindowViews().mapNotNull { it.timePicker() }.single()
            assertTrue(picker.is24HourView())
            assertEquals(19, picker.hour)
            picker.hour = 20
            picker.minute = 45
            assertTrue(requireNotNull(picker.rootView.findViewById<View>(android.R.id.button1)).performClick())
        }
        clock.assert(hasText("20:45"))
        compose.onNodeWithTag("reminder_switch_dinner").assertIsOff()
        compose.runOnIdle {
            assertEquals(listOf("edit"), calls)
            assertEquals(Reminder(ReminderKind.DINNER, LocalTime.of(20, 45)), state.reminders.last())
        }
    }

    @Test
    fun weightToggleReflectsTodaysEntryAndTestDoesNotChangeOtherSlots() {
        val entry = Entry(Measurement(today, weightKg = 76.25), mapOf(Field.WEIGHT_KG to Origin.MANUAL))
        state = state.copy(entries = listOf(entry))
        showReminders()
        val toggle = compose.onNodeWithTag("reminder_switch_weight")
        toggle.performScrollTo().assertIsOff().performClick()
        toggle.assertIsOn()
        compose.onNodeWithTag("reminder_weight_done").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("76,25", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("reminder_test").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf("schedule", "test"), calls)
            assertEquals(listOf(Reminder(ReminderKind.WEIGHT, enabled = true)), state.reminders.filter { it.enabled })
        }
        toggle.performScrollTo().performClick()
        compose.onNodeWithTag("reminder_weight_done").assertDoesNotExist()
    }

    @Test
    fun notificationPermissionAndBlockedChannelsHaveDifferentRecoveryStates() {
        state = state.copy(canNotify = false)
        showReminders()
        compose.onNodeWithText("Notificações desativadas").assertExists()
        compose.onNodeWithTag("reminder_settings").performScrollTo().performClick()
        compose.runOnIdle {
            state = state.copy(canNotify = true, blockedChannels = setOf(ReminderKind.WEIGHT))
        }
        compose.onNodeWithText("Ative a categoria Pesagem", substring = true).assertExists()
        compose.onNodeWithTag("reminder_test").assertIsNotEnabled()
        compose.runOnIdle { state = state.copy(blockedChannels = setOf(ReminderKind.LUNCH)) }
        compose.onNodeWithText("Ative a categoria Alimentação", substring = true).assertExists()
        compose.onNodeWithTag("reminder_test").assertIsEnabled()
        compose.runOnIdle { assertEquals(listOf("notificationSettings"), calls) }
    }

    @Test
    fun partialConsentShowsEachGrantAndAllowsReviewOrManualSync() {
        state = state.copy(access = Access(HealthAvailability.AVAILABLE))
        showHealth()
        compose.onNodeWithText("Sincronizar agora").assertDoesNotExist()
        compose.onNodeWithText("Conectar ao Health Connect").performScrollTo().performClick()
        compose.runOnIdle {
            state = state.copy(access = Access(HealthAvailability.AVAILABLE, setOf(Field.WEIGHT_KG, Field.LEAN_KG)))
        }
        compose.onNodeWithText("Acesso parcial · 2 de 4").assertExists()
        compose.onNodeWithContentDescription("Peso, leitura autorizada").assertExists()
        compose.onNodeWithContentDescription("Massa magra, leitura autorizada").assertExists()
        compose.onNodeWithContentDescription("Água corporal, sem acesso").assertExists()
        compose.onNodeWithContentDescription("Gordura corporal, sem acesso").assertExists()
        compose.onNodeWithText("Gerenciar permissões").performScrollTo().performClick()
        compose.onNodeWithText("Sincronizar agora").performScrollTo().performClick()
        compose.onNodeWithText("Consultando…").assertIsNotEnabled()
        compose.onNodeWithText("Sincronizar ao abrir").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(listOf("connect", "healthSettings", "read"), calls) }
    }

    @Test
    fun todaysReaderDoesNotNeedAnyHealthOrFilePermission() {
        state = state.copy(access = Access(HealthAvailability.UNAVAILABLE))
        showHealth()
        val read = compose.onNodeWithText("Ler medidas de hoje")
        read.performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf("composeToday"), calls)
            state = state.copy(task = Task.READ, access = Access(HealthAvailability.AVAILABLE))
        }
        read.assertIsNotEnabled()
    }

    @Test
    fun unavailableProviderOffersSamsungFileInsteadOfSync() {
        state = state.copy(access = Access(HealthAvailability.UNAVAILABLE))
        showHealth()
        compose.onNodeWithText("Indisponível").assertExists()
        compose.onNodeWithText("Conectar ao Health Connect").assertDoesNotExist()
        compose.onNodeWithText("Sincronizar agora").assertDoesNotExist()
        compose.onNodeWithText("Importar CSV da Samsung").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("choose:${FileKind.SAMSUNG.name}"), calls) }
    }

    @Test
    fun confirmationReportsDroppedDataAndDisablesRepeatSubmission() {
        showPreview(Origin.SAMSUNG_CSV, ImportReport(2, 1, 3, 4))
        compose.onNodeWithText("Revisar importação").assertExists()
        compose.onNodeWithText("28/02/2024 a 01/03/2024").assertExists()
        compose.onNode(hasText("Novos registros") and hasText("2")).assertExists()
        compose.onNode(hasText("Incompatíveis") and hasText("4")).assertExists()
        compose.onNode(hasText("Linhas ignoradas") and hasText("5")).assertExists()
        compose.onNode(hasText("Campos inválidos") and hasText("7")).assertExists()
        compose.runOnIdle { assertTrue(calls.isEmpty()) }
        compose.onNodeWithText("Importar").performScrollTo().performClick()
        compose.onNodeWithText("Salvando…").assertIsNotEnabled()
        compose.onNodeWithText("Cancelar").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(listOf("accept"), calls) }
    }

    @Test
    fun backupCanBeCancelledWithoutApplyingAnUpdate() {
        showPreview(Origin.BACKUP, ImportReport(0, 1, 0, 0))
        compose.onNodeWithText("Revisar restauração").assertExists()
        compose.onNodeWithText("A cópia só preenche campos vazios.").assertExists()
        compose.onNodeWithText("Restaurar").assertIsEnabled()
        compose.onNodeWithText("Cancelar").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("cancel"), calls) }
    }

    @Test
    fun noChangePreviewOnlyOffersClose() {
        showPreview(Origin.SAMSUNG, ImportReport(0, 0, 2, 0))
        compose.onNodeWithText("Nenhuma alteração para aplicar.").assertExists()
        compose.onNodeWithText("Importar").assertDoesNotExist()
        compose.onNodeWithText("Fechar").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("cancel"), calls) }
    }

    private fun updateReminder(value: Reminder) {
        state = state.copy(reminders = state.reminders.map { if (it.kind == value.kind) value else it })
    }

    private fun showReminders() = show {
        ReminderScreen(
            state = state, onTimeChange = { calls += "edit"; updateReminder(it) },
            actions = actions, onBack = { calls += "back" },
        )
    }

    private fun showHealth() = show {
        HealthScreen(
            state = state, onMessage = { calls += "message" },
            onRead = { calls += "read"; state = state.copy(task = Task.READ) },
            onAutomatic = { calls += "automatic" }, onRetry = { calls += "retry" },
            onReadToday = { calls += "composeToday" },
            actions = actions, onBack = { calls += "back" },
        )
    }

    private fun showPreview(origin: Origin, report: ImportReport) {
        val preview = ImportPreview(
            origin, report, today.minusDays(2), today, skipped = 5, duplicates = 6, invalidFields = 7,
        )
        show {
            PreviewDialog(
                preview, busy = state.busy,
                onAccept = { calls += "accept"; state = state.copy(task = Task.APPLY) },
                onCancel = { calls += "cancel" },
            )
        }
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { FlamingoTheme(dark = true) { Surface(content = content) } }
    }

    private fun View.timePicker(): TimePicker? {
        if (this is TimePicker) return this
        if (this is ViewGroup) {
            for (index in 0 until childCount) getChildAt(index).timePicker()?.let { return it }
        }
        return null
    }
}
