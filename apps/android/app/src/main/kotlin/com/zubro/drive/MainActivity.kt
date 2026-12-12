package com.zubro.drive

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.zubro.drive.data.db.TransferStatus
import com.zubro.drive.security.VaultSessionManager
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.ui.auth.VaultAuthScreen
import com.zubro.drive.ui.drive.DriveScreen
import com.zubro.drive.ui.photos.PhotosTimelineScreen
import com.zubro.drive.ui.settings.VaultSettingsScreen
import com.zubro.drive.ui.telegram.TelegramConnectPanel
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.ZubroDriveTheme
import com.zubro.drive.ui.transfers.TransfersScreen
import com.zubro.drive.ui.viewer.MediaViewerScreen
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        lifecycleScope.launch {
            VaultSessionManager.flagSecure.collect { secure ->
                if (secure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }

        setContent {
            ZubroDriveTheme {
                ZubroDriveRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> {
                val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(single)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) ?: emptyList()
                } else {
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: emptyList()
                }
            }
            else -> emptyList()
        }
        if (uris.isNotEmpty()) {
            viewModel.enqueuePendingShare(uris)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZubroDriveRoot(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var showTelegramConnectSheet by remember { mutableStateOf(false) }
    var pendingIndexExportPassword by remember { mutableStateOf("") }
    var pendingIndexImportPassword by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.uploadUris(uris)
        }
    }

    val exportIndexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pw = pendingIndexExportPassword
        pendingIndexExportPassword = ""
        if (uri != null && pw.isNotEmpty()) {
            viewModel.exportLocalRecoveryIndex(uri, pw)
        }
    }

    val importIndexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pw = pendingIndexImportPassword
        pendingIndexImportPassword = ""
        if (uri != null && pw.isNotEmpty()) {
            viewModel.importLocalRecoveryIndex(uri, pw)
        }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshDeviceBuckets()
    }

    LaunchedEffect(state.statusBanner, state.errorBanner) {
        val msg = state.errorBanner ?: state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHost.showSnackbar(msg)
            viewModel.clearBanners()
        }
    }

    val profile = state.activeProfile
    if (profile == null) {
        VaultAuthScreen(
            accounts = state.accounts,
            errorMessage = state.errorBanner,
            isBusy = state.isBusy,
            onCreateAccount = { u, d, p, h -> viewModel.createVaultAccount(u, d, p, h) },
            onUnlockPassword = { id, pw -> viewModel.unlockWithPassword(id, pw) },
            onUnlockBiometrics = { act, prof -> viewModel.unlockWithBiometrics(act, prof) },
            onDeleteAccount = { id -> viewModel.deleteAccount(id) },
            onDismissError = { viewModel.clearBanners() }
        )
        return
    }

    // Flush shared intents once Telegram vault channel is ready
    LaunchedEffect(profile.vaultChatId, state.pendingSharedUris) {
        if (profile.vaultChatId != 0L && state.pendingSharedUris.isNotEmpty() && state.tgAuthState is TgAuthState.Ready) {
            viewModel.flushPendingSharedUris()
        }
    }

    val canInterceptBack = state.selectedViewerFile != null ||
        showTelegramConnectSheet ||
        state.isSelectionMode ||
        state.searchQuery.isNotEmpty() ||
        (state.selectedTab == DriveTab.DRIVE && state.currentFolderId != null) ||
        state.selectedTab != DriveTab.DRIVE

    BackHandler(enabled = canInterceptBack) {
        when {
            state.selectedViewerFile != null -> viewModel.closeViewer()
            showTelegramConnectSheet -> showTelegramConnectSheet = false
            state.isSelectionMode -> viewModel.clearSelection()
            state.searchQuery.isNotEmpty() -> viewModel.setSearchQuery("")
            state.selectedTab == DriveTab.DRIVE && state.currentFolderId != null -> viewModel.navigateUpOneFolder()
            state.selectedTab != DriveTab.DRIVE -> viewModel.selectTab(DriveTab.DRIVE)
        }
    }

    val activeTransfersCount = state.transfers.count {
        it.status == TransferStatus.RUNNING ||
            it.status == TransferStatus.ENCRYPTING ||
            it.status == TransferStatus.QUEUED ||
            it.status == TransferStatus.FLOOD_WAIT
    }

    Box(modifier = Modifier.fillMaxSize().background(VaultCanvas)) {
        Scaffold(
            containerColor = VaultCanvas,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHost) { data ->
                    Snackbar(snackbarData = data, containerColor = VaultSurface)
                }
            },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = VaultSurface),
                    title = {
                        Column {
                            Text("ZubroDrive", style = MaterialTheme.typography.titleLarge)
                            val tgLabel = if (state.tgAuthState is TgAuthState.Ready && profile.vaultChatId != 0L) {
                                "@${profile.username} · ${profile.vaultChatTitle}"
                            } else {
                                "@${profile.username} · Connect Telegram"
                            }
                            Text(
                                text = tgLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = if (profile.vaultChatId != 0L) VaultEmerald else VaultTextMuted
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showTelegramConnectSheet = !showTelegramConnectSheet }) {
                            Icon(
                                imageVector = Icons.Outlined.CloudSync,
                                contentDescription = "Telegram Connection",
                                tint = if (state.tgAuthState is TgAuthState.Ready && profile.vaultChatId != 0L) VaultEmerald else VaultTextMuted
                            )
                        }
                        IconButton(onClick = { viewModel.lockVault() }) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Lock Vault")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(containerColor = VaultSurface) {
                    NavigationBarItem(
                        selected = !showTelegramConnectSheet && state.selectedTab == DriveTab.DRIVE,
                        onClick = { showTelegramConnectSheet = false; viewModel.selectTab(DriveTab.DRIVE) },
                        icon = { Icon(Icons.Outlined.Folder, null) },
                        label = { Text("Drive") }
                    )
                    NavigationBarItem(
                        selected = !showTelegramConnectSheet && state.selectedTab == DriveTab.PHOTOS,
                        onClick = { showTelegramConnectSheet = false; viewModel.selectTab(DriveTab.PHOTOS) },
                        icon = { Icon(Icons.Outlined.PhotoLibrary, null) },
                        label = { Text("Photos") }
                    )
                    NavigationBarItem(
                        selected = !showTelegramConnectSheet && state.selectedTab == DriveTab.TRANSFERS,
                        onClick = { showTelegramConnectSheet = false; viewModel.selectTab(DriveTab.TRANSFERS) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (activeTransfersCount > 0) {
                                        Badge { Text("$activeTransfersCount") }
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.SwapVert, null)
                            }
                        },
                        label = { Text("Queue") }
                    )
                    NavigationBarItem(
                        selected = !showTelegramConnectSheet && state.selectedTab == DriveTab.SETTINGS,
                        onClick = {
                            showTelegramConnectSheet = false
                            viewModel.selectTab(DriveTab.SETTINGS)
                            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                arrayOf(
                                    Manifest.permission.READ_MEDIA_IMAGES,
                                    Manifest.permission.READ_MEDIA_VIDEO,
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            } else {
                                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                            }
                            mediaPermissionLauncher.launch(perms)
                        },
                        icon = { Icon(Icons.Outlined.Settings, null) },
                        label = { Text("Vault") }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showTelegramConnectSheet) {
                    TelegramConnectPanel(
                        profile = profile,
                        authState = state.tgAuthState,
                        tgUser = state.tgUser,
                        candidateChannels = state.candidateChannels,
                        isBusy = state.isBusy,
                        onSaveApiCredentials = { id, hash -> viewModel.saveTelegramApiCredentials(id, hash) },
                        onResetApiCredentials = { viewModel.resetTelegramApiCredentials() },
                        onSendPhone = { viewModel.sendTelegramPhone(it) },
                        onVerifyOtp = { viewModel.submitTelegramOtp(it) },
                        onVerify2Fa = { viewModel.submitTelegram2Fa(it) },
                        onCreatePrivateChannel = { viewModel.createAndBindPrivateVaultChannel() },
                        onBindSavedMessages = {
                            viewModel.bindSavedMessages()
                            showTelegramConnectSheet = false
                        },
                        onSelectChannel = { ch ->
                            viewModel.selectExistingVaultChannel(ch)
                            showTelegramConnectSheet = false
                        },
                        onRestoreFromChannel = { cid, pw ->
                            viewModel.restoreVaultIndexFromTelegram(cid, pw)
                            showTelegramConnectSheet = false
                        }
                    )
                } else {
                    when (state.selectedTab) {
                        DriveTab.DRIVE -> DriveScreen(
                            state = state,
                            loadThumbBytes = { viewModel.loadThumbBytes(it) },
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            onFilterChange = { viewModel.setFilter(it) },
                            onSortChange = { viewModel.setSort(it) },
                            onToggleGridView = { viewModel.toggleGridView() },
                            onOpenFolder = { viewModel.openFolder(it) },
                            onCreateFolder = { viewModel.createFolder(it) },
                            onRenameFolder = { f, n -> viewModel.renameFolder(f, n) },
                            onToggleStarFolder = { viewModel.toggleStarFolder(it) },
                            onTrashFolder = { viewModel.trashFolder(it) },
                            onRestoreFolder = { viewModel.restoreFolder(it) },
                            onDeleteFolderForever = { viewModel.deleteFolderForever(it) },
                            onOpenFile = { viewModel.openFileInViewer(it) },
                            onRenameFile = { f, n -> viewModel.renameFile(f, n) },
                            onMoveFile = { f, dest -> viewModel.moveFile(f, dest) },
                            onToggleStarFile = { viewModel.toggleStarFile(it) },
                            onTrashFile = { viewModel.trashFile(it) },
                            onRestoreFile = { viewModel.restoreFile(it) },
                            onDeleteFileForever = { viewModel.deleteFileForever(it) },
                            onEmptyTrash = { viewModel.emptyTrash() },
                            onToggleSelectFolder = { viewModel.toggleFolderSelection(it) },
                            onToggleSelectFile = { viewModel.toggleFileSelection(it) },
                            onSelectAll = { viewModel.selectAllVisible() },
                            onClearSelection = { viewModel.clearSelection() },
                            onBatchMoveFiles = { viewModel.batchMoveSelectedFiles(it) },
                            onBatchStar = { viewModel.batchStarSelected() },
                            onBatchTrash = { viewModel.batchTrashSelected() },
                            onBatchRestore = { viewModel.batchRestoreSelected() },
                            onBatchDeleteForever = { viewModel.batchDeleteSelectedForever() },
                            onPickFilesToUpload = { filePicker.launch(arrayOf("*/*")) },
                            onGoToTelegramSetup = { showTelegramConnectSheet = true }
                        )

                        DriveTab.PHOTOS -> PhotosTimelineScreen(
                            mediaFiles = state.allPhotosAndVideos,
                            loadThumbBytes = { viewModel.loadThumbBytes(it) },
                            onOpenFile = { viewModel.openFileInViewer(it) }
                        )

                        DriveTab.TRANSFERS -> TransfersScreen(
                            transfers = state.transfers,
                            onPause = { viewModel.pauseTransfer(it) },
                            onResume = { viewModel.resumeTransfer(it) },
                            onCancel = { viewModel.cancelTransfer(it) },
                            onClearFinished = { viewModel.clearFinishedTransfers() }
                        )

                        DriveTab.SETTINGS -> VaultSettingsScreen(
                            state = state,
                            onToggleBiometrics = { act, en -> viewModel.toggleBiometrics(act, en) },
                            onChangeMasterPassword = { oldPw, newPw -> viewModel.changeMasterPassword(oldPw, newPw) },
                            onUpdateSecurityPrefs = { sec, mins -> viewModel.updateSecurityPrefs(sec, mins) },
                            onToggleBucket = { viewModel.toggleBucketBackup(it) },
                            onUpdateAutoBackupPrefs = { w, c, v -> viewModel.updateAutoBackupConstraints(w, c, v) },
                            onRunAutoBackupNow = { viewModel.runAutoBackupNow() },
                            onBackupIndexToTelegram = { viewModel.backupVaultIndexToTelegram(it) },
                            onExportOfflineIndexRequest = { pw ->
                                pendingIndexExportPassword = pw
                                exportIndexLauncher.launch("zubrodrive-${profile.username}.zdidx")
                            },
                            onImportOfflineIndexRequest = { pw ->
                                pendingIndexImportPassword = pw
                                importIndexLauncher.launch(arrayOf("*/*"))
                            },
                            onClearTempCache = { viewModel.clearLocalTempCache() },
                            onLockOrSwitchAccount = { viewModel.lockVault() },
                            onDisconnectTelegram = { viewModel.disconnectTelegram() },
                            onOpenTelegramSetup = { showTelegramConnectSheet = true }
                        )
                    }
                }
            }
        }

        // Fullscreen Encrypted Media & PDF Viewer overlay
        state.selectedViewerFile?.let { file ->
            MediaViewerScreen(
                file = file,
                decryptedLocalFile = state.viewerReadyLocalFile,
                hasPrev = viewModel.hasAdjacentViewerFile(-1),
                hasNext = viewModel.hasAdjacentViewerFile(1),
                onPrev = { viewModel.openAdjacentViewerFile(-1) },
                onNext = { viewModel.openAdjacentViewerFile(1) },
                onClose = { viewModel.closeViewer() },
                onExportToDownloads = { f, local -> viewModel.exportDecryptedToDownloads(f, local) },
                onShareFile = { f, local -> viewModel.shareDecryptedFile(f, local) }
            )
        }
    }
}
