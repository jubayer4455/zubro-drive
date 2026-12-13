package com.zubro.drive.ui.viewer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.zubro.drive.data.db.MediaCategory
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.engine.EncryptedVaultMediaDataSource
import com.zubro.drive.ui.common.formatBytes
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultOnAccent
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MediaViewerScreen(
    file: VaultFile,
    decryptedLocalFile: File?,
    streamFactory: EncryptedVaultMediaDataSource.Factory?,
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleKeepOffline: (VaultFile) -> Unit,
    onExportSharePack: (VaultFile) -> Unit,
    onClose: () -> Unit,
    onDownloadFile: (VaultFile) -> Unit,
    onExportToDownloads: (VaultFile, File) -> Unit,
    onShareFile: (VaultFile, File) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = VaultCanvas
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VaultSurface)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close", tint = VaultTextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                    val subtitle = when {
                        file.keepOffline -> "${formatBytes(file.sizeBytes)} · Pinned Offline Vault"
                        streamFactory != null -> "${formatBytes(file.sizeBytes)} · Zero-Wait AES-GCM Stream"
                        else -> "${formatBytes(file.sizeBytes)} · Private Cache"
                    }
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = VaultTextMuted
                    )
                }
                IconButton(onClick = { onToggleKeepOffline(file) }) {
                    Icon(
                        Icons.Outlined.OfflinePin,
                        contentDescription = "Keep Offline",
                        tint = if (file.keepOffline) VaultEmerald else VaultTextMuted
                    )
                }
                IconButton(onClick = { onExportSharePack(file) }) {
                    Icon(Icons.Outlined.Lock, contentDescription = "Share Encrypted .zdpack", tint = VaultTextMuted)
                }
                if (hasPrev) {
                    IconButton(onClick = onPrev) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous", tint = VaultTextPrimary)
                    }
                }
                if (hasNext) {
                    IconButton(onClick = onNext) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next", tint = VaultTextPrimary)
                    }
                }
                if (file.chunks.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            if (decryptedLocalFile != null) {
                                onExportToDownloads(file, decryptedLocalFile)
                            } else {
                                onDownloadFile(file)
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = "Download to Phone", tint = VaultTextPrimary)
                    }
                }
                if (decryptedLocalFile != null) {
                    IconButton(onClick = { onShareFile(file, decryptedLocalFile) }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share", tint = VaultTextPrimary)
                    }
                }
            }
            HorizontalDivider(color = VaultBorder)

            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (streamFactory != null && (file.category == MediaCategory.VIDEO || file.category == MediaCategory.AUDIO)) {
                    StreamingMedia3PlayerView(file = file, factory = streamFactory)
                } else if (decryptedLocalFile == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = VaultEmerald)
                        Text("Decrypting AES-256-GCM chunks...", color = VaultTextMuted)
                    }
                } else {
                    val isPdf = file.mimeType == "application/pdf" || file.name.endsWith(".pdf", ignoreCase = true)
                    when {
                        file.category == MediaCategory.IMAGE -> ZoomableImagePreview(decryptedLocalFile)
                        file.category == MediaCategory.VIDEO || file.category == MediaCategory.AUDIO -> LocalMedia3PlayerView(decryptedLocalFile)
                        isPdf -> PdfPageViewer(decryptedLocalFile)
                        file.mimeType.startsWith("text/") ||
                            file.name.endsWith(".json", ignoreCase = true) ||
                            file.name.endsWith(".md", ignoreCase = true) ||
                            file.name.endsWith(".txt", ignoreCase = true) -> TextFilePreview(decryptedLocalFile)
                        else -> GenericDecryptedCard(file, decryptedLocalFile, onExportToDownloads, onShareFile)
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun StreamingMedia3PlayerView(
    file: VaultFile,
    factory: EncryptedVaultMediaDataSource.Factory
) {
    val context = LocalContext.current
    val player = remember(file.id) {
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse("zubro://vault/${file.id}"))
            .setMimeType(file.mimeType)
            .build()
        val source = ProgressiveMediaSource.Factory(factory).createMediaSource(mediaItem)
        ExoPlayer.Builder(context).build().apply {
            setMediaSource(source)
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
            }
        },
        modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)
    )
}

@Composable
private fun LocalMedia3PlayerView(localFile: File) {
    val context = LocalContext.current
    val player = remember(localFile.absolutePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(localFile)))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
            }
        },
        modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)
    )
}

@Composable
private fun PdfPageViewer(localFile: File) {
    var pageIndex by remember(localFile.absolutePath) { mutableIntStateOf(0) }
    var pageCount by remember(localFile.absolutePath) { mutableIntStateOf(0) }
    var scale by remember(localFile.absolutePath, pageIndex) { mutableFloatStateOf(1f) }
    var offset by remember(localFile.absolutePath, pageIndex) { mutableStateOf(Offset.Zero) }

    val rendered by produceState<ImageBitmap?>(initialValue = null, key1 = localFile.absolutePath, key2 = pageIndex) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (renderer.pageCount == 0) return@runCatching null
                        val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val targetW = (page.width * 2).coerceAtMost(2048).coerceAtLeast(720)
                            val targetH = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * targetW).toInt().coerceAtLeast(720)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp.asImageBitmap()
                        }
                    }
                }
            }.getOrNull()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (rendered == null) {
                CircularProgressIndicator(color = VaultEmerald)
            } else {
                Image(
                    bitmap = rendered!!,
                    contentDescription = "PDF Page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .pointerInput(pageIndex) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                offset = if (nextScale > 1f) offset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
        }

        if (pageCount > 0) {
            Surface(
                color = VaultSurfaceElevated,
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (pageIndex > 0) pageIndex-- },
                        enabled = pageIndex > 0,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Text("Prev Page", color = VaultTextPrimary)
                    }
                    Text(
                        text = "Page ${pageIndex + 1} / $pageCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = VaultTextPrimary
                    )
                    OutlinedButton(
                        onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                        enabled = pageIndex < pageCount - 1,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Text("Next Page", color = VaultTextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImagePreview(localFile: File) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = localFile.absolutePath) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(localFile.absolutePath)?.asImageBitmap()
        }
    }

    var scale by remember(localFile.absolutePath) { mutableFloatStateOf(1f) }
    var offset by remember(localFile.absolutePath) { mutableStateOf(Offset.Zero) }

    if (bmp == null) {
        CircularProgressIndicator(color = VaultEmerald)
    } else {
        Image(
            bitmap = bmp!!,
            contentDescription = localFile.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(localFile.absolutePath) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
private fun TextFilePreview(localFile: File) {
    val content by produceState(initialValue = "Loading...", key1 = localFile.absolutePath) {
        value = withContext(Dispatchers.IO) {
            runCatching { localFile.readText().take(80_000) }.getOrElse { "Unable to read text file" }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = VaultTextPrimary
        )
    }
}

@Composable
private fun GenericDecryptedCard(
    file: VaultFile,
    localFile: File,
    onExport: (VaultFile, File) -> Unit,
    onShare: (VaultFile, File) -> Unit
) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Outlined.LockOpen, contentDescription = null, tint = VaultTextPrimary, modifier = Modifier.size(48.dp))
        Text(file.name, style = MaterialTheme.typography.titleLarge, color = VaultTextPrimary)
        Text("Decrypted and verified (${formatBytes(localFile.length())})", color = VaultTextMuted)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { onExport(file, localFile) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
            ) {
                Text("Save to Downloads")
            }
            OutlinedButton(
                onClick = { onShare(file, localFile) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VaultBorder)
            ) {
                Text("Open With / Share", color = VaultTextPrimary)
            }
        }
    }
}
