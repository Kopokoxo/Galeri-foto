package com.example.data

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val bucketId: String,
    val bucketName: String,
    val relativePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val dateTakenMs: Long,
    val durationMs: Long = 0L,
    val isVideo: Boolean = false,
    val isGif: Boolean = false,
    val isVault: Boolean = false,
    val isTrashed: Boolean = false,
    val isImported: Boolean = false,
    val localPath: String? = null,
) {
    val sortTimeMs: Long
        get() = if (dateTakenMs > 0L) dateTakenMs else dateModifiedSec * 1000L
}

@Immutable
data class Album(
    val id: String,
    val name: String,
    val path: String,
    val count: Int,
    val coverItem: MediaItem?,
    val latestTimeMs: Long,
    val totalSizeBytes: Long,
    val isVirtual: Boolean = false,
    val isHidden: Boolean = false,
    val isPinned: Boolean = false,
)

@Immutable
data class ExifDetails(
    val fileName: String,
    val path: String,
    val mimeType: String,
    val sizeFormatted: String,
    val resolution: String,
    val dateFormatted: String,
    val durationFormatted: String? = null,
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val aperture: String? = null,
    val shutterSpeed: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val orientation: String? = null,
    val hasGps: Boolean = false,
)

enum class SortOption(val label: String) {
    DATE_DESC("Terbaru"),
    DATE_ASC("Terlama"),
    NAME_ASC("Nama A–Z"),
    NAME_DESC("Nama Z–A"),
    SIZE_DESC("Ukuran Terbesar"),
    SIZE_ASC("Ukuran Terkecil"),
}

enum class AlbumViewMode(val label: String) {
    GRID("Grid"),
    LIST("Daftar"),
    COMPACT("Ringkas"),
}

enum class ThemeMode(val label: String) {
    DARK("Abu Gelap (AOSP)"),
    AMOLED("AMOLED Hitam"),
    LIGHT("Terang"),
    SYSTEM("Ikuti Sistem"),
}

enum class AccentPreset(val label: String, val colorHex: Long) {
    TEAL("Teal Lineage", 0xFF4DB6AC),
    AMBER("Emas Amber", 0xFFFFCA28),
    CORAL("Koral Merah", 0xFFEF5350),
    SKY("Biru AOSP", 0xFF64B5F6),
    EMERALD("Mint", 0xFF81C784),
}

enum class AutoLockTimeout(val label: String, val durationMs: Long) {
    IMMEDIATE("Langsung", 0L),
    SEC_30("30 Detik", 30_000L),
    MIN_1("1 Menit", 60_000L),
    MIN_5("5 Menit", 300_000L),
}

enum class CropRatio(val label: String, val ratio: Float?) {
    ORIGINAL("Asli", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    THREE_FOUR("3:4", 3f / 4f),
    SIXTEEN_NINE("16:9", 16f / 9f),
    NINE_SIXTEEN("9:16", 9f / 16f),
}

enum class PhotoFilter(val label: String) {
    NONE("Asli"),
    BW("Hitam Putih"),
    SEPIA("Sepia"),
    VIVID("Vivid"),
    COOL("Dingin"),
    WARM("Hangat"),
    FILM("Film"),
}

enum class HomeTab(val label: String) {
    PHOTOS("Foto"),
    FOLDERS("Folder"),
}

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.TEAL,
    val albumViewMode: AlbumViewMode = AlbumViewMode.GRID,
    val gridColumns: Int = 3,
    val mediaSort: SortOption = SortOption.DATE_DESC,
    val albumSort: SortOption = SortOption.DATE_DESC,
    val showFilenames: Boolean = false,
    val showHiddenFolders: Boolean = false,
    val appLockEnabled: Boolean = false,
    val vaultLockEnabled: Boolean = true,
    val biometricEnabled: Boolean = true,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATE,
    val slideshowIntervalSec: Int = 3,
    val excludedFolders: Set<String> = emptySet(),
    val pinnedAlbums: Set<String> = emptySet(),
    val hasPinSet: Boolean = false,
)

object VirtualAlbumIds {
    const val ALL_MEDIA = "__all_media__"
    const val VAULT = "__vault__"
    const val TRASH = "__trash__"
    const val IMPORTED = "__imported__"
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format("%d:%02d:%02d", h, m, s)
    } else {
        String.format("%d:%02d", m, s)
    }
}
