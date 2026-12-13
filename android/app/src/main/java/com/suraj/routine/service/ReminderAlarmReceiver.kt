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

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val repo = RoutineRepository(context.applicationContext)

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            ReminderScheduler.scheduleAll(context.applicationContext, repo)
            return
        }

        val settings = repo.appSettings.value
        val notifTime = intent.getStringExtra("notif_time") ?: ""
        if (settings.notifEnabled && !repo.isInQuietHours(notifTime, settings.notifQuietStart, settings.notifQuietEnd)) {
            val id = intent.getIntExtra("notif_id", 101)
            val title = intent.getStringExtra("notif_title") ?: "Suraj Routine"
            val body = intent.getStringExtra("notif_body") ?: return

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val contentPi = PendingIntent.getActivity(
                    context,
                    id,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val notif = NotificationCompat.Builder(context, SurajRoutineApp.DAILY_REMINDER_CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(contentPi)
                    .build()
                nm.notify(id, notif)
            }
        }

        // Re-schedule upcoming alarms cleanly
        ReminderScheduler.scheduleAll(context.applicationContext, repo)
    }
}
