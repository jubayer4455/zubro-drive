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
import com.zubro.drive.data.auth.VaultAccountRegistry
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.BackupBucketConfig
import com.zubro.drive.data.db.MediaCategory
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.data.db.VaultFolder
import com.zubro.drive.data.db.VaultStorageStats
import com.zubro.drive.engine.AutoBackupSignal
import com.zubro.drive.engine.AutoBackupWorkScheduler
import com.zubro.drive.engine.DeviceMediaBucket
import com.zubro.drive.engine.MediaAutoBackupScanner
import com.zubro.drive.engine.ThumbnailCryptoHelper
import com.zubro.drive.engine.TransferEngine
import com.zubro.drive.engine.VaultRecoveryManager
import com.zubro.drive.security.ActiveVaultSession
import com.zubro.drive.security.BiometricKeyManager
import com.zubro.drive.security.VaultSessionManager
import com.zubro.drive.telegram.TelegramChannelInfo
import com.zubro.drive.telegram.TelegramUserInfo
import com.zubro.drive.telegram.TelegramVaultRepository
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.telegram.VaultTdClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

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
    TRASH
}

enum class SortOption {
    NEWEST,
    NAME_ASC,
    SIZE_DESC
}

data class DriveUiState(
    val accounts: List<VaultProfile> = emptyList(),
    val activeProfile: VaultProfile? = null,
    val selectedTab: DriveTab = DriveTab.DRIVE,
    val currentFolderId: String? = null,
    val folderPath: List<VaultFolder> = emptyList(),
    val visibleFolders: List<VaultFolder> = emptyList(),
    val visibleFiles: List<VaultFile> = emptyList(),
    val allPhotosAndVideos: List<VaultFile> = emptyList(),
    val transfers: List<TransferItem> = emptyList(),
    val stats: VaultStorageStats = VaultStorageStats(),
    val searchQuery: String = "",
    val filter: DriveFilter = DriveFilter.ALL,
    val sort: SortOption = SortOption.NEWEST,
    val isGridView: Boolean = true,
    val tgAuthState: TgAuthState = TgAuthState.Uninitialized,
    val tgUser: TelegramUserInfo? = null,
    val candidateChannels: List<TelegramChannelInfo> = emptyList(),
    val deviceBuckets: List<DeviceMediaBucket> = emptyList(),
    val enabledBucketIds: Set<String> = emptySet(),
    val selectedViewerFile: VaultFile? = null,
    val viewerReadyLocalFile: File? = null,
    val isBusy: Boolean = false,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val pendingSharedUris: List<Uri> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val registry = VaultAccountRegistry(appContext)

    private val _uiState = MutableStateFlow(DriveUiState(accounts = registry.listAccounts()))
    val uiState: StateFlow<DriveUiState> = _uiState.asStateFlow()

    private var activeDb: VaultDatabase? = null
    private var tdClient: VaultTdClient? = null
    private var tgRepo: TelegramVaultRepository? = null
    private var transferEngine: TransferEngine? = null

    private val queryTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            VaultSessionManager.activeSession.collect { session ->
                if (session == null) {
                    teardownRuntime()
                    _uiState.update {
                        it.copy(
                            accounts = registry.listAccounts(),
                            activeProfile = null,
                            visibleFolders = emptyList(),
                            visibleFiles = emptyList(),
                            allPhotosAndVideos = emptyList(),
                            transfers = emptyList(),
                            tgAuthState = TgAuthState.Uninitialized,
                            tgUser = null,
                            candidateChannels = emptyList(),
                            selectedViewerFile = null,
                            viewerReadyLocalFile = null
                        )
                    }
                } else {
                    initializeRuntimeForSession(session)
                }
            }
        }
    }

    private fun teardownRuntime() {
        AutoBackupSignal.pendingSyncHandler = null
        transferEngine?.close()
        transferEngine = null
        tdClient?.close()
        tdClient = null
        tgRepo = null
        activeDb?.close()
        activeDb = null
        ThumbnailCryptoHelper.clearMemoryCache()
    }

    private fun initializeRuntimeForSession(session: ActiveVaultSession) {
        teardownRuntime()
        val db = VaultDatabase(appContext, session.vaultRootDir, session.metadataKey)
        activeDb = db

        _uiState.update {
            it.copy(
                accounts = registry.listAccounts(),
                activeProfile = session.profile,
                currentFolderId = null,
                filter = DriveFilter.ALL,
                searchQuery = ""
            )
        }

        if (session.profile.telegramApiId > 0 && session.profile.telegramApiHash.isNotBlank()) {
            startTdLib(session, session.profile.telegramApiId, session.profile.telegramApiHash)
        }

        AutoBackupSignal.pendingSyncHandler = {
            runAutoBackupNow()
        }

        viewModelScope.launch {
            combine(
                db.folders,
                db.files,
                db.backupBuckets,
                queryTrigger
            ) { folders, files, buckets, _ ->
                Triple(folders, files, buckets)
            }.collect { (folders, files, buckets) ->
                recomputeDriveLists(session, db, folders, files, buckets)
            }
        }
    }

    private fun startTdLib(session: ActiveVaultSession, apiId: Int, apiHash: String) {
        tdClient?.close()
        val client = VaultTdClient(
            tdlibDir = session.tdlibDir.absolutePath,
            databaseEncryptionKey = session.tdDbKey,
            apiId = apiId,
            apiHash = apiHash
        )
        val repo = TelegramVaultRepository(client)
        val engine = TransferEngine(appContext, session, db = activeDb ?: return, telegramRepo = repo)

        tdClient = client
        tgRepo = repo
        transferEngine = engine
        client.start()

        viewModelScope.launch {
            client.authState.collect { auth ->
                _uiState.update { it.copy(tgAuthState = auth) }
                if (auth is TgAuthState.Ready) {
                    loadTelegramIdentityAndChannels()
                }
            }
        }

        viewModelScope.launch {
            engine.transfers.collect { list ->
                _uiState.update { it.copy(transfers = list) }
            }
        }
    }

    private fun recomputeDriveLists(
        session: ActiveVaultSession,
        db: VaultDatabase,
        allFolders: List<VaultFolder>,
        allFiles: List<VaultFile>,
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
            val searchMatch = q.isBlank() || file.name.lowercase().contains(q)
            val filterMatch = when (state.filter) {
                DriveFilter.ALL -> if (q.isNotBlank()) true else file.folderId == state.currentFolderId
                DriveFilter.STARRED -> file.isStarred
                DriveFilter.IMAGES -> file.category == MediaCategory.IMAGE
                DriveFilter.VIDEOS -> file.category == MediaCategory.VIDEO
                DriveFilter.DOCUMENTS -> file.category == MediaCategory.DOCUMENT || file.category == MediaCategory.ARCHIVE || file.category == MediaCategory.OTHER
                DriveFilter.AUDIO -> file.category == MediaCategory.AUDIO
                DriveFilter.TRASH -> true
            }
            trashOk && searchMatch && filterMatch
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
                allPhotosAndVideos = timeline,
                stats = db.computeStats(session.thumbsDir, session.secureTmpDir),
                enabledBucketIds = buckets.filter { b -> b.enabled }.map { b -> b.bucketId }.toSet()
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
                    val (profile, rootKey) = registry.unlockWithPassword(vaultId, password.toCharArray())
                    try {
                        VaultSessionManager.openSession(appContext, profile, rootKey)
                    } finally {
                        rootKey.fill(0)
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
                com.zubro.drive.security.VaultCrypto.androidBase64Decode(ivB64)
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
                        statusBanner = "Bound private channel: ${channel.title}"
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Failed to create Telegram channel") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun selectExistingVaultChannel(channel: TelegramChannelInfo) {
        val session = VaultSessionManager.activeSession.value ?: return
        val updated = session.profile.copy(vaultChatId = channel.chatId, vaultChatTitle = channel.title)
        registry.updateAccount(updated)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update { it.copy(activeProfile = updated, statusBanner = "Vault storage set to ${channel.title}") }
    }

    fun disconnectTelegram() {
        val session = VaultSessionManager.activeSession.value ?: return
        val repo = tgRepo
        viewModelScope.launch {
            runCatching { repo?.logout() }
            val updated = session.profile.copy(vaultChatId = 0L, vaultChatTitle = "")
            registry.updateAccount(updated)
            VaultSessionManager.refreshProfile(updated)
            _uiState.update { it.copy(tgUser = null, candidateChannels = emptyList(), statusBanner = "Telegram disconnected") }
        }
    }

    // ---- Drive & File Operations ----

    fun selectTab(tab: DriveTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == DriveTab.SETTINGS) {
            refreshDeviceBuckets()
        }
    }

    fun openFolder(folderId: String?) {
        _uiState.update { it.copy(currentFolderId = folderId, filter = DriveFilter.ALL) }
        queryTrigger.update { it + 1 }
    }

    fun setFilter(filter: DriveFilter) {
        _uiState.update { it.copy(filter = filter) }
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
    }

    fun renameFolder(folder: VaultFolder, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        activeDb?.upsertFolder(folder.copy(name = clean, updatedAtMs = System.currentTimeMillis()))
    }

    fun toggleStarFolder(folder: VaultFolder) {
        activeDb?.upsertFolder(folder.copy(isStarred = !folder.isStarred, updatedAtMs = System.currentTimeMillis()))
    }

    fun trashFolder(folder: VaultFolder) {
        activeDb?.upsertFolder(folder.copy(isTrashed = true, trashedAtMs = System.currentTimeMillis()))
    }

    fun restoreFolder(folder: VaultFolder) {
        activeDb?.upsertFolder(folder.copy(isTrashed = false, trashedAtMs = null))
    }

    fun renameFile(file: VaultFile, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        activeDb?.upsertFile(file.copy(name = clean, updatedAtMs = System.currentTimeMillis()))
    }

    fun moveFile(file: VaultFile, targetFolderId: String?) {
        activeDb?.upsertFile(file.copy(folderId = targetFolderId, updatedAtMs = System.currentTimeMillis()))
    }

    fun toggleStarFile(file: VaultFile) {
        activeDb?.upsertFile(file.copy(isStarred = !file.isStarred, updatedAtMs = System.currentTimeMillis()))
    }

    fun trashFile(file: VaultFile) {
        activeDb?.upsertFile(file.copy(isTrashed = true, trashedAtMs = System.currentTimeMillis()))
    }

    fun restoreFile(file: VaultFile) {
        activeDb?.upsertFile(file.copy(isTrashed = false, trashedAtMs = null))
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
            if (session != null && !file.localThumbFile.isNullOrBlank()) {
                File(session.thumbsDir, file.localThumbFile).delete()
            }
            db.deleteFilePermanently(file.id)
            _uiState.update { it.copy(statusBanner = "Deleted ${file.name} from vault & Telegram") }
        }
    }

    fun deleteFolderForever(folder: VaultFolder) {
        activeDb?.deleteFolderPermanently(folder.id)
    }

    fun uploadUris(uris: List<Uri>) {
        val engine = transferEngine ?: run {
            _uiState.update { it.copy(errorBanner = "Connect your Telegram account before uploading") }
            return
        }
        val session = VaultSessionManager.activeSession.value ?: return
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
        val engine = transferEngine ?: return
        val cached = engine.getExistingDecryptedFile(file)
        _uiState.update { it.copy(selectedViewerFile = file, viewerReadyLocalFile = cached) }
        if (cached == null) {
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
    }

    fun closeViewer() {
        _uiState.update { it.copy(selectedViewerFile = null, viewerReadyLocalFile = null) }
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
            fileKey = session.fileKey
        )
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
        val current = db.backupBuckets.value.associateBy { it.bucketId }.toMutableMap()
        val prev = current[bucket.bucketId]?.enabled ?: false
        current[bucket.bucketId] = BackupBucketConfig(
            bucketId = bucket.bucketId,
            bucketName = bucket.bucketName,
            enabled = !prev
        )
        db.saveBackupBuckets(current.values.toList())
        val profile = VaultSessionManager.activeSession.value?.profile ?: return
        if (current.values.any { it.enabled }) {
            AutoBackupWorkScheduler.schedule(appContext, profile.autoBackupWifiOnly, profile.autoBackupChargingOnly)
        } else {
            AutoBackupWorkScheduler.cancel(appContext)
        }
    }

    fun updateAutoBackupConstraints(wifiOnly: Boolean, chargingOnly: Boolean, includeVideos: Boolean) {
        val session = VaultSessionManager.activeSession.value ?: return
        val updated = session.profile.copy(
            autoBackupWifiOnly = wifiOnly,
            autoBackupChargingOnly = chargingOnly,
            autoBackupIncludeVideos = includeVideos
        )
        registry.updateAccount(updated)
        VaultSessionManager.refreshProfile(updated)
        _uiState.update { it.copy(activeProfile = updated) }
        if (activeDb?.backupBuckets?.value?.any { it.enabled } == true) {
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
        _uiState.update { it.copy(statusBanner = "Cleared decrypted temp cache") }
    }

    fun backupVaultIndexToTelegram(masterPassword: String) {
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
                    masterPassword = masterPassword.toCharArray()
                )
            }.onSuccess { msgId ->
                _uiState.update { it.copy(statusBanner = "Encrypted Vault Index backed up & pinned (Msg #$msgId)") }
            }.onFailure { e ->
                _uiState.update { it.copy(errorBanner = e.message ?: "Index backup failed") }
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
                val (snapshot, recoveredRootKey) = VaultRecoveryManager.restoreVaultIndexFromTelegram(
                    repo = repo,
                    chatId = channelChatId,
                    masterPassword = masterPassword.toCharArray()
                )
                try {
                    // If current vault is empty, adopt the recovered root key so existing TG chunks decrypt!
                    val updatedProfile = if (db.files.value.isEmpty()) {
                        val imported = registry.importRecoveredAccount(
                            username = snapshot.vaultUsername,
                            displayName = snapshot.vaultDisplayName,
                            password = masterPassword.toCharArray(),
                            recoveredRootKey = recoveredRootKey,
                            telegramApiId = session.profile.telegramApiId,
                            telegramApiHash = session.profile.telegramApiHash,
                            vaultChatId = snapshot.vaultChatId,
                            vaultChatTitle = snapshot.vaultChatTitle
                        )
                        // Copy TDLib session so user stays logged in seamlessly
                        val newTdDir = File(appContext.filesDir, "vaults/${imported.vaultId}/tdlib")
                        session.tdlibDir.copyRecursively(newTdDir, overwrite = true)
                        VaultSessionManager.openSession(appContext, imported, recoveredRootKey)
                        activeDb?.importSnapshot(snapshot)
                        imported
                    } else {
                        VaultRecoveryManager.applySnapshotToCurrentVault(db, registry, session.profile, snapshot)
                    }
                    _uiState.update {
                        it.copy(
                            activeProfile = updatedProfile,
                            statusBanner = "Restored ${snapshot.files.size} files & ${snapshot.folders.size} folders from Telegram"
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

    fun clearBanners() {
        _uiState.update { it.copy(statusBanner = null, errorBanner = null) }
    }
}
