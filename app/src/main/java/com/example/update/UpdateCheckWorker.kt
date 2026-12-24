package com.example.update

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import java.util.concurrent.TimeUnit

/**
 * Periodic background updater powered by WorkManager.
 * Uses the exact same [GitHubUpdateRepository], [GitHubReleaseParser], and shared
 * preferences/single-flight coordination as foreground checks.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = repositoryProvider(applicationContext)

        // Never interfere with an active download, verification, permission prompt, or install.
        if (repository.isDownloadOrInstallActive()) {
            return Result.success()
        }

        val result = repository.checkForUpdates(
            force = false,
            currentVersionCode = currentVersionCodeProvider(),
            currentVersionName = currentVersionNameProvider(),
        )

        return when (result) {
            is UpdateCheckResult.UpToDate,
            is UpdateCheckResult.UpdateAvailable,
            is UpdateCheckResult.Skipped,
            -> Result.success()

            is UpdateCheckResult.Error -> {
                if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }
        }
    }

    companion object {
        private const val TAG = "UpdateCheckWorker"
        const val WORK_NAME = "brvo_periodic_update_check"
        private const val MAX_RETRY_ATTEMPTS = 3

        @VisibleForTesting
        var repositoryProvider: (Context) -> GitHubUpdateRepository = { ctx ->
            GitHubUpdateRepository(ctx.applicationContext)
        }

        @VisibleForTesting
        var currentVersionCodeProvider: () -> Int = { BuildConfig.VERSION_CODE }

        @VisibleForTesting
        var currentVersionNameProvider: () -> String = { BuildConfig.VERSION_NAME }

        fun buildPeriodicWorkRequest(): PeriodicWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val intervalHours = TimeUnit.MILLISECONDS.toHours(
                UpdateConfig.DEFAULT_CHECK_INTERVAL_MILLIS,
            ).coerceAtLeast(1L)

            return PeriodicWorkRequestBuilder<UpdateCheckWorker>(
                intervalHours,
                TimeUnit.HOURS,
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    30L,
                    TimeUnit.MINUTES,
                )
                .addTag(WORK_NAME)
                .build()
        }

        fun schedulePeriodicCheck(context: Context) {
            try {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(
                        WORK_NAME,
                        ExistingPeriodicWorkPolicy.KEEP,
                        buildPeriodicWorkRequest(),
                    )
            } catch (e: IllegalStateException) {
                // WorkManager may not be initialized in isolated unit test environments.
                Log.w(TAG, "Skipping periodic update schedule: ${e.message}")
            }
        }

        @VisibleForTesting
        fun resetTestOverrides() {
            repositoryProvider = { ctx -> GitHubUpdateRepository(ctx.applicationContext) }
            currentVersionCodeProvider = { BuildConfig.VERSION_CODE }
            currentVersionNameProvider = { BuildConfig.VERSION_NAME }
        }
    }
}
