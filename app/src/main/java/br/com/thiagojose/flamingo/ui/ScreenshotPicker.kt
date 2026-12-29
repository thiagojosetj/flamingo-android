package br.com.thiagojose.flamingo.ui

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.health.readCompositionImage
import br.com.thiagojose.flamingo.health.readImageBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val IMAGE_ERROR = "Não consegui ler a captura. Escolha uma imagem mais nítida ou cole o texto."

internal sealed interface CaptureRead {
    data object Loading : CaptureRead
    data class Result(val text: String) : CaptureRead
    data class Failure(val message: String) : CaptureRead
}

@Composable
internal fun ScreenshotPicker(
    report: (CaptureRead) -> Unit,
    sharedImage: Uri? = null,
    onSharedRead: () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf(false) }
    suspend fun read(uri: Uri) {
        if (reading) return
        reading = true
        report(CaptureRead.Loading)
        try {
            val text = withContext(Dispatchers.IO) {
                require(uri.scheme == ContentResolver.SCHEME_CONTENT)
                val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use(::readImageBytes)
                readCompositionImage(context, bytes)
            }
            report(if (text.isBlank()) CaptureRead.Failure(IMAGE_ERROR) else CaptureRead.Result(text))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Nunca propague o caminho, o conteúdo da leitura ou o erro do provedor.
            report(CaptureRead.Failure(IMAGE_ERROR))
        } catch (_: LinkageError) {
            report(CaptureRead.Failure("Leitura de imagem indisponível neste aparelho. Cole o texto das medidas."))
        } finally {
            reading = false
        }
    }
    LaunchedEffect(Unit) {
        if (sharedImage != null) {
            read(sharedImage)
            onSharedRead()
        }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { read(uri) }
    }
    Action(
        label = if (reading) "Lendo no aparelho…" else "Escolher captura de tela",
        modifier = Modifier.testTag("composition_pick"),
        icon = R.drawable.ic_upload,
        secondary = true,
        enabled = !reading,
    ) {
        try {
            picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            report(CaptureRead.Failure("Seletor de fotos indisponível. Cole o texto das medidas."))
        } catch (_: SecurityException) {
            report(CaptureRead.Failure("O Android não liberou o seletor de fotos. Cole o texto das medidas."))
        }
    }
    Caption("A foto selecionada é lida no celular e não fica salva no Flamingo.")
}
