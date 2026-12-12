package com.zubro.drive.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * On-device local OCR and text indexer.
 * Reads plaintext documents directly and extracts text from images / PDF first pages using ML Kit
 * without sending any bytes over the network.
 */
object OcrTextIndexer {

    private const val MAX_OCR_CHARS = 2500

    suspend fun extractSearchableText(
        context: Context,
        uri: Uri,
        mimeType: String,
        displayName: String
    ): String = withContext(Dispatchers.IO) {
        runCatching {
            when {
                mimeType.startsWith("text/") ||
                    mimeType == "application/json" ||
                    mimeType == "application/xml" ||
                    displayName.endsWith(".md", ignoreCase = true) ||
                    displayName.endsWith(".csv", ignoreCase = true) -> {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val buf = CharArray(MAX_OCR_CHARS)
                        val count = reader.read(buf)
                        if (count > 0) String(buf, 0, count).trim() else ""
                    } ?: ""
                }

                mimeType.startsWith("image/") -> {
                    val bmp = decodeScaledBitmap(context, uri, maxEdge = 1280) ?: return@withContext ""
                    try {
                        recognizeBitmapText(bmp)
                    } finally {
                        bmp.recycle()
                    }
                }

                mimeType == "application/pdf" || displayName.endsWith(".pdf", ignoreCase = true) -> {
                    extractPdfFirstPageOcr(context, uri)
                }

                else -> ""
            }
        }.getOrDefault("")
    }

    private suspend fun extractPdfFirstPageOcr(context: Context, uri: Uri): String {
        val tmp = File(context.cacheDir, "ocr_pdf_${System.currentTimeMillis()}.pdf")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
            } ?: return ""
            val pfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            if (renderer.pageCount <= 0) {
                renderer.close()
                pfd.close()
                return ""
            }
            val page = renderer.openPage(0)
            val w = (page.width * 2).coerceIn(400, 1400)
            val h = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * w).toInt().coerceIn(400, 2000)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            renderer.close()
            pfd.close()
            try {
                recognizeBitmapText(bmp)
            } finally {
                bmp.recycle()
            }
        } catch (_: Throwable) {
            ""
        } finally {
            tmp.delete()
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        val maxDim = maxOf(opts.outWidth, opts.outHeight)
        if (maxDim <= 0) return null
        var sample = 1
        while (maxDim / sample > maxEdge) sample *= 2
        val decOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decOpts)
        }
    }

    private suspend fun recognizeBitmapText(bitmap: Bitmap): String {
        return runCatching {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, 0)
            val recognized = suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result.text)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume("")
                    }
                cont.invokeOnCancellation { runCatching { recognizer.close() } }
            }
            recognizer.close()
            recognized.trim().take(MAX_OCR_CHARS)
        }.getOrDefault("")
    }
}
