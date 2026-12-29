package br.com.thiagojose.flamingo.ui

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.health.readCompositionImage
import br.com.thiagojose.flamingo.health.readImageBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ScreenshotPicker(
    session: ReaderSession,
    sharedImage: Uri? = null,
    onSharedRead: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext
    fun read(uri: Uri) = session.read {
        withContext(Dispatchers.IO) {
            require(uri.scheme == ContentResolver.SCHEME_CONTENT)
            val bytes = requireNotNull(app.contentResolver.openInputStream(uri)).use(::readImageBytes)
            readCompositionImage(app, bytes)
        }
    }
    LaunchedEffect(Unit) {
        if (sharedImage != null) {
            read(sharedImage)
            onSharedRead()
        }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) read(uri)
    }
    Action(
        label = if (session.reading) "Lendo no aparelho…" else "Escolher captura de tela",
        modifier = Modifier.testTag("composition_pick"),
        icon = R.drawable.ic_upload,
        secondary = true,
        enabled = !session.reading,
    ) {
        try {
            picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            session.report(CaptureRead.Failure("Seletor de fotos indisponível. Cole o texto das medidas."))
        } catch (_: SecurityException) {
            session.report(CaptureRead.Failure("O Android não liberou o seletor de fotos. Cole o texto das medidas."))
        }
    }
    Caption("A foto selecionada é lida no celular e não fica salva no Flamingo.")
}
