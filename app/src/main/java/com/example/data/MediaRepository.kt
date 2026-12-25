package com.example.data

import android.app.RecoverableSecurityException
import android.app.WallpaperManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OperationResult(
    val succeededCount: Int,
    val hiddenOriginalUris: Set<String> = emptySet(),
    val pendingDeleteUris: List<Uri> = emptyList(),
)

class MediaRepository(private val context: Context) {

    private val vaultDir: File
        get() = File(context.filesDir, "vault").apply {
            mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }

    private val trashDir: File
        get() = File(context.filesDir, "trash").apply {
            mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }

    suspend fun loadDeviceMedia(includeHidden: Boolean): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        items.addAll(queryCollection(isVideo = false, includeHidden = includeHidden))
        items.addAll(queryCollection(isVideo = true, includeHidden = includeHidden))
        items.sortByDescending { it.sortTimeMs }
        items
    }

    suspend fun loadImportedMedia(uris: Set<String>): List<MediaItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<MediaItem>()
        uris.forEachIndexed { idx, raw ->
            val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return@forEachIndexed
            val meta = querySingleDocument(uri) ?: return@forEachIndexed
            result.add(
                MediaItem(
                    id = -1000L - idx,
                    uri = uri,
                    displayName = meta.first,
                    bucketId = VirtualAlbumIds.IMPORTED,
                    bucketName = "Impor Pilihan",
                    relativePath = "Pilihan",
                    mimeType = meta.third,
                    sizeBytes = meta.second,
                    width = 0,
                    height = 0,
                    dateAddedSec = System.currentTimeMillis() / 1000L,
                    dateModifiedSec = System.currentTimeMillis() / 1000L,
                    dateTakenMs = System.currentTimeMillis(),
                    isVideo = meta.third.startsWith("video/"),
                    isGif = meta.third == "image/gif" || meta.first.endsWith(".gif", true),
                    isImported = true,
                ),
            )
        }
        result
    }

    suspend fun loadVaultItems(): List<MediaItem> = withContext(Dispatchers.IO) {
        val files = vaultDir.listFiles()?.filter { it.isFile && it.name != ".nomedia" } ?: emptyList()
        files.sortedByDescending { it.lastModified() }.mapIndexedNotNull { idx, file ->
            val mime = guessMime(file.name)
            val uri = safeFileUri(file) ?: return@mapIndexedNotNull null
            MediaItem(
                id = -5000L - idx,
                uri = uri,
                displayName = file.name.substringAfter("__", file.name),
                bucketId = VirtualAlbumIds.VAULT,
                bucketName = "Brankas Privat",
                relativePath = "Brankas",
                mimeType = mime,
                sizeBytes = file.length(),
                width = 0,
                height = 0,
                dateAddedSec = file.lastModified() / 1000L,
                dateModifiedSec = file.lastModified() / 1000L,
                dateTakenMs = file.lastModified(),
                isVideo = mime.startsWith("video/"),
                isGif = mime == "image/gif",
                isVault = true,
                localPath = file.absolutePath,
            )
        }
    }

    suspend fun loadTrashItems(): List<MediaItem> = withContext(Dispatchers.IO) {
        val files = trashDir.listFiles()?.filter { it.isFile && it.name != ".nomedia" } ?: emptyList()
        files.sortedByDescending { it.lastModified() }.mapIndexedNotNull { idx, file ->
            val mime = guessMime(file.name)
            val uri = safeFileUri(file) ?: return@mapIndexedNotNull null
            MediaItem(
                id = -9000L - idx,
                uri = uri,
                displayName = file.name.substringAfter("__", file.name),
                bucketId = VirtualAlbumIds.TRASH,
                bucketName = "Sampah",
                relativePath = "Sampah",
                mimeType = mime,
                sizeBytes = file.length(),
                width = 0,
                height = 0,
                dateAddedSec = file.lastModified() / 1000L,
                dateModifiedSec = file.lastModified() / 1000L,
                dateTakenMs = file.lastModified(),
                isVideo = mime.startsWith("video/"),
                isGif = mime == "image/gif",
                isVault = true,
                isTrashed = true,
                localPath = file.absolutePath,
            )
        }
    }

    private fun safeFileUri(file: File): Uri? =
        runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrElse {
            Uri.fromFile(file)
        }

    private fun queryCollection(isVideo: Boolean, includeHidden: Boolean): List<MediaItem> {
        val collection = if (isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        }

        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATE_TAKEN,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projection.add(MediaStore.MediaColumns.DATA)
        }
        if (isVideo) {
            projection.add(MediaStore.Video.Media.DURATION)
        }

        val list = mutableListOf<MediaItem>()
        runCatching {
            context.contentResolver.query(
                collection,
                projection.toTypedArray(),
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val bucketIdCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
                val bucketNameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val widthCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                val heightCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                val addedCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val modCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val takenCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    c.getColumnIndex(MediaStore.MediaColumns.DATA)
                }
                val durCol = if (isVideo) c.getColumnIndex(MediaStore.Video.Media.DURATION) else -1

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: "media_$id"
                    val bucketId = c.getString(bucketIdCol) ?: "0"
                    val bucketName = c.getString(bucketNameCol) ?: "Lainnya"
                    val relPathRaw = if (pathCol >= 0) c.getString(pathCol) ?: "" else ""
                    val relPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        relPathRaw.trimEnd('/')
                    } else {
                        File(relPathRaw).parent ?: relPathRaw
                    }
                    if (!includeHidden && (bucketName.startsWith(".") || relPath.contains("/."))) {
                        continue
                    }
                    val mime = c.getString(mimeCol) ?: if (isVideo) "video/mp4" else "image/jpeg"
                    val size = c.getLong(sizeCol)
                    if (size <= 0L) continue
                    val width = c.getInt(widthCol)
                    val height = c.getInt(heightCol)
                    val added = c.getLong(addedCol)
                    val mod = c.getLong(modCol)
                    val taken = if (takenCol >= 0) c.getLong(takenCol) else 0L
                    val dur = if (durCol >= 0) c.getLong(durCol) else 0L
                    val uri = ContentUris.withAppendedId(collection, id)
                    list.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            displayName = name,
                            bucketId = bucketId,
                            bucketName = bucketName,
                            relativePath = relPath.ifBlank { bucketName },
                            mimeType = mime,
                            sizeBytes = size,
                            width = width,
                            height = height,
                            dateAddedSec = added,
                            dateModifiedSec = mod,
                            dateTakenMs = taken,
                            durationMs = dur,
                            isVideo = isVideo,
                            isGif = mime.equals("image/gif", true) || name.endsWith(".gif", true),
                        ),
                    )
                }
            }
        }
        return list
    }

    private fun querySingleDocument(uri: Uri): Triple<String, Long, String>? {
        return runCatching {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            var name = "media_${System.currentTimeMillis()}"
            var size = 0L
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0) name = c.getString(nIdx) ?: name
                    if (sIdx >= 0) size = c.getLong(sIdx)
                }
            }
            Triple(name, size, mime)
        }.getOrNull()
    }

    fun buildAlbums(
        deviceMedia: List<MediaItem>,
        importedMedia: List<MediaItem>,
        vaultItems: List<MediaItem>,
        trashItems: List<MediaItem>,
        settings: AppSettings,
    ): List<Album> {
        val visibleMedia = deviceMedia.filterNot { item ->
            settings.excludedFolders.contains(item.relativePath) ||
                settings.excludedFolders.contains(item.bucketId)
        }
        val grouped = visibleMedia.groupBy { it.bucketId }
        val realAlbums = grouped.map { (bucketId, items) ->
            val sorted = items.sortedByDescending { it.sortTimeMs }
            val first = sorted.first()
            Album(
                id = bucketId,
                name = first.bucketName,
                path = first.relativePath,
                count = items.size,
                coverItem = first,
                latestTimeMs = first.sortTimeMs,
                totalSizeBytes = items.sumOf { it.sizeBytes },
                isHidden = first.bucketName.startsWith(".") || first.relativePath.contains("/."),
                isPinned = settings.pinnedAlbums.contains(bucketId),
            )
        }

        val sortedReal = when (settings.albumSort) {
            SortOption.DATE_DESC -> realAlbums.sortedWith(compareByDescending<Album> { it.isPinned }.thenByDescending { it.latestTimeMs })
            SortOption.DATE_ASC -> realAlbums.sortedWith(compareByDescending<Album> { it.isPinned }.thenBy { it.latestTimeMs })
            SortOption.NAME_ASC -> realAlbums.sortedWith(compareByDescending<Album> { it.isPinned }.thenBy { it.name.lowercase() })
            SortOption.NAME_DESC -> realAlbums.sortedWith(compareByDescending<Album> { it.isPinned }.thenByDescending { it.name.lowercase() })
            SortOption.SIZE_DESC -> realAlbums.sortedWith(compareByDescending<Album> { it.isPinned }.thenByDescending { it.totalSizeBytes })
            SortOption.SIZE_ASC -> realAlbums.sortedWith(compareByDescending<Album> { it.isPinned }.thenBy { it.totalSizeBytes })
        }

        val result = mutableListOf<Album>()
        if (importedMedia.isNotEmpty()) {
            result.add(
                Album(
                    id = VirtualAlbumIds.IMPORTED,
                    name = "Impor Pilihan",
                    path = "Foto Picker",
                    count = importedMedia.size,
                    coverItem = importedMedia.firstOrNull(),
                    latestTimeMs = importedMedia.maxOfOrNull { it.sortTimeMs } ?: 0L,
                    totalSizeBytes = importedMedia.sumOf { it.sizeBytes },
                    isVirtual = true,
                ),
            )
        }
        result.addAll(sortedReal)
        return result
    }

    suspend fun moveToVault(items: List<MediaItem>): OperationResult = withContext(Dispatchers.IO) {
        var count = 0
        val hiddenUris = mutableSetOf<String>()
        val pendingDelete = mutableListOf<Uri>()
        items.forEach { item ->
            if (item.isVault) return@forEach
            val dest = File(vaultDir, "${System.currentTimeMillis()}__${sanitizeName(item.displayName)}")
            val ok = copyUriToFile(item.uri, dest)
            if (ok) {
                count++
                hiddenUris.add(item.uri.toString())
                if (!item.isImported) {
                    val deletedDirectly = tryDirectDelete(item.uri)
                    if (!deletedDirectly) {
                        pendingDelete.add(item.uri)
                    }
                }
                FastImageLoader.evictUri(item.uri.toString())
            }
        }
        OperationResult(count, hiddenUris, pendingDelete)
    }

    suspend fun restoreFromVault(items: List<MediaItem>): Int = withContext(Dispatchers.IO) {
        var count = 0
        items.forEach { item ->
            val src = item.localPath?.let { File(it) } ?: return@forEach
            if (!src.exists()) return@forEach
            if (saveFileToGallery(src, item.displayName, item.mimeType, "Pictures/Galeri Foto")) {
                src.delete()
                FastImageLoader.evictUri(item.uri.toString())
                count++
            }
        }
        count
    }

    suspend fun moveToTrash(items: List<MediaItem>): OperationResult = withContext(Dispatchers.IO) {
        var count = 0
        val hiddenUris = mutableSetOf<String>()
        val pendingDelete = mutableListOf<Uri>()
        items.forEach { item ->
            if (item.isTrashed) return@forEach
            if (item.isVault && !item.localPath.isNullOrBlank()) {
                val src = File(item.localPath)
                val dest = File(trashDir, "${System.currentTimeMillis()}__${sanitizeName(item.displayName)}")
                val moved = runCatching {
                    src.renameTo(dest) || (src.copyTo(dest, true).exists() && src.delete())
                }.getOrDefault(false)
                if (moved) {
                    FastImageLoader.evictUri(item.uri.toString())
                    count++
                }
            } else {
                val dest = File(trashDir, "${System.currentTimeMillis()}__${sanitizeName(item.displayName)}")
                if (copyUriToFile(item.uri, dest)) {
                    hiddenUris.add(item.uri.toString())
                    if (!item.isImported) {
                        val deletedDirectly = tryDirectDelete(item.uri)
                        if (!deletedDirectly) {
                            pendingDelete.add(item.uri)
                        }
                    }
                    FastImageLoader.evictUri(item.uri.toString())
                    count++
                }
            }
        }
        OperationResult(count, hiddenUris, pendingDelete)
    }

    suspend fun restoreFromTrash(items: List<MediaItem>): Int = withContext(Dispatchers.IO) {
        var count = 0
        items.forEach { item ->
            val src = item.localPath?.let { File(it) } ?: return@forEach
            if (!src.exists()) return@forEach
            if (saveFileToGallery(src, item.displayName, item.mimeType, "Pictures/Galeri Foto")) {
                src.delete()
                FastImageLoader.evictUri(item.uri.toString())
                count++
            }
        }
        count
    }

    suspend fun deletePermanently(items: List<MediaItem>): OperationResult = withContext(Dispatchers.IO) {
        var count = 0
        val hiddenUris = mutableSetOf<String>()
        val pendingDelete = mutableListOf<Uri>()
        items.forEach { item ->
            if (!item.localPath.isNullOrBlank()) {
                val deleted = runCatching { File(item.localPath).delete() }.getOrDefault(false)
                if (deleted) {
                    FastImageLoader.evictUri(item.uri.toString())
                    count++
                }
            } else {
                hiddenUris.add(item.uri.toString())
                if (tryDirectDelete(item.uri)) {
                    FastImageLoader.evictUri(item.uri.toString())
                    count++
                } else {
                    pendingDelete.add(item.uri)
                    count++
                }
            }
        }
        OperationResult(count, hiddenUris, pendingDelete)
    }

    fun buildDeleteIntentSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
            }.getOrNull()
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            val first = uris.first()
            try {
                context.contentResolver.delete(first, null, null)
                null
            } catch (e: SecurityException) {
                (e as? RecoverableSecurityException)?.userAction?.actionIntent?.intentSender
            }
        } else {
            null
        }
    }

    private fun tryDirectDelete(uri: Uri): Boolean {
        return try {
            context.contentResolver.delete(uri, null, null) > 0
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val files = trashDir.listFiles()?.filter { it.isFile && it.name != ".nomedia" } ?: emptyList()
        var count = 0
        files.forEach { if (it.delete()) count++ }
        count
    }

    suspend fun copyItemsToFolder(items: List<MediaItem>, targetRelativePath: String): Int =
        withContext(Dispatchers.IO) {
            var count = 0
            items.forEach { item ->
                val temp = File(context.cacheDir, "copy_${System.currentTimeMillis()}_${sanitizeName(item.displayName)}")
                if (copyUriToFile(item.uri, temp)) {
                    if (saveFileToGallery(temp, item.displayName, item.mimeType, targetRelativePath)) {
                        count++
                    }
                    temp.delete()
                }
            }
            count
        }

    suspend fun moveItemsToFolder(items: List<MediaItem>, targetRelativePath: String): OperationResult =
        withContext(Dispatchers.IO) {
            var count = 0
            val hiddenUris = mutableSetOf<String>()
            val pendingDelete = mutableListOf<Uri>()
            items.forEach { item ->
                val temp = File(context.cacheDir, "move_${System.currentTimeMillis()}_${sanitizeName(item.displayName)}")
                if (copyUriToFile(item.uri, temp)) {
                    if (saveFileToGallery(temp, item.displayName, item.mimeType, targetRelativePath)) {
                        if (item.isVault && !item.localPath.isNullOrBlank()) {
                            runCatching { File(item.localPath).delete() }
                        } else if (!item.isImported) {
                            hiddenUris.add(item.uri.toString())
                            if (!tryDirectDelete(item.uri)) {
                                pendingDelete.add(item.uri)
                            }
                        }
                        FastImageLoader.evictUri(item.uri.toString())
                        count++
                    }
                    temp.delete()
                }
            }
            OperationResult(count, hiddenUris, pendingDelete)
        }

    suspend fun renameItem(item: MediaItem, newName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = sanitizeName(newName)
        if (clean.isBlank()) return@withContext false
        if (item.isVault && !item.localPath.isNullOrBlank()) {
            val src = File(item.localPath)
            val prefix = src.name.substringBefore("__", System.currentTimeMillis().toString())
            val dest = File(src.parentFile, "${prefix}__$clean")
            return@withContext src.renameTo(dest)
        }
        return@withContext runCatching {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, clean) }
            context.contentResolver.update(item.uri, values, null, null) > 0
        }.getOrDefault(false)
    }

    suspend fun saveEditedImage(
        original: Bitmap,
        rotationDeg: Float,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        cropRatio: CropRatio,
        filter: PhotoFilter,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        originalName: String,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val matrix = Matrix().apply {
                postRotate(rotationDeg)
                postScale(if (flipHorizontal) -1f else 1f, if (flipVertical) -1f else 1f)
            }
            var transformed = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)

            val ratio = cropRatio.ratio
            if (ratio != null && transformed.width > 0 && transformed.height > 0) {
                val cur = transformed.width.toFloat() / transformed.height.toFloat()
                val (cropW, cropH) = if (cur > ratio) {
                    (transformed.height * ratio).toInt() to transformed.height
                } else {
                    transformed.width to (transformed.width / ratio).toInt()
                }
                val x = ((transformed.width - cropW) / 2).coerceAtLeast(0)
                val y = ((transformed.height - cropH) / 2).coerceAtLeast(0)
                val cropped = Bitmap.createBitmap(transformed, x, y, cropW.coerceAtLeast(1), cropH.coerceAtLeast(1))
                if (cropped !== transformed) transformed.recycle()
                transformed = cropped
            }

            val output = Bitmap.createBitmap(transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(buildColorMatrix(filter, brightness, contrast, saturation))
            }
            canvas.drawBitmap(transformed, 0f, 0f, paint)
            if (transformed !== output && transformed !== original) transformed.recycle()

            val baseName = originalName.substringBeforeLast(".")
            val fileName = "${baseName}_kilat_${System.currentTimeMillis()}.jpg"
            val temp = File(context.cacheDir, fileName)
            FileOutputStream(temp).use { out ->
                output.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            output.recycle()
            val saved = saveFileToGallery(temp, fileName, "image/jpeg", "Pictures/KilatPic")
            temp.delete()
            saved
        }.getOrDefault(false)
    }

    suspend fun setAsWallpaper(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = FastImageLoader.loadFullImage(context, item, 2048) ?: return@withContext false
            WallpaperManager.getInstance(context).setBitmap(bmp)
            true
        }.getOrDefault(false)
    }

    suspend fun readExifDetails(item: MediaItem): ExifDetails = withContext(Dispatchers.IO) {
        val dateFormat = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault())
        var make: String? = null
        var model: String? = null
        var aperture: String? = null
        var shutter: String? = null
        var iso: String? = null
        var focal: String? = null
        var orientation: String? = null
        var hasGps = false
        var width = item.width
        var height = item.height

        if (!item.isVideo) {
            runCatching {
                val exif = if (!item.localPath.isNullOrBlank() && File(item.localPath).exists()) {
                    ExifInterface(item.localPath)
                } else {
                    context.contentResolver.openInputStream(item.uri)?.use { ExifInterface(it) }
                }
                exif?.let {
                    make = it.getAttribute(ExifInterface.TAG_MAKE)
                    model = it.getAttribute(ExifInterface.TAG_MODEL)
                    aperture = it.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { f -> "f/$f" }
                    shutter = it.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { e ->
                        val v = e.toDoubleOrNull()
                        if (v != null && v < 1.0 && v > 0.0) "1/${(1.0 / v).toInt()} s" else "${e}s"
                    }
                    val isoRaw = it.getAttribute("ISOSpeedRatings") ?: it.getAttribute("PhotographicSensitivity")
                    iso = isoRaw?.let { i -> "ISO $i" }
                    focal = it.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { fl ->
                        val parts = fl.split("/")
                        if (parts.size == 2) {
                            val num = parts[0].toDoubleOrNull() ?: 0.0
                            val den = parts[1].toDoubleOrNull() ?: 1.0
                            if (den > 0) String.format("%.1f mm", num / den) else fl
                        } else "$fl mm"
                    }
                    val oriInt = it.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                    orientation = when (oriInt) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> "90°"
                        ExifInterface.ORIENTATION_ROTATE_180 -> "180°"
                        ExifInterface.ORIENTATION_ROTATE_270 -> "270°"
                        else -> "Normal"
                    }
                    hasGps = !it.getAttribute(ExifInterface.TAG_GPS_LATITUDE).isNullOrBlank()
                    if (width <= 0) width = it.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                    if (height <= 0) height = it.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                }
            }
        }

        ExifDetails(
            fileName = item.displayName,
            path = item.relativePath,
            mimeType = item.mimeType,
            sizeFormatted = formatFileSize(item.sizeBytes),
            resolution = if (width > 0 && height > 0) "$width × $height px" else "Tidak diketahui",
            dateFormatted = dateFormat.format(Date(item.sortTimeMs)),
            durationFormatted = if (item.isVideo && item.durationMs > 0L) formatDuration(item.durationMs) else null,
            cameraMake = make,
            cameraModel = model,
            aperture = aperture,
            shutterSpeed = shutter,
            iso = iso,
            focalLength = focal,
            orientation = orientation,
            hasGps = hasGps,
        )
    }

    fun shareItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val uris = ArrayList<Uri>(items.map { it.uri })
        val intent = if (items.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = if (items.all { !it.isVideo }) "image/*" else "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(intent, "Bagikan via")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
    }

    private fun copyUriToFile(uri: Uri, dest: File): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: return@runCatching false
        dest.exists() && dest.length() > 0L
    }.getOrDefault(false)

    private fun saveFileToGallery(
        src: File,
        displayName: String,
        mimeType: String,
        relativePath: String,
    ): Boolean = runCatching {
        val cleanPath = relativePath.trim('/').ifBlank { "Pictures/KilatPic" }
        val isVideo = mimeType.startsWith("video/")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, sanitizeName(displayName))
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$cleanPath/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(collection, values) ?: return@runCatching false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { inp -> inp.copyTo(out) }
            } ?: return@runCatching false
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStorageDirectory(), cleanPath).apply { mkdirs() }
            val dest = File(dir, sanitizeName(displayName))
            src.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mimeType), null)
            dest.exists()
        }
    }.getOrDefault(false)

    private fun sanitizeName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "media_${System.currentTimeMillis()}" }

    private fun guessMime(fileName: String): String = when (fileName.substringAfterLast(".", "").lowercase()) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        "3gp" -> "video/3gpp"
        else -> "image/jpeg"
    }
}

fun buildColorMatrix(
    filter: PhotoFilter,
    brightness: Float,
    contrast: Float,
    saturation: Float,
): ColorMatrix {
    val result = ColorMatrix()

    // Base filter matrix
    val filterMatrix = when (filter) {
        PhotoFilter.NONE -> ColorMatrix()
        PhotoFilter.BW -> ColorMatrix().apply { setSaturation(0f) }
        PhotoFilter.SEPIA -> ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        PhotoFilter.VIVID -> ColorMatrix().apply { setSaturation(1.45f) }
        PhotoFilter.COOL -> ColorMatrix(
            floatArrayOf(
                0.92f, 0f, 0f, 0f, 0f,
                0f, 1.0f, 0f, 0f, 5f,
                0f, 0f, 1.18f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        PhotoFilter.WARM -> ColorMatrix(
            floatArrayOf(
                1.14f, 0f, 0f, 0f, 12f,
                0f, 1.02f, 0f, 0f, 4f,
                0f, 0f, 0.85f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        PhotoFilter.FILM -> ColorMatrix(
            floatArrayOf(
                1.08f, 0.04f, 0f, 0f, 12f,
                0f, 1.02f, 0.02f, 0f, 8f,
                0f, 0f, 0.92f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
    result.postConcat(filterMatrix)

    // Saturation
    if (saturation != 1f) {
        val sat = ColorMatrix().apply { setSaturation(saturation) }
        result.postConcat(sat)
    }

    // Contrast & Brightness
    val b = brightness * 100f
    val c = contrast
    val t = 128f * (1f - c) + b
    val bc = ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    result.postConcat(bc)
    return result
}
