package com.zubro.drive

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.data.db.TransferStatus
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.engine.FreeUpSpaceManager
import com.zubro.drive.security.VaultSessionManager
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.ui.auth.VaultAuthScreen
import com.zubro.drive.ui.common.formatBytes
import com.zubro.drive.ui.common.themeModeIcon
import com.zubro.drive.ui.common.themeModeShortLabel
import com.zubro.drive.ui.drive.DriveScreen
import com.zubro.drive.ui.photos.PhotosTimelineScreen
import com.zubro.drive.ui.settings.VaultSettingsScreen
import com.zubro.drive.ui.telegram.TelegramConnectPanel
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultDanger
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary
import com.zubro.drive.ui.theme.ZubroDriveTheme
import com.zubro.drive.ui.transfers.TransfersScreen
import com.zubro.drive.ui.viewer.MediaViewerScreen
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
            navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE)
        )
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
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val resolvedDark = when (state.uiPrefs.themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT_WHITE -> false
                AppThemeMode.OLED_BLACK -> true
            }
            LaunchedEffect(resolvedDark) {
                if (resolvedDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.BLACK),
                        navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
                        navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE)
                    )
                }
            }
            ZubroDriveTheme(themeMode = state.uiPrefs.themeMode) {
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
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }
    var showTelegramConnectSheet by remember { mutableStateOf(false) }

    var pendingIndexExportPassword by remember { mutableStateOf("") }
    var pendingIndexImportPassword by remember { mutableStateOf("") }
    var pendingSharePackFiles by remember { mutableStateOf<List<VaultFile>?>(null) }
    var pendingSharePackPassword by remember { mutableStateOf("") }
    var importingSharePackAskPassword by remember { mutableStateOf(false) }
    var pendingSharePackImportPassword by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.uploadUris(uris)
    }

    val exportIndexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pw = pendingIndexExportPassword
        pendingIndexExportPassword = ""
        if (uri != null && pw.isNotEmpty()) viewModel.exportLocalRecoveryIndex(uri, pw)
    }

    val importIndexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pw = pendingIndexImportPassword
        pendingIndexImportPassword = ""
        if (uri != null && pw.isNotEmpty()) viewModel.importLocalRecoveryIndex(uri, pw)
    }

    val exportPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val files = pendingSharePackFiles
        val pw = pendingSharePackPassword
        pendingSharePackFiles = null
        pendingSharePackPassword = ""
        if (uri != null && !files.isNullOrEmpty() && pw.isNotEmpty()) {
            viewModel.exportSharePack(files, uri, pw)
        }
    }

    val importPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pw = pendingSharePackImportPassword
        pendingSharePackImportPassword = ""
        if (uri != null && pw.isNotEmpty()) viewModel.importSharePack(uri, pw)
    }

    val spaceCleanerPlatformLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val count = state.spaceCleanerSummary?.items?.size ?: 0
            viewModel.onSpaceCleanerPlatformCompleted(count)
        } else {
            viewModel.dismissSpaceCleaner()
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
            themeMode = state.uiPrefs.themeMode,
            restoreWizard = state.restoreWizard,
            errorMessage = state.errorBanner,
            isBusy = state.isBusy,
            onToggleTheme = { viewModel.cycleThemeMode() },
            onCreateAccount = { u, d, p, h -> viewModel.createVaultAccount(u, d, p, h) },
            onUnlockPassword = { id, pw -> viewModel.unlockWithPassword(id, pw) },
            onUnlockBiometrics = { act, prof -> viewModel.unlockWithBiometrics(act, prof) },
            onSignInWithUserId = { u, pw -> viewModel.signInWithUserIdAndPassword(u, pw) },
            onDeleteAccount = { id -> viewModel.deleteAccount(id) },
            onResetLocalWithRecoveryCode = { id, code, newPw -> viewModel.resetPasswordWithLocalRecoveryCode(id, code, newPw) },
            onResetLocalWithBiometrics = { act, prof, newPw -> viewModel.resetPasswordWithBiometrics(act, prof, newPw) },
            onStartRemoteForgotRecovery = { u, code, newPw -> viewModel.startForgotPasswordRemoteRecovery(u, code, newPw) },
            onStartRestoreDefault = { viewModel.startTelegramRestoreWizard() },
            onStartRestoreCustomApi = { id, hash -> viewModel.startTelegramRestoreWizard(id, hash) },
            onRestorePhone = { viewModel.sendRestorePhone(it) },
            onRestoreOtp = { viewModel.submitRestoreOtp(it) },
            onRestore2Fa = { viewModel.submitRestore2Fa(it) },
            onSelectRestoreChannel = { viewModel.selectRestoreChannel(it) },
            onCompleteTelegramRestore = { viewModel.completeTelegramRestore(it) },
            onCompleteTelegramWithRecoveryCode = { code, newPw -> viewModel.completeTelegramRestoreWithRecoveryCode(code, newPw) },
            onRestoreFromLocalFile = { uri, pw -> viewModel.restoreFromLocalIndexOnWelcome(uri, pw) },
            onCancelRestore = { viewModel.cancelRestoreWizard() },
            onDismissError = { viewModel.clearBanners() }
        )
        return
    }

    val newRecoveryCode = state.pendingNewRecoveryCode
    if (newRecoveryCode != null) {
        val clipboardContext = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.dismissNewRecoveryCode() },
            title = {
                androidx.compose.material3.Text(
                    text = "Save Your Recovery Key",
                    style = androidx.compose.material3.MaterialTheme.typography.titleLarge
                )
            },
            text = {
                androidx.compose.foundation.layout.Column(
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.Text(
                        text = "Keep this Recovery Key somewhere safe (offline notes or password manager). If you ever forget your Master Password on this or a new phone, this key lets you reset it and recover all encrypted Telegram backups.",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                    androidx.compose.material3.Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
                        ),
                        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        androidx.compose.material3.Text(
                            text = newRecoveryCode,
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            ),
                            modifier = androidx.compose.ui.Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = { viewModel.dismissNewRecoveryCode() }
                ) {
                    androidx.compose.material3.Text("Saved Safely")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val cb = clipboardContext.getSystemService(android.content.ClipboardManager::class.java)
                        cb?.setPrimaryClip(android.content.ClipData.newPlainText("ZubroDrive Recovery Key", newRecoveryCode))
                        android.widget.Toast.makeText(clipboardContext, "Recovery Key copied", android.widget.Toast.LENGTH_SHORT).show()
                    }
                ) {
                    androidx.compose.material3.Text("Copy Key")
                }
            }
        )
    }

    LaunchedEffect(profile.vaultChatId, state.pendingSharedUris) {
        if (profile.vaultChatId != 0L && state.pendingSharedUris.isNotEmpty() && state.tgAuthState is TgAuthState.Ready) {
            viewModel.flushPendingSharedUris()
        }
    }

    val canInterceptBack = state.selectedViewerFile != null ||
        showTelegramConnectSheet ||
        state.isSelectionMode ||
        state.selectedPhotoIds.isNotEmpty() ||
        state.searchQuery.isNotEmpty() ||
        (state.selectedTab == DriveTab.DRIVE && state.currentFolderId != null) ||
        state.selectedTab != DriveTab.DRIVE

    BackHandler(enabled = canInterceptBack) {
        when {
            state.selectedViewerFile != null -> viewModel.closeViewer()
            showTelegramConnectSheet -> showTelegramConnectSheet = false
            state.isSelectionMode -> viewModel.clearSelection()
            state.selectedPhotoIds.isNotEmpty() -> viewModel.clearPhotoSelection()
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
                    Snackbar(
                        snackbarData = data,
                        containerColor = VaultEmerald,
                        contentColor = com.zubro.drive.ui.theme.VaultOnAccent
                    )
                }
            },
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = VaultCanvas),
                        title = {
                            Column {
                                Text("ZubroDrive", style = MaterialTheme.typography.titleLarge, color = VaultTextPrimary)
                                val tgLabel = when {
                                    state.isDecoyMode -> "@${profile.username} · Local Vault"
                                    state.tgAuthState is TgAuthState.Ready && profile.vaultChatId != 0L -> "@${profile.username} · ${profile.vaultChatTitle}"
                                    else -> "@${profile.username} · Local Mode"
                                }
                                Text(
                                    text = tgLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = VaultTextMuted
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { viewModel.cycleThemeMode() }) {
                                Icon(
                                    imageVector = themeModeIcon(state.uiPrefs.themeMode),
                                    contentDescription = "Theme: ${themeModeShortLabel(state.uiPrefs.themeMode)}",
                                    tint = VaultTextPrimary
                                )
                            }
                            if (!state.isDecoyMode) {
                                IconButton(onClick = { showTelegramConnectSheet = !showTelegramConnectSheet }) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudSync,
                                        contentDescription = "Telegram Connection",
                                        tint = if (state.tgAuthState is TgAuthState.Ready && profile.vaultChatId != 0L) VaultTextPrimary else VaultTextMuted
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.lockVault() }) {
                                Icon(Icons.Outlined.Lock, contentDescription = "Lock Vault", tint = VaultTextPrimary)
                            }
                        }
                    )
                    HorizontalDivider(color = VaultBorder)
                }
            },
            bottomBar = {
                Column {
                    HorizontalDivider(color = VaultBorder)
                    NavigationBar(containerColor = VaultCanvas) {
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
                                ) { Icon(Icons.Outlined.SwapVert, null) }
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
            }
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                // Non-intrusive monochrome Update banner
                if (!state.isDecoyMode &&
                    state.updateState.updateAvailable &&
                    state.updateState.tag != state.uiPrefs.dismissedUpdateTag
                ) {
                    Surface(
                        color = VaultSurface,
                        border = BorderStroke(1.dp, VaultBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Update ${state.updateState.tag} ready",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.downloadAndInstallUpdate() }) {
                                Text("Install", color = VaultTextPrimary, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = { viewModel.dismissUpdateBanner() }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = VaultTextMuted)
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (showTelegramConnectSheet && !state.isDecoyMode) {
                        TelegramConnectPanel(
                            profile = profile,
                            authState = state.tgAuthState,
                            tgUser = state.tgUser,
                            candidateChannels = state.candidateChannels,
                            isProbingChannel = state.isProbingChannel,
                            channelBackupProbe = state.channelBackupProbe,
                            isBusy = state.isBusy,
                            onSaveApiCredentials = { id, hash -> viewModel.saveTelegramApiCredentials(id, hash) },
                            onResetApiCredentials = { viewModel.resetTelegramApiCredentials() },
                            onSendPhone = { viewModel.sendTelegramPhone(it) },
                            onVerifyOtp = { viewModel.submitTelegramOtp(it) },
                            onVerify2Fa = { viewModel.submitTelegram2Fa(it) },
                            onCreatePrivateChannel = { viewModel.createAndBindPrivateVaultChannel() },
                            onBindSavedMessages = {
                                viewModel.bindSavedMessages()
                            },
                            onSelectChannel = { ch ->
                                viewModel.selectExistingVaultChannel(ch)
                            },
                            onRestoreFromChannel = { cid, pw ->
                                viewModel.restoreVaultIndexFromTelegram(cid, pw)
                                showTelegramConnectSheet = false
                            },
                            onDoneClose = { showTelegramConnectSheet = false }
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
                                onDownloadFile = { viewModel.downloadVaultFilesToDevice(listOf(it)) },
                                onRenameFile = { f, n -> viewModel.renameFile(f, n) },
                                onMoveFile = { f, dest -> viewModel.moveFile(f, dest) },
                                onToggleStarFile = { viewModel.toggleStarFile(it) },
                                onToggleKeepOffline = { viewModel.toggleKeepOffline(it) },
                                onExportSharePack = { files -> pendingSharePackFiles = files },
                                onImportSharePack = { importingSharePackAskPassword = true },
                                onTrashFile = { viewModel.trashFile(it) },
                                onRestoreFile = { viewModel.restoreFile(it) },
                                onDeleteFileForever = { viewModel.deleteFileForever(it) },
                                onSaveNote = { id, t, b, pin -> viewModel.saveEncryptedNote(id, t, b, pin) },
                                onTogglePinNote = { viewModel.togglePinNote(it) },
                                onTrashNote = { viewModel.trashNote(it) },
                                onRestoreNote = { viewModel.restoreNote(it) },
                                onDeleteNoteForever = { viewModel.deleteNoteForever(it) },
                                onEmptyTrash = { viewModel.emptyTrash() },
                                onToggleSelectFolder = { viewModel.toggleFolderSelection(it) },
                                onToggleSelectFile = { viewModel.toggleFileSelection(it) },
                                onSelectAll = { viewModel.selectAllVisible() },
                                onClearSelection = { viewModel.clearSelection() },
                                onBatchMoveFiles = { viewModel.batchMoveSelectedFiles(it) },
                                onBatchDownloadFiles = { viewModel.downloadSelectedDriveFiles() },
                                onBatchStar = { viewModel.batchStarSelected() },
                                onBatchTrash = { viewModel.batchTrashSelected() },
                                onBatchRestore = { viewModel.batchRestoreSelected() },
                                onBatchDeleteForever = { viewModel.batchDeleteSelectedForever() },
                                onPickFilesToUpload = { filePicker.launch(arrayOf("*/*")) },
                                onGoToTelegramSetup = { showTelegramConnectSheet = true }
                            )

                            DriveTab.PHOTOS -> PhotosTimelineScreen(
                                mediaFiles = state.allPhotosAndVideos,
                                selectedPhotoIds = state.selectedPhotoIds,
                                loadThumbBytes = { viewModel.loadThumbBytes(it) },
                                onOpenFile = { viewModel.openFileInViewer(it) },
                                onToggleSelectPhoto = { viewModel.togglePhotoSelection(it) },
                                onSelectAllPhotos = { viewModel.selectAllPhotos() },
                                onClearPhotoSelection = { viewModel.clearPhotoSelection() },
                                onDownloadSelectedPhotos = { viewModel.downloadSelectedPhotos() },
                                onScanFreeUpSpace = { viewModel.scanReclaimableSpace() }
                            )

                            DriveTab.TRANSFERS -> TransfersScreen(
                                transfers = state.transfers,
                                pendingLockedDepositsCount = state.pendingLockedDepositsCount,
                                onPause = { viewModel.pauseTransfer(it) },
                                onResume = { viewModel.resumeTransfer(it) },
                                onCancel = { viewModel.cancelTransfer(it) },
                                onClearFinished = { viewModel.clearFinishedTransfers() }
                            )

                            DriveTab.SETTINGS -> VaultSettingsScreen(
                                state = state,
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSetStealthAlias = { viewModel.setStealthLauncherAlias(it) },
                                onToggleBiometrics = { act, en -> viewModel.toggleBiometrics(act, en) },
                                onChangeMasterPassword = { oldPw, newPw -> viewModel.changeMasterPassword(oldPw, newPw) },
                                onRegenerateRecoveryCode = { viewModel.regenerateRecoveryCode() },
                                onConfigureDuressPassword = { viewModel.configureDuressPassword(it) },
                                onDisableDuressPassword = { viewModel.disableDuressPassword() },
                                onUpdateSecurityPrefs = { sec, mins -> viewModel.updateSecurityPrefs(sec, mins) },
                                onToggleBucket = { viewModel.toggleBucketBackup(it) },
                                onUpdateAutoBackupPrefs = { w, c, v, locked, interval ->
                                    viewModel.updateAutoBackupConstraints(w, c, v, locked, interval)
                                },
                                onRunAutoBackupNow = { viewModel.runAutoBackupNow() },
                                onScanSpaceCleaner = { viewModel.scanReclaimableSpace() },
                                onCheckForUpdate = { viewModel.checkForAppUpdate(silent = false) },
                                onInstallUpdate = { viewModel.downloadAndInstallUpdate() },
                                onBackupIndexNowAuto = { viewModel.backupVaultIndexToTelegram(null) },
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
        }

        // Fullscreen Encrypted Media, Streaming & PDF Viewer overlay
        state.selectedViewerFile?.let { file ->
            MediaViewerScreen(
                file = file,
                decryptedLocalFile = state.viewerReadyLocalFile,
                streamFactory = state.viewerMediaDataSourceFactory,
                hasPrev = viewModel.hasAdjacentViewerFile(-1),
                hasNext = viewModel.hasAdjacentViewerFile(1),
                onPrev = { viewModel.openAdjacentViewerFile(-1) },
                onNext = { viewModel.openAdjacentViewerFile(1) },
                onToggleKeepOffline = { viewModel.toggleKeepOffline(it) },
                onExportSharePack = { pendingSharePackFiles = listOf(it) },
                onClose = { viewModel.closeViewer() },
            onDownloadFile = { viewModel.downloadVaultFilesToDevice(listOf(it)) },
                onExportToDownloads = { f, local -> viewModel.exportDecryptedToDownloads(f, local) },
                onShareFile = { f, local -> viewModel.shareDecryptedFile(f, local) }
            )
        }
    }

    // Share Pack Export Password Dialog
    pendingSharePackFiles?.let { files ->
        var packPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingSharePackFiles = null },
            containerColor = VaultSurfaceElevated,
            title = { Text("Create Encrypted .zdpack Share") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Set a one-time share password (6+ chars) for ${files.size} file(s). Recipients import this pack using the same password.",
                        color = VaultTextMuted
                    )
                    OutlinedTextField(
                        value = packPw,
                        onValueChange = { packPw = it },
                        label = { Text("Share Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingSharePackPassword = packPw
                        exportPackLauncher.launch("zubroshare-${files.first().name.take(20)}.zdpack")
                    },
                    enabled = packPw.length >= 6
                ) { Text("Create .zdpack", color = VaultTextPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingSharePackFiles = null }) { Text("Cancel") } }
        )
    }

    // Share Pack Import Password Dialog
    if (importingSharePackAskPassword) {
        var packPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { importingSharePackAskPassword = false },
            containerColor = VaultSurfaceElevated,
            title = { Text("Import Encrypted .zdpack") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the share password, then pick the .zdpack file.", color = VaultTextMuted)
                    OutlinedTextField(
                        value = packPw,
                        onValueChange = { packPw = it },
                        label = { Text("Share Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingSharePackImportPassword = packPw
                        importingSharePackAskPassword = false
                        importPackLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = packPw.length >= 6
                ) { Text("Select File", color = VaultTextPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { importingSharePackAskPassword = false }) { Text("Cancel") } }
        )
    }

    // Free Up Phone Space Dialog
    val cleanerSummary = state.spaceCleanerSummary
    if (cleanerSummary != null && cleanerSummary.items.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissSpaceCleaner() },
            containerColor = VaultSurfaceElevated,
            title = { Text("Free Up ${formatBytes(cleanerSummary.totalReclaimableBytes)}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Found ${cleanerSummary.items.size} local photo/video(s) already verified via SHA-256 & stored in your Telegram Vault channel. Deleting local copies frees phone storage without losing cloud backups.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uris = cleanerSummary.items.map { it.uri }
                        val pi = FreeUpSpaceManager.buildPlatformDeletePendingIntent(context, uris)
                        if (pi != null) {
                            spaceCleanerPlatformLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                        } else {
                            viewModel.deleteReclaimedMediaLegacy(uris)
                        }
                    }
                ) {
                    Text("Delete Local Copies", color = VaultDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissSpaceCleaner() }) {
                    Text("Keep Copies", color = VaultTextPrimary)
                }
            }
        )
    }
}
