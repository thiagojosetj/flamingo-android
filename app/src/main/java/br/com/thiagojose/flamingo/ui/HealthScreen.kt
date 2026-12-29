package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.diary.Access
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.diary.FileKind
import br.com.thiagojose.flamingo.diary.ImportPreview
import br.com.thiagojose.flamingo.diary.Task
import br.com.thiagojose.flamingo.health.DirectAccess
import br.com.thiagojose.flamingo.health.HealthAvailability
import br.com.thiagojose.flamingo.health.SamsungRoute
import java.time.Instant
import java.time.ZoneId

private val healthFields = listOf(Field.WEIGHT_KG, Field.FAT_PERCENT, Field.WATER_KG, Field.LEAN_KG)

private val SamsungRoute.label: String
    get() = when (this) {
        SamsungRoute.DIRECT -> "Samsung Health · leitura direta"
        SamsungRoute.HEALTH_CONNECT -> "Samsung Health · Health Connect"
    }

@Composable
internal fun HealthScreen(
    state: DiaryState,
    onMessage: (String) -> Unit,
    onRead: () -> Unit,
    onAutomatic: (Boolean) -> Unit,
    onRetry: () -> Unit,
    actions: PlatformActions,
    onReadToday: () -> Unit,
    onBack: () -> Unit,
) {
    val access = state.access
    val unavailable = !access.directGranted && access.status == HealthAvailability.UNAVAILABLE
    val chooseCsv = {
        if (!state.busy) actions.choose(FileKind.SAMSUNG)
        else onMessage("Aguarde a operação em andamento.")
    }
    Page {
        PageTitle("Samsung Health", onBack = onBack)
        if (access.direct != null && !access.directGranted) {
            Panel {
                Text("Leitura direta", style = fonts.titleLarge)
                if (access.direct == DirectAccess.REQUESTABLE) {
                    Caption(
                        "Autorize a leitura de composição corporal dos últimos 30 dias, incluindo peso, gordura, " +
                            "músculo esquelético, água e massa magra, quando disponíveis.",
                    )
                    if (state.profile.automaticRead) {
                        Caption("A sincronização ao abrir vai dar preferência à leitura direta.")
                    }
                    Action(
                        "Autorizar leitura direta", icon = R.drawable.ic_watch,
                        enabled = !state.busy && actions.requestDirect != null,
                    ) { actions.requestDirect?.invoke() }
                } else {
                    Caption(
                        "A leitura direta está indisponível. Confira se o Samsung Health está atualizado e configurado. " +
                            "Além da sua permissão, o Flamingo precisa de autorização da Samsung para o app e sua assinatura digital.",
                    )
                    Action("Verificar leitura direta", secondary = true, enabled = !state.busy, onClick = onRetry)
                }
            }
        }
        Panel(gap = 14.dp) {
            ConnectionStatus(access)
            access.error?.takeUnless { access.directGranted }?.let {
                Text(
                    it, color = palette.error, style = fonts.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (access.directGranted) {
                Caption(
                    "O Flamingo lê o peso e a composição dos últimos 30 dias no Samsung Health. " +
                        "O músculo esquelético aparece se a medição incluir esse dado. A água usa cerca de 1 kg por litro.",
                )
                if (access.connectGranted) {
                    Caption("Se a leitura direta falhar, o Flamingo usará os dados autorizados no Health Connect.")
                }
                Synchronize(state, onRead)
            } else when (access.status) {
                HealthAvailability.AVAILABLE -> if (access.connectGranted) {
                    PermissionSummary(access.granted)
                    Caption("O Flamingo lê os dados que o Samsung Health compartilhou nos últimos 30 dias.")
                    Synchronize(state, onRead)
                } else {
                    Caption(
                        "Você escolhe quais dados dos últimos 30 dias liberar. " +
                            "O Flamingo pode ler peso, gordura, água corporal e massa magra.",
                    )
                    Action(
                        "Conectar ao Health Connect",
                        enabled = !state.busy, onClick = actions.connect,
                    )
                }
                HealthAvailability.UPDATE_REQUIRED -> {
                    Caption("Instale ou atualize o Health Connect para liberar a leitura das medidas.")
                    Action(
                        "Instalar ou atualizar", icon = R.drawable.ic_download,
                        enabled = !state.busy, onClick = actions.installHealth,
                    )
                }
                HealthAvailability.UNAVAILABLE -> {
                    Caption("Você pode ler uma captura, importar um arquivo da Samsung ou preencher o registro à mão.")
                    Action(
                        "Importar CSV da Samsung", icon = R.drawable.ic_file_spreadsheet,
                        enabled = !state.busy, onClick = chooseCsv,
                    )
                }
                null -> if (access.error == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    Action("Tentar novamente", icon = R.drawable.ic_refresh_cw, enabled = !state.busy) {
                        onRetry()
                    }
                }
            }
            state.profile.lastReadMillis?.let {
                val time = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                val day = time.toLocalDate().relativeTo(state.today)
                val source = state.lastReadVia?.takeIf { access.direct != null }?.let { " · ${it.label}" }.orEmpty()
                Text(
                    "Última consulta · $day às ${time.toLocalTime().clock()}$source",
                    style = fonts.bodySmall, color = palette.onSurfaceVariant,
                )
            }
            if (access.connected || state.profile.automaticRead) {
                Rule()
                AutomaticRead(state, onAutomatic)
            }
        }
        Section("Conexão e dados")
        Panel(padding = 0.dp, gap = 0.dp) {
            if (access.status == HealthAvailability.AVAILABLE) {
                Item(
                    R.drawable.ic_settings_2, "Gerenciar permissões",
                    "Escolha o que o Flamingo pode ler no Health Connect.", tint = palette.tertiary,
                    onClick = actions.healthSettings,
                )
                Rule(70.dp)
            }
            Item(
                R.drawable.ic_heart_pulse, "Abrir Samsung Health",
                when {
                    access.directGranted -> "Para revogar a leitura direta, vá a Configurações › Apps › Flamingo."
                    unavailable -> "Confira as medidas do seu Galaxy Watch."
                    else -> "Em Configurações › Health Connect, permita gravar as medidas do relógio."
                },
                tint = palette.secondary, onClick = actions.samsung,
            )
            Rule(70.dp)
            Item(
                R.drawable.ic_upload, "Ler medidas de hoje",
                "Use uma captura ou cole o texto da composição corporal. Confira os valores antes de salvar.",
                tint = palette.tertiary, enabled = !state.busy, onClick = onReadToday,
            )
            if (!unavailable) {
                Rule(70.dp)
                Item(
                    R.drawable.ic_file_spreadsheet, "Importar CSV da Samsung",
                    "Em “Baixar dados pessoais”, procure o arquivo de peso.", onClick = chooseCsv,
                )
            }
        }
        if (access.directGranted) {
            Caption("Revogar o acesso mantém as cópias importadas. Apague os registros no diário se desejar removê-los.")
        } else if (unavailable) {
            Caption("No Samsung Health, vá a Configurações › Baixar dados pessoais e selecione o CSV de peso no Flamingo.")
        } else {
            Caption(
                "O Health Connect não fornece músculo esquelético. Use “Ler medidas de hoje” para completar o registro. " +
                    "Água e massa magra dependem do que o Samsung Health compartilha.",
            )
        }
    }
}

@Composable
private fun Synchronize(state: DiaryState, onRead: () -> Unit) {
    Action(
        if (state.task == Task.READ) "Consultando…" else "Sincronizar agora",
        icon = R.drawable.ic_refresh_cw, enabled = !state.busy, onClick = onRead,
    )
}

@Composable
private fun ConnectionStatus(access: Access) {
    val status = if (access.directGranted) "Leitura direta autorizada" else when (access.status) {
        HealthAvailability.AVAILABLE -> when {
            !access.connected -> "Sem acesso"
            access.granted.containsAll(healthFields) -> "Leitura autorizada"
            else -> "Acesso parcial · ${access.granted.size} de ${healthFields.size}"
        }
        HealthAvailability.UPDATE_REQUIRED -> "Instalação ou atualização necessária"
        HealthAvailability.UNAVAILABLE -> "Indisponível"
        null -> if (access.error == null) "Verificando acesso…" else "Falha na verificação"
    }
    val color = if (access.connected) palette.secondary else palette.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Badge(R.drawable.ic_watch, color, 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(if (access.directGranted) "Composição corporal" else "Health Connect", style = fonts.titleLarge)
            Text(status, style = fonts.labelMedium, color = color)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionSummary(granted: Set<Field>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        for (field in healthFields) {
            val allowed = field in granted
            val tint = if (allowed) palette.onSecondaryContainer else palette.onSurfaceVariant
            val fill = if (allowed) palette.secondaryContainer else palette.surfaceVariant
            Row(
                modifier = Modifier.background(fill, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .clearAndSetSemantics {
                        contentDescription = field.title + if (allowed) ", leitura autorizada" else ", sem acesso"
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Glyph(if (allowed) R.drawable.ic_check else R.drawable.ic_x, tint, 15.dp)
                Text(field.title, style = fonts.labelMedium, color = tint)
            }
        }
    }
}

@Composable
private fun AutomaticRead(state: DiaryState, onToggle: (Boolean) -> Unit) {
    val automatic = state.profile.automaticRead
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                value = automatic, enabled = !state.busy, role = Role.Switch, onValueChange = onToggle,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Sincronizar ao abrir", Modifier.weight(1f), style = fonts.titleMedium)
            Switch(checked = automatic, enabled = !state.busy, onCheckedChange = null)
        }
        Caption(
            when {
                !state.access.connected -> "Pausado até que o acesso seja restabelecido."
                automatic -> "Importa ao voltar ao app, sem leitura em segundo plano."
                else -> "Ao ativar, importa agora e ao voltar ao app, sem prévia nem leitura em segundo plano."
            },
        )
    }
}

@Composable
internal fun PreviewDialog(
    preview: ImportPreview,
    busy: Boolean,
    onAccept: () -> Unit,
    onCancel: () -> Unit,
) {
    val restore = preview.origin == Origin.BACKUP
    val report = preview.report
    val period = if (preview.first == preview.last) preview.first.numeric()
    else "${preview.first.numeric()} a ${preview.last.numeric()}"
    Dialog(onDismissRequest = { if (!busy) onCancel() }) {
        Panel(padding = 0.dp) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (restore) "Revisar restauração" else "Revisar importação",
                    style = fonts.headlineSmall, modifier = Modifier.semantics { heading() },
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(preview.readVia?.label ?: preview.origin.title, style = fonts.titleMedium, color = palette.primary)
                    Caption(period)
                }
                Rule()
                PreviewCount("Novos registros", report.inserted)
                PreviewCount("Atualizações", report.updated)
                PreviewCount("Sem alteração", report.unchanged)
                if (report.rejected > 0) PreviewCount("Incompatíveis", report.rejected)
                if (preview.skipped > 0) PreviewCount("Linhas ignoradas", preview.skipped)
                if (preview.duplicates > 0) PreviewCount("Linhas agrupadas", preview.duplicates)
                if (preview.invalidFields > 0) PreviewCount("Campos inválidos", preview.invalidFields)
                Rule()
                if (preview.hasChanges) {
                    Caption(
                        when (preview.origin) {
                            Origin.BACKUP -> "A cópia só preenche campos vazios."
                            Origin.SAMSUNG_CSV -> "Dados manuais e sincronizados serão preservados."
                            else -> "Os dados que você registrou à mão serão preservados."
                        } + if (report.inserted > 0) " Dias excluídos podem voltar." else "",
                    )
                    Action(
                        when {
                            busy -> "Salvando…"
                            restore -> "Restaurar"
                            else -> "Importar"
                        },
                        enabled = !busy, onClick = onAccept,
                    )
                } else {
                    Caption("Nenhuma alteração para aplicar.")
                }
                TextButton(onClick = onCancel, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (preview.hasChanges) "Cancelar" else "Fechar", style = fonts.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun PreviewCount(label: String, value: Int) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Caption(label, Modifier.weight(1f))
        Text(value.toString(), style = fonts.titleMedium)
    }
}
