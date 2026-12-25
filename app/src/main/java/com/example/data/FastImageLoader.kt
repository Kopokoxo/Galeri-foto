package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Zero-dependency, QuickPic-grade image loader.
 * Uses an in-memory LruCache + WebP disk thumbnail cache + native platform decoders.
 */
object FastImageLoader {
    private var memoryCache: LruCache<String, Bitmap>? = null
    private var fullCache: LruCache<String, Bitmap>? = null
    private var cacheDir: File? = null

    fun init(context: Context) {
        if (memoryCache != null) return
        val maxMemKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val thumbBudgetKb = (maxMemKb / 6).coerceIn(8 * 1024, 64 * 1024)
        val fullBudgetKb = (maxMemKb / 6).coerceIn(12 * 1024, 72 * 1024)
        memoryCache = object : LruCache<String, Bitmap>(thumbBudgetKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
        fullCache = object : LruCache<String, Bitmap>(fullBudgetKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
        cacheDir = File(context.applicationContext.cacheDir, "thumbs").apply { mkdirs() }
    }

    suspend fun loadThumbnail(context: Context, item: MediaItem, sizePx: Int = 360): Bitmap? {
        init(context)
        val key = "${item.uri}_${item.dateModifiedSec}_$sizePx"
        memoryCache?.get(key)?.let { if (!it.isRecycled) return it }

        return withContext(Dispatchers.IO) {
            val diskFile = diskFileFor(key)
            if (diskFile != null && diskFile.exists() && diskFile.length() > 0L) {
                BitmapFactory.decodeFile(diskFile.absolutePath)?.let { cached ->
                    memoryCache?.put(key, cached)
                    return@withContext cached
                }
            }

            val decoded = decodeThumbnailPlatform(context, item, sizePx) ?: return@withContext null
            memoryCache?.put(key, decoded)
            if (diskFile != null) {
                runCatching {
                    FileOutputStream(diskFile).use { out ->
                        val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        decoded.compress(fmt, 80, out)
                    }
                }
            }
            decoded
        }
    }

    suspend fun loadFullImage(context: Context, item: MediaItem, maxDimPx: Int = 2048): Bitmap? {
        init(context)
        val key = "full_${item.uri}_${item.dateModifiedSec}_$maxDimPx"
        fullCache?.get(key)?.let { if (!it.isRecycled) return it }

        return withContext(Dispatchers.IO) {
            val bmp = if (item.isVideo) {
                decodeVideoFrame(context, item, maxDimPx)
            } else {
                decodeSampledBitmap(context, item, maxDimPx)
            }
            if (bmp != null) {
                fullCache?.put(key, bmp)
            }
            bmp
        }
    }

    fun getCacheSizeBytes(context: Context): Long {
        init(context)
        return cacheDir?.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clearCache(context: Context) {
        init(context)
        memoryCache?.evictAll()
        fullCache?.evictAll()
        cacheDir?.listFiles()?.forEach { it.delete() }
    }

    fun evictUri(uriString: String) {
        memoryCache?.snapshot()?.keys?.filter { it.startsWith(uriString) }?.forEach {
            memoryCache?.remove(it)
        }
        fullCache?.snapshot()?.keys?.filter { it.contains(uriString) }?.forEach {
            fullCache?.remove(it)
        }
    }

    private fun decodeThumbnailPlatform(context: Context, item: MediaItem, sizePx: Int): Bitmap? {
        // Fast vault / local file path
        if (item.isVault && !item.localPath.isNullOrBlank()) {
            return decodeSampledFile(item.localPath, sizePx)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !item.isImported) {
            val loaded = runCatching {
                context.contentResolver.loadThumbnail(item.uri, Size(sizePx, sizePx), null)
            }.getOrNull()
            if (loaded != null) return loaded
        }
        return if (item.isVideo) {
            decodeVideoFrame(context, item, sizePx)
        } else {
            decodeSampledBitmap(context, item, sizePx)
        }
    }

    private fun decodeVideoFrame(context: Context, item: MediaItem, maxDimPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (!item.localPath.isNullOrBlank() && File(item.localPath).exists()) {
                retriever.setDataSource(item.localPath)
            } else {
                retriever.setDataSource(context, item.uri)
            }
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxDimPx, maxDimPx)
            } else {
                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            frame
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampledBitmap(context: Context, item: MediaItem, maxDimPx: Int): Bitmap? {
        if (!item.localPath.isNullOrBlank() && item.isVault) {
            return decodeSampledFile(item.localPath, maxDimPx)
        }
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimPx)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val orientation = runCatching {
                context.contentResolver.openInputStream(item.uri)?.use { exifStream ->
                    ExifInterface(exifStream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            applyExifOrientation(raw, orientation)
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeSampledFile(path: String, maxDimPx: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return null
            val orientation = runCatching {
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            applyExifOrientation(raw, orientation)
        } catch (_: Throwable) {
            null
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = maxOf(width, height)
        while (largest / sample > maxDim * 1.4f) {
            sample *= 2
        }
        return sample
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                .also { if (it !== bitmap) bitmap.recycle() }
        }.getOrDefault(bitmap)
    }

    private fun diskFileFor(key: String): File? {
        val dir = cacheDir ?: return null
        val hash = MessageDigest.getInstance("MD5").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.webp")
    }
}

@Composable
fun rememberThumbnailBitmap(item: MediaItem, sizePx: Int = 360): Bitmap? {
    val context = LocalContext.current
    return produceState<Bitmap?>(initialValue = null, key1 = item.uri, key2 = item.dateModifiedSec, key3 = sizePx) {
        value = FastImageLoader.loadThumbnail(context, item, sizePx)
    }.value
}

@Composable
fun rememberFullBitmap(item: MediaItem, maxDimPx: Int = 2048): Bitmap? {
    val context = LocalContext.current
    return produceState<Bitmap?>(initialValue = null, key1 = item.uri, key2 = item.dateModifiedSec, key3 = maxDimPx) {
        value = FastImageLoader.loadFullImage(context, item, maxDimPx)
    }.value
}
