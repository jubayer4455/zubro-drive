package com.zubro.drive.ui.photos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.ui.common.formatDateGroupHeader
import com.zubro.drive.ui.common.formatDuration
import com.zubro.drive.ui.drive.EncryptedFileThumbnail
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultOnAccent
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultTextDim
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun PhotosTimelineScreen(
    mediaFiles: List<VaultFile>,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    onOpenFile: (VaultFile) -> Unit,
    onScanFreeUpSpace: () -> Unit
) {
    if (mediaFiles.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().background(VaultCanvas).padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = VaultTextDim, modifier = Modifier.size(44.dp))
                Text("No Photos or Videos Yet", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                Text(
                    "Uploaded or auto-backed-up media appears here in original lossless quality, grouped by month.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextMuted
                )
            }
        }
        return
    }

    val grouped = remember(mediaFiles) {
        mediaFiles.groupBy { formatDateGroupHeader(it.createdAtMs) }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().background(VaultCanvas),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        item(key = "hdr_space_cleaner", span = { GridItemSpan(3) }) {
            Surface(
                color = VaultSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, tint = VaultTextPrimary, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Free Up Phone Storage", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Remove local gallery duplicates already verified in Telegram", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                    }
                    OutlinedButton(
                        onClick = onScanFreeUpSpace,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Spacer(Modifier.width(2.dp))
                        Text("Scan", color = VaultTextPrimary)
                    }
                }
            }
        }

        grouped.forEach { (monthTitle, itemsInMonth) ->
            item(key = "hdr_$monthTitle", span = { GridItemSpan(3) }) {
                Text(
                    text = "$monthTitle (${itemsInMonth.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = VaultTextPrimary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp, start = 4.dp)
                )
            }
            items(itemsInMonth, key = { it.id }) { media ->
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenFile(media) }
                ) {
                    EncryptedFileThumbnail(file = media, loadThumbBytes = loadThumbBytes, modifier = Modifier.fillMaxSize())
                    if (media.keepOffline) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                            color = VaultEmerald,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.OfflinePin,
                                contentDescription = "Offline pinned",
                                tint = VaultOnAccent,
                                modifier = Modifier.padding(2.dp).size(12.dp)
                            )
                        }
                    }
                    if (media.durationMs > 0L) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                            color = VaultEmerald.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = formatDuration(media.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = VaultOnAccent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
