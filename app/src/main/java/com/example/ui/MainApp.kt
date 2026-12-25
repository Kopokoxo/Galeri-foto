package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AlbumViewMode
import com.example.data.HomeTab
import com.example.data.MediaItem
import com.example.data.VirtualAlbumIds
import com.example.ui.screens.AlbumMediaScreen
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.ConfirmActionDialog
import com.example.ui.screens.FolderPickerDialog
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.RenameDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SlideshowIntervalDialog
import com.example.ui.screens.SortDialog
import com.example.ui.theme.KilatPicTheme

private fun requiredMediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasAnyMediaPermission(context: Context): Boolean {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        }
        else -> {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }
}

@Composable
fun MainApp(viewModel: GalleryViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Dialog states
    var showAlbumSortDialog by remember { mutableStateOf(false) }
    var showMediaSortDialog by remember { mutableStateOf(false) }
    var showSlideshowDialog by remember { mutableStateOf(false) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MediaItem?>(null) }
    var copyTargets by remember { mutableStateOf<List<MediaItem>?>(null) }
    var moveTargets by remember { mutableStateOf<List<MediaItem>?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.onPermissionUpdated(hasAnyMediaPermission(context))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImportedUris(uris)
        }
    }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onPendingDeleteResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(state.pendingDeleteIntentSender) {
        val sender = state.pendingDeleteIntentSender ?: return@LaunchedEffect
        viewModel.consumePendingDeleteIntentSender()
        runCatching {
            deleteRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    // Check initial permission & refresh on resume
    LaunchedEffect(Unit) {
        viewModel.onPermissionUpdated(hasAnyMediaPermission(context))
    }

    // Lifecycle observer for automatic App Lock on backgrounding & instant gallery refresh
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPaused()
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppResumed()
                    viewModel.onPermissionUpdated(hasAnyMediaPermission(context))
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Snackbar feedback
    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    // Global BackHandler when not on root Albums screen or when PIN overlay is shown
    BackHandler(
        enabled = state.backStack.isNotEmpty() ||
            state.isMultiSelectActive ||
            state.isSearchActive ||
            (state.pinPromptMode != null && state.pinPromptMode != PinPromptMode.UnlockApp),
    ) {
        viewModel.navigateBack()
    }

    KilatPicTheme(
        themeMode = state.settings.themeMode,
        accentPreset = state.settings.accentPreset,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val activePinMode = state.pinPromptMode
            if (activePinMode != null) {
                AppLockScreen(
                    mode = activePinMode,
                    biometricEnabled = state.settings.biometricEnabled,
                    onSubmitPin = { viewModel.submitPin(it) },
                    onBiometricSuccess = { viewModel.onBiometricSuccess() },
                    onDismiss = { viewModel.dismissPinPrompt() },
                )
            } else {
                Crossfade(targetState = state.screen, label = "screen_crossfade") { screen ->
                    when (screen) {
                        is GalleryScreen.Albums -> {
                            AlbumsScreen(
                                state = state,
                                onSelectTab = { viewModel.setHomeTab(it) },
                                onOpenAlbum = { id, name -> viewModel.openAlbum(id, name) },
                                onOpenViewer = { item ->
                                    viewModel.navigateTo(GalleryScreen.Viewer(VirtualAlbumIds.ALL_MEDIA, item.uri.toString()))
                                },
                                onRequestPermission = { permissionLauncher.launch(requiredMediaPermissions()) },
                                onPickPhotos = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                    )
                                },
                                onOpenSettings = { viewModel.navigateTo(GalleryScreen.Settings) },
                                onChangeColumns = { viewModel.setGridColumns(it) },
                                onChangeAlbumViewMode = { viewModel.setAlbumViewMode(it) },
                                onTogglePinAlbum = { viewModel.togglePinAlbum(it) },
                                onExcludeAlbum = { path ->
                                    viewModel.toggleExcludeFolder(path)
                                    viewModel.showMessage("Folder disembunyikan (bisa dipulihkan di Pengaturan)")
                                },
                                onToggleSelect = { viewModel.toggleSelection(it) },
                                onSelectAllPhotos = { viewModel.selectAllInAlbum(VirtualAlbumIds.ALL_MEDIA) },
                                onClearSelection = { viewModel.clearSelection() },
                                onShareSelected = { viewModel.shareMedia(it) },
                                onRequestCopySelected = { copyTargets = it },
                                onRequestMoveSelected = { moveTargets = it },
                                onMoveToVaultSelected = { viewModel.moveToVault(it) },
                                onMoveToTrashSelected = { viewModel.moveToTrash(it) },
                            )
                        }

                        is GalleryScreen.AlbumMedia -> {
                            AlbumMediaScreen(
                                state = state,
                                albumId = screen.albumId,
                                title = screen.title,
                                onBack = { viewModel.navigateBack() },
                                onOpenViewer = { item ->
                                    viewModel.navigateTo(GalleryScreen.Viewer(screen.albumId, item.uri.toString()))
                                },
                                onToggleSelect = { viewModel.toggleSelection(it) },
                                onSelectAll = { viewModel.selectAllInAlbum(screen.albumId) },
                                onClearSelection = { viewModel.clearSelection() },
                                onChangeColumns = { viewModel.setGridColumns(it) },
                                onShowSortDialog = { showMediaSortDialog = true },
                                onShareSelected = { viewModel.shareMedia(it) },
                                onMoveToVaultSelected = { viewModel.moveToVault(it) },
                                onRestoreFromVaultSelected = { viewModel.restoreFromVault(it) },
                                onMoveToTrashSelected = { viewModel.moveToTrash(it) },
                                onRestoreFromTrashSelected = { viewModel.restoreFromTrash(it) },
                                onDeletePermanentlySelected = { viewModel.deletePermanently(it) },
                                onEmptyTrash = { showEmptyTrashDialog = true },
                                onRequestCopySelected = { copyTargets = it },
                                onRequestMoveSelected = { moveTargets = it },
                                onPickPhotos = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                    )
                                },
                            )
                        }

                        is GalleryScreen.Viewer -> {
                            MediaViewerScreen(
                                state = state,
                                albumId = screen.albumId,
                                initialUri = screen.initialUri,
                                onBack = { viewModel.navigateBack() },
                                onShare = { viewModel.shareMedia(listOf(it)) },
                                onEdit = { viewModel.navigateTo(GalleryScreen.Editor(it)) },
                                onDelete = { item ->
                                    if (item.isTrashed) viewModel.deletePermanently(listOf(item))
                                    else viewModel.moveToTrash(listOf(item))
                                },
                                onMoveToVault = { viewModel.moveToVault(listOf(it)) },
                                onRestoreFromVault = { viewModel.restoreFromVault(listOf(it)) },
                                onSetWallpaper = { viewModel.setWallpaper(it) },
                                onRequestRename = { renameTarget = it },
                                onRequestCopy = { copyTargets = listOf(it) },
                                onRequestMove = { moveTargets = listOf(it) },
                                onLoadExif = { viewModel.loadExif(it) },
                                onDismissExif = { viewModel.dismissExif() },
                                onRequestSlideshowSettings = { showSlideshowDialog = true },
                            )
                        }

                        is GalleryScreen.Editor -> {
                            PhotoEditorScreen(
                                item = screen.item,
                                onBack = { viewModel.navigateBack() },
                                onSave = { rot, flipH, flipV, crop, filter, bright, contrast, sat ->
                                    viewModel.saveEditedPhoto(
                                        item = screen.item,
                                        rotationDeg = rot,
                                        flipH = flipH,
                                        flipV = flipV,
                                        cropRatio = crop,
                                        filter = filter,
                                        brightness = bright,
                                        contrast = contrast,
                                        saturation = sat,
                                    )
                                },
                            )
                        }

                        is GalleryScreen.Settings -> {
                            SettingsScreen(
                                state = state,
                                onBack = { viewModel.navigateBack() },
                                onToggleAppLock = { viewModel.toggleAppLock(it) },
                                onChangePin = { viewModel.startChangePin() },
                                onToggleVaultLock = { viewModel.setVaultLockEnabled(it) },
                                onToggleBiometric = { viewModel.setBiometricEnabled(it) },
                                onSelectAutoLock = { viewModel.setAutoLockTimeout(it) },
                                onSelectTheme = { viewModel.setThemeMode(it) },
                                onSelectAccent = { viewModel.setAccentPreset(it) },
                                onSelectAlbumView = { viewModel.setAlbumViewMode(it) },
                                onSelectGridCols = { viewModel.setGridColumns(it) },
                                onToggleShowFilenames = { viewModel.setShowFilenames(it) },
                                onToggleShowHidden = { viewModel.setShowHiddenFolders(it) },
                                onRemoveExcludedFolder = { viewModel.toggleExcludeFolder(it) },
                                onOpenVault = { viewModel.openAlbum(VirtualAlbumIds.VAULT, "Brankas Privat") },
                                onOpenTrash = { viewModel.openAlbum(VirtualAlbumIds.TRASH, "Sampah") },
                                onClearCache = { viewModel.clearThumbnailCache() },
                            )
                        }
                    }
                }
            }

            // Dialogs
            if (showAlbumSortDialog) {
                SortDialog(
                    title = "Urutkan Album",
                    current = state.settings.albumSort,
                    onSelect = { viewModel.setAlbumSort(it) },
                    onDismiss = { showAlbumSortDialog = false },
                )
            }
            if (showMediaSortDialog) {
                SortDialog(
                    title = "Urutkan Foto & Video",
                    current = state.settings.mediaSort,
                    onSelect = { viewModel.setMediaSort(it) },
                    onDismiss = { showMediaSortDialog = false },
                )
            }
            if (showSlideshowDialog) {
                SlideshowIntervalDialog(
                    currentSec = state.settings.slideshowIntervalSec,
                    onConfirm = { viewModel.setSlideshowInterval(it) },
                    onDismiss = { showSlideshowDialog = false },
                )
            }
            if (showEmptyTrashDialog) {
                ConfirmActionDialog(
                    title = "Kosongkan Sampah?",
                    message = "Semua ${state.trashItems.size} item di Sampah akan dihapus permanen dan tidak bisa dikembalikan.",
                    confirmLabel = "Hapus Permanen",
                    onConfirm = { viewModel.emptyTrash() },
                    onDismiss = { showEmptyTrashDialog = false },
                )
            }
            renameTarget?.let { item ->
                RenameDialog(
                    currentName = item.displayName,
                    onConfirm = { newName -> viewModel.renameItem(item, newName) },
                    onDismiss = { renameTarget = null },
                )
            }
            copyTargets?.let { items ->
                FolderPickerDialog(
                    title = "Salin ${items.size} item ke…",
                    albums = state.albums,
                    onSelectPath = { path -> viewModel.copyToFolder(items, path) },
                    onDismiss = { copyTargets = null },
                )
            }
            moveTargets?.let { items ->
                FolderPickerDialog(
                    title = "Pindahkan ${items.size} item ke…",
                    albums = state.albums,
                    onSelectPath = { path -> viewModel.moveToFolder(items, path) },
                    onDismiss = { moveTargets = null },
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            ) { data ->
                Snackbar(snackbarData = data)
            }
        }
    }
}
