package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.bmi
import br.com.thiagojose.flamingo.core.number
import br.com.thiagojose.flamingo.diary.Appearance
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.diary.DiaryViewModel
import br.com.thiagojose.flamingo.diary.FileKind
import br.com.thiagojose.flamingo.diary.Profile
import br.com.thiagojose.flamingo.diary.editText
import br.com.thiagojose.flamingo.updates.UpdateState

@Composable
internal fun Settings(
    state: DiaryState,
    model: DiaryViewModel,
    open: (Route) -> Unit,
    updates: UpdateState,
    profile: () -> Unit,
) {
    val prefs = state.profile
    val active = state.reminders.count { it.enabled }
    val text = listOfNotNull(
        prefs.heightCm?.let { "${it.editText()} cm" },
        prefs.targetKg?.let { "Meta de ${it.simple()} kg" },
    ).joinToString("  ·  ").ifEmpty { "Informe sua altura para ver o IMC" }
    Page {
        PageTitle("Ajustes")
        Panel(padding = 0.dp, gap = 0.dp) {
            Item(R.drawable.ic_ruler, "Altura e meta", text, onClick = profile)
            Rule(70.dp)
            Item(
                R.drawable.ic_bell, "Lembretes",
                when {
                    active == 0 -> "Pesagem e alimentação"
                    !state.canNotify -> "Notificações bloqueadas no Android"
                    else -> "$active de 4 horários ligados"
                },
                palette.secondary,
            ) { open(Route.REMINDERS) }
            Rule(70.dp)
            Item(
                R.drawable.ic_watch, "Samsung Health",
                when {
                    !state.access.connected -> "Configurar a integração"
                    prefs.automaticRead -> "Sincronizar ao abrir"
                    state.access.directGranted -> "Leitura direta autorizada"
                    else -> "Conectado pelo Health Connect"
                },
                palette.tertiary,
            ) { open(Route.HEALTH) }
        }
        Section("Aparência")
        Choices(Appearance.entries.map { it.label }, prefs.appearance.ordinal) {
            model.appearance(Appearance.entries[it])
        }
        Section("Dados e aplicativo")
        Panel(padding = 0.dp, gap = 0.dp) {
            Item(R.drawable.ic_file_spreadsheet, "Cópias e privacidade", "Exportar, restaurar ou apagar", palette.secondary) {
                open(Route.DATA)
            }
            Rule(70.dp)
            Item(
                R.drawable.ic_download, "Atualizações",
                updates.available?.let { "Flamingo ${it.version} disponível" }
                    ?: if (updates.automatic) "Verificar ao abrir" else "Consultar versões no GitHub",
            ) { open(Route.UPDATES) }
            Rule(70.dp)
            Item(R.drawable.ic_info, "Sobre o Flamingo", "Versão, métricas e créditos", palette.tertiary) {
                open(Route.ABOUT)
            }
        }
        Caption("Seu diário funciona sem internet. As atualizações pelo GitHub são opcionais.")
    }
}

@Composable
internal fun ProfileDialog(
    profile: Profile,
    save: (Double?, Double?) -> Unit,
    close: () -> Unit,
) {
    var height by rememberSaveable { mutableStateOf(profile.heightCm?.editText().orEmpty()) }
    var target by rememberSaveable { mutableStateOf(profile.targetKg?.editText().orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val cm = Field.HEIGHT_CM.parse(height)
    val kg = Field.WEIGHT_KG.parse(target)
    val invalidHeight = height.isNotBlank() && cm == null
    val invalidTarget = target.isNotBlank() && kg == null
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Altura e meta", style = fonts.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Caption("Os dois campos são opcionais. Deixe em branco para remover.")
                DecimalField(
                    height, "Altura", "cm", Modifier.testTag("profile_height"),
                    if (submitted && invalidHeight) Field.HEIGHT_CM.hint else null,
                ) { height = it }
                DecimalField(
                    target, "Meta de peso", "kg", Modifier.testTag("profile_target"),
                    if (submitted && invalidTarget) Field.WEIGHT_KG.hint else null,
                ) { target = it }
                Caption("Use sua altura em centímetros. A meta serve como referência pessoal.")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    submitted = true
                    if (!invalidHeight && !invalidTarget) {
                        save(cm, kg)
                        close()
                    }
                },
                modifier = Modifier.testTag("profile_save"),
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } },
    )
}

@Composable
internal fun BmiDialog(state: DiaryState, close: () -> Unit, profile: () -> Unit) {
    val weight = state.entries.firstOrNull { it.measurement.date <= state.today && it.measurement.weightKg != null }
        ?.measurement?.weightKg
    val height = state.profile.heightCm
    val index = bmi(weight, height)
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Índice de massa corporal", style = fonts.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (index != null && weight != null && height != null) {
                    Text("${number(index)} kg/m²", style = fonts.headlineMedium, color = palette.primary)
                    Text("${weight.simple()} kg e ${height.editText()} cm", style = fonts.titleMedium)
                }
                Caption("O IMC divide o peso em quilos pela altura em metros ao quadrado.")
                Caption("O índice não distingue gordura de músculo. Idade, fase da vida e gestação influenciam a interpretação.")
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Entendi") } },
        dismissButton = { TextButton(onClick = profile) { Text("Alterar altura") } },
    )
}

@Composable
internal fun DataScreen(
    state: DiaryState,
    model: DiaryViewModel,
    actions: PlatformActions,
    clearUpdates: () -> Unit,
    back: () -> Unit,
) {
    var exporting by rememberSaveable { mutableStateOf(false) }
    var erasing by rememberSaveable { mutableStateOf(false) }
    Page {
        PageTitle("Cópias e privacidade", onBack = back)
        Panel {
            Badge(R.drawable.ic_shield_check, palette.secondary)
            Text("Seu diário fica neste aparelho", style = fonts.titleLarge)
            Caption("Sem conta, anúncios ou envio de medidas pelo Flamingo. Se desinstalar o app sem uma cópia, você perde o histórico local.")
            if (state.entries.isEmpty()) Caption("Adicione uma medição para liberar a exportação.")
            Action(
                "Exportar medidas", Modifier.testTag("export_csv"), icon = R.drawable.ic_download,
                enabled = !state.busy && state.entries.isNotEmpty(),
            ) { exporting = true }
            Action(
                "Restaurar cópia do Flamingo", Modifier.testTag("restore_csv"), icon = R.drawable.ic_upload,
                enabled = !state.busy, secondary = true,
            ) { actions.choose(FileKind.FLAMINGO) }
            Caption("A restauração preenche apenas dados ausentes. Você confere as mudanças antes de confirmar.")
        }
        Panel {
            Text("Permissões de saúde", style = fonts.titleMedium)
            Caption("Para revogar o acesso, selecione Flamingo nas permissões do Health Connect. As cópias já importadas ficam no diário.")
            TextButton(onClick = actions.healthSettings) { Text("Abrir Health Connect") }
        }
        TextButton(
            onClick = { erasing = true }, enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("erase_all"),
        ) {
            Glyph(R.drawable.ic_trash_2, palette.error, 18.dp)
            Text("Apagar todos os dados locais", Modifier.padding(start = 8.dp), color = palette.error)
        }
    }
    if (exporting) Confirm(
        "Guardar uma cópia?",
        "O CSV contém datas e medidas em texto simples. Escolha um destino privado. Se escolher uma pasta na nuvem, o serviço poderá receber o arquivo.",
        "Escolher destino", { exporting = false }, enabled = !state.busy && state.entries.isNotEmpty(),
    ) {
        exporting = false
        actions.export()
    }
    if (erasing) Confirm(
        "Apagar o diário?",
        "Isso apaga todas as medidas, altura, meta e preferências do Flamingo. Também desliga os lembretes, a sincronização e as atualizações automáticas. Os arquivos exportados, as permissões do Android e o Samsung Health não serão alterados. Esta ação é permanente.",
        "Apagar tudo", { erasing = false }, danger = true, enabled = !state.busy,
    ) {
        erasing = false
        clearUpdates()
        model.eraseAll()
    }
}

@Composable
internal fun About(back: () -> Unit) {
    val context = LocalContext.current
    var license by remember { mutableStateOf<Int?>(null) }
    val version = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    Page {
        PageTitle("Sobre", onBack = back)
        Brand()
        Caption("Versão $version  ·  Diário corporal para Android")
        Panel {
            Text("Como ler as medidas", style = fonts.titleLarge)
            Caption("O histórico reúne as medidas do dia, mesmo quando feitas em horários diferentes. As médias usam apenas os dias com pesagem. A variação no período compara o último peso ao primeiro.")
            Caption("O IMC usa a altura atual e o peso mais recente. Os percentuais de músculo, água e massa magra usam o peso da mesma data. Para água corporal em litros, usamos cerca de 1 kg por litro.")
            Caption("Os valores servem para acompanhamento pessoal. Medidas do relógio são estimativas e não substituem uma avaliação profissional.")
        }
        Section("Créditos")
        Panel(padding = 0.dp, gap = 0.dp) {
            Item(R.drawable.ic_info, "Plus Jakarta Sans", "SIL Open Font License 1.1") {
                license = R.raw.plus_jakarta_sans_license
            }
            Rule(70.dp)
            Item(R.drawable.ic_info, "Ícones Lucide", "Licenças ISC e MIT", palette.tertiary) {
                license = R.raw.lucide_license
            }
            Rule(70.dp)
            Item(R.drawable.ic_info, "Leitura de imagens", "Tesseract, modelo de português e bibliotecas", palette.secondary) {
                license = R.raw.ocr_licenses
            }
        }
    }
    license?.let { resource ->
        val resources = LocalResources.current
        val text = remember(resource, resources) {
            resources.openRawResource(resource).bufferedReader().use { it.readText() }
        }
        AlertDialog(
            onDismissRequest = { license = null },
            title = { Text(if (resource == R.raw.ocr_licenses) "Licenças de OCR" else "Licença") },
            text = { Text(text, Modifier.verticalScroll(rememberScrollState()), style = fonts.bodySmall) },
            confirmButton = { TextButton(onClick = { license = null }) { Text("Fechar") } },
        )
    }
}
