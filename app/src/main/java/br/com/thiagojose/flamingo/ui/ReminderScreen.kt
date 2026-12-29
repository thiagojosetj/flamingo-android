package br.com.thiagojose.flamingo.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.reminders.Reminder
import br.com.thiagojose.flamingo.reminders.ReminderKind
import java.time.LocalTime

@Composable
internal fun ReminderScreen(
    state: DiaryState,
    onTimeChange: (Reminder) -> Unit,
    actions: PlatformActions,
    onBack: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val weightBlocked = ReminderKind.WEIGHT in state.blockedChannels
    val mealsBlocked = state.blockedChannels.any { it != ReminderKind.WEIGHT }
    val weightEnabled = state.reminders.any { it.kind == ReminderKind.WEIGHT && it.enabled }

    Page {
        PageTitle("Lembretes", "Os avisos são diários. Toque no horário para mudar.", onBack)
        if (!state.canNotify || weightBlocked || mealsBlocked) {
            val explanation = when {
                !state.canNotify -> "Ao ligar um lembrete, permita que o Flamingo envie notificações."
                weightBlocked && mealsBlocked -> "Ative as categorias Pesagem e Alimentação no Android."
                weightBlocked -> "Ative a categoria Pesagem no Android para receber o aviso e testar a notificação."
                else -> "Ative a categoria Alimentação no Android para receber os avisos das refeições."
            }
            val title = when {
                !state.canNotify -> "Notificações desativadas"
                weightBlocked && mealsBlocked -> "Categorias bloqueadas"
                else -> "Categoria bloqueada"
            }
            Panel(
                Modifier.testTag("reminder_settings"), padding = 16.dp, gap = 7.dp,
                onClick = actions.notificationSettings,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Glyph(R.drawable.ic_bell, palette.primary, 19.dp)
                    Text(title, style = fonts.titleMedium)
                }
                Caption(explanation)
                Text("Abrir configurações", style = fonts.labelLarge, color = palette.primary)
            }
        }
        Panel(Modifier.testTag("reminder_list"), padding = 0.dp, gap = 0.dp) {
            state.reminders.forEachIndexed { index, reminder ->
                if (index > 0) Rule(indent = 66.dp)
                ReminderRow(
                    reminder = reminder,
                    editTime = { editing = reminder.kind.name },
                    toggle = { enabled -> actions.schedule(reminder.copy(enabled = enabled)) },
                )
            }
        }
        if (state.canNotify && !weightBlocked && weightEnabled && state.hasWeightToday) {
            Row(
                Modifier.testTag("reminder_weight_done"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(R.drawable.ic_check, palette.secondary, 19.dp)
                Text(
                    "Peso registrado hoje. O próximo aviso de pesagem será amanhã.",
                    color = palette.secondary, style = fonts.bodyMedium,
                )
            }
        }
        Action(
            "Testar notificação", Modifier.testTag("reminder_test"), icon = R.drawable.ic_bell,
            enabled = !weightBlocked, onClick = actions.test,
        )
        Caption("O teste envia um aviso de pesagem sem alterar horários. A economia de bateria pode atrasar os avisos.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_shield_check, palette.secondary, 19.dp)
            Caption("Suas medidas ficam fora das notificações.")
        }
    }

    state.reminders.firstOrNull { it.kind.name == editing }?.let { reminder ->
        ReminderClock(
            reminder,
            onSave = { updated ->
                editing = null
                onTimeChange(updated)
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun ReminderRow(reminder: Reminder, editTime: () -> Unit, toggle: (Boolean) -> Unit) {
    val kind = reminder.kind
    val key = kind.name.lowercase()
    val (icon, tint) = when (kind) {
        ReminderKind.WEIGHT -> R.drawable.ic_sunrise to palette.primary
        ReminderKind.BREAKFAST -> R.drawable.ic_coffee to palette.tertiary
        ReminderKind.LUNCH -> R.drawable.ic_utensils to palette.secondary
        ReminderKind.DINNER -> R.drawable.ic_moon to palette.tertiary
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).testTag("reminder_time_$key").clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClickLabel = "Alterar horário", onClick = editTime)
                .heightIn(min = 72.dp).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Badge(icon, tint, 38.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(kind.label, style = fonts.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(reminder.time.clock(), color = palette.primary, style = fonts.titleLarge)
                    Glyph(R.drawable.ic_pencil, palette.primary, 15.dp)
                }
            }
        }
        Switch(
            checked = reminder.enabled,
            onCheckedChange = toggle,
            modifier = Modifier.testTag("reminder_switch_$key").semantics {
                contentDescription = "Lembrete de ${kind.label.lowercase(brazil)}"
            },
        )
    }
}

@Composable
private fun ReminderClock(reminder: Reminder, onSave: (Reminder) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val theme = if (isNight) {
        android.R.style.Theme_Material_Dialog_Alert
    } else {
        android.R.style.Theme_Material_Light_Dialog_Alert
    }
    DisposableEffect(context, reminder, theme) {
        val dialog = TimePickerDialog(
            context, theme,
            { _, hour, minute -> onSave(reminder.copy(time = LocalTime.of(hour, minute))) },
            reminder.time.hour, reminder.time.minute, true,
        )
        dialog.setOnDismissListener { onDismiss() }
        dialog.show()
        onDispose {
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
    }
}
