package br.com.thiagojose.flamingo.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.diary.MeasurementDraft
import br.com.thiagojose.flamingo.health.MAX_COMPOSITION_TEXT
import br.com.thiagojose.flamingo.health.readCompositionText

/** The source text stays in this dialog. Applying only fills the open draft. */
@Composable
internal fun CompositionReader(
    draft: MeasurementDraft,
    onApply: (Map<Field, String>) -> Unit,
    onDismiss: () -> Unit,
    initialText: String = "",
    sourcePicker: @Composable ((ReaderSession) -> Unit)? = null,
) {
    val context = LocalContext.current
    val model = viewModel<CompositionReaderModel>()
    val session = remember(model) { model.open(initialText) }
    val text = session.text
    val reading = session.reading
    val problem = session.problem
    val read = remember(text) { readCompositionText(text) }
    val edits = session.edits
    val refillCleared = session.refillCleared
    val paused = reading || problem != null
    val preview = remember(draft, read, edits, paused, refillCleared) {
        CompositionPreview(draft, read, edits, paused, refillCleared)
    }
    val tooLong = text.length > MAX_COMPOSITION_TEXT
    fun dismiss() {
        model.close()
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = ::dismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Conferir medidas", style = fonts.headlineSmall)
                Caption("Dia do registro · ${draft.date.numeric()}")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Caption("Use uma única medição do Samsung Health. Confira o dia e as unidades.")
                sourcePicker?.invoke(session)
                OutlinedTextField(
                    enabled = !reading,
                    value = if (tooLong) "" else text,
                    onValueChange = session::replaceText,
                    modifier = Modifier.fillMaxWidth().testTag("composition_text"),
                    label = { Text("Texto das medidas") },
                    placeholder = { Text("Água corporal 41,2 kg") },
                    minLines = 2,
                    maxLines = 4,
                    textStyle = fonts.bodyMedium,
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = {
                        TextButton(enabled = !reading, onClick = {
                            val pasted = pastedText(context)
                            if (pasted.isNullOrBlank()) {
                                session.problem = "Não foi possível colar. Copie o texto de uma medição e tente novamente."
                            } else session.replaceText(pasted)
                        }) { Text("Colar") }
                    },
                )
                val notice = problem
                when {
                    reading -> Unit // No editable suggestions until the selected photo has been read.
                    notice != null -> {
                        Text(
                            notice, color = palette.error, style = fonts.bodyMedium,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        if (text.isNotBlank() && !tooLong) {
                            TextButton(onClick = { session.problem = null }) { Text("Retomar leitura anterior") }
                        }
                    }
                    tooLong -> Caption("O texto é muito longo. Selecione apenas uma medição.")
                    text.isBlank() -> Caption("Inclua o nome, o valor e a unidade de cada medida.")
                    !preview.matchesDay -> Text(
                        "O texto contém outra data. Confira a seleção ou abra o dia correto no registro.",
                        style = fonts.bodyMedium, color = palette.error,
                    )
                    read.ambiguous.isNotEmpty() -> {
                        val names = read.ambiguous.joinToString { it.title }
                        Text(
                            "Há mais de um valor para $names. Deixe uma única medição no texto.",
                            style = fonts.bodyMedium, color = palette.error,
                        )
                    }
                    read.values.isEmpty() -> Caption("Nenhuma medida reconhecida. Confira se há um nome e a unidade kg, % ou L.")
                    else -> {
                        val kept = preview.preserved - preview.cleared
                        if (kept.isNotEmpty()) {
                            val names = kept.joinToString { it.title }
                            Caption("Mantido como está no registro · $names")
                        }
                        if (preview.cleared.isNotEmpty()) {
                            Caption("Você apagou do rascunho · " + preview.cleared.joinToString { it.title })
                            TextButton(onClick = { session.refillCleared = !refillCleared }) {
                                Text(if (refillCleared) "Manter em branco" else "Incluir na prévia")
                            }
                        }
                        if (preview.suggestions.isNotEmpty()) {
                            Caption("Corrija os valores ou apague os que quiser ignorar.")
                        }
                        if (edits.isNotEmpty()) {
                            Caption("Se alterar o texto de origem, a prévia será refeita sem essas correções.")
                        }
                        if (read.waterInLitres && Field.WATER_KG in preview.suggestions) {
                            Caption("Para água corporal, 1 L equivale a aproximadamente 1 kg.")
                        }
                        for ((field, value) in preview.suggestions) {
                            DecimalField(
                                value, field.title, if (field == Field.FAT_PERCENT) "%" else "kg",
                                modifier = Modifier.testTag("review_${field.name}"),
                                error = preview.errors[field],
                            ) { session.edits = edits + (field to it) }
                        }
                        if (preview.errors.keys.any { it !in preview.suggestions }) {
                            Text("Corrija os campos inválidos no registro.", color = palette.error, style = fonts.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = preview.accepted.isNotEmpty(),
                modifier = Modifier.testTag("composition_apply"),
                onClick = {
                    model.close()
                    onApply(preview.accepted)
                },
            ) { Text("Preencher") }
        },
        dismissButton = { TextButton(onClick = ::dismiss) { Text("Cancelar") } },
    )
}

// Called exclusively from the paste action. Do not resolve URIs or read other items.
private fun pastedText(context: Context): String? = try {
    context.getSystemService(ClipboardManager::class.java)?.primaryClip
        ?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.text?.toString()
} catch (_: SecurityException) {
    null
}
