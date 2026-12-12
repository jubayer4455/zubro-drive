package com.zubro.drive.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.zubro.drive.BuildConfig
import com.zubro.drive.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class AppReleaseRemoteInfo(
    val available: Boolean = false,
    val tag: String = "",
    val version: String = "",
    val apkUrl: String = "",
    val arm64Url: String? = null,
    val armv7Url: String? = null,
    val sha256: String? = null,
    val arm64Sha256: String? = null,
    val armv7Sha256: String? = null,
    val releasePageUrl: String = "",
    val sizeBytes: Long? = null
)

data class UpdateCheckState(
    val checked: Boolean = false,
    val updateAvailable: Boolean = false,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val latestVersion: String = BuildConfig.VERSION_NAME,
    val tag: String = "",
    val apkUrl: String = "",
    val expectedSha256: String? = null,
    val sizeBytes: Long? = null,
    val isDownloading: Boolean = false,
    val error: String? = null
)

object SemVerComparator {
    fun isNewer(candidate: String, current: String): Boolean {
        val cParts = candidate.trimStart('v', 'V').split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val rParts = current.trimStart('v', 'V').split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(cParts.size, rParts.size)
        for (i in 0 until maxLen) {
            val a = cParts.getOrElse(i) { 0 }
            val b = rParts.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}

/**
 * Checks zubrodrive.vercel.app/api/release for signed updates, verifies SHA-256 checksums,
 * and hands the verified APK to Android's package installer via FileProvider.
 */
object UpdateChecker {

    private const val RELEASE_API_URL = "https://zubrodrive.vercel.app/api/release"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(): UpdateCheckState = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            require(code in 200..299) { "Update server returned HTTP $code" }
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val info = json.decodeFromString<AppReleaseRemoteInfo>(raw)
            val isArm64 = Build.SUPPORTED_ABIS.any { it.contains("arm64") }
            val selectedUrl = when {
                isArm64 && !info.arm64Url.isNullOrBlank() -> info.arm64Url
                !isArm64 && !info.armv7Url.isNullOrBlank() -> info.armv7Url
                else -> info.apkUrl
            }
            val selectedSha = when {
                isArm64 && !info.arm64Sha256.isNullOrBlank() -> info.arm64Sha256
                !isArm64 && !info.armv7Sha256.isNullOrBlank() -> info.armv7Sha256
                else -> info.sha256
            }
            val hasNewer = info.available && SemVerComparator.isNewer(info.version, BuildConfig.VERSION_NAME)
            UpdateCheckState(
                checked = true,
                updateAvailable = hasNewer,
                currentVersion = BuildConfig.VERSION_NAME,
                latestVersion = info.version.ifBlank { BuildConfig.VERSION_NAME },
                tag = info.tag,
                apkUrl = selectedUrl,
                expectedSha256 = selectedSha,
                sizeBytes = info.sizeBytes
            )
        }.getOrElse { e ->
            UpdateCheckState(
                checked = true,
                updateAvailable = false,
                currentVersion = BuildConfig.VERSION_NAME,
                error = e.message ?: "Unable to reach update service"
            )
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        url: String,
        expectedSha256: String?
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }
        val apkFile = File(updatesDir, "ZubroDrive-Update.apk")

        var currentUrl = url
        var redirects = 0
        var finalConn: HttpURLConnection
        while (true) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            val status = conn.responseCode
            if (status in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                require(!loc.isNullOrBlank() && redirects < 6) { "Redirect failed while downloading APK" }
                currentUrl = loc
                redirects++
            } else {
                finalConn = conn
                break
            }
        }

        require(finalConn.responseCode in 200..299) { "Download failed (HTTP ${finalConn.responseCode})" }
        finalConn.inputStream.use { input ->
            apkFile.outputStream().use { out -> input.copyTo(out) }
        }
        finalConn.disconnect()

        if (!expectedSha256.isNullOrBlank()) {
            val actualSha = FileInputStream(apkFile).use { VaultCrypto.sha256Hex(it).first }
            if (!actualSha.equals(expectedSha256.trim(), ignoreCase = true)) {
                apkFile.delete()
                throw SecurityException("APK SHA-256 verification failed! Aborting install.")
            }
        }
        apkFile
    }

    fun launchInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
