package com.amrreda.swiftgrab.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.amrreda.swiftgrab.SwiftGrabApp
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DownloadSchedulerWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SwiftGrabApp
        app.coordinator.triggerScheduledTasks()
        return Result.success()
    }

    companion object {
        private const val NIGHT_WORK_NAME = "swiftgrab_night_queue_check"

        fun scheduleAt(context: Context, taskId: Long, triggerAtMillis: Long) {
            val delayMillis = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(1000L)
            val req = OneTimeWorkRequestBuilder<DownloadSchedulerWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .addTag("scheduled_task_$taskId")
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "scheduled_task_$taskId",
                    ExistingWorkPolicy.REPLACE,
                    req
                )
            }
        }

        fun scheduleNightWindowCheck(context: Context, startMinutes: Int) {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, startMinutes / 60)
                set(Calendar.MINUTE, startMinutes % 60)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= now.timeInMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val initialDelay = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
            val req = PeriodicWorkRequestBuilder<DownloadSchedulerWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    NIGHT_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
            }
        }
    }
}
