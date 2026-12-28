package com.suraj.routine

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class SurajRoutineApp : Application() {

    companion object {
        const val TIMER_CHANNEL_ID = "suraj_rest_timer_channel"
        const val COMPLETION_CHANNEL_ID = "suraj_timer_completion_channel"
        const val WORKOUT_CARD_CHANNEL_ID = "suraj_workout_card_channel"
        const val DAILY_REMINDER_CHANNEL_ID = "suraj_daily_reminder_channel"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        com.suraj.routine.data.CloudSyncManager.init(this)
        com.suraj.routine.data.AppUpdater.init(this)
        com.suraj.routine.service.CloudSyncWorker.schedulePeriodic(
            this,
            com.suraj.routine.data.CloudSyncManager.state.value.wifiOnly
        )
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Ongoing timer channel (silent update so chronometer runs smoothly on lockscreen)
            val timerChannel = NotificationChannel(
                TIMER_CHANNEL_ID,
                "Rest Timer Countdown",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live rest countdown chronometer on notification shade & lockscreen"
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            // Completion alert channel (high importance with sound, vibration & heads-up)
            val completionChannel = NotificationChannel(
                COMPLETION_CHANNEL_ID,
                "Rest Complete Alert",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts you with chime & vibration when rest time is over even when screen is off"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 220L, 120L, 220L, 120L, 420L)
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            // Ongoing active workout set tracker card (silent lockscreen card matching openGym)
            val workoutCardChannel = NotificationChannel(
                WORKOUT_CARD_CHANNEL_ID,
                "Active Workout Tracker",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows current exercise and set progress during your gym session"
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val dailyReminderChannel = NotificationChannel(
                DAILY_REMINDER_CHANNEL_ID,
                "Daily V6.3 Schedule Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled offline reminders for pre-workout, meals, night walk, sleep, and check-ins"
                enableVibration(true)
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            notificationManager.createNotificationChannel(timerChannel)
            notificationManager.createNotificationChannel(completionChannel)
            notificationManager.createNotificationChannel(workoutCardChannel)
            notificationManager.createNotificationChannel(dailyReminderChannel)
        }
    }
}

