package com.zubro.drive.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import com.zubro.drive.security.VaultCrypto
import java.io.ByteArrayOutputStream
import java.io.File

data class ExtractedMediaInfo(
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val thumbFileName: String? = null
)

/**
 * Generates compact WebP thumbnails for images and videos, encrypts them at rest with AES-256-GCM,
 * and caches decrypted bytes only in an in-memory LRU cache that is cleared on vault lock.
 */
object ThumbnailCryptoHelper {

    // 16 MB in-memory LRU cache of decrypted thumbnail bytes (key = "$vaultId:$fileId")
    private val memoryCache = object : LruCache<String, ByteArray>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }

    fun clearMemoryCache() {
        memoryCache.evictAll()
    }

    fun extractAndSaveEncryptedThumb(
        context: Context,
        uri: Uri,
        mimeType: String,
        fileId: String,
        thumbsDir: File,
        fileKey: ByteArray
    ): ExtractedMediaInfo {
        return runCatching {
            val bitmapAndMeta: Pair<Bitmap?, Triple<Int, Int, Long>> = when {
                mimeType.startsWith("image/") -> extractImageThumb(context, uri)
                mimeType.startsWith("video/") -> extractVideoThumb(context, uri)
                else -> null to Triple(0, 0, 0L)
            }

            val bmp = bitmapAndMeta.first
            val (w, h, dur) = bitmapAndMeta.second
            var savedFileName: String? = null

            if (bmp != null) {
                try {
                    val out = ByteArrayOutputStream()
                    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                    bmp.compress(format, 75, out)
                    val webpBytes = out.toByteArray()
                    val encrypted = VaultCrypto.encryptBytes(
                        key = fileKey,
                        plaintext = webpBytes,
                        aad = "thumb:$fileId".toByteArray(Charsets.UTF_8)
                    )
                    val thumbName = "$fileId.zdt"
                    File(thumbsDir, thumbName).writeBytes(encrypted)
                    savedFileName = thumbName
                } finally {
                    bmp.recycle()
                }
            }
            ExtractedMediaInfo(width = w, height = h, durationMs = dur, thumbFileName = savedFileName)
        }.getOrDefault(ExtractedMediaInfo())
    }

    fun loadDecryptedThumbBytes(
        vaultId: String,
        fileId: String,
        thumbFileName: String?,
        thumbsDir: File,
        fileKey: ByteArray
    ): ByteArray? {
        if (thumbFileName.isNullOrBlank()) return null
        val cacheKey = "$vaultId:$fileId"
        memoryCache.get(cacheKey)?.let { return it }

        val file = File(thumbsDir, thumbFileName)
        if (!file.exists()) return null
        return runCatching {
            val plain = VaultCrypto.decryptBytes(
                key = fileKey,
                ivAndCiphertext = file.readBytes(),
                aad = "thumb:$fileId".toByteArray(Charsets.UTF_8)
            )
            memoryCache.put(cacheKey, plain)
            plain
        }.getOrNull()
    }

    private fun extractImageThumb(context: Context, uri: Uri): Pair<Bitmap?, Triple<Int, Int, Long>> {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth.coerceAtLeast(0)
        val origH = boundsOpts.outHeight.coerceAtLeast(0)
        if (origW == 0 || origH == 0) return null to Triple(0, 0, 0L)

        var sampleSize = 1
        while (origW / sampleSize > 512 || origH / sampleSize > 512) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null to Triple(origW, origH, 0L)

        val scaled = scaleBitmapMax(decoded, 320)
        if (scaled !== decoded) decoded.recycle()
        return scaled to Triple(origW, origH, 0L)
    }

    private fun extractVideoThumb(context: Context, uri: Uri): Pair<Bitmap?, Triple<Int, Int, Long>> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            val scaled = frame?.let {
                val s = scaleBitmapMax(it, 320)
                if (s !== it) it.recycle()
                s
            }
            scaled to Triple(w, h, duration)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleBitmapMax(source: Bitmap, maxEdge: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxEdge) return source
        val ratio = maxEdge.toFloat() / maxSide.toFloat()
        val targetW = (source.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
