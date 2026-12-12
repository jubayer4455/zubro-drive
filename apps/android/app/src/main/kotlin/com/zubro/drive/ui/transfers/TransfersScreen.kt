package com.zubro.drive.ui.transfers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zubro.drive.data.db.TransferDirection
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.TransferStatus
import com.zubro.drive.ui.common.formatBytes
import com.zubro.drive.ui.theme.VaultAmber
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultDanger
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextDim
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun TransfersScreen(
    transfers: List<TransferItem>,
    pendingLockedDepositsCount: Int = 0,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onClearFinished: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(VaultCanvas)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Transfer Queue", style = MaterialTheme.typography.titleLarge, color = VaultTextPrimary)
                Text(
                    "SQLite persistent · Foreground DataSync · FloodWait safe",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextMuted
                )
            }
            if (transfers.any { it.status == TransferStatus.COMPLETED || it.status == TransferStatus.CANCELLED }) {
                TextButton(onClick = onClearFinished) {
                    Text("Clear Done", color = VaultTextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (pendingLockedDepositsCount > 0) {
            Surface(
                color = VaultSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$pendingLockedDepositsCount sealed background backup(s) staged while locked — syncing when Telegram connects.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextMuted,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (transfers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.SwapVert, contentDescription = null, tint = VaultTextDim, modifier = Modifier.size(44.dp))
                    Text("No active transfers", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                    Text(
                        "Uploads and decrypting downloads persist across restarts and run via Foreground Service.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(transfers, key = { it.id }) { item ->
                    TransferCard(item, onPause, onResume, onCancel)
                }
            }
        }
    }
}

@Composable
private fun TransferCard(
    item: TransferItem,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit
) {
    val accent = when (item.status) {
        TransferStatus.COMPLETED -> VaultEmerald
        TransferStatus.FAILED, TransferStatus.CANCELLED -> VaultDanger
        TransferStatus.FLOOD_WAIT, TransferStatus.PAUSED -> VaultAmber
        else -> VaultEmerald
    }

    val speedSuffix = if (item.speedBytesPerSec > 0L && item.status == TransferStatus.RUNNING) {
        " · ${formatBytes(item.speedBytesPerSec)}/s"
    } else ""

    Surface(
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = if (item.direction == TransferDirection.UPLOAD) Icons.Outlined.CloudUpload else Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = accent
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, color = VaultTextPrimary)
                    Text(
                        "${item.status.name} · Chunk ${item.currentChunk}/${item.totalChunks} · ${formatBytes(item.processedBytes)}/${formatBytes(item.totalBytes)}$speedSuffix",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = accent
                    )
                }

                when (item.status) {
                    TransferStatus.RUNNING, TransferStatus.ENCRYPTING, TransferStatus.QUEUED -> {
                        IconButton(onClick = { onPause(item.id) }) {
                            Icon(Icons.Outlined.Pause, contentDescription = "Pause", tint = VaultTextPrimary)
                        }
                        IconButton(onClick = { onCancel(item.id) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = VaultTextMuted)
                        }
                    }
                    TransferStatus.PAUSED, TransferStatus.FAILED -> {
                        IconButton(onClick = { onResume(item.id) }) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume", tint = VaultTextPrimary)
                        }
                        IconButton(onClick = { onCancel(item.id) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = VaultTextMuted)
                        }
                    }
                    else -> Unit
                }
            }

            if (item.status != TransferStatus.COMPLETED && item.status != TransferStatus.CANCELLED) {
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                    color = accent,
                    trackColor = VaultBorder
                )
            }

            if (!item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.status == TransferStatus.COMPLETED) VaultTextMuted else accent
                )
            }
        }
    }
}
