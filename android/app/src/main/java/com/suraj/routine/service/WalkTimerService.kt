package com.suraj.routine.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import com.suraj.routine.MainActivity
import com.suraj.routine.R
import com.suraj.routine.SurajRoutineApp
import com.suraj.routine.data.RoutineRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

data class WalkTimerState(
    val totalSeconds: Int = 1200,
    val remainingSeconds: Int = 1200,
    val isRunning: Boolean = false,
    val isActive: Boolean = false,
    val completedNow: Boolean = false
)

/**
 * Foreground countdown timer for the nightly 20-minute walk checklist item (Section 4).
 * Works in background / screen off with pause/resume, completion sound + vibration, and auto-marks done.
 */
class WalkTimerService : Service() {

    companion object {
        const val WALK_NOTIFICATION_ID = 2001
        const val WALK_DONE_NOTIFICATION_ID = 2002

        const val ACTION_START = "com.suraj.routine.WALK_START"
        const val ACTION_PAUSE_RESUME = "com.suraj.routine.WALK_PAUSE_RESUME"
        const val ACTION_STOP = "com.suraj.routine.WALK_STOP"
        const val EXTRA_MINUTES = "extra_walk_minutes"

        private val _state = MutableStateFlow(WalkTimerState())
        val state: StateFlow<WalkTimerState> = _state.asStateFlow()

        fun startWalk(context: Context, minutes: Int) {
            val intent = Intent(context, WalkTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MINUTES, minutes.coerceIn(1, 120))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun togglePauseResume(context: Context) {
            context.startService(Intent(context, WalkTimerService::class.java).apply {
                action = ACTION_PAUSE_RESUME
            })
        }

        fun stopWalk(context: Context) {
            context.startService(Intent(context, WalkTimerService::class.java).apply {
                action = ACTION_STOP
            })
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var endTimeMs = 0L
    private var remainingSec = 1200
    private var totalSec = 1200
    private var isRunning = false

    private val ticker = object : Runnable {
        override fun run() {
            if (!isRunning) return
            val left = ((endTimeMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            remainingSec = left
            _state.value = WalkTimerState(totalSec, remainingSec, isRunning = true, isActive = true)
            if (left > 0) {
                updateNotif()
                handler.postDelayed(this, 1000L)
            } else {
                onWalkFinished()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val mins = intent.getIntExtra(EXTRA_MINUTES, 20).coerceIn(1, 120)
                totalSec = mins * 60
                remainingSec = totalSec
                endTimeMs = System.currentTimeMillis() + totalSec * 1000L
                isRunning = true
                _state.value = WalkTimerState(totalSec, remainingSec, isRunning = true, isActive = true)
                startForeground(WALK_NOTIFICATION_ID, buildNotif())
                handler.removeCallbacks(ticker)
                handler.post(ticker)
            }
            ACTION_PAUSE_RESUME -> {
                if (isRunning) {
                    isRunning = false
                    handler.removeCallbacks(ticker)
                    _state.value = WalkTimerState(totalSec, remainingSec, isRunning = false, isActive = true)
                    updateNotif()
                } else if (remainingSec > 0) {
                    endTimeMs = System.currentTimeMillis() + remainingSec * 1000L
                    isRunning = true
                    _state.value = WalkTimerState(totalSec, remainingSec, isRunning = true, isActive = true)
                    updateNotif()
                    handler.post(ticker)
                }
            }
            ACTION_STOP -> {
                isRunning = false
                handler.removeCallbacks(ticker)
                _state.value = WalkTimerState(totalSec, 0, isRunning = false, isActive = false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun onWalkFinished() {
        isRunning = false
        handler.removeCallbacks(ticker)
        // Auto-mark night walk checklist item done for today!
        runCatching {
            val repo = RoutineRepository(applicationContext)
            repo.updateDailyHabits(LocalDate.now()) { it.copy(nightWalk = true) }
            repo.setChecklistItemDone(LocalDate.now(), "night_walk", true)
        }
        _state.value = WalkTimerState(totalSec, 0, isRunning = false, isActive = false, completedNow = true)

        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(applicationContext, uri)?.play()
        }
        runCatching {
            val vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 120, 300, 120, 450), -1))
            }
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            WALK_DONE_NOTIFICATION_ID,
            NotificationCompat.Builder(this, SurajRoutineApp.COMPLETION_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Night Walk Complete!")
                .setContentText("Walk checklist item marked done automatically.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotif(): Notification {
        val mm = remainingSec / 60
        val ss = remainingSec % 60
        val openPi = PendingIntent.getActivity(
            this, 2001,
            Intent(this, MainActivity::class.java).putExtra("deep_link", "/checklist/night-walk"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pausePi = PendingIntent.getService(
            this, 2002,
            Intent(this, WalkTimerService::class.java).setAction(ACTION_PAUSE_RESUME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this, 2003,
            Intent(this, WalkTimerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, SurajRoutineApp.TIMER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Night Walk Timer")
            .setContentText("%02d:%02d remaining".format(mm, ss))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi)
            .addAction(0, if (isRunning) "Pause" else "Resume", pausePi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    private fun updateNotif() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(WALK_NOTIFICATION_ID, buildNotif())
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        super.onDestroy()
    }
}

