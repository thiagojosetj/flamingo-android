package br.com.thiagojose.flamingo.diary

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.data.Entry
import br.com.thiagojose.flamingo.data.ImportReport
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.health.DirectAccess
import br.com.thiagojose.flamingo.health.HealthAvailability
import br.com.thiagojose.flamingo.health.SamsungReading
import br.com.thiagojose.flamingo.health.SamsungRoute
import br.com.thiagojose.flamingo.reminders.Reminder
import br.com.thiagojose.flamingo.reminders.ReminderKind
import java.time.LocalDate

enum class Task { OPEN, SAVE, DELETE, READ, FILE, EXPORT, APPLY, ERASE }

internal enum class CaptureAction { WAIT, OPEN, REJECT }

internal fun DiaryState.captureAction() = when {
    loadFailed || editor != null || preview != null || (busy && task != Task.OPEN) -> CaptureAction.REJECT
    !ready || !profile.started || task == Task.OPEN -> CaptureAction.WAIT
    else -> CaptureAction.OPEN
}

internal fun SamsungRoute.importOrigin(automatic: Boolean): Origin = when (this) {
    SamsungRoute.DIRECT -> if (automatic) Origin.SAMSUNG_DIRECT_AUTO else Origin.SAMSUNG_DIRECT
    SamsungRoute.HEALTH_CONNECT -> if (automatic) Origin.SAMSUNG_AUTO else Origin.SAMSUNG
}

data class Access(
    val status: HealthAvailability? = null,
    val granted: Set<Field> = emptySet(),
    val error: String? = null,
    val direct: DirectAccess? = null,
) {
    val connectGranted get() = status == HealthAvailability.AVAILABLE && granted.isNotEmpty()
    val directGranted get() = direct == DirectAccess.GRANTED
    val connected get() = directGranted || connectGranted

    internal fun afterRead(reading: SamsungReading): Access =
        if (reading.connectFields == null) copy(direct = reading.direct, error = null)
        else Access(HealthAvailability.AVAILABLE, reading.connectFields, direct = reading.direct)
}

data class ImportPreview(
    val origin: Origin,
    val report: ImportReport,
    val first: LocalDate,
    val last: LocalDate,
    val skipped: Int,
    val duplicates: Int,
    val invalidFields: Int,
    val readVia: SamsungRoute? = null,
) {
    val hasChanges get() = report.inserted + report.updated > 0
    override fun toString() = "ImportPreview(…)"
}

data class DiaryState(
    val ready: Boolean = false,
    val loadFailed: Boolean = false,
    val task: Task? = null,
    val today: LocalDate = LocalDate.now(),
    val profile: Profile = Profile(),
    val entries: List<Entry> = emptyList(),
    val editor: MeasurementDraft? = null,
    val preview: ImportPreview? = null,
    val access: Access = Access(),
    val lastReadVia: SamsungRoute? = null,
    val reminders: List<Reminder> = emptyList(),
    val canNotify: Boolean = false,
    val blockedChannels: Set<ReminderKind> = emptySet(),
) {
    val busy get() = task != null
    val hasWeightToday get() = entries.any { it.measurement.date == today && it.measurement.weightKg != null }

    override fun toString() = "DiaryState(…)"
}
