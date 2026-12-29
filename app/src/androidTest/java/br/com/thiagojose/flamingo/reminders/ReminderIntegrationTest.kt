package br.com.thiagojose.flamingo.reminders

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.MainActivity
import br.com.thiagojose.flamingo.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Não envia broadcasts, registra alarmes, cria canais nem publica notificações. */
@RunWith(AndroidJUnit4::class)
class ReminderIntegrationTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun onlyRunOnTheDebugPackage() {
        assumeTrue(context.packageName == "br.com.thiagojose.flamingo.debug")
    }

    @Test
    fun mergedManifestDeclaresReminderPermissionsWithoutExactAlarmAccess() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions.orEmpty().toSet()
        assertTrue(Manifest.permission.RECEIVE_BOOT_COMPLETED in requested)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assertTrue(Manifest.permission.POST_NOTIFICATIONS in requested)
        }
        assertFalse("android.permission.SCHEDULE_EXACT_ALARM" in requested)
        assertFalse("android.permission.USE_EXACT_ALARM" in requested)
    }

    @Test
    fun privateReceiverHandlesBootUpdateAndClockChanges() {
        val manager = context.packageManager
        val target = ComponentName(context, ReminderReceiver::class.java)
        val receiver = manager.getReceiverInfo(target, 0)
        assertTrue(receiver.enabled)
        assertFalse(receiver.exported)
        val actions = listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
        for (action in actions) {
            val intent = Intent(action).setPackage(context.packageName)
            val matches = manager.queryBroadcastReceivers(intent, 0)
            assertTrue(action, matches.any { it.activityInfo?.name == target.className })
        }
    }

    @Test
    fun alarmIntentsAddressOnlyTheReceiverAndCarryOnlySlotAndTrigger() {
        val trigger = Instant.parse("2026-10-12T10:20:00Z")
        val receiver = ComponentName(context, ReminderReceiver::class.java)
        for (kind in ReminderKind.entries) {
            val alarm = ReminderReceiver.alarm(context, kind, trigger)
            val cancellation = ReminderReceiver.alarm(context, kind, null)
            assertEquals(receiver, alarm.component)
            assertEquals("br.com.thiagojose.flamingo.action.DELIVER_REMINDER", alarm.action)
            assertTrue(alarm.filterEquals(cancellation))
            assertEquals(setOf("reminder_id", "reminder_trigger"), alarm.extras?.keySet())
            assertEquals(kind.requestCode, alarm.getIntExtra("reminder_id", -1))
            assertEquals(trigger.toEpochMilli(), alarm.getLongExtra("reminder_trigger", -1L))
            assertNull(alarm.data)
            assertNull(alarm.clipData)
        }
    }

    @Test
    fun installedAppReusesTheDiaryTaskAndHasALoadableNotificationIcon() {
        val destination = ComponentName(context, MainActivity::class.java)
        val activity = context.packageManager.getActivityInfo(destination, 0)
        assertTrue(activity.enabled)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, activity.launchMode)
        val icon = requireNotNull(context.getDrawable(R.drawable.ic_notification))
        assertTrue(icon.intrinsicWidth > 0 && icon.intrinsicHeight > 0)
    }

    @Test
    fun onlyWeighInOpensTheEditorAndRemindersNeverCarryAnImage() {
        val notifications = ReminderNotifications(context)
        val reuse = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        for (kind in ReminderKind.entries) {
            val request = notifications.destination(kind)
            assertEquals(ComponentName(context, MainActivity::class.java), request.component)
            val action = if (kind == ReminderKind.WEIGHT) ReminderScheduler.ACTION_WEIGH_IN else Intent.ACTION_MAIN
            assertEquals(action, request.action)
            assertEquals(reuse, request.flags)
            assertNull(request.data)
            assertNull(request.clipData)
            assertNull(request.extras)
        }
    }

    @Test
    fun isolatedPreferencesPreserveIndependentSchedulesAndClearAllSlots() {
        val filename = "test-reminders-${UUID.randomUUID()}"
        val temporary = context.getSharedPreferences(filename, Context.MODE_PRIVATE)
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this

            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                check(mode == Context.MODE_PRIVATE)
                return temporary
            }
        }
        try {
            val store = ReminderPreferences(isolated)
            val weight = DailySchedule(
                reminder = Reminder(ReminderKind.WEIGHT, LocalTime.of(7, 20), enabled = true),
                pending = Instant.parse("2026-10-12T10:20:00Z"),
                handledOn = LocalDate.of(2026, 10, 10),
                skippedOn = LocalDate.of(2026, 10, 11),
            )
            val meal = DailySchedule(Reminder(ReminderKind.LUNCH, LocalTime.of(13, 15), enabled = true))
            store.write(weight)
            store.write(meal)
            val reopened = ReminderPreferences(isolated)
            assertEquals(weight, reopened.read(ReminderKind.WEIGHT))
            assertEquals(meal, reopened.read(ReminderKind.LUNCH))
            reopened.write(weight.copy(skippedOn = null))
            assertNull(store.read(ReminderKind.WEIGHT).skippedOn)
            assertEquals(meal, store.read(ReminderKind.LUNCH))
            reopened.clear()
            assertTrue(temporary.all.isEmpty())
            for (kind in ReminderKind.entries) assertEquals(DailySchedule(Reminder(kind)), store.read(kind))
        } finally {
            // Aguarde as escritas assíncronas antes de remover apenas o arquivo exclusivo do teste.
            val flushed = temporary.edit().clear().commit()
            context.deleteSharedPreferences(filename)
            assertTrue(flushed)
        }
    }
}
