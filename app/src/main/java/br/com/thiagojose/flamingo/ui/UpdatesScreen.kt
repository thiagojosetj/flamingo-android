package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
) {
    val release = state.available
    var missingObtainium by remember { mutableStateOf(false) }
    Page {
        PageTitle("Atualizações", onBack = onBack)
        Panel {
            UpdateStatus(state, release)
            if (release != null) Download(release, state.installed.endsWith("-dev"), onDownload)
            Action(
                if (state.error == null) "Verificar agora" else "Tentar novamente",
                Modifier.testTag("updates_check"), R.drawable.ic_refresh_cw,
                secondary = release != null, enabled = !state.checking, onClick = onCheck,
            )
            Caption("A consulta usa a internet e mostra a última versão pública do GitHub. Nenhuma medida é enviada.")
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
            Caption("Ao ativar esta opção ou voltar ao app, o Flamingo consulta o GitHub no máximo uma vez a cada 24 horas. Se houver novidade, você verá um aviso em Hoje.")
        }
        Panel(gap = 8.dp) {
            Text("Em segundo plano", style = fonts.titleMedium)
            Caption("Se você usa o Obtainium, adicione o Flamingo para acompanhar versões mesmo com o diário fechado. O Android pode pedir confirmação para instalar.")
            Action(
                "Abrir no Obtainium", Modifier.testTag("updates_obtainium"), secondary = true,
            ) { missingObtainium = !onObtainium() }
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

@Composable
private fun UpdateStatus(state: UpdateState, release: Release?) {
    val title = when {
        state.checking -> "Consultando o GitHub…"
        state.error != null -> "Consulta indisponível"
        release != null -> "Versão ${release.version} disponível"
        state.latest != null -> "Seu app está atualizado"
        else -> "Flamingo para Android"
    }
    val icon = when {
        state.error != null -> R.drawable.ic_info
        release != null -> R.drawable.ic_download
        state.latest != null -> R.drawable.ic_check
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
