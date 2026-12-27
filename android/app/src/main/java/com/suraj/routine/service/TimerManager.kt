package com.suraj.routine.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.suraj.routine.MainActivity
import com.suraj.routine.R
import com.suraj.routine.SurajRoutineApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TimerState(
    val remainingSeconds: Int = 90,
    val totalSeconds: Int = 90,
    val isRunning: Boolean = false,
    val isMuted: Boolean = false,
    val exerciseName: String = "Rest Timer"
)

object TimerManager {

    const val WORKOUT_CARD_NOTIFICATION_ID = 1003

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    fun updateState(state: TimerState) {
        _timerState.value = state
    }

    fun startTimer(context: Context, seconds: Int, exerciseName: String = "Rest Timer") {
        val intent = Intent(context, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_START
            putExtra(RestTimerService.EXTRA_SECONDS, seconds)
            putExtra(RestTimerService.EXTRA_EXERCISE_NAME, exerciseName)
        }
        startService(context, intent)
    }

    fun pauseTimer(context: Context) {
        val intent = Intent(context, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_PAUSE
        }
        startService(context, intent)
    }

    fun resumeTimer(context: Context) {
        val intent = Intent(context, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_RESUME
        }
        startService(context, intent)
    }

    fun adjustTimer(context: Context, deltaSeconds: Int) {
        val intent = Intent(context, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_ADJUST
            putExtra(RestTimerService.EXTRA_DELTA_SECONDS, deltaSeconds)
        }
        startService(context, intent)
    }

    fun stopTimer(context: Context) {
        val intent = Intent(context, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_STOP
        }
        startService(context, intent)
    }

    fun toggleMute(context: Context) {
        val intent = Intent(context, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_TOGGLE_MUTE
        }
        startService(context, intent)
    }

    fun testSound(context: Context, repository: com.suraj.routine.data.RoutineRepository? = null, soundId: String? = null) {
        val repo = repository ?: com.suraj.routine.data.RoutineRepository(context.applicationContext)
        val activeId = soundId ?: repo.appSettings.value.restSoundId
        RestToneEngine.playEndSound(context, repo, activeId, includeWarningPreview = activeId == "suraj_default")
    }

    /**
     * Posts a silent openGym-style ongoing workout progress card on the lockscreen/notification shade
     * so Suraj can see exercise, current weight x reps, and session progress at a glance.
     */
    fun postWorkoutCardNotification(
        context: Context,
        dayTitle: String,
        exerciseName: String,
        setSummary: String,
        completedSets: Int,
        totalSets: Int
    ) {
        try {
            if (totalSets <= 0 || completedSets >= totalSets) {
                dismissWorkoutCardNotification(context)
                return
            }
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context, 10, openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val promotedExtras = Bundle().apply {
                putBoolean("android.requestPromotedOngoing", true)
            }
            val notif = NotificationCompat.Builder(context, SurajRoutineApp.WORKOUT_CARD_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setColor(0xFFA3E635.toInt())
                .setContentTitle("$exerciseName • $completedSets/$totalSets sets")
                .setContentText("$dayTitle — $setSummary")
                .setSubText("SURAJ ${com.suraj.routine.data.AppVersion.VERSION_LABEL}")
                .setProgress(totalSets, completedSets.coerceIn(0, totalSets), false)
                .setCategory(NotificationCompat.CATEGORY_WORKOUT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setContentIntent(pendingIntent)
                .addExtras(promotedExtras)
                .build()

            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.notify(WORKOUT_CARD_NOTIFICATION_ID, notif)
        } catch (_: Exception) {
        }
    }

    fun dismissWorkoutCardNotification(context: Context) {
        try {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.cancel(WORKOUT_CARD_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    private fun startService(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}

