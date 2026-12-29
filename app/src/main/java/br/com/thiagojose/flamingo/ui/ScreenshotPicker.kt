package br.com.thiagojose.flamingo.ui

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.health.readCompositionImage
import br.com.thiagojose.flamingo.health.readImageBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val IMAGE_ERROR = "Não consegui ler a captura. Escolha uma imagem mais nítida ou cole o texto."

@Composable
internal fun ScreenshotPicker(onText: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri == null || reading) return@rememberLauncherForActivityResult
        onText("")
        reading = true
        message = null
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
                    val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use(::readImageBytes)
                    readCompositionImage(context, bytes)
                }
                if (text.isBlank()) message = IMAGE_ERROR else onText(text)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Nunca propague o caminho, o conteúdo da leitura ou o erro do provedor.
                message = IMAGE_ERROR
            } catch (_: LinkageError) {
                message = "Leitura de imagem indisponível neste aparelho. Cole o texto das medidas."
            } finally {
                reading = false
            }
        }
    }
    Action(
        label = if (reading) "Lendo no aparelho…" else "Escolher captura de tela",
        modifier = Modifier.testTag("composition_pick"),
        icon = R.drawable.ic_upload,
        secondary = true,
        enabled = !reading,
    ) {
        message = null
        try {
            picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            message = "Seletor de fotos indisponível. Cole o texto das medidas."
        } catch (_: SecurityException) {
            message = "O Android não liberou o seletor de fotos. Cole o texto das medidas."
        }
    }
    val notice = message
    if (notice == null) {
        Caption("A foto selecionada é lida no celular e não fica salva no Flamingo.")
    } else {
        Text(
            notice, color = palette.error, style = fonts.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
