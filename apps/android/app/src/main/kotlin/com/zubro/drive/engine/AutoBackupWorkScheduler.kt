package com.zubro.drive.engine

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zubro.drive.data.auth.VaultAccountRegistry
import com.zubro.drive.security.VaultSessionManager
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager backup worker.
 *
 * Security invariant:
 * - Unlocked vault: queues & uploads directly to Telegram.
 * - Locked vault: if [autoBackupWhileLockedEnabled] is on, seals new media using ONLY the vault's
 *   ECIES Public Key into zero-plaintext `sealed_deposits/`, never touching plaintext keys or TDLib.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val session = VaultSessionManager.activeSession.value
        if (session != null && session.profile.vaultChatId != 0L) {
            AutoBackupSignal.requestSync()
            return Result.success()
        }

        // Vault is locked: check accounts that opted into Public-Key Sealed Deposit staging
        val registry = VaultAccountRegistry(applicationContext)
        for (profile in registry.listAccounts()) {
            if (!profile.isHiddenDecoy && profile.autoBackupWhileLockedEnabled) {
                runCatching {
                    LockedDepositManager.stageLockedDepositsForProfile(applicationContext, profile)
                }
            }
        }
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
