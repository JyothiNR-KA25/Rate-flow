package com.rateflow.app.retention

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rateflow.app.RateFlowApplication
import java.util.concurrent.TimeUnit

class RetentionCleanupWorker(
    appContext: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(appContext, workerParameters) {
    override suspend fun doWork(): Result = runCatching {
        val runtime = (applicationContext as RateFlowApplication).runtime
        val retentionDays = runtime.repository.getSetting("retention_days")
            ?.toIntOrNull()
            ?.coerceIn(1, 3_650)
            ?: 90
        runtime.repository.deleteNotificationsBefore(System.currentTimeMillis() - retentionDays * 86_400_000L)
        Result.success()
    }.getOrElse { Result.retry() }

    companion object {
        private const val UNIQUE_WORK_NAME = "rateflow-retention-cleanup"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RetentionCleanupWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}