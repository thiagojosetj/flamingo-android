package br.com.thiagojose.flamingo.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.data.ImportReport
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.diary.Access
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.diary.ImportPreview
import br.com.thiagojose.flamingo.health.DirectAccess
import br.com.thiagojose.flamingo.health.HealthAvailability
import br.com.thiagojose.flamingo.health.SamsungRoute
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SamsungConnectionTest {
    @get:Rule
    val compose = createComposeRule()

    private var access by mutableStateOf(Access(HealthAvailability.UNAVAILABLE))
    private val events = mutableListOf<String>()

    @Test
    fun publicBuildDoesNotOfferAProviderItCannotUse() {
        show()
        compose.onNodeWithText("Leitura direta").assertDoesNotExist()
        compose.onNodeWithText("Autorizar leitura direta").assertDoesNotExist()
        compose.onNodeWithText("Importar CSV da Samsung").assertExists()
    }

    @Test
    fun directPermissionIsExplicitAndWorksEvenWithoutHealthConnect() {
        access = access.copy(direct = DirectAccess.REQUESTABLE)
        show()
        compose.onNodeWithText("Sincronizar agora").assertDoesNotExist()
        compose.onNodeWithText("Autorizar leitura direta").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf("ask"), events)
            access = access.copy(direct = DirectAccess.GRANTED)
        }
        compose.onNodeWithText("Sincronizar agora").performScrollTo().performClick()
        compose.onNodeWithText("Sincronizar ao abrir").performScrollTo().assertIsOff().performClick()
        compose.runOnIdle { assertEquals(listOf("ask", "sync", "auto"), events) }
    }

    @Test
    fun revokingDirectAccessRestoresTheHealthConnectSource() {
        access = Access(HealthAvailability.AVAILABLE, setOf(Field.WEIGHT_KG), direct = DirectAccess.GRANTED)
        show()
        compose.onNodeWithText("Leitura direta autorizada").assertExists()
        compose.runOnIdle { access = access.copy(direct = DirectAccess.REQUESTABLE) }
        compose.onNodeWithText("Leitura direta autorizada").assertDoesNotExist()
        compose.onNodeWithText("Acesso parcial · 1 de 4").assertExists()
        compose.onNodeWithText("Sincronizar agora").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("sync"), events) }
    }

    @Test
    fun directAccessProblemsDoNotHideGrantedHealthConnectReads() {
        access = Access(HealthAvailability.AVAILABLE, setOf(Field.WEIGHT_KG), direct = DirectAccess.UNAVAILABLE)
        show()
        compose.onNodeWithText("autorização da Samsung", substring = true).assertExists()
        compose.onNodeWithText("Sincronizar agora").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("sync"), events) }
    }

    @Test
    fun previewDistinguishesDirectAndFallbackReadings() {
        var route by mutableStateOf(SamsungRoute.DIRECT)
        val day = LocalDate.of(2026, 1, 2)
        compose.setContent {
            FlamingoTheme(dark = false) {
                PreviewDialog(
                    ImportPreview(Origin.SAMSUNG, ImportReport(1, 0, 0, 0), day, day, 0, 0, 0, route),
                    busy = false, onAccept = {}, onCancel = {},
                )
            }
        }
        compose.onNodeWithText("Samsung Health · leitura direta").assertExists()
        compose.runOnIdle { route = SamsungRoute.HEALTH_CONNECT }
        compose.onNodeWithText("Samsung Health · leitura direta").assertDoesNotExist()
        compose.onNodeWithText("Samsung Health · Health Connect").assertExists()
    }

    private fun show() {
        val actions = PlatformActions(
            connect = {}, healthSettings = {}, installHealth = {}, samsung = {},
            notificationSettings = {}, schedule = {}, test = {}, choose = {}, export = {},
            requestDirect = { events += "ask" },
        )
        compose.setContent {
            FlamingoTheme(dark = true) {
                Surface {
                    HealthScreen(
                        DiaryState(ready = true, access = access), onMessage = {},
                        onRead = { events += "sync" }, onAutomatic = { if (it) events += "auto" },
                        onRetry = {}, actions = actions, onReadToday = { events += "composeToday" }, onBack = {},
                    )
                }
            }
        }
    }
}
