package br.com.thiagojose.flamingo.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import br.com.thiagojose.flamingo.MainActivity
import br.com.thiagojose.flamingo.R
import java.util.concurrent.TimeUnit

internal class ReminderNotifications(private val context: Context) {
    private val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))

    fun createChannels() {
        val importance = NotificationManager.IMPORTANCE_DEFAULT
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(WEIGHT_CHANNEL, "Pesagem", importance),
                NotificationChannel(MEAL_CHANNEL, "Alimentação", importance),
            ),
        )
    }

    fun enabled(): Boolean = manager.areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun canNotify(kind: ReminderKind): Boolean = enabled() &&
        manager.getNotificationChannel(kind.channel)?.importance != NotificationManager.IMPORTANCE_NONE

    fun show(kind: ReminderKind, test: Boolean): Boolean {
        createChannels()
        if (!canNotify(kind)) return false
        val title = if (test) "Teste de lembrete · " + kind.label else kind.label
        val publicVersion = Notification.Builder(context, kind.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Flamingo")
            .setContentText("Você tem um lembrete.")
            .build()
        val notification = Notification.Builder(context, kind.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentTitle(title)
            .setContentText(kind.message)
            .setStyle(Notification.BigTextStyle().bigText(kind.message))
            .setContentIntent(openApp(kind))
            .setAutoCancel(true)
            .setTimeoutAfter(TimeUnit.HOURS.toMillis(2))
            .build()
        return try {
            manager.notify(if (test) TEST_TAG else null, kind.requestCode, notification)
            true
        } catch (_: SecurityException) {
            // Permission can be revoked between checking it and handing off to Android.
            false
        }
    }

    fun cancelDaily(kind: ReminderKind) = manager.cancel(kind.requestCode)

    fun cancel(kind: ReminderKind) {
        cancelDaily(kind)
        manager.cancel(TEST_TAG, kind.requestCode)
    }

    internal fun destination(kind: ReminderKind) = Intent(context, MainActivity::class.java).apply {
        action = if (kind == ReminderKind.WEIGHT) ReminderScheduler.ACTION_WEIGH_IN else Intent.ACTION_MAIN
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

    private fun openApp(kind: ReminderKind): PendingIntent {
        return PendingIntent.getActivity(
            context,
            kind.requestCode,
            destination(kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private val ReminderKind.channel: String
        get() = if (this == ReminderKind.WEIGHT) WEIGHT_CHANNEL else MEAL_CHANNEL

    private val ReminderKind.message: String
        get() = when (this) {
            ReminderKind.WEIGHT -> "Toque para registrar o peso de hoje."
            ReminderKind.BREAKFAST -> "Que tal escolher uma fruta para acompanhar o café da manhã?"
            ReminderKind.LUNCH -> "Que tal acrescentar uma verdura ou um legume ao prato?"
            ReminderKind.DINNER -> "Se puder, faça uma pausa nas telas e aproveite a refeição com calma."
        }

    private companion object {
        const val WEIGHT_CHANNEL = "daily_weight"
        const val MEAL_CHANNEL = "daily_meals"
        const val TEST_TAG = "reminder_preview"
    }
}
