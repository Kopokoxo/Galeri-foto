package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccentPreset
import com.example.data.Album
import com.example.data.AlbumViewMode
import com.example.data.AppSettings
import com.example.data.AutoLockTimeout
import com.example.data.CropRatio
import com.example.data.ExifDetails
import com.example.data.FastImageLoader
import com.example.data.HomeTab
import com.example.data.MediaItem
import com.example.data.MediaRepository
import com.example.data.PhotoFilter
import com.example.data.PreferencesStore
import com.example.data.SortOption
import com.example.data.ThemeMode
import com.example.data.VirtualAlbumIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface GalleryScreen {
    data object Albums : GalleryScreen
    data class AlbumMedia(val albumId: String, val title: String) : GalleryScreen
    data class Viewer(val albumId: String, val initialUri: String) : GalleryScreen
    data class Editor(val item: MediaItem) : GalleryScreen
    data object Settings : GalleryScreen
}

sealed interface PinPromptMode {
    data object UnlockApp : PinPromptMode
    data object UnlockVault : PinPromptMode
    data object SetupNewPin : PinPromptMode
    data object ConfirmNewPin : PinPromptMode
    data object ChangePinVerifyOld : PinPromptMode
    data object DisableAppLockVerify : PinPromptMode
}

data class GalleryUiState(
    val settings: AppSettings = AppSettings(),
    val homeTab: HomeTab = HomeTab.PHOTOS,
    val screen: GalleryScreen = GalleryScreen.Albums,
    val backStack: List<GalleryScreen> = emptyList(),
    val hasMediaPermission: Boolean = false,
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val deviceMedia: List<MediaItem> = emptyList(),
    val importedMedia: List<MediaItem> = emptyList(),
    val vaultItems: List<MediaItem> = emptyList(),
    val trashItems: List<MediaItem> = emptyList(),
    val albums: List<Album> = emptyList(),
    val selectedUris: Set<String> = emptySet(),
    val isAppLocked: Boolean = false,
    val isVaultUnlocked: Boolean = false,
    val pinPromptMode: PinPromptMode? = null,
    val pendingNewPin: String = "",
    val pendingVaultOpenAfterPin: Boolean = false,
    val exifDetails: ExifDetails? = null,
    val cacheSizeBytes: Long = 0L,
    val snackbarMessage: String? = null,
    val pendingDeleteIntentSender: IntentSender? = null,
) {
    val isMultiSelectActive: Boolean get() = selectedUris.isNotEmpty()

    fun allVisibleMedia(): List<MediaItem> {
        val visibleDevice = deviceMedia.filterNot { item ->
            settings.excludedFolders.contains(item.relativePath) ||
                settings.excludedFolders.contains(item.bucketId)
        }
        return (importedMedia + visibleDevice).distinctBy { it.uri.toString() }
    }

    fun mediaForAlbum(albumId: String): List<MediaItem> {
        val raw = when (albumId) {
            VirtualAlbumIds.ALL_MEDIA -> allVisibleMedia()
            VirtualAlbumIds.IMPORTED -> importedMedia
            VirtualAlbumIds.VAULT -> vaultItems
            VirtualAlbumIds.TRASH -> trashItems
            else -> deviceMedia.filter { it.bucketId == albumId }
        }
        return when (settings.mediaSort) {
            SortOption.DATE_DESC -> raw.sortedByDescending { it.sortTimeMs }
            SortOption.DATE_ASC -> raw.sortedBy { it.sortTimeMs }
            SortOption.NAME_ASC -> raw.sortedBy { it.displayName.lowercase() }
            SortOption.NAME_DESC -> raw.sortedByDescending { it.displayName.lowercase() }
            SortOption.SIZE_DESC -> raw.sortedByDescending { it.sizeBytes }
            SortOption.SIZE_ASC -> raw.sortedBy { it.sizeBytes }
        }
    }

    fun filteredAlbums(): List<Album> {
        if (searchQuery.isBlank()) return albums
        val q = searchQuery.trim().lowercase()
        return albums.filter { it.name.lowercase().contains(q) || it.path.lowercase().contains(q) }
    }
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PreferencesStore(application)
    private val repo = MediaRepository(application)

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    init {
        FastImageLoader.init(application)
        val settings = prefs.loadSettings()
        _uiState.update {
            it.copy(
                settings = settings,
                isAppLocked = settings.appLockEnabled && settings.hasPinSet,
                pinPromptMode = if (settings.appLockEnabled && settings.hasPinSet) PinPromptMode.UnlockApp else null,
                cacheSizeBytes = FastImageLoader.getCacheSizeBytes(application),
            )
        }
        refreshVaultAndTrash()
    }

    fun onPermissionUpdated(granted: Boolean) {
        _uiState.update { it.copy(hasMediaPermission = granted) }
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val currentSettings = _uiState.value.settings
            val hiddenUris = prefs.getHiddenUris()
            val rawDevice = if (_uiState.value.hasMediaPermission) {
                repo.loadDeviceMedia(currentSettings.showHiddenFolders)
            } else {
                emptyList()
            }
            val device = rawDevice.filterNot { hiddenUris.contains(it.uri.toString()) }
            val imported = repo.loadImportedMedia(prefs.getImportedUris())
                .filterNot { hiddenUris.contains(it.uri.toString()) }
            val vault = repo.loadVaultItems()
            val trash = repo.loadTrashItems()
            val albums = repo.buildAlbums(device, imported, vault, trash, currentSettings)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    deviceMedia = device,
                    importedMedia = imported,
                    vaultItems = vault,
                    trashItems = trash,
                    albums = albums,
                    cacheSizeBytes = FastImageLoader.getCacheSizeBytes(getApplication()),
                )
            }
        }
    }

    private fun refreshVaultAndTrash() {
        viewModelScope.launch {
            val hiddenUris = prefs.getHiddenUris()
            val imported = repo.loadImportedMedia(prefs.getImportedUris())
                .filterNot { hiddenUris.contains(it.uri.toString()) }
            val vault = repo.loadVaultItems()
            val trash = repo.loadTrashItems()
            _uiState.update { state ->
                val cleanDevice = state.deviceMedia.filterNot { hiddenUris.contains(it.uri.toString()) }
                state.copy(
                    deviceMedia = cleanDevice,
                    importedMedia = imported,
                    vaultItems = vault,
                    trashItems = trash,
                    albums = repo.buildAlbums(cleanDevice, imported, vault, trash, state.settings),
                )
            }
        }
    }

    fun addImportedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val existing = prefs.getImportedUris().toMutableSet()
        uris.forEach { uri ->
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            existing.add(uri.toString())
        }
        prefs.setImportedUris(existing)
        showMessage("${uris.size} media ditambahkan")
        refreshAll()
    }

    fun openExternalUri(uri: Uri) {
        viewModelScope.launch {
            addImportedUris(listOf(uri))
            navigateTo(GalleryScreen.Viewer(VirtualAlbumIds.IMPORTED, uri.toString()))
        }
    }

    // Navigation
    fun setHomeTab(tab: HomeTab) {
        _uiState.update { it.copy(homeTab = tab, selectedUris = emptySet()) }
    }

    fun navigateTo(target: GalleryScreen) {
        _uiState.update { state ->
            state.copy(
                screen = target,
                backStack = state.backStack + state.screen,
                selectedUris = emptySet(),
            )
        }
    }

    fun openAlbum(albumId: String, title: String) {
        if (albumId == VirtualAlbumIds.VAULT) {
            val s = _uiState.value.settings
            if (s.vaultLockEnabled && s.hasPinSet && !_uiState.value.isVaultUnlocked) {
                _uiState.update {
                    it.copy(
                        pinPromptMode = PinPromptMode.UnlockVault,
                        pendingVaultOpenAfterPin = true,
                    )
                }
                return
            }
        }
        navigateTo(GalleryScreen.AlbumMedia(albumId, title))
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.pinPromptMode != null && state.pinPromptMode != PinPromptMode.UnlockApp) {
            _uiState.update { it.copy(pinPromptMode = null, pendingNewPin = "", pendingVaultOpenAfterPin = false) }
            return true
        }
        if (state.isMultiSelectActive) {
            clearSelection()
            return true
        }
        if (state.isSearchActive) {
            _uiState.update { it.copy(isSearchActive = false, searchQuery = "") }
            return true
        }
        val prev = state.backStack.lastOrNull() ?: return false
        _uiState.update {
            it.copy(
                screen = prev,
                backStack = it.backStack.dropLast(1),
                selectedUris = emptySet(),
                exifDetails = null,
            )
        }
        return true
    }

    // Lifecycle app lock
    fun onAppPaused() {
        prefs.setLastBackgroundMs(SystemClock.elapsedRealtime())
    }

    fun onAppResumed() {
        val state = _uiState.value
        if (!state.settings.appLockEnabled || !state.settings.hasPinSet) return
        val lastBg = prefs.getLastBackgroundMs()
        if (lastBg <= 0L) return
        val elapsed = SystemClock.elapsedRealtime() - lastBg
        if (elapsed >= state.settings.autoLockTimeout.durationMs) {
            _uiState.update {
                it.copy(
                    isAppLocked = true,
                    isVaultUnlocked = false,
                    pinPromptMode = PinPromptMode.UnlockApp,
                )
            }
        }
    }

    fun lockNow() {
        val s = _uiState.value.settings
        if (!s.hasPinSet) {
            _uiState.update { it.copy(pinPromptMode = PinPromptMode.SetupNewPin, pendingNewPin = "") }
            return
        }
        _uiState.update {
            it.copy(
                isAppLocked = true,
                isVaultUnlocked = false,
                pinPromptMode = PinPromptMode.UnlockApp,
            )
        }
    }

    // PIN workflows
    fun startSetupPin() {
        _uiState.update { it.copy(pinPromptMode = PinPromptMode.SetupNewPin, pendingNewPin = "") }
    }

    fun startChangePin() {
        _uiState.update { it.copy(pinPromptMode = PinPromptMode.ChangePinVerifyOld, pendingNewPin = "") }
    }

    fun toggleAppLock(enable: Boolean) {
        val s = _uiState.value.settings
        if (enable) {
            if (!s.hasPinSet) {
                startSetupPin()
            } else {
                prefs.setAppLockEnabled(true)
                _uiState.update { it.copy(settings = it.settings.copy(appLockEnabled = true)) }
                showMessage("Kunci aplikasi diaktifkan")
            }
        } else {
            if (s.hasPinSet) {
                _uiState.update { it.copy(pinPromptMode = PinPromptMode.DisableAppLockVerify) }
            }
        }
    }

    fun submitPin(pin: String): Boolean {
        val state = _uiState.value
        val mode = state.pinPromptMode ?: return true
        return when (mode) {
            PinPromptMode.UnlockApp -> {
                if (prefs.verifyPin(pin)) {
                    _uiState.update { it.copy(isAppLocked = false, pinPromptMode = null) }
                    true
                } else {
                    false
                }
            }
            PinPromptMode.UnlockVault -> {
                if (prefs.verifyPin(pin)) {
                    val shouldOpen = state.pendingVaultOpenAfterPin
                    _uiState.update {
                        it.copy(
                            isVaultUnlocked = true,
                            pinPromptMode = null,
                            pendingVaultOpenAfterPin = false,
                        )
                    }
                    if (shouldOpen) {
                        navigateTo(GalleryScreen.AlbumMedia(VirtualAlbumIds.VAULT, "Brankas Privat"))
                    }
                    true
                } else {
                    false
                }
            }
            PinPromptMode.SetupNewPin -> {
                _uiState.update { it.copy(pendingNewPin = pin, pinPromptMode = PinPromptMode.ConfirmNewPin) }
                true
            }
            PinPromptMode.ConfirmNewPin -> {
                if (pin == state.pendingNewPin) {
                    prefs.setPin(pin)
                    prefs.setAppLockEnabled(true)
                    _uiState.update {
                        it.copy(
                            settings = it.settings.copy(hasPinSet = true, appLockEnabled = true),
                            pendingNewPin = "",
                            pinPromptMode = null,
                        )
                    }
                    showMessage("PIN berhasil disimpan & Kunci App aktif")
                    true
                } else {
                    _uiState.update { it.copy(pendingNewPin = "", pinPromptMode = PinPromptMode.SetupNewPin) }
                    showMessage("PIN tidak cocok, ulangi")
                    false
                }
            }
            PinPromptMode.ChangePinVerifyOld -> {
                if (prefs.verifyPin(pin)) {
                    _uiState.update { it.copy(pinPromptMode = PinPromptMode.SetupNewPin, pendingNewPin = "") }
                    true
                } else {
                    false
                }
            }
            PinPromptMode.DisableAppLockVerify -> {
                if (prefs.verifyPin(pin)) {
                    prefs.setAppLockEnabled(false)
                    _uiState.update {
                        it.copy(
                            settings = it.settings.copy(appLockEnabled = false),
                            pinPromptMode = null,
                        )
                    }
                    showMessage("Kunci aplikasi dinonaktifkan")
                    true
                } else {
                    false
                }
            }
        }
    }

    fun onBiometricSuccess() {
        val state = _uiState.value
        when (state.pinPromptMode) {
            PinPromptMode.UnlockApp -> {
                _uiState.update { it.copy(isAppLocked = false, pinPromptMode = null) }
            }
            PinPromptMode.UnlockVault -> {
                val shouldOpen = state.pendingVaultOpenAfterPin
                _uiState.update {
                    it.copy(
                        isVaultUnlocked = true,
                        pinPromptMode = null,
                        pendingVaultOpenAfterPin = false,
                    )
                }
                if (shouldOpen) {
                    navigateTo(GalleryScreen.AlbumMedia(VirtualAlbumIds.VAULT, "Brankas Privat"))
                }
            }
            else -> Unit
        }
    }

    fun dismissPinPrompt() {
        val mode = _uiState.value.pinPromptMode
        if (mode != PinPromptMode.UnlockApp) {
            _uiState.update { it.copy(pinPromptMode = null, pendingNewPin = "", pendingVaultOpenAfterPin = false) }
        }
    }

    // Search & Selection
    fun setSearchActive(active: Boolean) {
        _uiState.update { it.copy(isSearchActive = active, searchQuery = if (!active) "" else it.searchQuery) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleSelection(uri: String) {
        _uiState.update { state ->
            val next = state.selectedUris.toMutableSet()
            if (!next.add(uri)) next.remove(uri)
            state.copy(selectedUris = next)
        }
    }

    fun selectAllInAlbum(albumId: String) {
        val allUris = _uiState.value.mediaForAlbum(albumId).map { it.uri.toString() }.toSet()
        _uiState.update { it.copy(selectedUris = allUris) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedUris = emptySet()) }
    }

    // Media Actions
    fun shareMedia(items: List<MediaItem>) {
        repo.shareItems(items)
        clearSelection()
    }

    private fun applyHiddenAndPromptDelete(hidden: Set<String>, pendingDelete: List<Uri>) {
        if (hidden.isNotEmpty()) {
            val next = prefs.getHiddenUris().toMutableSet()
            next.addAll(hidden)
            prefs.setHiddenUris(next)
        }
        if (pendingDelete.isNotEmpty()) {
            val sender = repo.buildDeleteIntentSender(pendingDelete)
            if (sender != null) {
                _uiState.update { it.copy(pendingDeleteIntentSender = sender) }
            }
        }
    }

    fun consumePendingDeleteIntentSender() {
        _uiState.update { it.copy(pendingDeleteIntentSender = null) }
    }

    fun onPendingDeleteResult(approved: Boolean) {
        if (approved) {
            refreshAll()
        }
    }

    fun moveToVault(items: List<MediaItem>) {
        viewModelScope.launch {
            val res = repo.moveToVault(items)
            applyHiddenAndPromptDelete(res.hiddenOriginalUris, res.pendingDeleteUris)
            showMessage("${res.succeededCount} item disembunyikan ke Brankas Privat")
            clearSelection()
            refreshAll()
        }
    }

    fun restoreFromVault(items: List<MediaItem>) {
        viewModelScope.launch {
            val count = repo.restoreFromVault(items)
            showMessage("$count item dipulihkan ke Galeri")
            clearSelection()
            refreshAll()
        }
    }

    fun moveToTrash(items: List<MediaItem>) {
        viewModelScope.launch {
            val res = repo.moveToTrash(items)
            applyHiddenAndPromptDelete(res.hiddenOriginalUris, res.pendingDeleteUris)
            showMessage("${res.succeededCount} item dipindahkan ke Sampah")
            clearSelection()
            refreshAll()
        }
    }

    fun restoreFromTrash(items: List<MediaItem>) {
        viewModelScope.launch {
            val count = repo.restoreFromTrash(items)
            showMessage("$count item dipulihkan")
            clearSelection()
            refreshAll()
        }
    }

    fun deletePermanently(items: List<MediaItem>) {
        viewModelScope.launch {
            val res = repo.deletePermanently(items)
            applyHiddenAndPromptDelete(res.hiddenOriginalUris, res.pendingDeleteUris)
            showMessage("${res.succeededCount} item dihapus permanen")
            clearSelection()
            refreshAll()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = repo.emptyTrash()
            showMessage("Sampah dikosongkan ($count item)")
            refreshAll()
        }
    }

    fun copyToFolder(items: List<MediaItem>, targetPath: String) {
        viewModelScope.launch {
            val count = repo.copyItemsToFolder(items, targetPath)
            showMessage("$count item disalin ke $targetPath")
            clearSelection()
            refreshAll()
        }
    }

    fun moveToFolder(items: List<MediaItem>, targetPath: String) {
        viewModelScope.launch {
            val res = repo.moveItemsToFolder(items, targetPath)
            applyHiddenAndPromptDelete(res.hiddenOriginalUris, res.pendingDeleteUris)
            showMessage("${res.succeededCount} item dipindahkan ke $targetPath")
            clearSelection()
            refreshAll()
        }
    }

    fun renameItem(item: MediaItem, newName: String) {
        viewModelScope.launch {
            val ok = repo.renameItem(item, newName)
            showMessage(if (ok) "Nama file diubah" else "Gagal mengubah nama (batas izin Android)")
            refreshAll()
        }
    }

    fun setWallpaper(item: MediaItem) {
        viewModelScope.launch {
            val ok = repo.setAsWallpaper(item)
            showMessage(if (ok) "Wallpaper berhasil dipasang" else "Gagal memasang wallpaper")
        }
    }

    fun loadExif(item: MediaItem) {
        viewModelScope.launch {
            val details = repo.readExifDetails(item)
            _uiState.update { it.copy(exifDetails = details) }
        }
    }

    fun dismissExif() {
        _uiState.update { it.copy(exifDetails = null) }
    }

    fun saveEditedPhoto(
        item: MediaItem,
        rotationDeg: Float,
        flipH: Boolean,
        flipV: Boolean,
        cropRatio: CropRatio,
        filter: PhotoFilter,
        brightness: Float,
        contrast: Float,
        saturation: Float,
    ) {
        viewModelScope.launch {
            val bmp = FastImageLoader.loadFullImage(getApplication(), item, 2048)
            if (bmp == null) {
                showMessage("Gagal memuat gambar")
                return@launch
            }
            val saved = repo.saveEditedImage(
                original = bmp,
                rotationDeg = rotationDeg,
                flipHorizontal = flipH,
                flipVertical = flipV,
                cropRatio = cropRatio,
                filter = filter,
                brightness = brightness,
                contrast = contrast,
                saturation = saturation,
                originalName = item.displayName,
            )
            if (saved) {
                showMessage("Disimpan ke Pictures/Galeri Foto")
                refreshAll()
                navigateBack()
            } else {
                showMessage("Gagal menyimpan hasil edit")
            }
        }
    }

    // Settings mutations
    fun setThemeMode(mode: ThemeMode) {
        prefs.setThemeMode(mode)
        _uiState.update { it.copy(settings = it.settings.copy(themeMode = mode)) }
    }

    fun setAccentPreset(accent: AccentPreset) {
        prefs.setAccentPreset(accent)
        _uiState.update { it.copy(settings = it.settings.copy(accentPreset = accent)) }
    }

    fun setAlbumViewMode(mode: AlbumViewMode) {
        prefs.setAlbumViewMode(mode)
        _uiState.update { it.copy(settings = it.settings.copy(albumViewMode = mode)) }
    }

    fun setGridColumns(cols: Int) {
        val c = cols.coerceIn(2, 5)
        prefs.setGridColumns(c)
        _uiState.update { it.copy(settings = it.settings.copy(gridColumns = c)) }
    }

    fun setMediaSort(sort: SortOption) {
        prefs.setMediaSort(sort)
        _uiState.update { it.copy(settings = it.settings.copy(mediaSort = sort)) }
    }

    fun setAlbumSort(sort: SortOption) {
        prefs.setAlbumSort(sort)
        _uiState.update { state ->
            val nextSettings = state.settings.copy(albumSort = sort)
            state.copy(
                settings = nextSettings,
                albums = repo.buildAlbums(state.deviceMedia, state.importedMedia, state.vaultItems, state.trashItems, nextSettings),
            )
        }
    }

    fun setShowFilenames(show: Boolean) {
        prefs.setShowFilenames(show)
        _uiState.update { it.copy(settings = it.settings.copy(showFilenames = show)) }
    }

    fun setShowHiddenFolders(show: Boolean) {
        prefs.setShowHiddenFolders(show)
        _uiState.update { it.copy(settings = it.settings.copy(showHiddenFolders = show)) }
        refreshAll()
    }

    fun setVaultLockEnabled(enabled: Boolean) {
        prefs.setVaultLockEnabled(enabled)
        _uiState.update { it.copy(settings = it.settings.copy(vaultLockEnabled = enabled)) }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.setBiometricEnabled(enabled)
        _uiState.update { it.copy(settings = it.settings.copy(biometricEnabled = enabled)) }
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        prefs.setAutoLockTimeout(timeout)
        _uiState.update { it.copy(settings = it.settings.copy(autoLockTimeout = timeout)) }
    }

    fun setSlideshowInterval(sec: Int) {
        val s = sec.coerceIn(1, 15)
        prefs.setSlideshowIntervalSec(s)
        _uiState.update { it.copy(settings = it.settings.copy(slideshowIntervalSec = s)) }
    }

    fun toggleExcludeFolder(path: String) {
        val next = _uiState.value.settings.excludedFolders.toMutableSet()
        if (!next.add(path)) next.remove(path)
        prefs.setExcludedFolders(next)
        _uiState.update { state ->
            val nextSettings = state.settings.copy(excludedFolders = next)
            state.copy(
                settings = nextSettings,
                albums = repo.buildAlbums(state.deviceMedia, state.importedMedia, state.vaultItems, state.trashItems, nextSettings),
            )
        }
    }

    fun togglePinAlbum(bucketId: String) {
        val next = _uiState.value.settings.pinnedAlbums.toMutableSet()
        val pinned = next.add(bucketId)
        if (!pinned) next.remove(bucketId)
        prefs.setPinnedAlbums(next)
        _uiState.update { state ->
            val nextSettings = state.settings.copy(pinnedAlbums = next)
            state.copy(
                settings = nextSettings,
                albums = repo.buildAlbums(state.deviceMedia, state.importedMedia, state.vaultItems, state.trashItems, nextSettings),
            )
        }
        showMessage(if (pinned) "Album disematkan di atas" else "Sematkan album dilepas")
    }

    fun clearThumbnailCache() {
        FastImageLoader.clearCache(getApplication())
        _uiState.update { it.copy(cacheSizeBytes = 0L) }
        showMessage("Cache thumbnail dibersihkan")
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
