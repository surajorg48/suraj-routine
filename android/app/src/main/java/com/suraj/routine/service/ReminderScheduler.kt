package com.suraj.routine.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.suraj.routine.data.RoutineRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object ReminderScheduler {
    private const val ACTION_DAILY_REMINDER = "com.suraj.routine.DAILY_REMINDER_ALARM"
    private val KNOWN_IDS = listOf(101, 102, 103, 104, 105, 106, 107, 108)

    fun scheduleAll(context: Context, repo: RoutineRepository = RoutineRepository(context.applicationContext)) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAll(context, alarmManager)

        val settings = repo.appSettings.value
        if (!settings.notifEnabled) return

        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val scheduledRequestCodes = mutableSetOf<Int>()

        // Queue today's remaining alarms and tomorrow's alarms (keeps max 6/day cleanly queued offline)
        for (dayOffset in 0L..1L) {
            val targetDate = LocalDate.now().plusDays(dayOffset)
            val specs = repo.buildDailyNotificationsForDate(targetDate)
            for (spec in specs) {
                val parts = spec.timeHHmm.split(":")
                val h = (parts.getOrNull(0)?.toIntOrNull() ?: 6).coerceIn(0, 23)
                val m = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
                val fireDt = targetDate.atTime(h, m, 0)
                if (!fireDt.isAfter(now.plusSeconds(5))) continue

                val reqCode = spec.id * 10 + dayOffset.toInt()
                if (!scheduledRequestCodes.add(reqCode)) continue

                val triggerAtMillis = fireDt.atZone(zone).toInstant().toEpochMilli()
                val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                    action = ACTION_DAILY_REMINDER
                    putExtra("notif_id", spec.id)
                    putExtra("notif_title", spec.title)
                    putExtra("notif_body", spec.body)
                    putExtra("notif_time", spec.timeHHmm)
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                try {
                    val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
                    if (canExact) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                    } else {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                    }
                } catch (e: SecurityException) {
                    Log.w("ReminderScheduler", "Exact alarm unavailable, falling back to inexact: ${e.message}")
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
            }
        }
    }

    private fun cancelAll(context: Context, alarmManager: AlarmManager) {
        for (id in KNOWN_IDS) {
            for (dayOffset in 0..1) {
                val reqCode = id * 10 + dayOffset
                val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                    action = ACTION_DAILY_REMINDER
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        }
    }
}
