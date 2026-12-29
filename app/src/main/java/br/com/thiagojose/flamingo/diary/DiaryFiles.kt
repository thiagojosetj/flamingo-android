package br.com.thiagojose.flamingo.diary

import android.content.ContentResolver
import android.net.Uri
import br.com.thiagojose.flamingo.core.DiaryCsv
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.health.SamsungCsv
import java.io.IOException

enum class FileKind { SAMSUNG, FLAMINGO }

internal class ImportBatch(
    val records: List<Measurement>,
    val origin: Origin,
    val skipped: Int = 0,
    val duplicates: Int = 0,
    val invalidFields: Int = 0,
)

/** Acesso pontual ao documento selecionado. O app não guarda a URI nem solicita acesso à pasta. */
internal class DiaryFiles(private val resolver: ContentResolver) {
    fun load(uri: Uri, kind: FileKind): ImportBatch {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        val stream = resolver.openInputStream(uri) ?: throw IOException()
        return stream.bufferedReader(Charsets.UTF_8).use { reader ->
            when (kind) {
                FileKind.SAMSUNG -> {
                    val result = SamsungCsv.parse(reader)
                    ImportBatch(
                        result.measurements, Origin.SAMSUNG_CSV, result.skipped,
                        result.duplicates, result.invalidFields,
                    )
                }
                FileKind.FLAMINGO -> ImportBatch(DiaryCsv.read(reader), Origin.BACKUP)
            }
        }
    }

    fun export(uri: Uri, records: List<Measurement>) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        require(records.isNotEmpty())
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException()
        stream.bufferedWriter(Charsets.UTF_8).use { DiaryCsv.write(records, it) }
    }
}
