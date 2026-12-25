package com.example.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        val pinHash = prefs.getString(KEY_PIN_HASH, "") ?: ""
        return AppSettings(
            themeMode = enumOrDefault(prefs.getString(KEY_THEME, null), ThemeMode.DARK),
            accentPreset = enumOrDefault(prefs.getString(KEY_ACCENT, null), AccentPreset.TEAL),
            albumViewMode = enumOrDefault(prefs.getString(KEY_ALBUM_VIEW, null), AlbumViewMode.GRID),
            gridColumns = prefs.getInt(KEY_GRID_COLS, 3).coerceIn(2, 5),
            mediaSort = enumOrDefault(prefs.getString(KEY_MEDIA_SORT, null), SortOption.DATE_DESC),
            albumSort = enumOrDefault(prefs.getString(KEY_ALBUM_SORT, null), SortOption.DATE_DESC),
            showFilenames = prefs.getBoolean(KEY_SHOW_NAMES, false),
            showHiddenFolders = prefs.getBoolean(KEY_SHOW_HIDDEN, false),
            appLockEnabled = prefs.getBoolean(KEY_APP_LOCK, false) && pinHash.isNotBlank(),
            vaultLockEnabled = prefs.getBoolean(KEY_VAULT_LOCK, true),
            biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC, true),
            autoLockTimeout = enumOrDefault(
                prefs.getString(KEY_LOCK_TIMEOUT, null),
                AutoLockTimeout.IMMEDIATE,
            ),
            slideshowIntervalSec = prefs.getInt(KEY_SLIDESHOW_SEC, 3).coerceIn(1, 15),
            excludedFolders = prefs.getStringSet(KEY_EXCLUDED, emptySet())?.toSet() ?: emptySet(),
            pinnedAlbums = prefs.getStringSet(KEY_PINNED, emptySet())?.toSet() ?: emptySet(),
            hasPinSet = pinHash.isNotBlank(),
        )
    }

    fun setThemeMode(mode: ThemeMode) = prefs.edit().putString(KEY_THEME, mode.name).apply()
    fun setAccentPreset(accent: AccentPreset) = prefs.edit().putString(KEY_ACCENT, accent.name).apply()
    fun setAlbumViewMode(mode: AlbumViewMode) = prefs.edit().putString(KEY_ALBUM_VIEW, mode.name).apply()
    fun setGridColumns(cols: Int) = prefs.edit().putInt(KEY_GRID_COLS, cols.coerceIn(2, 5)).apply()
    fun setMediaSort(sort: SortOption) = prefs.edit().putString(KEY_MEDIA_SORT, sort.name).apply()
    fun setAlbumSort(sort: SortOption) = prefs.edit().putString(KEY_ALBUM_SORT, sort.name).apply()
    fun setShowFilenames(show: Boolean) = prefs.edit().putBoolean(KEY_SHOW_NAMES, show).apply()
    fun setShowHiddenFolders(show: Boolean) = prefs.edit().putBoolean(KEY_SHOW_HIDDEN, show).apply()
    fun setAppLockEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
    fun setVaultLockEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_VAULT_LOCK, enabled).apply()
    fun setBiometricEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
    fun setAutoLockTimeout(timeout: AutoLockTimeout) = prefs.edit().putString(KEY_LOCK_TIMEOUT, timeout.name).apply()
    fun setSlideshowIntervalSec(sec: Int) = prefs.edit().putInt(KEY_SLIDESHOW_SEC, sec.coerceIn(1, 15)).apply()

    fun setPin(pin: String) {
        val salt = PinSecurity.generateSalt()
        val hash = PinSecurity.hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_APP_LOCK, false)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, "") ?: ""
        val hash = prefs.getString(KEY_PIN_HASH, "") ?: ""
        return PinSecurity.verifyPin(pin, salt, hash)
    }

    fun setExcludedFolders(paths: Set<String>) {
        prefs.edit().putStringSet(KEY_EXCLUDED, paths.toSet()).apply()
    }

    fun setPinnedAlbums(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_PINNED, ids.toSet()).apply()
    }

    fun getImportedUris(): Set<String> =
        prefs.getStringSet(KEY_IMPORTED_URIS, emptySet())?.toSet() ?: emptySet()

    fun setImportedUris(uris: Set<String>) {
        prefs.edit().putStringSet(KEY_IMPORTED_URIS, uris.toSet()).apply()
    }

    fun getHiddenUris(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_URIS, emptySet())?.toSet() ?: emptySet()

    fun setHiddenUris(uris: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN_URIS, uris.toSet()).apply()
    }

    fun getLastBackgroundMs(): Long = prefs.getLong(KEY_LAST_BG_MS, 0L)
    fun setLastBackgroundMs(timeMs: Long) = prefs.edit().putLong(KEY_LAST_BG_MS, timeMs).apply()

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    companion object {
        private const val PREFS_NAME = "kilatpic_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_ACCENT = "accent_preset"
        private const val KEY_ALBUM_VIEW = "album_view"
        private const val KEY_GRID_COLS = "grid_cols"
        private const val KEY_MEDIA_SORT = "media_sort"
        private const val KEY_ALBUM_SORT = "album_sort"
        private const val KEY_SHOW_NAMES = "show_names"
        private const val KEY_SHOW_HIDDEN = "show_hidden"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_VAULT_LOCK = "vault_lock_enabled"
        private const val KEY_BIOMETRIC = "biometric_enabled"
        private const val KEY_LOCK_TIMEOUT = "lock_timeout"
        private const val KEY_SLIDESHOW_SEC = "slideshow_sec"
        private const val KEY_EXCLUDED = "excluded_folders"
        private const val KEY_PINNED = "pinned_albums"
        private const val KEY_IMPORTED_URIS = "imported_uris"
        private const val KEY_HIDDEN_URIS = "hidden_uris"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_LAST_BG_MS = "last_bg_ms"
    }
}
