package com.thehafam.airportalert.data.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.thehafam.airportalert.data.repo.StatusRepository
import com.thehafam.airportalert.data.repo.UserRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** 관심공항 상태를 Room에 갱신. 주기(1h, 네트워크 필요) + FCM 수신 즉시(expedited). */
@HiltWorker
class StatusSyncWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val users: UserRepository,
    private val status: StatusRepository,
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = try {
        val codes = users.awaitUser()?.watchlist.orEmpty()
        if (codes.isNotEmpty()) status.refresh(codes)
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "sync failed (attempt $runAttemptCount)", e)
        if (runAttemptCount < MAX_RETRY) Result.retry() else Result.failure()
    }

    companion object {
        private const val TAG = "StatusSyncWorker"
        private const val MAX_RETRY = 3
        private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedulePeriodic(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<StatusSyncWorker>(1, TimeUnit.HOURS)
                .setConstraints(network)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("status_sync", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun syncNow(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<StatusSyncWorker>()
                .setConstraints(network)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork("status_sync_now", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
