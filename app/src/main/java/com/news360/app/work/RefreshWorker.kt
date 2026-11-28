package com.news360.app.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.news360.app.data.repo.Maintenance
import com.news360.app.data.repo.NewsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val news: NewsRepository,
    private val maintenance: Maintenance,
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val report = news.refreshAll(manual = false)
        maintenance.run()
        // Retry (with back-off) only when every source failed; skipped runs (offline / Wi-Fi only) just wait for the next period.
        return if (report.skippedReason == null && report.sourcesTried > 0 && report.succeeded == 0) Result.retry() else Result.success()
    }
}

object RefreshScheduler {
    private const val WORK_NAME = "news_refresh"

    /** WorkManager enforces a 15-minute minimum. Battery-not-low keeps background work polite. */
    fun schedule(ctx: Context, intervalMin: Int, wifiOnly: Boolean) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(intervalMin.toLong().coerceAtLeast(15L), TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
