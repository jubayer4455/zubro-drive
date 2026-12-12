package com.zubro.drive.ui.drive

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zubro.drive.DriveFilter
import com.zubro.drive.DriveUiState
import com.zubro.drive.SortOption
import com.zubro.drive.data.db.MediaCategory
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.data.db.VaultFolder
import com.zubro.drive.ui.common.formatBytes
import com.zubro.drive.ui.common.formatDateShort
import com.zubro.drive.ui.common.formatDuration
import com.zubro.drive.ui.theme.VaultAmber
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultDanger
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultEmeraldContainer
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextDim
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun EncryptedFileThumbnail(
    file: VaultFile,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    modifier: Modifier = Modifier
) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = file.id, key2 = file.localThumbFile) {
        value = withContext(Dispatchers.IO) {
            val bytes = loadThumbBytes(file) ?: return@withContext null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }

    Box(
        modifier = modifier.background(VaultSurface),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp!!,
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (file.category == MediaCategory.VIDEO) {
                Icon(
                    imageVector = Icons.Outlined.PlayCircleOutline,
                    contentDescription = "Video",
                    tint = VaultTextPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }
        } else {
            Icon(
                imageVector = iconForFile(file),
                contentDescription = null,
                tint = VaultTextMuted,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

fun iconForFile(file: VaultFile): ImageVector = when (file.category) {
    MediaCategory.IMAGE -> Icons.Outlined.Image
    MediaCategory.VIDEO -> Icons.Outlined.VideoFile
    MediaCategory.AUDIO -> Icons.Outlined.AudioFile
    MediaCategory.DOCUMENT -> Icons.Outlined.Description
    MediaCategory.ARCHIVE -> Icons.Outlined.FolderZip
    MediaCategory.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

@Composable
fun DriveScreen(
    state: DriveUiState,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    onSearchChange: (String) -> Unit,
    onFilterChange: (DriveFilter) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleGridView: () -> Unit,
    onOpenFolder: (String?) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (VaultFolder, String) -> Unit,
    onToggleStarFolder: (VaultFolder) -> Unit,
    onTrashFolder: (VaultFolder) -> Unit,
    onRestoreFolder: (VaultFolder) -> Unit,
    onDeleteFolderForever: (VaultFolder) -> Unit,
    onOpenFile: (VaultFile) -> Unit,
    onRenameFile: (VaultFile, String) -> Unit,
    onMoveFile: (VaultFile, String?) -> Unit,
    onToggleStarFile: (VaultFile) -> Unit,
    onTrashFile: (VaultFile) -> Unit,
    onRestoreFile: (VaultFile) -> Unit,
    onDeleteFileForever: (VaultFile) -> Unit,
    onPickFilesToUpload: () -> Unit,
    onGoToTelegramSetup: () -> Unit
) {
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTargetFile by remember { mutableStateOf<VaultFile?>(null) }
    var renameTargetFolder by remember { mutableStateOf<VaultFolder?>(null) }
    var moveTargetFile by remember { mutableStateOf<VaultFile?>(null) }
    var infoTargetFile by remember { mutableStateOf<VaultFile?>(null) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val allActiveFolders = remember(state.visibleFolders, state.folderPath) {
        (state.folderPath + state.visibleFolders).distinctBy { it.id }
    }

    Box(modifier = Modifier.fillMaxSize().background(VaultCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search & Quick controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search encrypted files...", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )

                Box {
                    IconButton(onClick = { sortMenuOpen = true }) {
                        Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort", tint = VaultTextPrimary)
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Newest first") },
                            onClick = { onSortChange(SortOption.NEWEST); sortMenuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Name (A–Z)") },
                            onClick = { onSortChange(SortOption.NAME_ASC); sortMenuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Largest size") },
                            onClick = { onSortChange(SortOption.SIZE_DESC); sortMenuOpen = false }
                        )
                    }
                }

                IconButton(onClick = onToggleGridView) {
                    Icon(
                        imageVector = if (state.isGridView) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                        contentDescription = "Toggle Grid/List",
                        tint = VaultTextPrimary
                    )
                }
            }

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    DriveFilter.ALL to "All",
                    DriveFilter.STARRED to "Starred",
                    DriveFilter.IMAGES to "Images",
                    DriveFilter.VIDEOS to "Videos",
                    DriveFilter.DOCUMENTS to "Docs",
                    DriveFilter.AUDIO to "Audio",
                    DriveFilter.TRASH to "Trash"
                ).forEach { (f, label) ->
                    val selected = state.filter == f
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(f) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultEmeraldContainer,
                            selectedLabelColor = VaultEmerald
                        )
                    )
                }
            }

            // Breadcrumbs when inside ALL
            if (state.filter == DriveFilter.ALL && state.searchQuery.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.clickable { onOpenFolder(null) },
                        color = if (state.currentFolderId == null) VaultSurfaceElevated else VaultCanvas,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Home, contentDescription = "Root", modifier = Modifier.size(16.dp), tint = VaultEmerald)
                            Text("Vault", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    state.folderPath.forEach { folder ->
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = VaultTextDim, modifier = Modifier.size(16.dp))
                        Surface(
                            modifier = Modifier.clickable { onOpenFolder(folder.id) },
                            color = if (folder.id == state.currentFolderId) VaultSurfaceElevated else VaultCanvas,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Connect Telegram prompt banner if not bound yet
            if (state.activeProfile?.vaultChatId == 0L) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    color = VaultSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VaultAmber.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Telegram Vault Not Connected", style = MaterialTheme.typography.titleMedium, color = VaultAmber)
                            Text("Connect your Telegram account to upload encrypted backups.", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onGoToTelegramSetup, shape = RoundedCornerShape(10.dp)) {
                            Text("Connect")
                        }
                    }
                }
            }

            // Empty state
            if (state.visibleFolders.isEmpty() && state.visibleFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (state.filter == DriveFilter.TRASH) Icons.Outlined.DeleteOutline else Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = VaultTextDim,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (state.filter == DriveFilter.TRASH) "Trash is empty" else "No files here yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = if (state.filter == DriveFilter.TRASH) {
                                "Deleted items stay here until you wipe them permanently from Telegram."
                            } else {
                                "Tap Upload to encrypt & store original-quality photos, videos, or documents in Telegram."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextMuted
                        )
                    }
                }
            } else if (state.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.visibleFolders.isNotEmpty()) {
                        items(state.visibleFolders, key = { "fld_${it.id}" }) { folder ->
                            FolderGridCard(
                                folder = folder,
                                inTrash = state.filter == DriveFilter.TRASH,
                                onClick = { if (!folder.isTrashed) onOpenFolder(folder.id) },
                                onRename = { renameTargetFolder = folder },
                                onToggleStar = { onToggleStarFolder(folder) },
                                onTrash = { onTrashFolder(folder) },
                                onRestore = { onRestoreFolder(folder) },
                                onDeleteForever = { onDeleteFolderForever(folder) }
                            )
                        }
                    }

                    if (state.visibleFiles.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(Modifier.height(2.dp))
                        }
                        items(state.visibleFiles, key = { "fil_${it.id}" }) { file ->
                            FileGridCard(
                                file = file,
                                loadThumbBytes = loadThumbBytes,
                                inTrash = state.filter == DriveFilter.TRASH,
                                onClick = { if (!file.isTrashed) onOpenFile(file) },
                                onRename = { renameTargetFile = file },
                                onMove = { moveTargetFile = file },
                                onInfo = { infoTargetFile = file },
                                onToggleStar = { onToggleStarFile(file) },
                                onTrash = { onTrashFile(file) },
                                onRestore = { onRestoreFile(file) },
                                onDeleteForever = { onDeleteFileForever(file) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.visibleFolders, key = { "fld_${it.id}" }) { folder ->
                        FolderListRow(
                            folder = folder,
                            inTrash = state.filter == DriveFilter.TRASH,
                            onClick = { if (!folder.isTrashed) onOpenFolder(folder.id) },
                            onRename = { renameTargetFolder = folder },
                            onToggleStar = { onToggleStarFolder(folder) },
                            onTrash = { onTrashFolder(folder) },
                            onRestore = { onRestoreFolder(folder) },
                            onDeleteForever = { onDeleteFolderForever(folder) }
                        )
                    }
                    items(state.visibleFiles, key = { "fil_${it.id}" }) { file ->
                        FileListRow(
                            file = file,
                            loadThumbBytes = loadThumbBytes,
                            inTrash = state.filter == DriveFilter.TRASH,
                            onClick = { if (!file.isTrashed) onOpenFile(file) },
                            onRename = { renameTargetFile = file },
                            onMove = { moveTargetFile = file },
                            onInfo = { infoTargetFile = file },
                            onToggleStar = { onToggleStarFile(file) },
                            onTrash = { onTrashFile(file) },
                            onRestore = { onRestoreFile(file) },
                            onDeleteForever = { onDeleteFileForever(file) }
                        )
                    }
                }
            }
        }

        // Dual Action FABs
        if (state.filter != DriveFilter.TRASH) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { showNewFolderDialog = true },
                    containerColor = VaultSurfaceElevated,
                    contentColor = VaultTextPrimary
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder")
                }
                FloatingActionButton(
                    onClick = onPickFilesToUpload,
                    containerColor = VaultEmerald,
                    contentColor = VaultCanvas
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = "Upload files")
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = VaultSurfaceElevated,
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateFolder(name)
                        showNewFolderDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create", color = VaultEmerald) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTargetFile?.let { file ->
        var newName by remember(file.id) { mutableStateOf(file.name) }
        AlertDialog(
            onDismissRequest = { renameTargetFile = null },
            containerColor = VaultSurfaceElevated,
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = { onRenameFile(file, newName); renameTargetFile = null }) {
                    Text("Save", color = VaultEmerald)
                }
            },
            dismissButton = { TextButton(onClick = { renameTargetFile = null }) { Text("Cancel") } }
        )
    }

    renameTargetFolder?.let { folder ->
        var newName by remember(folder.id) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { renameTargetFolder = null },
            containerColor = VaultSurfaceElevated,
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = { onRenameFolder(folder, newName); renameTargetFolder = null }) {
                    Text("Save", color = VaultEmerald)
                }
            },
            dismissButton = { TextButton(onClick = { renameTargetFolder = null }) { Text("Cancel") } }
        )
    }

    moveTargetFile?.let { file ->
        AlertDialog(
            onDismissRequest = { moveTargetFile = null },
            containerColor = VaultSurfaceElevated,
            title = { Text("Move '${file.name}'") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onMoveFile(file, null); moveTargetFile = null },
                        color = VaultSurface,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Root Vault", modifier = Modifier.padding(12.dp))
                    }
                    allActiveFolders.forEach { f ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onMoveFile(file, f.id); moveTargetFile = null },
                            color = VaultSurface,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(f.name, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { moveTargetFile = null }) { Text("Cancel") } }
        )
    }

    infoTargetFile?.let { file ->
        AlertDialog(
            onDismissRequest = { infoTargetFile = null },
            containerColor = VaultSurfaceElevated,
            title = { Text("Encrypted File Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${file.name}", style = MaterialTheme.typography.bodyMedium)
                    Text("Size: ${formatBytes(file.sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                    Text("MIME: ${file.mimeType}", style = MaterialTheme.typography.bodyMedium)
                    Text("Encryption: AES-256-GCM (${file.chunks.size} chunk(s))", style = MaterialTheme.typography.bodyMedium, color = VaultEmerald)
                    Text("SHA-256: ${file.sha256.take(20)}...", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = VaultTextMuted)
                    Text("TG Channel ID: ${file.telegramChatId}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = VaultTextMuted)
                    Text("Uploaded: ${formatDateShort(file.createdAtMs)}", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                }
            },
            confirmButton = { TextButton(onClick = { infoTargetFile = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun FolderGridCard(
    folder: VaultFolder,
    inTrash: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onToggleStar: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = VaultAmber, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (folder.isStarred) {
                Icon(Icons.Outlined.Star, contentDescription = null, tint = VaultAmber, modifier = Modifier.size(16.dp))
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Menu", modifier = Modifier.size(18.dp))
                }
                FolderContextMenu(menuOpen, { menuOpen = false }, folder.isStarred, inTrash, onRename, onToggleStar, onTrash, onRestore, onDeleteForever)
            }
        }
    }
}

@Composable
private fun FolderListRow(
    folder: VaultFolder,
    inTrash: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onToggleStar: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    FolderGridCard(folder, inTrash, onClick, onRename, onToggleStar, onTrash, onRestore, onDeleteForever)
}

@Composable
private fun FileGridCard(
    file: VaultFile,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    inTrash: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onToggleStar: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            ) {
                EncryptedFileThumbnail(file = file, loadThumbBytes = loadThumbBytes, modifier = Modifier.fillMaxSize())
                if (file.durationMs > 0L) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                        color = VaultCanvas.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = formatDuration(file.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("${formatBytes(file.sizeBytes)} · AES-256", style = MaterialTheme.typography.labelMedium, color = VaultTextDim)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Options", modifier = Modifier.size(18.dp))
                    }
                    FileContextMenu(menuOpen, { menuOpen = false }, file.isStarred, inTrash, onRename, onMove, onInfo, onToggleStar, onTrash, onRestore, onDeleteForever)
                }
            }
        }
    }
}

@Composable
private fun FileListRow(
    file: VaultFile,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    inTrash: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onToggleStar: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EncryptedFileThumbnail(
                file = file,
                loadThumbBytes = loadThumbBytes,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                Text("${formatBytes(file.sizeBytes)} · ${formatDateShort(file.createdAtMs)}", style = MaterialTheme.typography.labelMedium, color = VaultTextMuted)
            }
            if (file.isStarred) {
                Icon(Icons.Outlined.Star, contentDescription = null, tint = VaultAmber, modifier = Modifier.size(16.dp))
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                }
                FileContextMenu(menuOpen, { menuOpen = false }, file.isStarred, inTrash, onRename, onMove, onInfo, onToggleStar, onTrash, onRestore, onDeleteForever)
            }
        }
    }
}

@Composable
private fun FolderContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isStarred: Boolean,
    inTrash: Boolean,
    onRename: () -> Unit,
    onToggleStar: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!inTrash) {
            DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { onDismiss(); onRename() })
            DropdownMenuItem(
                text = { Text(if (isStarred) "Unstar" else "Star") },
                leadingIcon = { Icon(if (isStarred) Icons.Outlined.Star else Icons.Outlined.StarOutline, null) },
                onClick = { onDismiss(); onToggleStar() }
            )
            DropdownMenuItem(text = { Text("Move to Trash") }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) }, onClick = { onDismiss(); onTrash() })
        } else {
            DropdownMenuItem(text = { Text("Restore") }, leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, null) }, onClick = { onDismiss(); onRestore() })
            DropdownMenuItem(text = { Text("Delete Forever", color = VaultDanger) }, leadingIcon = { Icon(Icons.Outlined.DeleteForever, null, tint = VaultDanger) }, onClick = { onDismiss(); onDeleteForever() })
        }
    }
}

@Composable
private fun FileContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isStarred: Boolean,
    inTrash: Boolean,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onToggleStar: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!inTrash) {
            DropdownMenuItem(text = { Text("Details & Hash") }, leadingIcon = { Icon(Icons.Outlined.Info, null) }, onClick = { onDismiss(); onInfo() })
            DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { onDismiss(); onRename() })
            DropdownMenuItem(text = { Text("Move to Folder") }, leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) }, onClick = { onDismiss(); onMove() })
            DropdownMenuItem(
                text = { Text(if (isStarred) "Unstar" else "Star") },
                leadingIcon = { Icon(if (isStarred) Icons.Outlined.Star else Icons.Outlined.StarOutline, null) },
                onClick = { onDismiss(); onToggleStar() }
            )
            DropdownMenuItem(text = { Text("Move to Trash") }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) }, onClick = { onDismiss(); onTrash() })
        } else {
            DropdownMenuItem(text = { Text("Restore") }, leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, null) }, onClick = { onDismiss(); onRestore() })
            DropdownMenuItem(text = { Text("Delete from Telegram", color = VaultDanger) }, leadingIcon = { Icon(Icons.Outlined.DeleteForever, null, tint = VaultDanger) }, onClick = { onDismiss(); onDeleteForever() })
        }
    }
}
