package br.com.thiagojose.flamingo.diary

import br.com.thiagojose.flamingo.data.ImportReport
import br.com.thiagojose.flamingo.data.Origin
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureRequestTest {
    private val idle = DiaryState(ready = true, profile = Profile(started = true))

    @Test fun waitsForTheStoreAndFirstRunWithoutSkippingOnboarding() {
        assertEquals(CaptureAction.WAIT, DiaryState().captureAction())
        assertEquals(CaptureAction.WAIT, idle.copy(ready = false, task = Task.OPEN).captureAction())
        assertEquals(CaptureAction.WAIT, DiaryState(ready = true).captureAction())
        assertEquals(CaptureAction.OPEN, idle.captureAction())
    }

    @Test fun neverReplacesARunningOperationOrAnImportUnderReview() {
        Task.entries.filterNot { it == Task.OPEN }.forEach { task ->
            assertEquals(task.name, CaptureAction.REJECT, idle.copy(task = task).captureAction())
        }
        val preview = ImportPreview(
            Origin.BACKUP, ImportReport(1, 0, 0, 0), idle.today, idle.today, 0, 0, 0,
        )
        assertEquals(CaptureAction.REJECT, idle.copy(preview = preview).captureAction())
        assertEquals(CaptureAction.REJECT, DiaryState(loadFailed = true).captureAction())
    }

    @Test fun rejectsEvenUnchangedDraftsIncludingOtherDates() {
        for (day in listOf(idle.today, idle.today.minusDays(1))) {
            val draft = MeasurementDraft(day, null)
            assertEquals(CaptureAction.REJECT, idle.copy(editor = draft).captureAction())
        }
    }
}
