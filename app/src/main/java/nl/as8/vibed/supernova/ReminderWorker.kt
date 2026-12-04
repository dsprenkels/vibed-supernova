package nl.as8.vibed.supernova

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import nl.as8.vibed.supernova.core.Reminders
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Runs once a day at the reminder time. Sends a nudge only if you haven't practised
 * today, and stops after three ignored nudges in a row (see core Reminders).
 */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val store = Store(applicationContext)
        var send = false
        val s = store.update { st ->
            val d = Reminders.onReminderTime(st.reminder, st.practisedOn(LocalDate.now().toEpochDay()))
            send = d.send
            st.copy(reminder = d.state)
        }
        if (send) notify(applicationContext, s.streakOn(LocalDate.now().toEpochDay()))
        if (s.reminder.enabled) schedule(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK = "daily-reminder"
        private const val CHANNEL = "reminder"

        /** Plans the next reminder, or cancels it when reminders are off. */
        fun schedule(context: Context) {
            val s = Store(context).load()
            val wm = WorkManager.getInstance(context)
            if (!s.reminder.enabled) { wm.cancelUniqueWork(WORK); return }
            val now = LocalTime.now()
            val minutes = Reminders.minutesUntil(s.reminder, now.hour * 60 + now.minute)
            val delaySec = minutes * 60L - now.second
            wm.enqueueUniqueWork(
                WORK, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(delaySec, TimeUnit.SECONDS).build(),
            )
        }

        fun notify(context: Context, streak: Int) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val text = if (streak > 0) "Keep your $streak-day streak going: one quick lesson." else "Two minutes of note reading today?"
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Time for Supernova")
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(1, n)
        }
    }
}
