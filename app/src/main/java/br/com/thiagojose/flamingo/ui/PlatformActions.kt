package br.com.thiagojose.flamingo.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import br.com.thiagojose.flamingo.diary.DiaryViewModel
import br.com.thiagojose.flamingo.diary.FileKind
import br.com.thiagojose.flamingo.reminders.Reminder
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class PlatformActions(
    val connect: () -> Unit,
    val healthSettings: () -> Unit,
    val installHealth: () -> Unit,
    val samsung: () -> Unit,
    val notificationSettings: () -> Unit,
    val schedule: (Reminder) -> Unit,
    val test: () -> Unit,
    val choose: (FileKind) -> Unit,
    val export: () -> Unit,
    val requestDirect: (() -> Unit)? = null,
)

/** Os launchers ficam no nível raiz para sobreviver à recriação da Activity durante um pedido. */
@Composable
internal fun platformActions(model: DiaryViewModel): PlatformActions {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val requestRead = model.requestSamsungRead
    var requesting by remember { mutableStateOf(false) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.loadFile(uri, FileKind.SAMSUNG)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.loadFile(uri, FileKind.FLAMINGO)
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) model.export(uri)
    }
    val permissions = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        model.checkAccess()
        model.message(
            if (granted.none { it in model.healthPermissions }) "Nenhum acesso concedido. O diário continua disponível."
            else "Acesso concedido. Toque em Sincronizar agora para conferir as medidas.",
        )
    }
    var requested by rememberSaveable { mutableStateOf<String?>(null) }
    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = requested
        requested = null
        model.refreshReminders()
        if (granted) {
            if (action == "test") model.testReminder()
            else model.state.value.reminders.find { it.kind.name == action }?.let { model.reminder(it.copy(enabled = true)) }
        } else {
            model.message("Permita notificações nas configurações para receber lembretes.")
        }
    }
    fun guarded(block: () -> Unit) {
        try {
            block()
        } catch (_: ActivityNotFoundException) {
            model.message("Este recurso não está disponível no aparelho.")
        } catch (_: SecurityException) {
            model.message("O Android não permitiu essa ação. Confira as permissões.")
        }
    }
    fun notificationSettings() = guarded {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
    fun askForAlerts(action: String, enabled: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requested = action
            notification.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!model.state.value.canNotify) {
            notificationSettings()
        } else enabled()
    }
    fun store(id: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$id".toUri()))
    }
    return PlatformActions(
        requestDirect = if (activity == null || requestRead == null || requesting) null else {
            {
                if (!requesting) {
                    requesting = true
                    scope.launch {
                        try {
                            val allowed = requestRead(activity)
                            model.message(
                                if (allowed) "Leitura direta autorizada."
                                else "Sem autorização direta. Você ainda pode usar o diário.",
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            model.message("Não foi possível pedir acesso ao Samsung Health.")
                        } finally {
                            requesting = false
                        }
                        model.checkAccess()
                    }
                }
            }
        },
        connect = { guarded { permissions.launch(model.healthPermissions) } },
        healthSettings = { guarded { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) } },
        installHealth = { guarded { store("com.google.android.apps.healthdata") } },
        samsung = {
            guarded {
                val id = "com.sec.android.app.shealth"
                val start = context.packageManager.getLaunchIntentForPackage(id)
                if (start == null) store(id) else context.startActivity(start)
            }
        },
        notificationSettings = ::notificationSettings,
        schedule = { reminder ->
            if (reminder.enabled) askForAlerts(reminder.kind.name) { model.reminder(reminder) }
            else model.reminder(reminder)
        },
        test = { askForAlerts("test", model::testReminder) },
        choose = { kind ->
            guarded {
                // Algumas versões do Meus Arquivos classificam CSV como texto simples ou arquivo binário.
                val picker = if (kind == FileKind.SAMSUNG) open else restore
                picker.launch(arrayOf("*/*"))
            }
        },
        export = { guarded { save.launch("flamingo-${LocalDate.now()}.csv") } },
    )
}
