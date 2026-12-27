package com.suraj.routine.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.suraj.routine.MainActivity
import com.suraj.routine.R
import com.suraj.routine.SurajRoutineApp
import com.suraj.routine.data.RoutineRepository

class RestTimerService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1001
        const val COMPLETION_NOTIFICATION_ID = 1002

        const val ACTION_START = "com.suraj.routine.ACTION_START"
        const val ACTION_PAUSE = "com.suraj.routine.ACTION_PAUSE"
        const val ACTION_RESUME = "com.suraj.routine.ACTION_RESUME"
        const val ACTION_ADJUST = "com.suraj.routine.ACTION_ADJUST"
        const val ACTION_STOP = "com.suraj.routine.ACTION_STOP"
        const val ACTION_TOGGLE_MUTE = "com.suraj.routine.ACTION_TOGGLE_MUTE"

        const val EXTRA_SECONDS = "extra_seconds"
        const val EXTRA_EXERCISE_NAME = "extra_exercise_name"
        const val EXTRA_DELTA_SECONDS = "extra_delta_seconds"
    }

    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var warningPlayer: MediaPlayer? = null
    private var chimePlayer: MediaPlayer? = null
    private lateinit var repository: RoutineRepository

    private var totalSeconds = 90
    private var remainingSeconds = 90
    private var isRunning = false
    private var isMuted = false
    private var targetEndTime = 0L
    private var exerciseName = "Rest Timer"
    private var hasPlayedWarning = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return

            val now = System.currentTimeMillis()
            val millisLeft = targetEndTime - now
            remainingSeconds = (millisLeft / 1000).toInt().coerceAtLeast(0)

            // 3-4s warning countdown sound
            if (remainingSeconds in 1..4 && !hasPlayedWarning) {
                hasPlayedWarning = true
                playWarningSound()
            }

            if (remainingSeconds > 0) {
                updateNotification()
                broadcastState()
                handler.postDelayed(this, 500)
            } else {
                // Completed!
                isRunning = false
                broadcastState()
                playCompletionSound()
                playCompletionVibration()
                showCompletionNotification()
                handler.postDelayed({ stopSelf() }, 6000)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = RoutineRepository(this)
        isMuted = repository.isTimerSoundMuted()

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SurajRoutine::RestTimerWakeLock"
        ).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val sec = intent.getIntExtra(EXTRA_SECONDS, 90)
                val ex = intent.getStringExtra(EXTRA_EXERCISE_NAME) ?: "Rest Timer"
                startTimer(sec, ex)
            }
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> resumeTimer()
            ACTION_ADJUST -> {
                val delta = intent.getIntExtra(EXTRA_DELTA_SECONDS, 10)
                adjustTimer(delta)
            }
            ACTION_STOP -> stopTimer()
            ACTION_TOGGLE_MUTE -> toggleMute()
        }
        return START_NOT_STICKY
    }

    private fun startTimer(seconds: Int, exName: String) {
        totalSeconds = seconds
        remainingSeconds = seconds
        exerciseName = exName
        hasPlayedWarning = false
        isRunning = true
        targetEndTime = System.currentTimeMillis() + (seconds * 1000L)

        wakeLock?.acquire( (seconds + 15) * 1000L )

        startForeground(NOTIFICATION_ID, buildTimerNotification())
        broadcastState()

        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    private fun pauseTimer() {
        if (!isRunning) return
        val now = System.currentTimeMillis()
        remainingSeconds = ((targetEndTime - now) / 1000).toInt().coerceAtLeast(0)
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        stopMediaPlayers()
        updateNotification()
        broadcastState()
    }

    private fun resumeTimer() {
        if (isRunning || remainingSeconds <= 0) return
        isRunning = true
        targetEndTime = System.currentTimeMillis() + (remainingSeconds * 1000L)
        wakeLock?.acquire( (remainingSeconds + 15) * 1000L )
        updateNotification()
        broadcastState()
        handler.post(tickRunnable)
    }

    private fun adjustTimer(delta: Int) {
        if (isRunning) {
            targetEndTime += (delta * 1000L)
            val now = System.currentTimeMillis()
            remainingSeconds = ((targetEndTime - now) / 1000).toInt().coerceAtLeast(5)
        } else {
            remainingSeconds = (remainingSeconds + delta).coerceAtLeast(5)
            totalSeconds = maxOf(totalSeconds, remainingSeconds)
        }
        if (remainingSeconds > 4) {
            hasPlayedWarning = false
        }
        updateNotification()
        broadcastState()
    }

    private fun stopTimer() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        stopMediaPlayers()
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        broadcastState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun toggleMute() {
        isMuted = !isMuted
        repository.setTimerSoundMuted(isMuted)
        if (isMuted) {
            stopMediaPlayers()
        }
        updateNotification()
        broadcastState()
    }

    private fun broadcastState() {
        TimerManager.updateState(
            TimerState(
                remainingSeconds = remainingSeconds,
                totalSeconds = totalSeconds,
                isRunning = isRunning,
                isMuted = isMuted,
                exerciseName = exerciseName
            )
        )
    }

    private fun playWarningSound() {
        val sp = getSharedPreferences("suraj_routine_prefs", Context.MODE_PRIVATE)
        val warnOn = sp.getBoolean("set_warning_countdown", true)
        if (isMuted || !warnOn) return
        try {
            warningPlayer?.release()
            warningPlayer = MediaPlayer.create(this, R.raw.countdown_warning).apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun playCompletionSound() {
        if (isMuted) return
        val sp = getSharedPreferences("suraj_routine_prefs", Context.MODE_PRIVATE)
        val soundId = sp.getString("set_rest_sound_id", "suraj_default") ?: "suraj_default"
        RestToneEngine.playEndSound(this, RoutineRepository(this), soundId, includeWarningPreview = false)
    }

    private fun playCompletionVibration() {
        val sp = getSharedPreferences("suraj_routine_prefs", Context.MODE_PRIVATE)
        val vibOn = sp.getBoolean("set_vibrate_enabled", true)
        if (isMuted || !vibOn) return
        try {
            val pattern = longArrayOf(0L, 220L, 120L, 220L, 120L, 420L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(android.os.VibratorManager::class.java)
                val vibrator = vm?.defaultVibrator
                vibrator?.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun stopMediaPlayers() {
        try {
            RestToneEngine.stopAny()
            warningPlayer?.stop()
            warningPlayer?.release()
            warningPlayer = null
            chimePlayer?.stop()
            chimePlayer?.release()
            chimePlayer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun buildTimerNotification(): Notification {
        val min = remainingSeconds / 60
        val sec = remainingSeconds % 60
        val timeFormatted = String.format("%d:%02d", min, sec)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 1: -15s
        val minus15Intent = Intent(this, TimerActionReceiver::class.java).apply {
            action = ACTION_ADJUST
            putExtra(EXTRA_DELTA_SECONDS, -15)
        }
        val minus15PendingIntent = PendingIntent.getBroadcast(
            this, 1, minus15Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 2: +15s
        val plus15Intent = Intent(this, TimerActionReceiver::class.java).apply {
            action = ACTION_ADJUST
            putExtra(EXTRA_DELTA_SECONDS, 15)
        }
        val plus15PendingIntent = PendingIntent.getBroadcast(
            this, 2, plus15Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 3: Skip
        val skipIntent = Intent(this, TimerActionReceiver::class.java).apply {
            action = ACTION_STOP
        }
        val skipPendingIntent = PendingIntent.getBroadcast(
            this, 3, skipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLabel = when {
            !isRunning -> "Paused ($timeFormatted)"
            isMuted -> "Rest • Muted"
            else -> "Rest • Sound On"
        }

        val promotedExtras = android.os.Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
        }

        val builder = NotificationCompat.Builder(this, SurajRoutineApp.TIMER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setColor(0xFFA3E635.toInt())
            .setContentTitle(if (isRunning) "Rest • $timeFormatted" else "Paused • $timeFormatted")
            .setContentText("$exerciseName • $statusLabel")
            .setSubText("REST TIMER")
            .setProgress(totalSeconds.coerceAtLeast(1), (totalSeconds - remainingSeconds).coerceIn(0, totalSeconds.coerceAtLeast(1)), false)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(0, "-15s", minus15PendingIntent)
            .addAction(0, "+15s", plus15PendingIntent)
            .addAction(0, "Skip", skipPendingIntent)
            .addExtras(promotedExtras)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (isRunning && targetEndTime > System.currentTimeMillis()) {
            builder.setWhen(targetEndTime)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
        }

        return builder.build()
    }

    private fun updateNotification() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID, buildTimerNotification())
    }

    private fun showCompletionNotification() {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, SurajRoutineApp.COMPLETION_CHANNEL_ID)
            .setContentTitle("Rest Complete — Time to Lift")
            .setContentText("Next set of $exerciseName is ready.")
            .setSubText("SURAJ ${com.suraj.routine.data.AppVersion.VERSION_LABEL}")
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setColor(0xFFA3E635.toInt())
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(COMPLETION_NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(tickRunnable)
        stopMediaPlayers()
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

