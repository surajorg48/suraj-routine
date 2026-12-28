package com.suraj.routine.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.suraj.routine.data.CloudSyncManager
import com.suraj.routine.data.RoutineRepository
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager sync worker (Amendment 1 Section 2.2).
 * Respects the user's Wi-Fi-only preference via NetworkType.UNMETERED vs CONNECTED.
 */
class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        CloudSyncManager.init(applicationContext)
        val st = CloudSyncManager.state.value
        if (!st.initialized || !st.signedIn || st.paused) {
            return Result.success()
        }
        val repo = RoutineRepository(applicationContext)
        val outcome = CloudSyncManager.syncNow(applicationContext, repo)
        return if (outcome.ok) Result.success() else Result.retry()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "suraj_cloud_sync_periodic"
        private const val ONESHOT_WORK_NAME = "suraj_cloud_sync_oneshot"

        fun schedulePeriodic(context: Context, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<CloudSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun enqueueNow(context: Context, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<CloudSyncWorker>()
                .setConstraints(constraints)
                .setInitialDelay(30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONESHOT_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}

