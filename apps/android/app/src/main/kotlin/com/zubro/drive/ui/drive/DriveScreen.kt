package com.zubro.drive.ui.drive

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VideoFile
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
import com.zubro.drive.data.db.EncryptedNote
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
import com.zubro.drive.ui.theme.VaultOnAccent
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
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = VaultEmerald.copy(alpha = 0.85f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayCircleOutline,
                        contentDescription = "Video",
                        tint = VaultOnAccent,
                        modifier = Modifier.padding(4.dp).size(22.dp)
                    )
                }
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
    onDownloadFile: (VaultFile) -> Unit,
    onRenameFile: (VaultFile, String) -> Unit,
    onMoveFile: (VaultFile, String?) -> Unit,
    onToggleStarFile: (VaultFile) -> Unit,
    onToggleKeepOffline: (VaultFile) -> Unit,
    onExportSharePack: (List<VaultFile>) -> Unit,
    onImportSharePack: () -> Unit,
    onTrashFile: (VaultFile) -> Unit,
    onRestoreFile: (VaultFile) -> Unit,
    onDeleteFileForever: (VaultFile) -> Unit,
    onSaveNote: (noteId: String?, title: String, content: String, isPinned: Boolean) -> Unit,
    onTogglePinNote: (EncryptedNote) -> Unit,
    onTrashNote: (EncryptedNote) -> Unit,
    onRestoreNote: (EncryptedNote) -> Unit,
    onDeleteNoteForever: (EncryptedNote) -> Unit,
    onEmptyTrash: () -> Unit,
    onToggleSelectFolder: (String) -> Unit,
    onToggleSelectFile: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchMoveFiles: (String?) -> Unit,
    onBatchDownloadFiles: () -> Unit,
    onBatchStar: () -> Unit,
    onBatchTrash: () -> Unit,
    onBatchRestore: () -> Unit,
    onBatchDeleteForever: () -> Unit,
    onPickFilesToUpload: () -> Unit,
    onGoToTelegramSetup: () -> Unit
) {
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<EncryptedNote?>(null) }
    var creatingNote by remember { mutableStateOf(false) }
    var renameTargetFile by remember { mutableStateOf<VaultFile?>(null) }
    var renameTargetFolder by remember { mutableStateOf<VaultFolder?>(null) }
    var moveTargetFile by remember { mutableStateOf<VaultFile?>(null) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var infoTargetFile by remember { mutableStateOf<VaultFile?>(null) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(VaultCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Selection bar OR Search bar
            if (state.isSelectionMode) {
                Surface(
                    color = VaultEmerald,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel selection", tint = VaultOnAccent)
                        }
                        Text(
                            text = "${state.selectedCount} selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultOnAccent,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onSelectAll) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Select all", tint = VaultOnAccent)
                        }
                        if (state.filter == DriveFilter.TRASH) {
                            IconButton(onClick = onBatchRestore) {
                                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = VaultOnAccent)
                            }
                            IconButton(onClick = onBatchDeleteForever) {
                                Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete Forever", tint = VaultOnAccent)
                            }
                        } else {
                            if (state.selectedFileIds.isNotEmpty()) {
                                IconButton(onClick = onBatchDownloadFiles) {
                                    Icon(Icons.Outlined.Download, contentDescription = "Download selected", tint = VaultOnAccent)
                                }
                                IconButton(
                                    onClick = {
                                        val selectedFiles = state.visibleFiles.filter { it.id in state.selectedFileIds }
                                        onExportSharePack(selectedFiles)
                                    }
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Share .zdpack", tint = VaultOnAccent)
                                }
                                IconButton(onClick = { showBatchMoveDialog = true }) {
                                    Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = "Move", tint = VaultOnAccent)
                                }
                            }
                            IconButton(onClick = onBatchStar) {
                                Icon(Icons.Outlined.Star, contentDescription = "Star", tint = VaultOnAccent)
                            }
                            IconButton(onClick = onBatchTrash) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Trash", tint = VaultOnAccent)
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search files, notes & OCR text...", maxLines = 1) },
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
                            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort / Actions", tint = VaultTextPrimary)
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
                            DropdownMenuItem(
                                text = { Text("Import Shared .zdpack") },
                                leadingIcon = { Icon(Icons.Outlined.UploadFile, null) },
                                onClick = { sortMenuOpen = false; onImportSharePack() }
                            )
                        }
                    }

                    IconButton(onClick = onToggleGridView) {
                        Icon(
                            imageVector = if (state.isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                            contentDescription = "Toggle Grid/List",
                            tint = VaultTextPrimary
                        )
                    }
                }
            }

            // Filter chips (Monochrome White & Black)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    DriveFilter.ALL to "All",
                    DriveFilter.NOTES to "Notes",
                    DriveFilter.OFFLINE to "Offline",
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
                        label = { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultEmerald,
                            selectedLabelColor = VaultOnAccent,
                            containerColor = VaultSurface,
                            labelColor = VaultTextMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = VaultBorder,
                            selectedBorderColor = VaultEmerald
                        )
                    )
                }
            }

            // Empty Trash bar
            if (state.filter == DriveFilter.TRASH &&
                (state.visibleFiles.isNotEmpty() || state.visibleFolders.isNotEmpty() || state.visibleNotes.isNotEmpty())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.visibleFiles.size} file(s), ${state.visibleFolders.size} folder(s), ${state.visibleNotes.size} note(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                    TextButton(onClick = { showEmptyTrashConfirm = true }) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = VaultDanger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Empty Trash", color = VaultDanger, fontWeight = FontWeight.SemiBold)
                    }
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
                        color = if (state.currentFolderId == null) VaultSurface else VaultCanvas,
                        shape = RoundedCornerShape(8.dp),
                        border = if (state.currentFolderId == null) BorderStroke(1.dp, VaultBorder) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Home, contentDescription = "Root", modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                            Text("Vault", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = VaultTextPrimary)
                        }
                    }
                    state.folderPath.forEach { folder ->
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = VaultTextDim, modifier = Modifier.size(16.dp))
                        Surface(
                            modifier = Modifier.clickable { onOpenFolder(folder.id) },
                            color = if (folder.id == state.currentFolderId) VaultSurface else VaultCanvas,
                            shape = RoundedCornerShape(8.dp),
                            border = if (folder.id == state.currentFolderId) BorderStroke(1.dp, VaultBorder) else null
                        ) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Connect Telegram prompt banner
            if (!state.isDecoyMode && state.activeProfile?.vaultChatId == 0L) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    color = VaultSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Connect Telegram Cloud", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                            Text("Bind a Private Channel to sync files beyond this device.", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onGoToTelegramSetup,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VaultEmerald)
                        ) {
                            Text("Connect", color = VaultTextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            val allEmpty = state.visibleFolders.isEmpty() && state.visibleFiles.isEmpty() && state.visibleNotes.isEmpty()
            if (allEmpty) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (state.filter == DriveFilter.TRASH) Icons.Outlined.DeleteOutline
                            else if (state.filter == DriveFilter.NOTES) Icons.AutoMirrored.Outlined.StickyNote2
                            else if (state.filter == DriveFilter.OFFLINE) Icons.Outlined.OfflinePin
                            else Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = VaultTextDim,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = when (state.filter) {
                                DriveFilter.TRASH -> "Trash is empty"
                                DriveFilter.NOTES -> "No encrypted notes yet"
                                DriveFilter.OFFLINE -> "No offline-pinned files"
                                else -> "No items in this folder"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = when (state.filter) {
                                DriveFilter.NOTES -> "Tap New Note to save encrypted passwords, keys, or personal notes locally."
                                DriveFilter.OFFLINE -> "Pin any document or photo via its menu or viewer to access it without internet."
                                DriveFilter.TRASH -> "Deleted items stay here until wiped permanently."
                                else -> "Tap Upload to encrypt files to Telegram or add notes & folders cleanly."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextMuted
                        )
                    }
                }
            } else if (state.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.visibleNotes.isNotEmpty()) {
                        items(state.visibleNotes, key = { "note_${it.id}" }) { note ->
                            NoteCard(
                                note = note,
                                inTrash = state.filter == DriveFilter.TRASH,
                                onClick = { if (!note.isTrashed) editingNote = note },
                                onTogglePin = { onTogglePinNote(note) },
                                onTrash = { onTrashNote(note) },
                                onRestore = { onRestoreNote(note) },
                                onDeleteForever = { onDeleteNoteForever(note) }
                            )
                        }
                    }

                    if (state.visibleFolders.isNotEmpty()) {
                        items(state.visibleFolders, key = { "fld_${it.id}" }) { folder ->
                            val isSelected = folder.id in state.selectedFolderIds
                            FolderGridCard(
                                folder = folder,
                                isSelected = isSelected,
                                inTrash = state.filter == DriveFilter.TRASH,
                                onClick = {
                                    if (state.isSelectionMode) onToggleSelectFolder(folder.id)
                                    else if (!folder.isTrashed) onOpenFolder(folder.id)
                                },
                                onLongClick = { onToggleSelectFolder(folder.id) },
                                onRename = { renameTargetFolder = folder },
                                onToggleStar = { onToggleStarFolder(folder) },
                                onTrash = { onTrashFolder(folder) },
                                onRestore = { onRestoreFolder(folder) },
                                onDeleteForever = { onDeleteFolderForever(folder) }
                            )
                        }
                    }

                    if (state.visibleFiles.isNotEmpty()) {
                        if (state.visibleFolders.isNotEmpty() || state.visibleNotes.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(2.dp)) }
                        }
                        items(state.visibleFiles, key = { "fil_${it.id}" }) { file ->
                            val isSelected = file.id in state.selectedFileIds
                            FileGridCard(
                                file = file,
                                isSelected = isSelected,
                                loadThumbBytes = loadThumbBytes,
                                inTrash = state.filter == DriveFilter.TRASH,
                                onClick = {
                                    if (state.isSelectionMode) onToggleSelectFile(file.id)
                                    else if (!file.isTrashed) onOpenFile(file)
                                },
                                onLongClick = { onToggleSelectFile(file.id) },
                                onDownload = { onDownloadFile(file) },
                                onRename = { renameTargetFile = file },
                                onMove = { moveTargetFile = file },
                                onInfo = { infoTargetFile = file },
                                onToggleStar = { onToggleStarFile(file) },
                                onToggleKeepOffline = { onToggleKeepOffline(file) },
                                onExportSharePack = { onExportSharePack(listOf(file)) },
                                onTrash = { onTrashFile(file) },
                                onRestore = { onRestoreFile(file) },
                                onDeleteForever = { onDeleteFileForever(file) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.visibleNotes, key = { "note_${it.id}" }) { note ->
                        NoteCard(
                            note = note,
                            inTrash = state.filter == DriveFilter.TRASH,
                            onClick = { if (!note.isTrashed) editingNote = note },
                            onTogglePin = { onTogglePinNote(note) },
                            onTrash = { onTrashNote(note) },
                            onRestore = { onRestoreNote(note) },
                            onDeleteForever = { onDeleteNoteForever(note) }
                        )
                    }
                    items(state.visibleFolders, key = { "fld_${it.id}" }) { folder ->
                        val isSelected = folder.id in state.selectedFolderIds
                        FolderGridCard(
                            folder = folder,
                            isSelected = isSelected,
                            inTrash = state.filter == DriveFilter.TRASH,
                            onClick = {
                                if (state.isSelectionMode) onToggleSelectFolder(folder.id)
                                else if (!folder.isTrashed) onOpenFolder(folder.id)
                            },
                            onLongClick = { onToggleSelectFolder(folder.id) },
                            onRename = { renameTargetFolder = folder },
                            onToggleStar = { onToggleStarFolder(folder) },
                            onTrash = { onTrashFolder(folder) },
                            onRestore = { onRestoreFolder(folder) },
                            onDeleteForever = { onDeleteFolderForever(folder) }
                        )
                    }
                    items(state.visibleFiles, key = { "fil_${it.id}" }) { file ->
                        val isSelected = file.id in state.selectedFileIds
                        FileListRow(
                            file = file,
                            isSelected = isSelected,
                            loadThumbBytes = loadThumbBytes,
                            inTrash = state.filter == DriveFilter.TRASH,
                            onClick = {
                                if (state.isSelectionMode) onToggleSelectFile(file.id)
                                else if (!file.isTrashed) onOpenFile(file)
                            },
                            onLongClick = { onToggleSelectFile(file.id) },
                            onDownload = { onDownloadFile(file) },
                            onRename = { renameTargetFile = file },
                            onMove = { moveTargetFile = file },
                            onInfo = { infoTargetFile = file },
                            onToggleStar = { onToggleStarFile(file) },
                            onToggleKeepOffline = { onToggleKeepOffline(file) },
                            onExportSharePack = { onExportSharePack(listOf(file)) },
                            onTrash = { onTrashFile(file) },
                            onRestore = { onRestoreFile(file) },
                            onDeleteForever = { onDeleteFileForever(file) }
                        )
                    }
                }
            }
        }

        // Triple Action FAB Stack: New Note / New Folder / Upload
        if (state.filter != DriveFilter.TRASH && !state.isSelectionMode) {
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { creatingNote = true },
                    containerColor = VaultSurfaceElevated,
                    contentColor = VaultTextPrimary
                ) {
                    Icon(Icons.AutoMirrored.Outlined.NoteAdd, contentDescription = "New encrypted note")
                }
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
                    contentColor = VaultOnAccent
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = "Upload files")
                }
            }
        }
    }

    // Encrypted Note Editor Dialog
    if (creatingNote || editingNote != null) {
        val current = editingNote
        var title by remember(current?.id) { mutableStateOf(current?.title ?: "") }
        var body by remember(current?.id) { mutableStateOf(current?.content ?: "") }
        var pinned by remember(current?.id) { mutableStateOf(current?.isPinned ?: false) }
        AlertDialog(
            onDismissRequest = { creatingNote = false; editingNote = null },
            containerColor = VaultSurfaceElevated,
            title = { Text(if (current == null) "New Encrypted Note" else "Edit Encrypted Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Encrypted Body (stored AES-256 in SQLite & .zdidx)") },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveNote(current?.id, title, body, pinned)
                        creatingNote = false
                        editingNote = null
                    },
                    enabled = title.isNotBlank() || body.isNotBlank()
                ) {
                    Text("Save Note", color = VaultTextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { creatingNote = false; editingNote = null }) {
                    Text("Cancel", color = VaultTextMuted)
                }
            }
        )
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
                    onClick = { onCreateFolder(name); showNewFolderDialog = false },
                    enabled = name.isNotBlank()
                ) { Text("Create", color = VaultTextPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    renameTargetFile?.let { file ->
        var newName by remember(file.id) { mutableStateOf(file.name) }
        AlertDialog(
            onDismissRequest = { renameTargetFile = null },
            containerColor = VaultSurfaceElevated,
            title = { Text("Rename File") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = { onRenameFile(file, newName); renameTargetFile = null }) {
                    Text("Save", color = VaultTextPrimary, fontWeight = FontWeight.Bold)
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
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = { onRenameFolder(folder, newName); renameTargetFolder = null }) {
                    Text("Save", color = VaultTextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { renameTargetFolder = null }) { Text("Cancel") } }
        )
    }

    moveTargetFile?.let { file ->
        MoveDestinationDialog(
            title = "Move '${file.name}'",
            folders = state.allActiveFolders,
            onSelectFolder = { dest -> onMoveFile(file, dest); moveTargetFile = null },
            onDismiss = { moveTargetFile = null }
        )
    }

    if (showBatchMoveDialog) {
        MoveDestinationDialog(
            title = "Move ${state.selectedFileIds.size} selected file(s)",
            folders = state.allActiveFolders,
            onSelectFolder = { dest -> onBatchMoveFiles(dest); showBatchMoveDialog = false },
            onDismiss = { showBatchMoveDialog = false }
        )
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            containerColor = VaultSurfaceElevated,
            title = { Text("Empty Trash Permanently?") },
            text = { Text("This deletes all trashed files, notes, and offline copies from your vault and Telegram channel.", color = VaultTextMuted) },
            confirmButton = {
                TextButton(onClick = { onEmptyTrash(); showEmptyTrashConfirm = false }) {
                    Text("Delete All", color = VaultDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showEmptyTrashConfirm = false }) { Text("Cancel") } }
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
                    Text("Encryption: AES-256-GCM (${file.chunks.size} chunk(s))", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Offline Vault: ${if (file.keepOffline) "Pinned locally (.zdv)" else "Cloud only"}", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                    if (file.encryptionKeyId.isNotBlank()) {
                        Text("Keyring ID: ${file.encryptionKeyId}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = VaultTextMuted)
                    }
                    if (file.ocrText.isNotBlank()) {
                        Text("OCR Indexed Preview:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(file.ocrText.take(180), style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                    }
                    Text("SHA-256: ${file.sha256.take(24)}...", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = VaultTextMuted)
                    Text("Uploaded: ${formatDateShort(file.createdAtMs)}", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                }
            },
            confirmButton = { TextButton(onClick = { infoTargetFile = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun NoteCard(
    note: EncryptedNote,
    inTrash: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (note.isPinned) VaultEmerald else VaultBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.StickyNote2, contentDescription = null, tint = VaultTextPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (note.isPinned) {
                    Icon(Icons.Outlined.PushPin, contentDescription = "Pinned", tint = VaultTextPrimary, modifier = Modifier.size(15.dp))
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Menu", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (!inTrash) {
                            DropdownMenuItem(
                                text = { Text(if (note.isPinned) "Unpin" else "Pin") },
                                onClick = { menuOpen = false; onTogglePin() }
                            )
                            DropdownMenuItem(
                                text = { Text("Move to Trash") },
                                onClick = { menuOpen = false; onTrash() }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Restore") },
                                onClick = { menuOpen = false; onRestore() }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Forever", color = VaultDanger) },
                                onClick = { menuOpen = false; onDeleteForever() }
                            )
                        }
                    }
                }
            }
            if (note.content.isNotBlank()) {
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text("AES-256 Note · ${formatDateShort(note.updatedAtMs)}", style = MaterialTheme.typography.labelMedium, color = VaultTextDim)
        }
    }
}

@Composable
private fun MoveDestinationDialog(
    title: String,
    folders: List<VaultFolder>,
    onSelectFolder: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VaultSurfaceElevated,
        title = { Text(title) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onSelectFolder(null) },
                        color = VaultSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) { Text("Root Vault", modifier = Modifier.padding(12.dp)) }
                }
                items(folders, key = { it.id }) { f ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onSelectFolder(f.id) },
                        color = VaultSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) { Text(f.name, modifier = Modifier.padding(12.dp)) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGridCard(
    folder: VaultFolder,
    isSelected: Boolean,
    inTrash: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onToggleStar: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) VaultEmerald else VaultBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.Folder,
                contentDescription = null,
                tint = VaultTextPrimary,
                modifier = Modifier.size(22.dp)
            )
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    file: VaultFile,
    isSelected: Boolean,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    inTrash: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleKeepOffline: () -> Unit,
    onExportSharePack: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) VaultEmerald else VaultBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            ) {
                EncryptedFileThumbnail(file = file, loadThumbBytes = loadThumbBytes, modifier = Modifier.fillMaxSize())
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Selected",
                        tint = VaultEmerald,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp)
                    )
                } else if (file.keepOffline) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                        color = VaultEmerald,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.OfflinePin,
                            contentDescription = "Offline pinned",
                            tint = VaultOnAccent,
                            modifier = Modifier.padding(3.dp).size(13.dp)
                        )
                    }
                }
                if (file.durationMs > 0L) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                        color = VaultEmerald.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = formatDuration(file.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = VaultOnAccent,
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
                    FileContextMenu(
                        menuOpen, { menuOpen = false }, file.isStarred, file.keepOffline, inTrash,
                        onDownload, onRename, onMove, onInfo, onToggleStar, onToggleKeepOffline, onExportSharePack, onTrash, onRestore, onDeleteForever
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    file: VaultFile,
    isSelected: Boolean,
    loadThumbBytes: (VaultFile) -> ByteArray?,
    inTrash: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleKeepOffline: () -> Unit,
    onExportSharePack: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) VaultEmerald else VaultBorder)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isSelected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = VaultEmerald, modifier = Modifier.size(28.dp))
            } else {
                EncryptedFileThumbnail(
                    file = file,
                    loadThumbBytes = loadThumbBytes,
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                Text("${formatBytes(file.sizeBytes)} · ${formatDateShort(file.createdAtMs)}", style = MaterialTheme.typography.labelMedium, color = VaultTextMuted)
            }
            if (file.keepOffline) {
                Icon(Icons.Outlined.OfflinePin, contentDescription = "Offline pinned", tint = VaultTextPrimary, modifier = Modifier.size(16.dp))
            }
            if (file.isStarred) {
                Icon(Icons.Outlined.Star, contentDescription = null, tint = VaultAmber, modifier = Modifier.size(16.dp))
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                }
                FileContextMenu(
                    menuOpen, { menuOpen = false }, file.isStarred, file.keepOffline, inTrash,
                    onDownload, onRename, onMove, onInfo, onToggleStar, onToggleKeepOffline, onExportSharePack, onTrash, onRestore, onDeleteForever
                )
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
    keepOffline: Boolean,
    inTrash: Boolean,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleKeepOffline: () -> Unit,
    onExportSharePack: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!inTrash) {
            DropdownMenuItem(text = { Text("Download to Phone") }, leadingIcon = { Icon(Icons.Outlined.Download, null) }, onClick = { onDismiss(); onDownload() })
            DropdownMenuItem(text = { Text("Details, OCR & Hash") }, leadingIcon = { Icon(Icons.Outlined.Info, null) }, onClick = { onDismiss(); onInfo() })
            DropdownMenuItem(
                text = { Text(if (keepOffline) "Remove Offline Pin" else "Keep Offline (Encrypted)") },
                leadingIcon = { Icon(Icons.Outlined.OfflinePin, null) },
                onClick = { onDismiss(); onToggleKeepOffline() }
            )
            DropdownMenuItem(text = { Text("Export Share Pack (.zdpack)") }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = { onDismiss(); onExportSharePack() })
            DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { onDismiss(); onRename() })
            DropdownMenuItem(text = { Text("Move to Folder") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null) }, onClick = { onDismiss(); onMove() })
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
