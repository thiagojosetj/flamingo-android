package br.com.thiagojose.flamingo.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.Instant

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> ReminderScheduler(context).rescheduleAll()

            ACTION_DELIVER -> {
                val id = intent.getIntExtra(EXTRA_ID, -1)
                val kind = ReminderKind.entries.firstOrNull { it.requestCode == id } ?: return
                val trigger = intent.getLongExtra(EXTRA_TRIGGER, 0L)
                ReminderScheduler(context).receive(kind, Instant.ofEpochMilli(trigger))
            }
        }
    }

    internal companion object {
        private const val ACTION_DELIVER = "br.com.thiagojose.flamingo.action.DELIVER_REMINDER"
        private const val EXTRA_ID = "reminder_id"
        private const val EXTRA_TRIGGER = "reminder_trigger"

        fun alarm(context: Context, kind: ReminderKind, trigger: Instant?): Intent =
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_DELIVER)
                .putExtra(EXTRA_ID, kind.requestCode)
                .putExtra(EXTRA_TRIGGER, trigger?.toEpochMilli() ?: 0L)
    }
}
