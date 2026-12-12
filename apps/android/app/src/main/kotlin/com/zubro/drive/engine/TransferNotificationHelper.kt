package com.zubro.drive.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.zubro.drive.MainActivity
import com.zubro.drive.R
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.TransferStatus

/**
 * Privacy-safe transfer status notification builder.
 * Never exposes filenames, folder names, or vault usernames on the lock screen.
 */
object TransferNotificationHelper {

    const val CHANNEL_ID = "zubrodrive_transfers"
    const val NOTIFICATION_ID = 4401

    fun ensureChannel(context: Context) {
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

    fun buildNotification(context: Context, items: List<TransferItem>): android.app.Notification {
        ensureChannel(context)
        val active = items.filter {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.ENCRYPTING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.FLOOD_WAIT
        }

        val total = active.sumOf { it.totalBytes.coerceAtLeast(0L) }
        val done = active.sumOf { it.processedBytes.coerceAtLeast(0L) }
        val pct = if (total > 0L) ((done * 100L) / total).toInt().coerceIn(0, 100) else 0
        val hasFloodWait = active.any { it.status == TransferStatus.FLOOD_WAIT }

        val title = when {
            active.isEmpty() -> "ZubroDrive · Sync complete"
            hasFloodWait -> "ZubroDrive · Rate limit pause (${active.size} queued)"
            else -> "ZubroDrive · AES-256 sync (${active.size} active)"
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            100,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(context, TransferForegroundService::class.java).apply {
            action = TransferForegroundService.ACTION_PAUSE_ALL
        }
        val pausePi = PendingIntent.getService(
            context,
            101,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("Encrypted transfer · $pct% complete")
            .setContentIntent(contentPi)
            .setOngoing(active.isNotEmpty())
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setProgress(100, pct, active.isNotEmpty() && total <= 0L)
            .apply {
                if (active.isNotEmpty()) {
                    addAction(0, "Pause All", pausePi)
                }
            }
            .build()
    }

    fun updateFromTransfers(context: Context, items: List<TransferItem>) {
        val active = items.filter {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.ENCRYPTING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.FLOOD_WAIT
        }
        TransferForegroundService.syncState(context, active.isNotEmpty())
    }

    fun clear(context: Context) {
        TransferForegroundService.syncState(context, hasActiveTransfers = false)
    }
}
