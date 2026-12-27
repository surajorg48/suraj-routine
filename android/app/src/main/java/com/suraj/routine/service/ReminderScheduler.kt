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
    const val ACTION_AUTO_END_CHECK = "com.suraj.routine.AUTO_END_WORKOUT_CHECK"
    private const val AUTO_END_REQ_CODE = 9991

    fun scheduleAll(context: Context, repo: RoutineRepository = RoutineRepository(context.applicationContext)) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAll(context, alarmManager)

        val settings = repo.appSettings.value
        if (!settings.notifEnabled) return

        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val scheduledIds = mutableSetOf<Int>()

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
                if (!scheduledIds.add(reqCode)) continue

                val triggerAtMillis = fireDt.atZone(zone).toInstant().toEpochMilli()
                val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                    action = ACTION_DAILY_REMINDER
                    putExtra("notif_id", spec.id)
                    putExtra("record_id", spec.recordId)
                    putExtra("notif_title", spec.title)
                    putExtra("notif_body", spec.body)
                    putExtra("notif_time", spec.timeHHmm)
                    putExtra("deep_link", spec.deepLink)
                    putExtra("is_water", spec.isWater)
                    putExtra("sound_on", spec.soundOn)
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleExactOrFallback(alarmManager, triggerAtMillis, pi)
            }
        }
    }

    /** Schedules an alarm check at lastActivityAt + thresholdMin so auto-end works even when app is closed. */
    fun scheduleAutoEndCheck(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_AUTO_END_CHECK
        }
        val pi = PendingIntent.getBroadcast(
            context,
            AUTO_END_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(alarmManager, triggerAtMillis, pi)
    }

    fun cancelAutoEndCheck(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            AUTO_END_REQ_CODE,
            Intent(context, ReminderAlarmReceiver::class.java).setAction(ACTION_AUTO_END_CHECK),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleExactOrFallback(am: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (e: SecurityException) {
            Log.w("ReminderScheduler", "Exact alarm unavailable, using inexact: ${e.message}")
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancelAll(context: Context, alarmManager: AlarmManager) {
        for (id in 200..225) {
            for (dayOffset in 0..1) {
                val reqCode = id * 10 + dayOffset
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    Intent(context, ReminderAlarmReceiver::class.java).setAction(ACTION_DAILY_REMINDER),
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
