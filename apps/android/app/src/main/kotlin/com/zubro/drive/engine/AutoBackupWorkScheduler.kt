package com.zubro.drive.engine

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zubro.drive.security.VaultSessionManager
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager backup worker.
 *
 * Security invariant: Vault keys are NEVER written plaintext to disk. If the user's vault is locked,
 * this worker skips cleanly without touching encrypted vault databases or Telegram sessions.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val session = VaultSessionManager.activeSession.value ?: return Result.success()
        if (session.profile.vaultChatId == 0L) return Result.success()
        AutoBackupSignal.requestSync()
        return Result.success()
    }
}

object AutoBackupSignal {
    @Volatile
    var pendingSyncHandler: (suspend () -> Unit)? = null

    suspend fun requestSync() {
        pendingSyncHandler?.invoke()
    }
}

object AutoBackupWorkScheduler {
    private const val WORK_NAME = "zubrodrive_auto_backup"

    fun schedule(context: Context, wifiOnly: Boolean, chargingOnly: Boolean) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresCharging(chargingOnly)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }
}
