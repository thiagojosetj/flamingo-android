package br.com.thiagojose.flamingo.health

import android.app.Activity
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** A ausência do adaptador é distinta de um SDK instalado sem consentimento. */
enum class DirectAccess { REQUESTABLE, GRANTED, UNAVAILABLE }

enum class SamsungRoute { DIRECT, HEALTH_CONNECT }

internal class SamsungDirect(
    val granted: suspend () -> Boolean,
    val read: suspend () -> List<Measurement>,
    val request: suspend (Activity) -> Boolean,
)

internal class SamsungReading(
    val records: List<Measurement>,
    val direct: DirectAccess?,
    val connectFields: Set<Field>?,
) {
    val route get() = if (connectFields == null) SamsungRoute.DIRECT else SamsungRoute.HEALTH_CONNECT
}

private suspend fun <T> attempt(timeoutMillis: Long, action: suspend () -> T): T? = try {
    withTimeoutOrNull(timeoutMillis) { action() }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    // Inclui autorização, incompatibilidade da plataforma e falhas do provedor.
    // A mensagem do SDK pode conter informações privadas.
    null
}

internal suspend fun SamsungDirect?.directAccess(): DirectAccess? {
    if (this == null) return null
    return when (attempt(4_000, granted)) {
        true -> DirectAccess.GRANTED
        false -> DirectAccess.REQUESTABLE
        null -> DirectAccess.UNAVAILABLE
    }
}

/** Uma única fonte por consulta. Revalide o consentimento após a última página. */
internal suspend fun readSamsungSource(
    sdk: SamsungDirect?,
    connect: suspend () -> HealthResult,
): SamsungReading {
    var access = sdk.directAccess()
    if (sdk != null && access == DirectAccess.GRANTED) {
        val rows = attempt(12_000, sdk.read)
        access = if (rows == null) DirectAccess.UNAVAILABLE else sdk.directAccess()
        if (rows != null && access == DirectAccess.GRANTED) {
            return SamsungReading(rows, access, null)
        }
    }
    val result = connect()
    return SamsungReading(result.records, access, result.fields)
}
