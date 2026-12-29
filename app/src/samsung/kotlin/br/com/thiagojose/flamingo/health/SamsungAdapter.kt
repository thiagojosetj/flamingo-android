package br.com.thiagojose.flamingo.health

import android.content.Context
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.DataType.BodyCompositionType
import com.samsung.android.sdk.health.data.request.DataTypes
import com.samsung.android.sdk.health.data.request.InstantTimeFilter
import com.samsung.android.sdk.health.data.request.ReadSourceFilter
import java.time.Instant
import java.time.ZoneId

internal const val HAS_SAMSUNG_SDK = true

/** Compilado somente na variante local com o AAR licenciado. */
internal fun samsungAdapter(context: Context): SamsungDirect? {
    val app = context.applicationContext
    // A ausência do Samsung Health nunca deve impedir a abertura do diário.
    val store by lazy { HealthDataService.getStore(app) }
    val access by lazy { setOf(Permission.of(DataTypes.BODY_COMPOSITION, AccessType.READ)) }
    return SamsungDirect(
        granted = { store.getGrantedPermissions(access).containsAll(access) },
        request = { activity -> store.requestPermissions(access, activity).containsAll(access) },
        read = {
            val now = Instant.now()
            val period = InstantTimeFilter.of(now.minus(READ_WINDOW), now)
            readSamsungDays(now, ZoneId.systemDefault()) { token ->
                val request = DataTypes.BODY_COMPOSITION.readDataRequestBuilder
                    .setInstantTimeFilter(period)
                    .setSourceFilter(ReadSourceFilter.fromPlatform())
                    .setPageSize(200)
                    .setPageToken(token)
                    .build()
                val response = store.readData(request)
                val points = response.dataList.map { point ->
                    SamsungComposition(
                        time = point.startTime,
                        offset = point.zoneOffset,
                        source = point.dataSource?.appId,
                        weightKg = point.getValue(BodyCompositionType.WEIGHT),
                        fatPercent = point.getValue(BodyCompositionType.BODY_FAT),
                        fatKg = point.getValue(BodyCompositionType.BODY_FAT_MASS),
                        skeletalKg = point.getValue(BodyCompositionType.SKELETAL_MUSCLE_MASS),
                        skeletalPercent = point.getValue(BodyCompositionType.SKELETAL_MUSCLE),
                        totalWaterLitres = point.getValue(BodyCompositionType.TOTAL_BODY_WATER),
                        leanKg = point.getValue(BodyCompositionType.FAT_FREE_MASS),
                        updatedAt = point.updateTime,
                    )
                }
                SamsungPage(points, response.pageToken)
            }
        },
    )
}
