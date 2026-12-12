package com.zubro.drive.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.zubro.drive.R
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.TransferStatus

/**
 * Privacy-safe transfer status notification.
 * Never exposes file names or vault usernames on the lock screen.
 */
object TransferNotificationHelper {

    private const val CHANNEL_ID = "zubrodrive_transfers"
    private const val NOTIFICATION_ID = 4401

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Encrypted Vault Transfers",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows encrypted upload and download progress without exposing file names."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun updateFromTransfers(context: Context, items: List<TransferItem>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val active = items.filter {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.ENCRYPTING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.FLOOD_WAIT
        }

        val nm = NotificationManagerCompat.from(context)
        if (active.isEmpty()) {
            nm.cancel(NOTIFICATION_ID)
            return
        }

        ensureChannel(context)
        val total = active.sumOf { it.totalBytes.coerceAtLeast(0L) }
        val done = active.sumOf { it.processedBytes.coerceAtLeast(0L) }
        val pct = if (total > 0L) ((done * 100L) / total).toInt().coerceIn(0, 100) else 0
        val hasFloodWait = active.any { it.status == TransferStatus.FLOOD_WAIT }

        val title = if (hasFloodWait) {
            "ZubroDrive · Rate limit pause (${active.size} queued)"
        } else {
            "ZubroDrive · Encrypting & syncing ${active.size} item(s)"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("AES-256-GCM · $pct% complete")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setProgress(100, pct, total <= 0L)

        runCatching { nm.notify(NOTIFICATION_ID, builder.build()) }
    }

    fun clear(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }
}
