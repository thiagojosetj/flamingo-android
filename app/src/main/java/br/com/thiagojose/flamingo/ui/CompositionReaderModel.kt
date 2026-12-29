package br.com.thiagojose.flamingo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.thiagojose.flamingo.core.Field
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private const val IMAGE_ERROR = "Não consegui ler a captura. Escolha uma imagem mais nítida ou cole o texto."

internal sealed interface CaptureRead {
    data object Loading : CaptureRead
    class Result(val text: String) : CaptureRead
    class Failure(val message: String) : CaptureRead
}

/** Only the current reader survives activity recreation. No text or image is placed in a saved-state bundle. */
internal class CompositionReaderModel : ViewModel() {
    private var current: ReaderSession? = null

    fun open(initialText: String): ReaderSession =
        current ?: ReaderSession(initialText, viewModelScope).also { current = it }

    fun close() {
        current?.discard()
        current = null
    }

    override fun onCleared() = close()
}

internal class ReaderSession(initialText: String, private val scope: CoroutineScope) {
    var text by mutableStateOf(initialText)
        private set
    var reading by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)
    var edits by mutableStateOf(emptyMap<Field, String>())
    var refillCleared by mutableStateOf(false)
    private var job: Job? = null

    fun replaceText(value: String) {
        problem = null
        if (value == text) return
        text = value
        edits = emptyMap()
        refillCleared = false
    }

    fun report(event: CaptureRead) {
        reading = event is CaptureRead.Loading
        when (event) {
            CaptureRead.Loading -> problem = null
            is CaptureRead.Failure -> problem = event.message
            is CaptureRead.Result -> replaceText(event.text)
        }
    }

    fun read(load: suspend () -> String) {
        if (reading) return
        report(CaptureRead.Loading)
        job = scope.launch {
            val result = try {
                val source = load()
                if (source.isBlank()) CaptureRead.Failure(IMAGE_ERROR) else CaptureRead.Result(source)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Provider exceptions can include a private URI or the content of a measurement.
                CaptureRead.Failure(IMAGE_ERROR)
            } catch (_: LinkageError) {
                CaptureRead.Failure("Leitura de imagem indisponível neste aparelho. Cole o texto das medidas.")
            }
            ensureActive()
            report(result)
        }
    }

    fun discard() {
        job?.cancel()
        job = null
        reading = false
        replaceText("")
        edits = emptyMap()
        refillCleared = false
    }
}
