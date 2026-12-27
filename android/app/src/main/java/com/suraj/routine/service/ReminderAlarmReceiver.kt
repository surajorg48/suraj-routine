package com.suraj.routine.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.suraj.routine.MainActivity
import com.suraj.routine.R
import com.suraj.routine.SurajRoutineApp
import com.suraj.routine.data.RoutineRepository
import java.time.LocalDate

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val repo = RoutineRepository(context.applicationContext)

        // Direct notification action buttons: log +250 / +500 ml without opening app (Section 3)
        if (action == NotificationDefaults.ACTION_LOG_WATER_250 || action == NotificationDefaults.ACTION_LOG_WATER_500) {
            val ml = if (action == NotificationDefaults.ACTION_LOG_WATER_250) 250 else 500
            repo.addWaterEntry(ml, LocalDate.now())
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notifId = intent.getIntExtra("notif_id", -1)
            if (notifId > 0) nm.cancel(notifId)
            ReminderScheduler.scheduleAll(context.applicationContext, repo)
            return
        }

        // Background inactivity workout auto-end check (Section 8.1)
        if (action == ReminderScheduler.ACTION_AUTO_END_CHECK) {
            val autoEnded = repo.checkAndAutoEndIfInactive(LocalDate.now())
            if (autoEnded != null) {
                TimerManager.dismissWorkoutCardNotification(context.applicationContext)
                repo.createAutoLocalBackup("post-workout")
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                ) {
                    val openPi = PendingIntent.getActivity(
                        context, 9992,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("deep_link", "/workout/${LocalDate.now()}")
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(
                        9992,
                        NotificationCompat.Builder(context, SurajRoutineApp.COMPLETION_CHANNEL_ID)
                            .setSmallIcon(R.mipmap.ic_launcher)
                            .setContentTitle("Workout Auto-Ended")
                            .setContentText("Saved as ending at ${autoEnded.outTime}, after your last set and its rest.")
                            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                            .setAutoCancel(true)
                            .setContentIntent(openPi)
                            .build()
                    )
                }
            }
            return
        }

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            ReminderScheduler.scheduleAll(context.applicationContext, repo)
            return
        }

        val settings = repo.appSettings.value
        val recordId = intent.getStringExtra("record_id") ?: ""
        val notifTime = intent.getStringExtra("notif_time") ?: ""
        val isWater = intent.getBooleanExtra("is_water", false)
        val allowDuringQuiet = recordId == "winddown"

        // Re-check water pace & active workout skip at fire time (Section 3)
        val activeWorkout = TimerManager.timerState.value.isRunning
        if (isWater && activeWorkout) {
            ReminderScheduler.scheduleAll(context.applicationContext, repo)
            return
        }

        val bodyText = if (isWater) {
            NotificationDefaults.evaluateWaterSmartMessage(
                loggedMl = repo.getWaterTotalForDate(LocalDate.now()),
                targetMl = settings.waterTargetMl,
                nowTime = java.time.LocalTime.now(),
                windowStartHHmm = settings.waterWindowStart,
                windowEndHHmm = settings.waterWindowEnd,
                smartMode = settings.waterSmartMode
            ) ?: run {
                ReminderScheduler.scheduleAll(context.applicationContext, repo)
                return
            }
        } else {
            intent.getStringExtra("notif_body") ?: return
        }

        if (settings.notifEnabled && (allowDuringQuiet || !repo.isInQuietHours(notifTime, settings.notifQuietStart, settings.notifQuietEnd))) {
            val id = intent.getIntExtra("notif_id", 201)
            val title = intent.getStringExtra("notif_title") ?: "Suraj Routine"
            val deepLink = intent.getStringExtra("deep_link") ?: "/workout/${LocalDate.now()}"
            val soundOn = intent.getBooleanExtra("sound_on", true)

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("deep_link", deepLink)
                }
                val contentPi = PendingIntent.getActivity(
                    context,
                    id,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val builder = NotificationCompat.Builder(context, SurajRoutineApp.DAILY_REMINDER_CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(bodyText)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(contentPi)
                if (!soundOn) builder.setSilent(true)

                if (isWater) {
                    val add250Pi = PendingIntent.getBroadcast(
                        context, id + 500,
                        Intent(context, ReminderAlarmReceiver::class.java).apply {
                            this.action = NotificationDefaults.ACTION_LOG_WATER_250
                            putExtra("notif_id", id)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val add500Pi = PendingIntent.getBroadcast(
                        context, id + 600,
                        Intent(context, ReminderAlarmReceiver::class.java).apply {
                            this.action = NotificationDefaults.ACTION_LOG_WATER_500
                            putExtra("notif_id", id)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    builder.addAction(0, "+250 ml", add250Pi)
                    builder.addAction(0, "+500 ml", add500Pi)
                }

                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(id, builder.build())
            }
        }

        ReminderScheduler.scheduleAll(context.applicationContext, repo)
    }
}
