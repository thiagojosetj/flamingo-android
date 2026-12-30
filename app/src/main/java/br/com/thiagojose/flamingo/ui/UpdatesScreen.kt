package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.updates.AutoStatus
import br.com.thiagojose.flamingo.updates.AutoUpdateState
import br.com.thiagojose.flamingo.updates.REPOSITORY
import br.com.thiagojose.flamingo.updates.Release
import br.com.thiagojose.flamingo.updates.UpdateError
import br.com.thiagojose.flamingo.updates.UpdateState
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun UpdatesScreen(
    state: UpdateState,
    onCheck: () -> Unit,
    onAutomatic: (Boolean) -> Unit,
    onDownload: (Release) -> Boolean,
    onObtainium: () -> Boolean,
    onBack: () -> Unit,
    autoUpdate: AutoUpdateState = AutoUpdateState(),
    onAutoUpdate: (Boolean) -> Unit = {},
    onAuthorizeInstall: () -> Unit = {},
) {
    val release = state.available
    val checkLabel = if (state.error == null) "Verificar agora" else "Tentar novamente"
    var missingObtainium by remember { mutableStateOf(false) }
    Page {
        PageTitle("Atualizações", onBack = onBack)
        Panel {
            UpdateStatus(state, release, autoUpdate.hasInstallationNotice)
            if (release != null) Download(release, state.installed.endsWith("-dev"), onDownload)
            Action(
                checkLabel,
                Modifier.testTag("updates_check"), R.drawable.ic_refresh_cw,
                secondary = release != null, enabled = !state.checking, onClick = onCheck,
            )
            Caption("A consulta usa a internet e mostra a última versão pública do GitHub. Nenhuma medida é enviada.")
        }
        if (autoUpdate.supported) {
            AutomaticInstallation(autoUpdate, checkLabel, onAutoUpdate, onAuthorizeInstall)
        }
        Panel {
            Row(
                Modifier.fillMaxWidth().testTag("updates_automatic")
                    .toggleable(state.automatic, role = Role.Switch, onValueChange = onAutomatic),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Verificar ao abrir", Modifier.weight(1f), style = fonts.titleMedium)
                Switch(checked = state.automatic, onCheckedChange = null)
            }
            Caption("Mostra um aviso em Hoje se houver uma nova versão. Ao ativar ou voltar ao app, o Flamingo consulta o GitHub no máximo uma vez a cada 24 horas.")
        }
        Panel(gap = 4.dp) {
            Caption("Se você já usa o Obtainium, pode acompanhar as versões do Flamingo por lá.")
            TextButton(
                onClick = { missingObtainium = !onObtainium() },
                modifier = Modifier.testTag("updates_obtainium"),
            ) { Text("Abrir no Obtainium") }
            if (missingObtainium) {
                Caption(
                    "Não foi possível abrir o Obtainium. Você pode verificar acima ou adicionar este endereço no aplicativo.",
                    Modifier.testTag("updates_obtainium_missing").semantics { liveRegion = LiveRegionMode.Polite },
                )
                SelectionContainer { Text(REPOSITORY, style = fonts.bodySmall, color = palette.primary) }
            }
        }
    }
}

// A consulta em primeiro plano e o instalador guardam resultados de momentos diferentes.
private val AutoUpdateState.hasInstallationNotice: Boolean
    get() = supported && enabled && when (status) {
        AutoStatus.IDLE, AutoStatus.CURRENT -> false
        AutoStatus.CHECKING, AutoStatus.INSTALLING, AutoStatus.NEEDS_CONFIRMATION,
        AutoStatus.FAILED, AutoStatus.INSTALL_FAILED -> true
    }

@Composable
private fun AutomaticInstallation(
    state: AutoUpdateState,
    checkLabel: String,
    onChange: (Boolean) -> Unit,
    onAuthorize: () -> Unit,
) {
    var confirm by remember(state.enabled) { mutableStateOf(false) }
    Panel {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("updates_auto_install")
                .toggleable(state.enabled, role = Role.Switch) { enable ->
                    if (enable) confirm = true else onChange(false)
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Atualizar automaticamente", Modifier.weight(1f), style = fonts.titleMedium)
            Switch(checked = state.enabled, onCheckedChange = null)
        }
        if (!state.enabled) {
            Caption("O Flamingo pode baixar e instalar novas versões oficiais em segundo plano, mesmo com o diário fechado.")
        } else {
            if (!state.authorized) {
                Caption("Para continuar, autorize o Flamingo em “Instalar apps desconhecidos” nas configurações do Android.")
                Action(
                    "Abrir configurações", Modifier.testTag("updates_authorize_install"),
                    R.drawable.ic_settings_2, secondary = true, onClick = onAuthorize,
                )
            }
            if (state.authorized || state.status == AutoStatus.NEEDS_CONFIRMATION ||
                state.status == AutoStatus.INSTALL_FAILED
            ) {
                val version = state.version?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
                val description = when (state.status) {
                    AutoStatus.IDLE -> "Aguardando o celular ficar ocioso em uma rede não tarifada."
                    AutoStatus.CHECKING -> "Verificando se há uma nova versão no GitHub…"
                    AutoStatus.CURRENT ->
                        "Verificação automática concluída. A próxima ocorre com o celular ocioso em uma rede não tarifada."
                    AutoStatus.INSTALLING -> "Instalando a atualização$version…"
                    AutoStatus.NEEDS_CONFIRMATION ->
                        "O Android pediu confirmação. Toque em “$checkLabel” e depois em “Baixar APK” para atualizar manualmente."
                    AutoStatus.INSTALL_FAILED ->
                        "Instalação interrompida ou recusada. Confira os avisos do Android e tente atualizar manualmente se o aparelho permitir."
                    AutoStatus.FAILED -> "Não foi possível concluir a atualização. Você pode tentar manualmente."
                }
                Caption(
                    description,
                    Modifier.testTag("updates_auto_status").semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
    if (confirm) {
        Confirm(
            title = "Ativar atualizações automáticas?",
            text = "O Flamingo poderá baixar e instalar novas versões sem perguntar a cada vez. Ele usará apenas o APK do repositório oficial no GitHub e verificará a assinatura. Nenhum dado do diário será enviado.\n\n" +
                "A tentativa ocorre a cada 6 horas, aproximadamente, com o celular ocioso em uma rede não tarifada. O Android pode adiar ou pedir sua confirmação.\n\n" +
                "Para instalar, o Flamingo precisa da permissão “Instalar apps desconhecidos”. Você pode desligar esta opção a qualquer momento.",
            action = "Ativar",
            dismiss = { confirm = false },
        ) {
            confirm = false
            onChange(true)
        }
    }
}

@Composable
private fun UpdateStatus(state: UpdateState, release: Release?, hasInstallationNotice: Boolean) {
    val upToDate = state.latest != null && release == null && !hasInstallationNotice
    val title = when {
        state.checking -> "Consultando o GitHub…"
        state.error != null -> "Consulta indisponível"
        release != null -> "Versão ${release.version} disponível"
        upToDate -> "Seu app está atualizado"
        else -> "Flamingo para Android"
    }
    val icon = when {
        state.error != null -> R.drawable.ic_info
        release != null -> R.drawable.ic_download
        upToDate -> R.drawable.ic_check
        else -> R.drawable.ic_refresh_cw
    }
    Row(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Badge(icon, if (state.error != null) palette.error else palette.secondary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = fonts.titleLarge)
            Caption("Versão instalada · ${state.installed}")
        }
    }
    if (state.checking) LinearProgressIndicator(Modifier.fillMaxWidth())
    state.error?.let { error ->
        val reason = when (error) {
            UpdateError.NETWORK -> "Não foi possível conectar. Confira a internet e tente de novo. O diário continua disponível."
            UpdateError.UNAVAILABLE -> "O GitHub não pôde responder agora. Tente novamente em alguns minutos."
            UpdateError.INVALID -> "Não foi possível confirmar a versão ou identificar o APK oficial. Tente mais tarde."
        }
        Text(reason, Modifier.testTag("updates_error"), style = fonts.bodyMedium, color = palette.error)
    }
    if (state.latest != null && state.lastAttempt != null) {
        val time = Instant.ofEpochMilli(state.lastAttempt).atZone(ZoneId.systemDefault())
        Text(
            "Última consulta em ${time.toLocalDate().numeric()} às ${time.toLocalTime().clock()}",
            style = fonts.bodySmall, color = palette.onSurfaceVariant,
        )
    }
}

@Composable
private fun Download(release: Release, development: Boolean, onDownload: (Release) -> Boolean) {
    var failed by remember(release) { mutableStateOf(false) }
    var showDigest by remember(release) { mutableStateOf(false) }
    Rule()
    val size = String.format(brazil, "%.1f MB", release.bytes / 1_000_000.0)
    Text("${release.fileName}  ·  $size", style = fonts.titleMedium)
    Caption("GitHub · thiagojosetj/flamingo-android")
    if (development) {
        Caption("O APK público instala o Flamingo separadamente desta versão de desenvolvimento.")
    } else {
        Caption("Abra o arquivo baixado e escolha Atualizar no Android. Mantenha o app instalado para preservar seu diário.")
    }
    Action("Baixar APK", Modifier.testTag("updates_download"), R.drawable.ic_download) {
        failed = !onDownload(release)
    }
    if (failed) {
        Caption("O Android não conseguiu abrir o link. Copie o endereço e abra no navegador.")
        SelectionContainer { Text(release.downloadUrl, style = fonts.bodySmall, color = palette.primary) }
    }
    release.sha256?.let { digest ->
        TextButton(onClick = { showDigest = !showDigest }) {
            Text(if (showDigest) "Ocultar SHA-256" else "Ver SHA-256 do APK")
        }
        if (showDigest) SelectionContainer { Text(digest, style = fonts.bodySmall) }
    }
}
