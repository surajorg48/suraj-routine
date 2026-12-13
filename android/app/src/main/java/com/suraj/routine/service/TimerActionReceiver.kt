package com.suraj.routine.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val serviceIntent = Intent(context, RestTimerService::class.java).apply {
            this.action = action
            if (intent.hasExtra(RestTimerService.EXTRA_DELTA_SECONDS)) {
                putExtra(
                    RestTimerService.EXTRA_DELTA_SECONDS,
                    intent.getIntExtra(RestTimerService.EXTRA_DELTA_SECONDS, 10)
                )
            }
        }
        context.startService(serviceIntent)
    }
}

