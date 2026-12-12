package com.zubro.drive

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zubro.drive.data.auth.AppUiPreferences
import com.zubro.drive.data.auth.AppUiPreferencesStore
import com.zubro.drive.data.auth.UnlockOutcome
import com.zubro.drive.data.auth.VaultAccountRegistry
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.data.db.BackupBucketConfig
import com.zubro.drive.data.db.EncryptedNote
import com.zubro.drive.data.db.MediaCategory
import com.zubro.drive.data.db.StealthLauncherAlias
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.data.db.VaultFolder
import com.zubro.drive.data.db.VaultStorageStats
import com.zubro.drive.engine.AutoBackupSignal
import com.zubro.drive.engine.AutoBackupWorkScheduler
import com.zubro.drive.engine.DeviceMediaBucket
import com.zubro.drive.engine.EncryptedVaultMediaDataSource
import com.zubro.drive.engine.FreeUpSpaceManager
import com.zubro.drive.engine.LockedDepositManager
import com.zubro.drive.engine.MediaAutoBackupScanner
import com.zubro.drive.engine.SealedPackageManager
import com.zubro.drive.engine.SpaceCleanerSummary
import com.zubro.drive.engine.StealthLauncherManager
import com.zubro.drive.engine.ThumbnailCryptoHelper
import com.zubro.drive.engine.TransferEngine
import com.zubro.drive.engine.TransferNotificationHelper
import com.zubro.drive.engine.UpdateCheckState
import com.zubro.drive.engine.UpdateChecker
import com.zubro.drive.engine.VaultRecoveryManager
import com.zubro.drive.security.ActiveVaultSession
import com.zubro.drive.security.BiometricKeyManager
import com.zubro.drive.security.VaultCrypto
import com.zubro.drive.security.VaultSessionManager
import com.zubro.drive.telegram.ChannelBackupProbe
import com.zubro.drive.telegram.TelegramChannelInfo
import com.zubro.drive.telegram.TelegramUserInfo
import com.zubro.drive.telegram.TelegramVaultRepository
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.telegram.VaultTdClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

enum class DriveTab {
    DRIVE,
    PHOTOS,
    TRANSFERS,
    SETTINGS
}

enum class DriveFilter {
    ALL,
    STARRED,
    IMAGES,
    VIDEOS,
    DOCUMENTS,
    AUDIO,
    NOTES,
    OFFLINE,
    TRASH
}

enum class SortOption {
    NEWEST,
    NAME_ASC,
    SIZE_DESC
}

data class RestoreWizardState(
    val active: Boolean = false,
    val customApiId: Int = BuildConfig.DEFAULT_TG_API_ID,
    val customApiHash: String = BuildConfig.DEFAULT_TG_API_HASH,
    val tgAuthState: TgAuthState = TgAuthState.Uninitialized,
    val tgUser: TelegramUserInfo? = null,
    val candidateChannels: List<TelegramChannelInfo> = emptyList(),
    val selectedChannel: TelegramChannelInfo? = null,
    val isProbingChannel: Boolean = false,
    val channelProbe: ChannelBackupProbe? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null
)

data class DriveUiState(
    val accounts: List<VaultProfile> = emptyList(),
    val activeProfile: VaultProfile? = null,
    val isDecoyMode: Boolean = false,
    val uiPrefs: AppUiPreferences = AppUiPreferences(),
    val selectedTab: DriveTab = DriveTab.DRIVE,
    val currentFolderId: String? = null,
    val folderPath: List<VaultFolder> = emptyList(),
    val visibleFolders: List<VaultFolder> = emptyList(),
    val visibleFiles: List<VaultFile> = emptyList(),
    val visibleNotes: List<EncryptedNote> = emptyList(),
    val allActiveFolders: List<VaultFolder> = emptyList(),
    val allPhotosAndVideos: List<VaultFile> = emptyList(),
    val selectedFolderIds: Set<String> = emptySet(),
    val selectedFileIds: Set<String> = emptySet(),
    val transfers: List<TransferItem> = emptyList(),
    val stats: VaultStorageStats = VaultStorageStats(),
    val searchQuery: String = "",
    val filter: DriveFilter = DriveFilter.ALL,
    val sort: SortOption = SortOption.NEWEST,
    val isGridView: Boolean = true,
    val tgAuthState: TgAuthState = TgAuthState.Uninitialized,
    val tgUser: TelegramUserInfo? = null,
    val candidateChannels: List<TelegramChannelInfo> = emptyList(),
    val channelBackupProbe: ChannelBackupProbe? = null,
    val isProbingChannel: Boolean = false,
    val restoreWizard: RestoreWizardState = RestoreWizardState(),
    val deviceBuckets: List<DeviceMediaBucket> = emptyList(),
    val enabledBucketIds: Set<String> = emptySet(),
    val selectedViewerFile: VaultFile? = null,
    val viewerReadyLocalFile: File? = null,
    val viewerMediaDataSourceFactory: EncryptedVaultMediaDataSource.Factory? = null,
    val updateState: UpdateCheckState = UpdateCheckState(),
    val spaceCleanerSummary: SpaceCleanerSummary? = null,
    val pendingLockedDepositsCount: Int = 0,
    val isBusy: Boolean = false,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val pendingSharedUris: List<Uri> = emptyList()
) {
    val isSelectionMode: Boolean
        get() = selectedFolderIds.isNotEmpty() || selectedFileIds.isNotEmpty()
    val selectedCount: Int
        get() = selectedFolderIds.size + selectedFileIds.size
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val registry = VaultAccountRegistry(appContext)
    private val uiPrefsStore = AppUiPreferencesStore(appContext)

    private val _uiState = MutableStateFlow(
        DriveUiState(
            accounts = registry.listAccounts(),
            uiPrefs = uiPrefsStore.load().copy(
                stealthAlias = StealthLauncherManager.currentAlias(appContext)
            )
        )
    )
    val uiState: StateFlow<DriveUiState> = _uiState.asStateFlow()

    private var activeDb: VaultDatabase? = null
    private var tdClient: VaultTdClient? = null
    private var tgRepo: TelegramVaultRepository? = null
    private var transferEngine: TransferEngine? = null

    private var dbObserverJob: Job? = null
    private var tdAuthJob: Job? = null
    private var transferObserverJob: Job? = null
    private var autoPinJob: Job? = null
    private var restoreTdClient: VaultTdClient? = null
    private var restoreTdRepo: TelegramVaultRepository? = null
    private var restoreTdJob: Job? = null
    private var recoveryTdKey: ByteArray? = null

    private val queryTrigger = MutableStateFlow(0)
    private val uploadsSinceAutoPin = AtomicInteger(0)

    init {
        viewModelScope.launch {
            VaultSessionManager.activeSession.collect { session ->
                if (session == null) {
                    teardownRuntime()
                    _uiState.update {
                        it.copy(
                            accounts = registry.listAccounts(),
                            activeProfile = null,
                            isDecoyMode = false,
                            visibleFolders = emptyList(),
                            visibleFiles = emptyList(),
                            visibleNotes = emptyList(),
                            allActiveFolders = emptyList(),
                            allPhotosAndVideos = emptyList(),
                            selectedFolderIds = emptySet(),
                            selectedFileIds = emptySet(),
                            transfers = emptyList(),
                            tgAuthState = TgAuthState.Uninitialized,
                            tgUser = null,
                            candidateChannels = emptyList(),
                            channelBackupProbe = null,
                            isProbingChannel = false,
                            selectedViewerFile = null,
                            viewerReadyLocalFile = null,
                            viewerMediaDataSourceFactory = null,
                            spaceCleanerSummary = null,
                            pendingLockedDepositsCount = 0
                        )
                    }
                } else {
                    initializeRuntimeForSession(session)
                }
            }
        }
        checkForAppUpdate(silent = true)
    }

    private fun teardownRuntime() {
        AutoBackupSignal.pendingSyncHandler = null
        autoPinJob?.cancel()
        autoPinJob = null
        dbObserverJob?.cancel()
        dbObserverJob = null
        tdAuthJob?.cancel()
        tdAuthJob = null
        transferObserverJob?.cancel()
        transferObserverJob = null
        transferEngine?.close()
        transferEngine = null
        tdClient?.close()
        tdClient = null
        tgRepo = null
        activeDb?.close()
        activeDb = null
        ThumbnailCryptoHelper.clearMemoryCache()
        TransferNotificationHelper.clear(appContext)
    }

    private fun initializeRuntimeForSession(session: ActiveVaultSession) {
        teardownRuntime()
        val db = VaultDatabase(appContext, session.vaultRootDir, session.metadataKey)
        activeDb = db
        uploadsSinceAutoPin.set(0)

        if (session.isDecoyMode && db.folders.value.isEmpty() && db.notes.value.isEmpty()) {
            seedDecoyStarterData(db)
        }

        val lockedPending = LockedDepositManager.countPendingDeposits(session.vaultRootDir)
        _uiState.update {
            it.copy(
                accounts = registry.listAccounts(),
                activeProfile = session.profile,
                isDecoyMode = session.isDecoyMode,
                currentFolderId = null,
                filter = DriveFilter.ALL,
                searchQuery = "",
                selectedFolderIds = emptySet(),
                selectedFileIds = emptySet(),
                pendingLockedDepositsCount = lockedPending,
                transfers = db.persistedTransfers.value
            )
        }

        if (!session.isDecoyMode &&
            session.profile.telegramApiId > 0 &&
            session.profile.telegramApiHash.isNotBlank()
        ) {
            startTdLib(session, session.profile.telegramApiId, session.profile.telegramApiHash)
        }

        AutoBackupSignal.pendingSyncHandler = {
            runAutoBackupNow()
        }

        dbObserverJob = viewModelScope.launch {
            combine(
                db.folders,
                db.files,
                db.notes,
                db.backupBuckets,
                queryTrigger
            ) { folders, files, notes, buckets, _ ->
                SnapshotData(folders, files, notes, buckets)
            }.collect { data ->
                recomputeDriveLists(session, db, data.folders, data.files, data.notes, data.buckets)
            }
        }
    }

    private data class SnapshotData(
        val folders: List<VaultFolder>,
        val files: List<VaultFile>,
        val notes: List<EncryptedNote>,
        val buckets: List<BackupBucketConfig>
    )

    private fun seedDecoyStarterData(db: VaultDatabase) {
        val now = System.currentTimeMillis()
        val sampleFolder = VaultFolder(id = UUID.randomUUID().toString(), name = "Receipts", updatedAtMs = now)
        db.upsertFolder(sampleFolder)
        db.upsertNote(
            EncryptedNote(
                id = UUID.randomUUID().toString(),
                title = "Monthly Groceries",
                content = "Rice 5kg, Olive oil, Coffee beans, Eggs, Mineral water",
                isPinned = true,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        db.upsertNote(
            EncryptedNote(
                id = UUID.randomUUID().toString(),
                title = "Reading List",
                content = "Designing Data-Intensive Applications\nClean Architecture",
                createdAtMs = now - 3_600_000L,
                updatedAtMs = now - 3_600_000L
            )
        )
    }

    private fun startTdLib(session: ActiveVaultSession, apiId: Int, apiHash: String) {
        tdAuthJob?.cancel()
        transferObserverJob?.cancel()
        transferEngine?.close()
        tdClient?.close()

        val client = VaultTdClient(
            tdlibDir = session.tdlibDir.absolutePath,
            databaseEncryptionKey = session.tdDbKey,
            apiId = apiId,
            apiHash = apiHash
        )
        val repo = TelegramVaultRepository(client)
        val db = activeDb ?: return
        val engine = TransferEngine(
            context = appContext,
            session = session,
            db = db,
            telegramRepo = repo,
            onUploadCommitted = {
                maybeAutoPinIndex(session, db, repo)
            }
        )

        tdClient = client
        tgRepo = repo
        transferEngine = engine
        client.start()

        tdAuthJob = viewModelScope.launch {
            client.authState.collect { auth ->
                _uiState.update { it.copy(tgAuthState = auth) }
                if (auth is TgAuthState.Ready) {
                    loadTelegramIdentityAndChannels()
                    val synced = engine.processPendingLockedDeposits()
                    if (synced > 0) {
                        _uiState.update {
                            it.copy(
                                pendingLockedDepositsCount = LockedDepositManager.countPendingDeposits(session.vaultRootDir),
                                statusBanner = "Uploaded $synced sealed background backup(s)"
                            )
                        }
                    }
                }
            }
        }

        transferObserverJob = viewModelScope.launch {
            engine.transfers.collect { list ->
                _uiState.update { it.copy(transfers = list) }
            }
        }
    }

    private suspend fun maybeAutoPinIndex(
        session: ActiveVaultSession,
        db: VaultDatabase,
        repo: TelegramVaultRepository
    ) {
        if (session.isDecoyMode || session.profile.vaultChatId == 0L) return
        val interval = session.profile.autoIndexPinEveryN
        if (interval <= 0) return
        if (interval <= 1) {
            scheduleDebouncedAutoPin(delayMs = 2_000L)
            return
        }
        val count = uploadsSinceAutoPin.incrementAndGet()
        if (count >= interval) {
            uploadsSinceAutoPin.set(0)
            runCatching {
                VaultRecoveryManager.backupVaultIndexToTelegram(
                    session = session,
                    db = db,
                    repo = repo,
                    masterPassword = null
                )
            }
        }
    }

    private fun scheduleDebouncedAutoPin(delayMs: Long = 3_000L) {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        val repo = tgRepo ?: return
        if (session.isDecoyMode || session.profile.vaultChatId == 0L || session.profile.autoIndexPinEveryN <= 0) return
        autoPinJob?.cancel()
        autoPinJob = viewModelScope.launch(Dispatchers.IO) {
            delay(delayMs)
            val activeSession = VaultSessionManager.activeSession.value ?: return@launch
            if (activeSession.profile.vaultId != session.profile.vaultId || activeSession.profile.vaultChatId == 0L) {
                return@launch
            }
            if (_uiState.value.tgAuthState !is TgAuthState.Ready) return@launch
            runCatching {
                VaultRecoveryManager.backupVaultIndexToTelegram(
                    session = activeSession,
                    db = db,
                    repo = repo,
                    masterPassword = null
                )
            }
        }
    }

    private fun recomputeDriveLists(
        session: ActiveVaultSession,
        db: VaultDatabase,
        allFolders: List<VaultFolder>,
        allFiles: List<VaultFile>,
        allNotes: List<EncryptedNote>,
        buckets: List<BackupBucketConfig>
    ) {
        val state = _uiState.value
        val q = state.searchQuery.trim().lowercase()
        val inTrash = state.filter == DriveFilter.TRASH

        val filteredFolders = allFolders.filter { folder ->
            val trashOk = folder.isTrashed == inTrash
            val searchOk = if (q.isNotBlank()) {
                folder.name.lowercase().contains(q)
            } else if (inTrash) {
                true
            } else if (state.filter == DriveFilter.STARRED) {
                folder.isStarred
            } else if (state.filter == DriveFilter.ALL) {
                folder.parentId == state.currentFolderId
            } else {
                false
            }
            trashOk && searchOk
        }

        val filteredFiles = allFiles.filter { file ->
            val trashOk = file.isTrashed == inTrash
            val searchMatch = q.isBlank() ||
                file.name.lowercase().contains(q) ||
                file.ocrText.lowercase().contains(q)
            val filterMatch = when (state.filter) {
                DriveFilter.ALL -> if (q.isNotBlank()) true else file.folderId == state.currentFolderId
                DriveFilter.STARRED -> file.isStarred
                DriveFilter.IMAGES -> file.category == MediaCategory.IMAGE
                DriveFilter.VIDEOS -> file.category == MediaCategory.VIDEO
                DriveFilter.DOCUMENTS -> file.category == MediaCategory.DOCUMENT ||
                    file.category == MediaCategory.ARCHIVE ||
                    file.category == MediaCategory.OTHER
                DriveFilter.AUDIO -> file.category == MediaCategory.AUDIO
                DriveFilter.OFFLINE -> file.keepOffline
                DriveFilter.NOTES -> false
                DriveFilter.TRASH -> true
            }
            trashOk && searchMatch && filterMatch
        }

        val filteredNotes = allNotes.filter { note ->
            val trashOk = note.isTrashed == inTrash
            val searchMatch = q.isBlank() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q)
            val scopeMatch = when (state.filter) {
                DriveFilter.NOTES -> true
                DriveFilter.STARRED -> note.isPinned
                DriveFilter.ALL -> if (q.isNotBlank()) true else note.folderId == state.currentFolderId
                DriveFilter.TRASH -> true
                else -> false
            }
            trashOk && searchMatch && scopeMatch
        }

        val sortedFolders = when (state.sort) {
            SortOption.NEWEST -> filteredFolders.sortedByDescending { it.updatedAtMs }
            SortOption.NAME_ASC -> filteredFolders.sortedBy { it.name.lowercase() }
            SortOption.SIZE_DESC -> filteredFolders.sortedBy { it.name.lowercase() }
        }

        val sortedFiles = when (state.sort) {
            SortOption.NEWEST -> filteredFiles.sortedByDescending { it.createdAtMs }
            SortOption.NAME_ASC -> filteredFiles.sortedBy { it.name.lowercase() }
            SortOption.SIZE_DESC -> filteredFiles.sortedByDescending { it.sizeBytes }
        }

        val breadcrumbs = buildBreadcrumbs(allFolders, state.currentFolderId)
        val timeline = allFiles
            .filter { !it.isTrashed && (it.category == MediaCategory.IMAGE || it.category == MediaCategory.VIDEO) }
            .sortedByDescending { it.createdAtMs }

        _uiState.update {
            it.copy(
                folderPath = breadcrumbs,
                visibleFolders = sortedFolders,
                visibleFiles = sortedFiles,
                visibleNotes = filteredNotes,
                allActiveFolders = allFolders.filterNot { f -> f.isTrashed }.sortedBy { f -> f.name.lowercase() },
                allPhotosAndVideos = timeline,
                stats = db.computeStats(session.thumbsDir, session.secureTmpDir, session.offlineDir),
                enabledBucketIds = buckets.filter { b -> b.enabled }.map { b -> b.bucketId }.toSet(),
                pendingLockedDepositsCount = LockedDepositManager.countPendingDeposits(session.vaultRootDir)
            )
        }
    }

    private fun buildBreadcrumbs(folders: List<VaultFolder>, currentId: String?): List<VaultFolder> {
        val map = folders.associateBy { it.id }
        val trail = mutableListOf<VaultFolder>()
        var cursor = currentId
        var guard = 0
        while (cursor != null && guard++ < 25) {
            val f = map[cursor] ?: break
            trail += f
            cursor = f.parentId
        }
        return trail.reversed()
    }

    // ---- Theme & Stealth ----

    fun setThemeMode(mode: AppThemeMode) {
        val next = _uiState.value.uiPrefs.copy(themeMode = mode)
        uiPrefsStore.save(next)
        _uiState.update { it.copy(uiPrefs = next) }
    }

    fun cycleThemeMode() {
        val next = when (_uiState.value.uiPrefs.themeMode) {
            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT_WHITE
            AppThemeMode.LIGHT_WHITE -> AppThemeMode.OLED_BLACK
            AppThemeMode.OLED_BLACK -> AppThemeMode.SYSTEM
        }
        setThemeMode(next)
    }

    fun setStealthLauncherAlias(alias: StealthLauncherAlias) {
        StealthLauncherManager.applyAlias(appContext, alias)
        val next = _uiState.value.uiPrefs.copy(stealthAlias = alias)
        uiPrefsStore.save(next)
        _uiState.update {
            it.copy(
                uiPrefs = next,
                statusBanner = "Launcher icon updated to '${alias.displayLabel}'"
            )
        }
    }

    // ---- Account & Auth ----

    fun createVaultAccount(
        username: String,
        displayName: String,
        password: String,
        hint: String
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.Default) {
                    val (profile, rootKey) = registry.createAccount(
                        username = username,
                        displayName = displayName,
                        password = password.toCharArray(),
                        passwordHint = hint,
                        defaultApiId = BuildConfig.DEFAULT_TG_API_ID,
                        defaultApiHash = BuildConfig.DEFAULT_TG_API_HASH
                    )
                    try {
                        VaultSessionManager.openSession(appContext, profile, rootKey)
                    } finally {
                        rootKey.fill(0)
                    }
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Account creation failed") }
            }
        }
    }

    fun unlockWithPassword(vaultId: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                withContext(Dispatchers.Default) {
                    val outcome = registry.unlockWithPasswordOrDuress(vaultId, password.toCharArray())
                    if (outcome is UnlockOutcome.Unlocked) {
                        try {
                            VaultSessionManager.openSession(
                                context = appContext,
                                profile = outcome.profile,
                                masterKey = outcome.rootKey,
                                isDecoyMode = outcome.isDecoy
                            )
                        } finally {
                            outcome.rootKey.fill(0)
                        }
                    }
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Incorrect password") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun unlockWithBiometrics(activity: FragmentActivity, profile: VaultProfile) {
        val ivB64 = profile.wrappedBioIvB64 ?: return
        runCatching {
            val cipher = BiometricKeyManager.createDecryptCipher(
                profile.vaultId,
                VaultCrypto.androidBase64Decode(ivB64)
            )
            BiometricKeyManager.showBiometricCryptoPrompt(
                activity = activity,
                title = "Unlock @${profile.username}",
                subtitle = "Authenticate with biometrics to open your isolated ZubroDrive vault",
                cipher = cipher,
                onSuccess = { authedCipher ->
                    viewModelScope.launch {
                        runCatching {
                            val (unlocked, rootKey) = registry.unlockWithBiometricCipher(profile.vaultId, authedCipher)
                            try {
                                VaultSessionManager.openSession(appContext, unlocked, rootKey)
                            } finally {
                                rootKey.fill(0)
                            }
                        }.onFailure { err ->
                            _uiState.update { it.copy(errorBanner = err.message ?: "Biometric unlock failed") }
                        }
                    }
                },
                onError = { msg ->
                    _uiState.update { it.copy(errorBanner = msg) }
                }
            )
        }.onFailure { e ->
            _uiState.update { it.copy(errorBanner = "Biometric key invalidated. Unlock with Master Password.") }
        }
    }

    fun toggleBiometrics(activity: FragmentActivity, enable: Boolean) {
        val session = VaultSessionManager.activeSession.value ?: return
        if (!enable) {
            val updated = registry.disableBiometrics(session.profile.vaultId)
            VaultSessionManager.refreshProfile(updated)
            _uiState.update { it.copy(activeProfile = updated, statusBanner = "Biometric unlock disabled") }
            return
        }
        if (!BiometricKeyManager.isBiometricAvailable(activity)) {
            _uiState.update { it.copy(errorBanner = "Strong biometrics not enrolled on this device") }
            return
        }
        runCatching {
            val cipher = BiometricKeyManager.createEncryptCipher(session.profile.vaultId)
            BiometricKeyManager.showBiometricCryptoPrompt(
                activity = activity,
                title = "Enable Fingerprint Unlock",
                subtitle = "Wrap your vault key in AndroidKeyStore hardware security",
                cipher = cipher,
                onSuccess = { authedCipher ->
                    val rootKey = session.masterKeyCopy()
                    try {
                        val updated = registry.enableBiometrics(session.profile.vaultId, rootKey, authedCipher)
                        VaultSessionManager.refreshProfile(updated)
                        _uiState.update { it.copy(activeProfile = updated, statusBanner = "Biometric unlock enabled") }
                    } finally {
                        rootKey.fill(0)
                    }
                },
                onError = { msg -> _uiState.update { it.copy(errorBanner = msg) } }
            )
        }.onFailure { e ->
            _uiState.update { it.copy(errorBanner = e.message ?: "Unable to initialize biometric keystore") }
        }
    }

    fun configureDuressPassword(duressPassword: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        if (session.isDecoyMode) return
        viewModelScope.launch {
            runCatching {
                val updated = withContext(Dispatchers.Default) {
                    registry.configureDuressVault(session.profile.vaultId, duressPassword.toCharArray())
                }
                VaultSessionManager.refreshProfile(updated)
                _uiState.update {
                    it.copy(
                        activeProfile = updated,
                        statusBanner = "Duress password configured — entering it silently opens a decoy vault"
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Unable to configure duress password") }
            }
        }
    }

    fun disableDuressPassword() {
        val session = VaultSessionManager.activeSession.value ?: return
        if (session.isDecoyMode) return
        val updated = registry.disableDuressVault(session.profile.vaultId)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update { it.copy(activeProfile = updated, statusBanner = "Duress vault removed") }
    }

    fun changeMasterPassword(oldPassword: String, newPassword: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        viewModelScope.launch {
            runCatching {
                val updated = withContext(Dispatchers.Default) {
                    registry.changeMasterPassword(
                        vaultId = session.profile.vaultId,
                        oldPassword = oldPassword.toCharArray(),
                        newPassword = newPassword.toCharArray()
                    )
                }
                VaultSessionManager.refreshProfile(updated)
                _uiState.update { it.copy(activeProfile = updated, statusBanner = "Master password updated cleanly") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Password update failed") }
            }
        }
    }

    fun deleteAccount(vaultId: String) {
        if (VaultSessionManager.activeSession.value?.profile?.vaultId == vaultId) {
            VaultSessionManager.lockCurrentSession()
        }
        registry.deleteAccount(vaultId)
        _uiState.update { it.copy(accounts = registry.listAccounts(), statusBanner = "Account securely wiped") }
    }

    fun lockVault() {
        VaultSessionManager.lockCurrentSession()
    }

    // ---- Telegram Connect ----

    fun saveTelegramApiCredentials(apiId: Int, apiHash: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        val cleanHash = apiHash.trim()
        if (apiId <= 0 || cleanHash.length < 16) {
            _uiState.update { it.copy(errorBanner = "Enter a valid Telegram API ID and API Hash from my.telegram.org") }
            return
        }
        val updated = session.profile.copy(telegramApiId = apiId, telegramApiHash = cleanHash)
        registry.updateAccount(updated)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update { it.copy(activeProfile = updated, statusBanner = "Telegram API credentials saved") }
        startTdLib(session, apiId, cleanHash)
    }

    fun resetTelegramApiCredentials() {
        val session = VaultSessionManager.activeSession.value ?: return
        tdAuthJob?.cancel()
        transferObserverJob?.cancel()
        transferEngine?.close()
        transferEngine = null
        tdClient?.close()
        tdClient = null
        tgRepo = null

        val updated = session.profile.copy(
            telegramApiId = BuildConfig.DEFAULT_TG_API_ID,
            telegramApiHash = BuildConfig.DEFAULT_TG_API_HASH,
            vaultChatId = 0L,
            vaultChatTitle = ""
        )
        registry.updateAccount(updated)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update {
            it.copy(
                activeProfile = updated,
                tgAuthState = TgAuthState.Uninitialized,
                tgUser = null,
                candidateChannels = emptyList(),
                statusBanner = "API credentials reset"
            )
        }
        if (updated.telegramApiId > 0 && updated.telegramApiHash.isNotBlank()) {
            startTdLib(session, updated.telegramApiId, updated.telegramApiHash)
        }
    }

    fun sendTelegramPhone(phone: String) {
        val repo = tgRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching { repo.sendPhoneNumber(phone) }
                .onFailure { e -> _uiState.update { it.copy(errorBanner = e.message) } }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun submitTelegramOtp(code: String) {
        val repo = tgRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching { repo.verifyOtpCode(code) }
                .onFailure { e -> _uiState.update { it.copy(errorBanner = e.message) } }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun submitTelegram2Fa(password: String) {
        val repo = tgRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching { repo.verify2FaPassword(password) }
                .onFailure { e -> _uiState.update { it.copy(errorBanner = e.message) } }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun loadTelegramIdentityAndChannels() {
        val repo = tgRepo ?: return
        viewModelScope.launch {
            runCatching {
                val user = repo.getCurrentUser()
                val channels = repo.listVaultCandidateChats()
                _uiState.update { it.copy(tgUser = user, candidateChannels = channels) }
            }
        }
    }

    fun createAndBindPrivateVaultChannel() {
        val session = VaultSessionManager.activeSession.value ?: return
        val repo = tgRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                val channel = repo.createPrivateVaultChannel(session.profile.username)
                val updated = session.profile.copy(vaultChatId = channel.chatId, vaultChatTitle = channel.title)
                registry.updateAccount(updated)
                VaultSessionManager.refreshProfile(updated)
                val refreshed = repo.listVaultCandidateChats()
                _uiState.update {
                    it.copy(
                        activeProfile = updated,
                        candidateChannels = refreshed,
                        channelBackupProbe = null,
                        statusBanner = "Bound private channel: ${channel.title}"
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Failed to create Telegram channel") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun bindSavedMessages() {
        val session = VaultSessionManager.activeSession.value ?: return
        val repo = tgRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null, channelBackupProbe = null) }
            runCatching {
                val saved = repo.getOrCreateSavedMessagesChat()
                val updated = session.profile.copy(vaultChatId = saved.chatId, vaultChatTitle = saved.title)
                registry.updateAccount(updated)
                VaultSessionManager.refreshProfile(updated)
                _uiState.update {
                    it.copy(
                        activeProfile = updated,
                        statusBanner = "Bound storage to Telegram Saved Messages"
                    )
                }
                probeActiveChannelForBackup(saved.chatId, repo)
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Unable to bind Saved Messages") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun selectExistingVaultChannel(channel: TelegramChannelInfo) {
        val session = VaultSessionManager.activeSession.value ?: return
        val updated = session.profile.copy(vaultChatId = channel.chatId, vaultChatTitle = channel.title)
        registry.updateAccount(updated)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update {
            it.copy(
                activeProfile = updated,
                channelBackupProbe = null,
                statusBanner = "Scanning ${channel.title} for backups..."
            )
        }
        val repo = tgRepo ?: return
        viewModelScope.launch {
            probeActiveChannelForBackup(channel.chatId, repo)
        }
    }

    private suspend fun probeActiveChannelForBackup(chatId: Long, repo: TelegramVaultRepository) {
        _uiState.update { it.copy(isProbingChannel = true) }
        val probe = runCatching {
            withContext(Dispatchers.IO) { repo.probeChannelBackup(chatId) }
        }.getOrNull()
        _uiState.update {
            it.copy(
                isProbingChannel = false,
                channelBackupProbe = probe,
                statusBanner = when {
                    probe?.hasIndexBackup == true -> "Backup found in channel! Enter old password below to restore."
                    probe != null && probe.chunkMessagesCount > 0 ->
                        "Found ${probe.chunkMessagesCount} chunk(s), no ZUBRODRIVE_INDEX catalog pinned"
                    else -> it.statusBanner
                }
            )
        }
    }

    fun disconnectTelegram() {
        val session = VaultSessionManager.activeSession.value ?: return
        val repo = tgRepo
        viewModelScope.launch {
            runCatching { repo?.logout() }
            val updated = session.profile.copy(vaultChatId = 0L, vaultChatTitle = "")
            registry.updateAccount(updated)
            VaultSessionManager.refreshProfile(updated)
            _uiState.update {
                it.copy(
                    activeProfile = updated,
                    tgUser = null,
                    candidateChannels = emptyList(),
                    channelBackupProbe = null,
                    isProbingChannel = false,
                    statusBanner = "Telegram disconnected"
                )
            }
        }
    }

    // ---- Drive, Multi-Select, Notes & File Operations ----

    fun selectTab(tab: DriveTab) {
        _uiState.update { it.copy(selectedTab = tab, selectedFolderIds = emptySet(), selectedFileIds = emptySet()) }
        if (tab == DriveTab.SETTINGS) {
            refreshDeviceBuckets()
        }
    }

    fun openFolder(folderId: String?) {
        _uiState.update {
            it.copy(
                currentFolderId = folderId,
                filter = DriveFilter.ALL,
                selectedFolderIds = emptySet(),
                selectedFileIds = emptySet()
            )
        }
        queryTrigger.update { it + 1 }
    }

    fun navigateUpOneFolder(): Boolean {
        val current = _uiState.value.currentFolderId ?: return false
        val parent = activeDb?.folders?.value?.firstOrNull { it.id == current }?.parentId
        openFolder(parent)
        return true
    }

    fun setFilter(filter: DriveFilter) {
        _uiState.update {
            it.copy(filter = filter, selectedFolderIds = emptySet(), selectedFileIds = emptySet())
        }
        queryTrigger.update { it + 1 }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
        queryTrigger.update { it + 1 }
    }

    fun setSort(sort: SortOption) {
        _uiState.update { it.copy(sort = sort) }
        queryTrigger.update { it + 1 }
    }

    fun toggleGridView() {
        _uiState.update { it.copy(isGridView = !it.isGridView) }
    }

    fun toggleFolderSelection(folderId: String) {
        _uiState.update { s ->
            val next = s.selectedFolderIds.toMutableSet()
            if (!next.add(folderId)) next.remove(folderId)
            s.copy(selectedFolderIds = next)
        }
    }

    fun toggleFileSelection(fileId: String) {
        _uiState.update { s ->
            val next = s.selectedFileIds.toMutableSet()
            if (!next.add(fileId)) next.remove(fileId)
            s.copy(selectedFileIds = next)
        }
    }

    fun selectAllVisible() {
        _uiState.update { s ->
            s.copy(
                selectedFolderIds = s.visibleFolders.map { it.id }.toSet(),
                selectedFileIds = s.visibleFiles.map { it.id }.toSet()
            )
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedFolderIds = emptySet(), selectedFileIds = emptySet()) }
    }

    fun createFolder(name: String) {
        val db = activeDb ?: return
        val clean = name.trim()
        if (clean.isBlank()) return
        val folder = VaultFolder(
            id = UUID.randomUUID().toString(),
            parentId = _uiState.value.currentFolderId,
            name = clean
        )
        db.upsertFolder(folder)
        scheduleDebouncedAutoPin(3_500L)
    }

    fun renameFolder(folder: VaultFolder, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        activeDb?.upsertFolder(folder.copy(name = clean, updatedAtMs = System.currentTimeMillis()))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun toggleStarFolder(folder: VaultFolder) {
        activeDb?.upsertFolder(folder.copy(isStarred = !folder.isStarred, updatedAtMs = System.currentTimeMillis()))
    }

    private fun collectDescendantFolderIds(rootId: String, allFolders: List<VaultFolder>): Set<String> {
        val result = linkedSetOf(rootId)
        val queue = ArrayDeque<String>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (child in allFolders) {
                if (child.parentId == cur && result.add(child.id)) {
                    queue.add(child.id)
                }
            }
        }
        return result
    }

    fun trashFolder(folder: VaultFolder) {
        val db = activeDb ?: return
        val now = System.currentTimeMillis()
        val treeIds = collectDescendantFolderIds(folder.id, db.folders.value)
        db.folders.value.filter { it.id in treeIds }.forEach {
            db.upsertFolder(it.copy(isTrashed = true, trashedAtMs = now))
        }
        db.files.value.filter { it.folderId in treeIds && !it.isTrashed }.forEach {
            db.upsertFile(it.copy(isTrashed = true, trashedAtMs = now))
        }
        scheduleDebouncedAutoPin(3_500L)
    }

    fun restoreFolder(folder: VaultFolder) {
        val db = activeDb ?: return
        val treeIds = collectDescendantFolderIds(folder.id, db.folders.value)
        db.folders.value.filter { it.id in treeIds }.forEach {
            db.upsertFolder(it.copy(isTrashed = false, trashedAtMs = null))
        }
        db.files.value.filter { it.folderId in treeIds && it.isTrashed }.forEach {
            db.upsertFile(it.copy(isTrashed = false, trashedAtMs = null))
        }
        scheduleDebouncedAutoPin(3_500L)
    }

    fun renameFile(file: VaultFile, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        activeDb?.upsertFile(file.copy(name = clean, updatedAtMs = System.currentTimeMillis()))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun moveFile(file: VaultFile, targetFolderId: String?) {
        activeDb?.upsertFile(file.copy(folderId = targetFolderId, updatedAtMs = System.currentTimeMillis()))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun toggleStarFile(file: VaultFile) {
        activeDb?.upsertFile(file.copy(isStarred = !file.isStarred, updatedAtMs = System.currentTimeMillis()))
    }

    fun toggleKeepOffline(file: VaultFile) {
        val engine = transferEngine
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        if (file.keepOffline) {
            session.clearOfflineFile(file.id)
            db.upsertFile(file.copy(keepOffline = false, updatedAtMs = System.currentTimeMillis()))
            _uiState.update { it.copy(statusBanner = "Removed '${file.name}' from offline cache") }
            return
        }
        if (engine == null) {
            _uiState.update { it.copy(errorBanner = "Connect Telegram once to cache file for offline use") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Caching '${file.name}' encrypted offline...") }
            runCatching {
                engine.pinOfflineEncryptedChunks(file)
            }.onSuccess {
                _uiState.update { it.copy(statusBanner = "Pinned '${file.name}' encrypted in offline vault") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Offline pin failed") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun trashFile(file: VaultFile) {
        activeDb?.upsertFile(file.copy(isTrashed = true, trashedAtMs = System.currentTimeMillis()))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun restoreFile(file: VaultFile) {
        activeDb?.upsertFile(file.copy(isTrashed = false, trashedAtMs = null))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun deleteFileForever(file: VaultFile) {
        val db = activeDb ?: return
        val repo = tgRepo
        val session = VaultSessionManager.activeSession.value
        viewModelScope.launch {
            runCatching {
                if (repo != null && file.telegramChatId != 0L && file.chunks.isNotEmpty()) {
                    repo.deleteMessages(file.telegramChatId, file.chunks.map { it.messageId })
                }
            }
            if (session != null) {
                if (!file.localThumbFile.isNullOrBlank()) {
                    File(session.thumbsDir, file.localThumbFile).delete()
                }
                session.clearOfflineFile(file.id)
            }
            db.deleteFilePermanently(file.id)
            _uiState.update { it.copy(statusBanner = "Deleted ${file.name} from vault & Telegram") }
            scheduleDebouncedAutoPin(2_500L)
        }
    }

    fun deleteFolderForever(folder: VaultFolder) {
        val db = activeDb ?: return
        val repo = tgRepo
        val session = VaultSessionManager.activeSession.value
        viewModelScope.launch {
            val treeIds = collectDescendantFolderIds(folder.id, db.folders.value)
            val childFiles = db.files.value.filter { it.folderId in treeIds }
            val byChat = childFiles.filter { it.telegramChatId != 0L }.groupBy { it.telegramChatId }
            byChat.forEach { (chatId, list) ->
                val msgIds = list.flatMap { f -> f.chunks.map { c -> c.messageId } }
                runCatching { repo?.deleteMessages(chatId, msgIds) }
            }
            childFiles.forEach { f ->
                if (session != null) {
                    if (!f.localThumbFile.isNullOrBlank()) {
                        File(session.thumbsDir, f.localThumbFile).delete()
                    }
                    session.clearOfflineFile(f.id)
                }
                db.deleteFilePermanently(f.id)
            }
            treeIds.forEach { id -> db.deleteFolderPermanently(id) }
            _uiState.update { it.copy(statusBanner = "Permanently deleted ${folder.name}") }
            scheduleDebouncedAutoPin(2_500L)
        }
    }

    fun emptyTrash() {
        val db = activeDb ?: return
        val repo = tgRepo
        val session = VaultSessionManager.activeSession.value
        viewModelScope.launch {
            val trashedFiles = db.files.value.filter { it.isTrashed }
            val trashedFolders = db.folders.value.filter { it.isTrashed }
            val trashedNotes = db.notes.value.filter { it.isTrashed }
            trashedFiles.filter { it.telegramChatId != 0L }.groupBy { it.telegramChatId }.forEach { (chatId, list) ->
                val msgIds = list.flatMap { f -> f.chunks.map { c -> c.messageId } }
                runCatching { repo?.deleteMessages(chatId, msgIds) }
            }
            trashedFiles.forEach { f ->
                if (session != null) {
                    if (!f.localThumbFile.isNullOrBlank()) {
                        File(session.thumbsDir, f.localThumbFile).delete()
                    }
                    session.clearOfflineFile(f.id)
                }
                db.deleteFilePermanently(f.id)
            }
            trashedFolders.forEach { db.deleteFolderPermanently(it.id) }
            trashedNotes.forEach { db.deleteNotePermanently(it.id) }
            _uiState.update { it.copy(statusBanner = "Emptied trash (${trashedFiles.size} file(s), ${trashedNotes.size} note(s))") }
        }
    }

    // ---- Encrypted Notes CRUD ----

    fun saveEncryptedNote(noteId: String?, title: String, content: String, isPinned: Boolean = false) {
        val db = activeDb ?: return
        val cleanTitle = title.trim().ifBlank { "Untitled Note" }
        val now = System.currentTimeMillis()
        val existing = noteId?.let { id -> db.notes.value.firstOrNull { it.id == id } }
        val note = EncryptedNote(
            id = existing?.id ?: UUID.randomUUID().toString(),
            folderId = existing?.folderId ?: _uiState.value.currentFolderId,
            title = cleanTitle,
            content = content,
            isPinned = existing?.isPinned ?: isPinned,
            isTrashed = existing?.isTrashed ?: false,
            createdAtMs = existing?.createdAtMs ?: now,
            updatedAtMs = now
        )
        db.upsertNote(note)
        _uiState.update { it.copy(statusBanner = "Encrypted note saved") }
        scheduleDebouncedAutoPin(3_500L)
    }

    fun togglePinNote(note: EncryptedNote) {
        activeDb?.upsertNote(note.copy(isPinned = !note.isPinned, updatedAtMs = System.currentTimeMillis()))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun trashNote(note: EncryptedNote) {
        activeDb?.upsertNote(note.copy(isTrashed = true, updatedAtMs = System.currentTimeMillis()))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun restoreNote(note: EncryptedNote) {
        activeDb?.upsertNote(note.copy(isTrashed = false, updatedAtMs = System.currentTimeMillis()))
        scheduleDebouncedAutoPin(3_500L)
    }

    fun deleteNoteForever(note: EncryptedNote) {
        activeDb?.deleteNotePermanently(note.id)
        scheduleDebouncedAutoPin(3_500L)
    }

    // ---- Batch Selection Actions ----

    fun batchMoveSelectedFiles(targetFolderId: String?) {
        val db = activeDb ?: return
        val fileIds = _uiState.value.selectedFileIds
        val now = System.currentTimeMillis()
        db.files.value.filter { it.id in fileIds }.forEach {
            db.upsertFile(it.copy(folderId = targetFolderId, updatedAtMs = now))
        }
        clearSelection()
        _uiState.update { it.copy(statusBanner = "Moved ${fileIds.size} file(s)") }
    }

    fun batchStarSelected() {
        val db = activeDb ?: return
        val s = _uiState.value
        val now = System.currentTimeMillis()
        db.folders.value.filter { it.id in s.selectedFolderIds }.forEach {
            db.upsertFolder(it.copy(isStarred = true, updatedAtMs = now))
        }
        db.files.value.filter { it.id in s.selectedFileIds }.forEach {
            db.upsertFile(it.copy(isStarred = true, updatedAtMs = now))
        }
        clearSelection()
    }

    fun batchTrashSelected() {
        val db = activeDb ?: return
        val s = _uiState.value
        db.folders.value.filter { it.id in s.selectedFolderIds }.forEach { trashFolder(it) }
        db.files.value.filter { it.id in s.selectedFileIds }.forEach { trashFile(it) }
        clearSelection()
    }

    fun batchRestoreSelected() {
        val db = activeDb ?: return
        val s = _uiState.value
        db.folders.value.filter { it.id in s.selectedFolderIds }.forEach { restoreFolder(it) }
        db.files.value.filter { it.id in s.selectedFileIds }.forEach { restoreFile(it) }
        clearSelection()
    }

    fun batchDeleteSelectedForever() {
        val db = activeDb ?: return
        val s = _uiState.value
        db.files.value.filter { it.id in s.selectedFileIds }.forEach { deleteFileForever(it) }
        db.folders.value.filter { it.id in s.selectedFolderIds }.forEach { deleteFolderForever(it) }
        clearSelection()
    }

    // ---- Share Pack (.zdpack) ----

    fun exportSharePack(files: List<VaultFile>, destUri: Uri, sharePassword: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                val bytes = SealedPackageManager.createSharePackBytes(session, files, sharePassword.toCharArray())
                appContext.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("Cannot open destination URI")
            }.onSuccess {
                clearSelection()
                _uiState.update { it.copy(statusBanner = "Exported ${files.size} file(s) as encrypted .zdpack") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Share pack export failed") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun importSharePack(srcUri: Uri, sharePassword: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                val bytes = appContext.contentResolver.openInputStream(srcUri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Cannot read .zdpack file")
                SealedPackageManager.importSharePackBytes(
                    packBytes = bytes,
                    sharePassword = sharePassword.toCharArray(),
                    session = session,
                    db = db,
                    targetFolderId = _uiState.value.currentFolderId
                )
            }.onSuccess { count ->
                _uiState.update { it.copy(statusBanner = "Imported $count encrypted file(s) from .zdpack") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Import failed") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    // ---- Uploads & Viewer (Streaming + Offline) ----

    fun uploadUris(uris: List<Uri>) {
        val session = VaultSessionManager.activeSession.value ?: return
        if (session.isDecoyMode) {
            _uiState.update { it.copy(errorBanner = "Connect Telegram in Settings to upload cloud files") }
            return
        }
        val engine = transferEngine ?: run {
            _uiState.update { it.copy(errorBanner = "Connect your Telegram account before uploading") }
            return
        }
        if (session.profile.vaultChatId == 0L) {
            _uiState.update { it.copy(errorBanner = "Bind a Private Telegram Vault channel first") }
            return
        }
        val folderId = _uiState.value.currentFolderId
        uris.forEach { uri -> engine.enqueueUpload(uri, folderId) }
        _uiState.update { it.copy(statusBanner = "Queued ${uris.size} encrypted upload(s)") }
    }

    fun enqueuePendingShare(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { it.copy(pendingSharedUris = it.pendingSharedUris + uris) }
    }

    fun flushPendingSharedUris() {
        val pending = _uiState.value.pendingSharedUris
        if (pending.isEmpty()) return
        _uiState.update { it.copy(pendingSharedUris = emptyList()) }
        uploadUris(pending)
    }

    fun openFileInViewer(file: VaultFile) {
        val session = VaultSessionManager.activeSession.value ?: return
        val isStreamableMedia = (file.category == MediaCategory.VIDEO || file.category == MediaCategory.AUDIO) &&
            file.chunks.isNotEmpty()
        val streamFactory = if (isStreamableMedia) {
            EncryptedVaultMediaDataSource.Factory(file, session, tgRepo)
        } else {
            null
        }

        val engine = transferEngine
        val cached = engine?.getExistingDecryptedFile(file) ?: existingLocalDecrypted(session, file)
        _uiState.update {
            it.copy(
                selectedViewerFile = file,
                viewerReadyLocalFile = cached,
                viewerMediaDataSourceFactory = streamFactory
            )
        }

        if (cached != null || isStreamableMedia) return

        // Decrypt from offline vault directly if offline or TransferEngine not started
        val allOfflinePresent = file.chunks.isNotEmpty() &&
            file.chunks.all { c -> session.offlineCacheFileFor(file.id, c.chunkIndex).exists() }
        if (allOfflinePresent) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { decryptFromOfflineChunks(session, file) }
                    .onSuccess { readyFile ->
                        if (_uiState.value.selectedViewerFile?.id == file.id) {
                            _uiState.update { it.copy(viewerReadyLocalFile = readyFile) }
                        }
                    }
                    .onFailure { e -> _uiState.update { it.copy(errorBanner = e.message) } }
            }
            return
        }

        if (engine == null) {
            _uiState.update { it.copy(errorBanner = "Connect Telegram to open non-offline file") }
            return
        }

        engine.enqueueDownloadToSecureCache(
            vaultFile = file,
            onReady = { readyFile ->
                if (_uiState.value.selectedViewerFile?.id == file.id) {
                    _uiState.update { it.copy(viewerReadyLocalFile = readyFile) }
                }
            },
            onError = { err ->
                _uiState.update { it.copy(errorBanner = err) }
            }
        )
    }

    private fun existingLocalDecrypted(session: ActiveVaultSession, file: VaultFile): File? {
        val safeName = file.name.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        val target = File(session.secureTmpDir, "${file.id}_$safeName")
        return if (target.exists() && target.length() == file.sizeBytes) target else null
    }

    private fun decryptFromOfflineChunks(session: ActiveVaultSession, file: VaultFile): File {
        val safeName = file.name.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        val dest = File(session.secureTmpDir, "${file.id}_$safeName")
        val tmp = File(session.secureTmpDir, "${file.id}_offline_assemble.tmp")
        val sorted = file.chunks.sortedBy { it.chunkIndex }
        val decryptKey = session.resolveFileKey(file)
        FileOutputStream(tmp).use { fos ->
            for (chunk in sorted) {
                val enc = session.offlineCacheFileFor(file.id, chunk.chunkIndex)
                val aad = "${file.id}:${chunk.chunkIndex}".toByteArray(Charsets.UTF_8)
                VaultCrypto.decryptFileToStream(decryptKey, enc, fos, aad)
            }
        }
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        return dest
    }

    fun openAdjacentViewerFile(delta: Int) {
        val current = _uiState.value.selectedViewerFile ?: return
        val pool = if (_uiState.value.selectedTab == DriveTab.PHOTOS) {
            _uiState.value.allPhotosAndVideos
        } else {
            _uiState.value.visibleFiles
        }
        val idx = pool.indexOfFirst { it.id == current.id }
        if (idx < 0) return
        val target = pool.getOrNull(idx + delta) ?: return
        openFileInViewer(target)
    }

    fun hasAdjacentViewerFile(delta: Int): Boolean {
        val current = _uiState.value.selectedViewerFile ?: return false
        val pool = if (_uiState.value.selectedTab == DriveTab.PHOTOS) {
            _uiState.value.allPhotosAndVideos
        } else {
            _uiState.value.visibleFiles
        }
        val idx = pool.indexOfFirst { it.id == current.id }
        return idx >= 0 && (idx + delta) in pool.indices
    }

    fun closeViewer() {
        _uiState.update {
            it.copy(
                selectedViewerFile = null,
                viewerReadyLocalFile = null,
                viewerMediaDataSourceFactory = null
            )
        }
    }

    fun exportDecryptedToDownloads(file: VaultFile, localDecrypted: File) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                        put(MediaStore.Downloads.MIME_TYPE, file.mimeType)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ZubroDrive")
                    }
                    val uri = appContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("MediaStore export unavailable")
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        localDecrypted.inputStream().use { it.copyTo(out) }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ZubroDrive").apply { mkdirs() }
                    localDecrypted.copyTo(File(dir, file.name), overwrite = true)
                }
            }.onSuccess {
                _uiState.update { it.copy(statusBanner = "Saved decrypted copy to Downloads/ZubroDrive/${file.name}") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Export failed") }
            }
        }
    }

    fun shareDecryptedFile(file: VaultFile, localDecrypted: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                localDecrypted
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = file.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(Intent.createChooser(intent, "Share ${file.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }.onFailure { e ->
            _uiState.update { it.copy(errorBanner = e.message ?: "Unable to share file") }
        }
    }

    fun loadThumbBytes(file: VaultFile): ByteArray? {
        val session = VaultSessionManager.activeSession.value ?: return null
        return ThumbnailCryptoHelper.loadDecryptedThumbBytes(
            vaultId = session.profile.vaultId,
            fileId = file.id,
            thumbFileName = file.localThumbFile,
            thumbsDir = session.thumbsDir,
            fileKey = session.resolveFileKey(file)
        )
    }

    // ---- Free Up Phone Space ----

    fun scanReclaimableSpace() {
        val db = activeDb ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val summary = FreeUpSpaceManager.scanReclaimableMedia(appContext, db)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    spaceCleanerSummary = summary,
                    statusBanner = if (summary.items.isEmpty()) {
                        "No verified duplicate local media found to clean"
                    } else null
                )
            }
        }
    }

    fun dismissSpaceCleaner() {
        _uiState.update { it.copy(spaceCleanerSummary = null) }
    }

    fun deleteReclaimedMediaLegacy(uris: List<Uri>) {
        viewModelScope.launch {
            val deleted = FreeUpSpaceManager.deleteLegacyDirect(appContext, uris)
            _uiState.update {
                it.copy(
                    spaceCleanerSummary = null,
                    statusBanner = "Freed space by removing $deleted backed-up local file(s)"
                )
            }
        }
    }

    fun onSpaceCleanerPlatformCompleted(deletedCount: Int) {
        _uiState.update {
            it.copy(
                spaceCleanerSummary = null,
                statusBanner = "Removed $deletedCount backed-up local photo/video(s) safely"
            )
        }
    }

    // ---- In-App Updater ----

    fun checkForAppUpdate(silent: Boolean = false) {
        viewModelScope.launch {
            val res = UpdateChecker.checkForUpdate()
            _uiState.update { state ->
                val banner = if (!silent && !res.updateAvailable && res.error == null) {
                    "You are on the latest release (v${res.currentVersion})"
                } else {
                    state.statusBanner
                }
                val err = if (!silent && res.error != null) res.error else state.errorBanner
                state.copy(updateState = res, statusBanner = banner, errorBanner = err)
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val current = _uiState.value.updateState
        if (!current.updateAvailable || current.apkUrl.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(updateState = it.updateState.copy(isDownloading = true, error = null)) }
            runCatching {
                val apkFile = UpdateChecker.downloadAndVerifyApk(
                    context = appContext,
                    url = current.apkUrl,
                    expectedSha256 = current.expectedSha256
                )
                UpdateChecker.launchInstaller(appContext, apkFile)
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        updateState = it.updateState.copy(isDownloading = false, error = e.message),
                        errorBanner = e.message ?: "Update failed"
                    )
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(updateState = it.updateState.copy(isDownloading = false))
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        val tag = _uiState.value.updateState.tag
        val nextPrefs = _uiState.value.uiPrefs.copy(dismissedUpdateTag = tag)
        uiPrefsStore.save(nextPrefs)
        _uiState.update { it.copy(uiPrefs = nextPrefs) }
    }

    // ---- Transfers ----

    fun pauseTransfer(id: String) = transferEngine?.pauseTransfer(id)
    fun resumeTransfer(id: String) = transferEngine?.resumeOrRetry(id)
    fun cancelTransfer(id: String) = transferEngine?.cancelTransfer(id)
    fun clearFinishedTransfers() = transferEngine?.clearFinished()

    // ---- Settings, Auto-Backup, Security & Recovery ----

    fun refreshDeviceBuckets() {
        viewModelScope.launch(Dispatchers.IO) {
            val buckets = MediaAutoBackupScanner.listMediaBuckets(appContext)
            _uiState.update { it.copy(deviceBuckets = buckets) }
        }
    }

    fun toggleBucketBackup(bucket: DeviceMediaBucket) {
        val db = activeDb ?: return
        val session = VaultSessionManager.activeSession.value ?: return
        val current = db.backupBuckets.value.associateBy { it.bucketId }.toMutableMap()
        val prev = current[bucket.bucketId]?.enabled ?: false
        current[bucket.bucketId] = BackupBucketConfig(
            bucketId = bucket.bucketId,
            bucketName = bucket.bucketName,
            enabled = !prev
        )
        val bucketList = current.values.toList()
        db.saveBackupBuckets(bucketList)

        if (session.profile.autoBackupWhileLockedEnabled) {
            LockedDepositManager.saveLockedBucketConfig(
                session.vaultRootDir,
                bucketList,
                session.profile.autoBackupIncludeVideos
            )
        }
        if (bucketList.any { it.enabled }) {
            AutoBackupWorkScheduler.schedule(appContext, session.profile.autoBackupWifiOnly, session.profile.autoBackupChargingOnly)
        } else {
            AutoBackupWorkScheduler.cancel(appContext)
        }
    }

    fun updateAutoBackupConstraints(
        wifiOnly: Boolean,
        chargingOnly: Boolean,
        includeVideos: Boolean,
        whileLocked: Boolean = _uiState.value.activeProfile?.autoBackupWhileLockedEnabled ?: false,
        autoIndexEveryN: Int = _uiState.value.activeProfile?.autoIndexPinEveryN ?: 1
    ) {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        val updated = session.profile.copy(
            autoBackupWifiOnly = wifiOnly,
            autoBackupChargingOnly = chargingOnly,
            autoBackupIncludeVideos = includeVideos,
            autoBackupWhileLockedEnabled = whileLocked,
            autoIndexPinEveryN = autoIndexEveryN
        )
        registry.updateAccount(updated)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update { it.copy(activeProfile = updated) }

        if (whileLocked) {
            LockedDepositManager.saveLockedBucketConfig(session.vaultRootDir, db.backupBuckets.value, includeVideos)
        } else {
            LockedDepositManager.clearLockedBucketConfig(session.vaultRootDir)
        }

        if (db.backupBuckets.value.any { it.enabled }) {
            AutoBackupWorkScheduler.schedule(appContext, wifiOnly, chargingOnly)
        }
    }

    fun runAutoBackupNow() {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        val engine = transferEngine ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Scanning device folders for new media...") }
            val count = MediaAutoBackupScanner.runBackupPass(
                context = appContext,
                session = session,
                db = db,
                engine = engine,
                enabledBuckets = db.backupBuckets.value,
                includeVideos = session.profile.autoBackupIncludeVideos
            )
            _uiState.update {
                it.copy(
                    isBusy = false,
                    statusBanner = if (count > 0) "Queued $count new file(s) for encrypted backup" else "All selected folders are up to date"
                )
            }
        }
    }

    fun updateSecurityPrefs(flagSecure: Boolean, autoLockMinutes: Int) {
        val session = VaultSessionManager.activeSession.value ?: return
        val updated = session.profile.copy(
            flagSecureEnabled = flagSecure,
            autoLockMinutes = autoLockMinutes
        )
        registry.updateAccount(updated)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update { it.copy(activeProfile = updated, statusBanner = "Security preferences updated") }
    }

    fun clearLocalTempCache() {
        val session = VaultSessionManager.activeSession.value ?: return
        session.secureTmpDir.listFiles()?.forEach { it.deleteRecursively() }
        queryTrigger.update { it + 1 }
        _uiState.update { it.copy(statusBanner = "Cleared decrypted temp cache (Offline Vault intact)") }
    }

    fun backupVaultIndexToTelegram(masterPassword: String? = null) {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        val repo = tgRepo ?: run {
            _uiState.update { it.copy(errorBanner = "Connect Telegram first") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                VaultRecoveryManager.backupVaultIndexToTelegram(
                    session = session,
                    db = db,
                    repo = repo,
                    masterPassword = masterPassword?.takeIf { it.isNotBlank() }?.toCharArray()
                )
            }.onSuccess { msgId ->
                _uiState.update { it.copy(statusBanner = "Encrypted Vault Index backed up & pinned (Msg #$msgId)") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Index backup failed") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun exportLocalRecoveryIndex(destUri: Uri, masterPassword: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                val payload = VaultRecoveryManager.createRecoveryEnvelopeBytes(
                    session = session,
                    db = db,
                    masterPassword = masterPassword.toCharArray()
                )
                appContext.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(payload)
                } ?: throw IllegalStateException("Cannot write to selected file")
            }.onSuccess {
                _uiState.update { it.copy(statusBanner = "Saved offline encrypted recovery file (.zdidx)") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Export failed") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun importLocalRecoveryIndex(srcUri: Uri, masterPassword: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                val bytes = appContext.contentResolver.openInputStream(srcUri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Cannot read selected recovery file")
                val (snapshot, recoveredRootKey) = VaultRecoveryManager.decryptRecoveryEnvelopeBytes(
                    envelopeBytes = bytes,
                    masterPassword = masterPassword.toCharArray()
                )
                try {
                    val updatedProfile = VaultRecoveryManager.applyRecoveredSnapshotWithKeyring(
                        session = session,
                        db = db,
                        registry = registry,
                        snapshot = snapshot,
                        recoveredRootKey = recoveredRootKey
                    )
                    VaultSessionManager.refreshProfile(updatedProfile)
                    _uiState.update {
                        it.copy(
                            activeProfile = updatedProfile,
                            statusBanner = "Imported ${snapshot.files.size} files, ${snapshot.folders.size} folders & ${snapshot.notes.size} notes"
                        )
                    }
                } finally {
                    recoveredRootKey.fill(0)
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Offline import failed") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun restoreVaultIndexFromTelegram(channelChatId: Long, masterPassword: String) {
        val session = VaultSessionManager.activeSession.value ?: return
        val db = activeDb ?: return
        val repo = tgRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorBanner = null) }
            runCatching {
                val (snapshot, recoveredRootKey) = withContext(Dispatchers.IO) {
                    VaultRecoveryManager.restoreVaultIndexFromTelegram(
                        repo = repo,
                        chatId = channelChatId,
                        masterPassword = masterPassword.toCharArray()
                    )
                }
                try {
                    val updatedProfile = VaultRecoveryManager.applyRecoveredSnapshotWithKeyring(
                        session = session,
                        db = db,
                        registry = registry,
                        snapshot = snapshot,
                        recoveredRootKey = recoveredRootKey
                    )
                    VaultSessionManager.refreshProfile(updatedProfile)
                    _uiState.update {
                        it.copy(
                            activeProfile = updatedProfile,
                            channelBackupProbe = null,
                            statusBanner = "Restored ${snapshot.files.size} files, ${snapshot.folders.size} folders & ${snapshot.notes.size} notes via keyring"
                        )
                    }
                } finally {
                    recoveredRootKey.fill(0)
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Restore failed") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    // ---- Welcome Screen One-Flow Telegram & Offline Backup Restore ----

    fun startTelegramRestoreWizard(
        customApiId: Int = BuildConfig.DEFAULT_TG_API_ID,
        customApiHash: String = BuildConfig.DEFAULT_TG_API_HASH
    ) {
        val cleanHash = customApiHash.trim()
        if (customApiId <= 0 || cleanHash.length < 16) {
            _uiState.update {
                it.copy(
                    restoreWizard = it.restoreWizard.copy(
                        active = true,
                        customApiId = customApiId,
                        customApiHash = cleanHash,
                        tgAuthState = TgAuthState.Uninitialized,
                        errorMessage = if (customApiId > 0 || cleanHash.isNotBlank()) "Enter valid Telegram API ID and Hash" else null
                    )
                )
            }
            return
        }

        restoreTdJob?.cancel()
        restoreTdJob = null
        restoreTdClient?.close()
        restoreTdClient = null
        restoreTdRepo = null
        recoveryTdKey?.fill(0)

        val recoveryDir = File(appContext.filesDir, "recovery_tdlib").apply {
            deleteRecursively()
            mkdirs()
        }
        val tdKey = VaultCrypto.randomBytes(32)
        recoveryTdKey = tdKey

        val client = VaultTdClient(
            tdlibDir = recoveryDir.absolutePath,
            databaseEncryptionKey = tdKey,
            apiId = customApiId,
            apiHash = cleanHash
        )
        val repo = TelegramVaultRepository(client)
        restoreTdClient = client
        restoreTdRepo = repo

        _uiState.update {
            it.copy(
                restoreWizard = RestoreWizardState(
                    active = true,
                    customApiId = customApiId,
                    customApiHash = cleanHash,
                    tgAuthState = TgAuthState.Initializing
                )
            )
        }
        client.start()

        restoreTdJob = viewModelScope.launch {
            client.authState.collect { auth ->
                _uiState.update { st ->
                    st.copy(restoreWizard = st.restoreWizard.copy(tgAuthState = auth))
                }
                if (auth is TgAuthState.Ready) {
                    runCatching {
                        val user = repo.getCurrentUser()
                        val channels = repo.listVaultCandidateChats()
                        _uiState.update { st ->
                            st.copy(
                                restoreWizard = st.restoreWizard.copy(
                                    tgUser = user,
                                    candidateChannels = channels,
                                    errorMessage = null
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun sendRestorePhone(phone: String) {
        val repo = restoreTdRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = true, errorMessage = null)) }
            runCatching { repo.sendPhoneNumber(phone) }
                .onFailure { e -> _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(errorMessage = e.message)) } }
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = false)) }
        }
    }

    fun submitRestoreOtp(code: String) {
        val repo = restoreTdRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = true, errorMessage = null)) }
            runCatching { repo.verifyOtpCode(code) }
                .onFailure { e -> _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(errorMessage = e.message)) } }
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = false)) }
        }
    }

    fun submitRestore2Fa(password: String) {
        val repo = restoreTdRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = true, errorMessage = null)) }
            runCatching { repo.verify2FaPassword(password) }
                .onFailure { e -> _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(errorMessage = e.message)) } }
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = false)) }
        }
    }

    fun selectRestoreChannel(channel: TelegramChannelInfo) {
        val repo = restoreTdRepo ?: return
        _uiState.update {
            it.copy(
                restoreWizard = it.restoreWizard.copy(
                    selectedChannel = channel,
                    isProbingChannel = true,
                    channelProbe = null,
                    errorMessage = null
                )
            )
        }
        viewModelScope.launch {
            val probe = runCatching {
                withContext(Dispatchers.IO) { repo.probeChannelBackup(channel.chatId) }
            }.getOrElse { e ->
                _uiState.update {
                    it.copy(
                        restoreWizard = it.restoreWizard.copy(
                            isProbingChannel = false,
                            errorMessage = e.message ?: "Unable to scan channel"
                        )
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    restoreWizard = it.restoreWizard.copy(
                        isProbingChannel = false,
                        channelProbe = probe
                    )
                )
            }
        }
    }

    fun completeTelegramRestore(masterPassword: String) {
        val wizard = _uiState.value.restoreWizard
        val channel = wizard.selectedChannel ?: return
        val repo = restoreTdRepo ?: return
        val client = restoreTdClient ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = true, errorMessage = null)) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val (snapshot, recoveredRootKey) = VaultRecoveryManager.restoreVaultIndexFromTelegram(
                        repo = repo,
                        chatId = channel.chatId,
                        masterPassword = masterPassword.toCharArray()
                    )
                    val tdKeyCopy = recoveryTdKey?.copyOf()
                    try {
                        restoreTdJob?.cancel()
                        restoreTdJob = null
                        client.closeAndAwait(2500L)
                        restoreTdClient = null
                        restoreTdRepo = null

                        val createdProfile = registry.importRecoveredAccount(
                            username = snapshot.vaultUsername,
                            displayName = snapshot.vaultDisplayName,
                            password = masterPassword.toCharArray(),
                            recoveredRootKey = recoveredRootKey,
                            telegramApiId = wizard.customApiId,
                            telegramApiHash = wizard.customApiHash,
                            vaultChatId = channel.chatId,
                            vaultChatTitle = channel.title,
                            customTdDbKey = tdKeyCopy
                        )

                        val vaultRootDir = File(appContext.filesDir, "vaults/${createdProfile.vaultId}").apply { mkdirs() }
                        val recoveryDir = File(appContext.filesDir, "recovery_tdlib")
                        val targetTdDir = File(vaultRootDir, "tdlib")
                        if (recoveryDir.exists()) {
                            targetTdDir.deleteRecursively()
                            if (!recoveryDir.renameTo(targetTdDir)) {
                                recoveryDir.copyRecursively(targetTdDir, overwrite = true)
                                recoveryDir.deleteRecursively()
                            }
                        }

                        val metaKey = VaultCrypto.deriveSubKey(recoveredRootKey, "metadata_v1")
                        val recoveredFileKey = VaultCrypto.deriveSubKey(recoveredRootKey, "files_v1")
                        val primaryKeyId = VaultCrypto.sha256Hex(recoveredFileKey).take(16)
                        recoveredFileKey.fill(0)
                        val initDb = VaultDatabase(appContext, vaultRootDir, metaKey)
                        val finalProfile = try {
                            VaultRecoveryManager.applyRecoveredSnapshot(
                                vaultId = createdProfile.vaultId,
                                currentProfile = createdProfile,
                                metadataKey = metaKey,
                                currentPrimaryFileKeyId = primaryKeyId,
                                db = initDb,
                                registry = registry,
                                snapshot = snapshot,
                                recoveredRootKey = recoveredRootKey
                            )
                        } finally {
                            initDb.close()
                            metaKey.fill(0)
                        }

                        withContext(Dispatchers.Main) {
                            recoveryTdKey?.fill(0)
                            recoveryTdKey = null
                            _uiState.update {
                                it.copy(
                                    restoreWizard = RestoreWizardState(),
                                    statusBanner = "Restored ${snapshot.files.size} files, ${snapshot.folders.size} folders & ${snapshot.notes.size} notes"
                                )
                            }
                            VaultSessionManager.openSession(appContext, finalProfile, recoveredRootKey)
                        }
                    } finally {
                        tdKeyCopy?.fill(0)
                        recoveredRootKey.fill(0)
                    }
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        restoreWizard = it.restoreWizard.copy(
                            isBusy = false,
                            errorMessage = e.message ?: "Restore failed"
                        )
                    )
                }
            }
        }
    }

    fun restoreFromLocalIndexOnWelcome(srcUri: Uri, masterPassword: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(restoreWizard = it.restoreWizard.copy(isBusy = true, errorMessage = null)) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = appContext.contentResolver.openInputStream(srcUri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Cannot read selected recovery file")
                    val (snapshot, recoveredRootKey) = VaultRecoveryManager.decryptRecoveryEnvelopeBytes(
                        envelopeBytes = bytes,
                        masterPassword = masterPassword.toCharArray()
                    )
                    try {
                        val createdProfile = registry.importRecoveredAccount(
                            username = snapshot.vaultUsername,
                            displayName = snapshot.vaultDisplayName,
                            password = masterPassword.toCharArray(),
                            recoveredRootKey = recoveredRootKey,
                            telegramApiId = BuildConfig.DEFAULT_TG_API_ID,
                            telegramApiHash = BuildConfig.DEFAULT_TG_API_HASH,
                            vaultChatId = snapshot.vaultChatId,
                            vaultChatTitle = snapshot.vaultChatTitle
                        )
                        val vaultRootDir = File(appContext.filesDir, "vaults/${createdProfile.vaultId}").apply { mkdirs() }
                        val metaKey = VaultCrypto.deriveSubKey(recoveredRootKey, "metadata_v1")
                        val recoveredFileKey = VaultCrypto.deriveSubKey(recoveredRootKey, "files_v1")
                        val primaryKeyId = VaultCrypto.sha256Hex(recoveredFileKey).take(16)
                        recoveredFileKey.fill(0)
                        val initDb = VaultDatabase(appContext, vaultRootDir, metaKey)
                        val finalProfile = try {
                            VaultRecoveryManager.applyRecoveredSnapshot(
                                vaultId = createdProfile.vaultId,
                                currentProfile = createdProfile,
                                metadataKey = metaKey,
                                currentPrimaryFileKeyId = primaryKeyId,
                                db = initDb,
                                registry = registry,
                                snapshot = snapshot,
                                recoveredRootKey = recoveredRootKey
                            )
                        } finally {
                            initDb.close()
                            metaKey.fill(0)
                        }

                        withContext(Dispatchers.Main) {
                            cancelRestoreWizard()
                            _uiState.update {
                                it.copy(
                                    statusBanner = "Restored ${snapshot.files.size} files & ${snapshot.notes.size} notes from .zdidx"
                                )
                            }
                            VaultSessionManager.openSession(appContext, finalProfile, recoveredRootKey)
                        }
                    } finally {
                        recoveredRootKey.fill(0)
                    }
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        restoreWizard = it.restoreWizard.copy(
                            isBusy = false,
                            errorMessage = e.message ?: "Offline restore failed"
                        )
                    )
                }
            }
        }
    }

    fun cancelRestoreWizard() {
        restoreTdJob?.cancel()
        restoreTdJob = null
        restoreTdClient?.close()
        restoreTdClient = null
        restoreTdRepo = null
        recoveryTdKey?.fill(0)
        recoveryTdKey = null
        File(appContext.filesDir, "recovery_tdlib").deleteRecursively()
        _uiState.update { it.copy(restoreWizard = RestoreWizardState()) }
    }

    override fun onCleared() {
        cancelRestoreWizard()
        teardownRuntime()
        super.onCleared()
    }

    fun clearBanners() {
        _uiState.update { it.copy(statusBanner = null, errorBanner = null) }
    }
}
