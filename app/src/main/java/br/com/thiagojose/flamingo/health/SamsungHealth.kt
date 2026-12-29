package br.com.thiagojose.flamingo.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.reflect.KClass

enum class HealthAvailability { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

class HealthResult(val records: List<Measurement>, val fields: Set<Field>)

/** Foreground-only, read-only access. Always check grants at the time of the operation. */
class SamsungHealth(context: Context) {
    private val app = context.applicationContext
    private val types = mapOf<Field, KClass<out Record>>(
        Field.WEIGHT_KG to WeightRecord::class,
        Field.FAT_PERCENT to BodyFatRecord::class,
        Field.WATER_KG to BodyWaterMassRecord::class,
        Field.LEAN_KG to LeanBodyMassRecord::class,
    )
    private val permissionByField = types.mapValues { HealthPermission.getReadPermission(it.value) }
    val permissions: Set<String> = permissionByField.values.toSet()

    fun allowedFields(permissions: Set<String>): Set<Field> =
        permissionByField.filterValues { it in permissions }.keys

    fun availability(): HealthAvailability = when (HealthConnectClient.getSdkStatus(app)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.UPDATE_REQUIRED
        else -> HealthAvailability.UNAVAILABLE
    }

    suspend fun grantedPermissions(): Set<String> {
        if (availability() != HealthAvailability.AVAILABLE) return emptySet()
        val client = HealthConnectClient.getOrCreate(app)
        return client.permissionController.getGrantedPermissions().intersect(permissions)
    }

    suspend fun read(): HealthResult {
        check(availability() == HealthAvailability.AVAILABLE) { "Health Connect indisponível." }
        val client = HealthConnectClient.getOrCreate(app)
        val granted = client.permissionController.getGrantedPermissions()
        val allowed = allowedFields(granted)
        if (allowed.isEmpty()) throw SecurityException("Acesso ao Health Connect revogado.")
        val now = Instant.now()
        val range = TimeRangeFilter.between(now.minus(READ_WINDOW), now)
        val origins = setOf(DataOrigin(SAMSUNG_HEALTH_PACKAGE))
        val records = readHealthDays(allowed, now, ZoneId.systemDefault()) { field, token ->
            val request = ReadRecordsRequest(
                recordType = types.getValue(field),
                timeRangeFilter = range,
                dataOriginFilter = origins,
                pageToken = token,
            )
            val response = client.readRecords(request)
            HealthPage(response.records.mapNotNull { it.toHealthPoint() }, response.pageToken)
        }
        return HealthResult(records, allowed)
    }
}

private fun Record.toHealthPoint(): HealthPoint? {
    fun point(field: Field, value: Double, time: Instant, offset: ZoneOffset?) = HealthPoint(
        field, value, time, offset, metadata.dataOrigin.packageName, metadata.lastModifiedTime,
    )
    return when (this) {
        is WeightRecord -> point(Field.WEIGHT_KG, weight.inKilograms, time, zoneOffset)
        is BodyFatRecord -> point(Field.FAT_PERCENT, percentage.value, time, zoneOffset)
        is BodyWaterMassRecord -> point(Field.WATER_KG, mass.inKilograms, time, zoneOffset)
        is LeanBodyMassRecord -> point(Field.LEAN_KG, mass.inKilograms, time, zoneOffset)
        else -> null
    }
}
