package com.zubro.drive.telegram

import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

sealed interface TgAuthState {
    data object Uninitialized : TgAuthState
    data object Initializing : TgAuthState
    data object WaitPhoneNumber : TgAuthState
    data class WaitCode(val phoneHint: String = "") : TgAuthState
    data class WaitPassword(val passwordHint: String = "") : TgAuthState
    data object Ready : TgAuthState
    data object LoggingOut : TgAuthState
    data object Closed : TgAuthState
    data class Error(val message: String) : TgAuthState
}

class TdException(val code: Int, override val message: String) : Exception(message) {
    val isFloodWait: Boolean
        get() = code == 429 || message.contains("FLOOD_WAIT", ignoreCase = true)

    val floodWaitSeconds: Long
        get() {
            val regex = Regex("FLOOD_WAIT_(\\d+)")
            val match = regex.find(message)
            return match?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?: Regex("(\\d+)").find(message)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?: 30L
        }
}

/**
 * Isolated per-vault TDLib coroutine client.
 * Initializes TDLib inside the vault's private directory with its HKDF-derived 32-byte DB encryption key.
 */
class VaultTdClient(
    private val tdlibDir: String,
    private val databaseEncryptionKey: ByteArray,
    private val apiId: Int,
    private val apiHash: String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _updates = MutableSharedFlow<TdApi.Update>(extraBufferCapacity = Channel.UNLIMITED)
    val updates: SharedFlow<TdApi.Update> = _updates.asSharedFlow()

    private val _authState = MutableStateFlow<TgAuthState>(TgAuthState.Uninitialized)
    val authState: StateFlow<TgAuthState> = _authState.asStateFlow()

    private val pending = ConcurrentHashMap<Long, CompletableDeferred<TdApi.Object>>()
    private val requestId = AtomicLong(0)
    private val started = AtomicBoolean(false)
    private val closedSignal = CompletableDeferred<Unit>()

    @Volatile
    private var nativeClient: Client? = null

    fun start() {
        if (!started.compareAndSet(false, true)) return
        _authState.value = TgAuthState.Initializing

        runCatching { Client.execute(TdApi.SetLogVerbosityLevel(1)) }

        nativeClient = Client.create(
            { obj ->
                if (obj is TdApi.Update) {
                    if (obj is TdApi.UpdateAuthorizationState) {
                        handleAuthState(obj.authorizationState)
                    }
                    _updates.tryEmit(obj)
                }
            },
            { _ -> },
            { _ -> }
        )
    }

    private fun handleAuthState(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                scope.launch {
                    try {
                        send(
                            TdApi.SetTdlibParameters().apply {
                                useTestDc = false
                                databaseDirectory = tdlibDir
                                filesDirectory = "$tdlibDir/files"
                                databaseEncryptionKey = this@VaultTdClient.databaseEncryptionKey.copyOf()
                                useFileDatabase = true
                                useChatInfoDatabase = true
                                useMessageDatabase = true
                                useSecretChats = false
                                apiId = this@VaultTdClient.apiId
                                apiHash = this@VaultTdClient.apiHash
                                systemLanguageCode = "en"
                                deviceModel = Build.MODEL ?: "Android"
                                systemVersion = Build.VERSION.RELEASE ?: "14"
                                applicationVersion = "1.0"
                            }
                        )
                    } catch (e: Exception) {
                        _authState.value = TgAuthState.Error(e.message ?: "Failed to initialize TDLib parameters")
                    }
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> _authState.value = TgAuthState.WaitPhoneNumber
            is TdApi.AuthorizationStateWaitCode -> {
                val hint = state.codeInfo?.phoneNumber ?: ""
                _authState.value = TgAuthState.WaitCode(hint)
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TgAuthState.WaitPassword(state.passwordHint ?: "")
            }
            is TdApi.AuthorizationStateReady -> _authState.value = TgAuthState.Ready
            is TdApi.AuthorizationStateLoggingOut -> _authState.value = TgAuthState.LoggingOut
            is TdApi.AuthorizationStateClosing -> Unit
            is TdApi.AuthorizationStateClosed -> {
                _authState.value = TgAuthState.Closed
                closedSignal.complete(Unit)
            }
            else -> Unit
        }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun <T : TdApi.Object> send(function: TdApi.Function<T>): T {
        val client = nativeClient ?: throw IllegalStateException("Telegram client is not started")
        val id = requestId.incrementAndGet()
        val deferred = CompletableDeferred<TdApi.Object>()
        pending[id] = deferred
        deferred.invokeOnCompletion { pending.remove(id) }

        try {
            client.send(function) { result ->
                when (result) {
                    is TdApi.Error -> deferred.completeExceptionally(TdException(result.code, result.message))
                    else -> deferred.complete(result)
                }
            }
        } catch (t: Throwable) {
            pending.remove(id)
            throw t
        }
        return deferred.await() as T
    }

    fun trackFile(fileId: Int): Flow<TdApi.File> =
        updates.filterIsInstance<TdApi.UpdateFile>()
            .map { it.file }
            .filter { it.id == fileId }
            .transformWhile { file ->
                emit(file)
                file.local.isDownloadingActive || file.remote.isUploadingActive
            }

    fun close() {
        runCatching { nativeClient?.send(TdApi.Close(), null, null) }
        nativeClient = null
        scope.cancel()
        pending.forEach { (_, d) -> d.completeExceptionally(CancellationException("TdClient closed")) }
        pending.clear()
        _authState.value = TgAuthState.Closed
    }

    suspend fun closeAndAwait(timeoutMs: Long = 2500L) {
        val client = nativeClient
        if (client != null) {
            runCatching { client.send(TdApi.Close(), null, null) }
            withTimeoutOrNull(timeoutMs) {
                closedSignal.await()
            }
        }
        nativeClient = null
        scope.cancel()
        pending.forEach { (_, d) -> d.completeExceptionally(CancellationException("TdClient closed")) }
        pending.clear()
        _authState.value = TgAuthState.Closed
    }
}
