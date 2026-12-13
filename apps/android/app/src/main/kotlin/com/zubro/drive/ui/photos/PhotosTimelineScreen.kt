package com.zubro.drive.ui.photos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotosTimelineScreen(
    mediaFiles: List<VaultFile>,
    selectedPhotoIds: Set<String>,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    onOpenFile: (VaultFile) -> Unit,
    onToggleSelectPhoto: (String) -> Unit,
    onSelectAllPhotos: () -> Unit,
    onClearPhotoSelection: () -> Unit,
    onDownloadSelectedPhotos: () -> Unit,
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

    val isSelecting = selectedPhotoIds.isNotEmpty()
    val grouped = remember(mediaFiles) {
        mediaFiles.groupBy { formatDateGroupHeader(it.createdAtMs) }
    }

    Column(modifier = Modifier.fillMaxSize().background(VaultCanvas)) {
        if (isSelecting) {
            Surface(
                color = VaultEmerald,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClearPhotoSelection) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = VaultOnAccent)
                    }
                    Text(
                        text = "${selectedPhotoIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultOnAccent,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onSelectAllPhotos) {
                        Icon(Icons.Outlined.SelectAll, contentDescription = "Select all", tint = VaultOnAccent)
                    }
                    IconButton(onClick = onDownloadSelectedPhotos) {
                        Icon(Icons.Outlined.Download, contentDescription = "Download selected", tint = VaultOnAccent)
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (!isSelecting) {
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null, tint = VaultTextPrimary, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Photos & Videos (${mediaFiles.size})", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text("Long-press to multi-select & download", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                            }
                            OutlinedButton(
                                onClick = { mediaFiles.firstOrNull()?.let { onToggleSelectPhoto(it.id) } },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VaultBorder)
                            ) {
                                Text("Select", color = VaultTextPrimary)
                            }
                            OutlinedButton(
                                onClick = onScanFreeUpSpace,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VaultBorder)
                            ) {
                                Text("Clean", color = VaultTextPrimary)
                            }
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
                    val isSelected = media.id in selectedPhotoIds
                    Surface(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = {
                                    if (isSelecting) onToggleSelectPhoto(media.id)
                                    else onOpenFile(media)
                                },
                                onLongClick = { onToggleSelectPhoto(media.id) }
                            ),
                        shape = RoundedCornerShape(10.dp),
                        border = if (isSelected) BorderStroke(2.5.dp, VaultEmerald) else null
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            EncryptedFileThumbnail(file = media, loadThumbBytes = loadThumbBytes, modifier = Modifier.fillMaxSize())

                            if (isSelecting) {
                                Surface(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                                    color = if (isSelected) VaultEmerald else VaultCanvas.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(99.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = if (isSelected) VaultOnAccent else VaultTextPrimary,
                                        modifier = Modifier.padding(2.dp).size(16.dp)
                                    )
                                }
                            } else if (media.keepOffline) {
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
    }
}
