package com.zubro.drive.engine

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.zubro.drive.data.db.TransferItem

/**
 * Foreground DataSync service keeping multi-chunk Telegram transfers alive when the screen turns off.
 */
class TransferForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_ALL) {
            pauseAllHandler?.invoke()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val items = currentTransfersProvider?.invoke().orEmpty()
        val notification = TransferNotificationHelper.buildNotification(this, items)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                TransferNotificationHelper.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(TransferNotificationHelper.NOTIFICATION_ID, notification)
        }

        if (items.isEmpty()) {
            stopForegroundCompat()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        isServiceRunning = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE_ALL = "com.zubro.drive.ACTION_PAUSE_ALL_TRANSFERS"
        @Volatile
        private var isServiceRunning = false

        @Volatile
        var currentTransfersProvider: (() -> List<TransferItem>)? = null

        @Volatile
        var pauseAllHandler: (() -> Unit)? = null

        fun syncState(context: Context, hasActiveTransfers: Boolean) {
            val appCtx = context.applicationContext
            if (hasActiveTransfers) {
                isServiceRunning = true
                val intent = Intent(appCtx, TransferForegroundService::class.java)
                runCatching { ContextCompat.startForegroundService(appCtx, intent) }
            } else if (isServiceRunning) {
                isServiceRunning = false
                runCatching { appCtx.stopService(Intent(appCtx, TransferForegroundService::class.java)) }
            }
        }
    }
}
