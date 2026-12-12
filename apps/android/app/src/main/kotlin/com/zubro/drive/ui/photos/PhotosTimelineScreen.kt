package com.zubro.drive.ui.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.ui.common.formatDateGroupHeader
import com.zubro.drive.ui.common.formatDuration
import com.zubro.drive.ui.drive.EncryptedFileThumbnail
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultTextDim
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun PhotosTimelineScreen(
    mediaFiles: List<VaultFile>,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    onOpenFile: (VaultFile) -> Unit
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
                    "Uploaded or auto-backed-up media appears here in original quality, grouped by month.",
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
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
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
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenFile(media) }
                ) {
                    EncryptedFileThumbnail(file = media, loadThumbBytes = loadThumbBytes, modifier = Modifier.fillMaxSize())
                    if (media.durationMs > 0L) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                            color = VaultCanvas.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = formatDuration(media.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
