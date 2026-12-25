package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Album
import com.example.data.AlbumViewMode
import com.example.data.HomeTab
import com.example.data.MediaItem
import com.example.data.VirtualAlbumIds
import com.example.data.formatFileSize
import com.example.ui.GalleryUiState
import com.example.ui.components.MaterialFramedIconButton
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.pinchStepDetector
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AlbumsScreen(
    state: GalleryUiState,
    onSelectTab: (HomeTab) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenViewer: (MediaItem) -> Unit,
    onRequestPermission: () -> Unit,
    onPickPhotos: () -> Unit,
    onOpenSettings: () -> Unit,
    onChangeColumns: (Int) -> Unit,
    onChangeAlbumViewMode: (AlbumViewMode) -> Unit,
    onTogglePinAlbum: (String) -> Unit,
    onExcludeAlbum: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAllPhotos: () -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: (List<MediaItem>) -> Unit,
    onRequestCopySelected: (List<MediaItem>) -> Unit,
    onRequestMoveSelected: (List<MediaItem>) -> Unit,
    onMoveToVaultSelected: (List<MediaItem>) -> Unit,
    onMoveToTrashSelected: (List<MediaItem>) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var zoomFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(zoomFeedback) {
        if (zoomFeedback != null) {
            delay(950)
            zoomFeedback = null
        }
    }

    val albums = state.albums
    val allPhotos = remember(
        state.deviceMedia,
        state.importedMedia,
        state.settings.excludedFolders,
        state.settings.mediaSort,
    ) {
        state.mediaForAlbum(VirtualAlbumIds.ALL_MEDIA)
    }
    val selectedItems = remember(allPhotos, state.selectedUris) {
        allPhotos.filter { state.selectedUris.contains(it.uri.toString()) }
    }
    val cols = state.settings.gridColumns.coerceIn(2, 5)
    val isPhotosTab = state.homeTab == HomeTab.PHOTOS

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (state.isMultiSelectActive && isPhotosTab) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.testTag("home_clear_selection_button"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Batal")
                        }
                    },
                    title = { Text("${state.selectedUris.size} dipilih") },
                    actions = {
                        IconButton(
                            onClick = onSelectAllPhotos,
                            modifier = Modifier.testTag("home_select_all_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_select_all),
                                contentDescription = "Pilih Semua",
                            )
                        }
                    },
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    title = {
                        Text(
                            text = "Galeri Foto",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    actions = {
                        MaterialFramedIconButton(
                            onClick = onOpenSettings,
                            testTag = "albums_settings_button",
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Pengaturan",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    },
                )
            }
        },
        bottomBar = {
            if (state.isMultiSelectActive && isPhotosTab) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HomeBatchButton(
                            label = "Bagikan",
                            iconRes = null,
                            vector = Icons.Default.Share,
                            onClick = { onShareSelected(selectedItems) },
                        )
                        HomeBatchButton(
                            label = "Salin",
                            iconRes = R.drawable.ic_copy,
                            onClick = { onRequestCopySelected(selectedItems) },
                        )
                        HomeBatchButton(
                            label = "Pindah",
                            iconRes = R.drawable.ic_move_folder,
                            onClick = { onRequestMoveSelected(selectedItems) },
                        )
                        HomeBatchButton(
                            label = "Kunci",
                            iconRes = R.drawable.ic_vault,
                            onClick = { onMoveToVaultSelected(selectedItems) },
                        )
                        HomeBatchButton(
                            label = "Hapus",
                            iconRes = null,
                            vector = Icons.Default.Delete,
                            tint = MaterialTheme.colorScheme.error,
                            onClick = { onMoveToTrashSelected(selectedItems) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (!state.isMultiSelectActive) {
                FloatingActionButton(
                    onClick = onPickPhotos,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("pick_photos_fab"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Foto")
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Only two clean AOSP Material view choices: Foto | Folder
            if (!state.isMultiSelectActive) {
                FotoFolderTabBar(
                    selectedTab = state.homeTab,
                    onSelectTab = onSelectTab,
                )
            }

            if (!state.hasMediaPermission && allPhotos.isEmpty() && albums.isEmpty()) {
                PermissionOnboardingCard(
                    onRequestPermission = onRequestPermission,
                    onPickPhotos = onPickPhotos,
                )
            } else if (!state.hasMediaPermission) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    CompactPermissionBanner(onRequestPermission = onRequestPermission)
                }
            }

            if (isPhotosTab) {
                val grouped = remember(allPhotos) {
                    val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                    allPhotos.groupBy { fmt.format(Date(it.sortTimeMs)) }
                }

                if (allPhotos.isEmpty()) {
                    if (state.hasMediaPermission) {
                        EmptySimpleView("Belum Ada Foto", "Cubit layar untuk mengatur ukuran grid.")
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier
                            .fillMaxSize()
                            .pinchStepDetector(
                                onZoomIn = {
                                    if (cols > 2) {
                                        val next = cols - 1
                                        onChangeColumns(next)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        zoomFeedback = "$next Kolom"
                                    }
                                },
                                onZoomOut = {
                                    if (cols < 5) {
                                        val next = cols + 1
                                        onChangeColumns(next)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        zoomFeedback = "$next Kolom"
                                    }
                                },
                            ),
                        contentPadding = PaddingValues(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        grouped.forEach { (dateLabel, itemsForDate) ->
                            item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_$dateLabel") {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                            items(itemsForDate, key = { it.uri.toString() }) { item ->
                                val uriStr = item.uri.toString()
                                val isSelected = state.selectedUris.contains(uriStr)
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (state.isMultiSelectActive) onToggleSelect(uriStr)
                                                else onOpenViewer(item)
                                            },
                                            onLongClick = { onToggleSelect(uriStr) },
                                        )
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    width = 3.dp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = RoundedCornerShape(4.dp),
                                                )
                                            } else Modifier,
                                        )
                                        .testTag("home_media_tile_${item.id}"),
                                ) {
                                    MediaThumbnail(
                                        item = item,
                                        sizePx = if (cols <= 2) 520 else 320,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (state.settings.showFilenames && cols <= 3) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .background(Color.Black.copy(alpha = 0.55f))
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = item.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Dipilih",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(Modifier.height(76.dp))
                        }
                    }
                }
            } else {
                val folderPinchMod = Modifier.pinchStepDetector(
                    onZoomIn = {
                        val next = when (state.settings.albumViewMode) {
                            AlbumViewMode.LIST -> AlbumViewMode.COMPACT
                            AlbumViewMode.COMPACT -> AlbumViewMode.GRID
                            AlbumViewMode.GRID -> AlbumViewMode.GRID
                        }
                        if (next != state.settings.albumViewMode) {
                            onChangeAlbumViewMode(next)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            zoomFeedback = "Tampilan: ${next.label}"
                        }
                    },
                    onZoomOut = {
                        val next = when (state.settings.albumViewMode) {
                            AlbumViewMode.GRID -> AlbumViewMode.COMPACT
                            AlbumViewMode.COMPACT -> AlbumViewMode.LIST
                            AlbumViewMode.LIST -> AlbumViewMode.LIST
                        }
                        if (next != state.settings.albumViewMode) {
                            onChangeAlbumViewMode(next)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            zoomFeedback = "Tampilan: ${next.label}"
                        }
                    },
                )

                if (albums.isEmpty()) {
                    if (state.hasMediaPermission) {
                        EmptySimpleView("Belum Ada Folder", "Cubit layar untuk mengubah tampilan folder.")
                    }
                } else if (state.settings.albumViewMode == AlbumViewMode.LIST) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(folderPinchMod),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(albums, key = { it.id }) { album ->
                            AlbumListRow(
                                album = album,
                                onClick = { onOpenAlbum(album.id, album.name) },
                                onTogglePin = { onTogglePinAlbum(album.id) },
                                onExclude = { onExcludeAlbum(album.relativeKey()) },
                            )
                        }
                        item { Spacer(Modifier.height(76.dp)) }
                    }
                } else {
                    val folderCols = if (state.settings.albumViewMode == AlbumViewMode.COMPACT) 3 else 2
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(folderCols),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(folderPinchMod),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(albums, key = { it.id }) { album ->
                            AlbumGridCard(
                                album = album,
                                compact = state.settings.albumViewMode == AlbumViewMode.COMPACT,
                                onClick = { onOpenAlbum(album.id, album.name) },
                                onTogglePin = { onTogglePinAlbum(album.id) },
                                onExclude = { onExcludeAlbum(album.relativeKey()) },
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(Modifier.height(76.dp))
                        }
                    }
                }
            }
        }

        // Subtle AOSP floating pill when user pinches to resize grid/view
        zoomFeedback?.let { label ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        }
    }
}

@Composable
private fun FotoFolderTabBar(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HomeTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val iconRes = if (tab == HomeTab.PHOTOS) R.drawable.ic_photo else R.drawable.ic_folder
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 10.dp)
                        .testTag("home_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySimpleView(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_photo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeBatchButton(
    label: String,
    iconRes: Int?,
    vector: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (vector != null) {
                    Icon(vector, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}

private fun Album.relativeKey(): String = path.ifBlank { id }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumGridCard(
    album: Album,
    compact: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onExclude: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (compact) 0.92f else 1.0f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { if (!album.isVirtual) menuExpanded = true },
            )
            .testTag("album_card_${album.id}"),
    ) {
        album.coverItem?.let { cover ->
            MediaThumbnail(
                item = cover,
                sizePx = 420,
                showBadges = false,
                modifier = Modifier.fillMaxSize(),
            )
        } ?: Icon(
            painter = painterResource(R.drawable.ic_folder),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier
                .size(44.dp)
                .align(Alignment.Center),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                    ),
                ),
        )

        if (album.isPinned) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(20.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "★",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${album.count} item",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f),
                )
                if (!compact && album.totalSizeBytes > 0L) {
                    Text(
                        text = "• ${formatFileSize(album.totalSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }
        }

        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
                text = { Text(if (album.isPinned) "Lepas Sematan" else "Sematkan di Atas") },
                onClick = {
                    menuExpanded = false
                    onTogglePin()
                },
            )
            DropdownMenuItem(
                text = { Text("Sembunyikan Folder") },
                onClick = {
                    menuExpanded = false
                    onExclude()
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumListRow(
    album: Album,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onExclude: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { if (!album.isVirtual) menuExpanded = true },
            )
            .testTag("album_row_${album.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                album.coverItem?.let { cover ->
                    MediaThumbnail(
                        item = cover,
                        sizePx = 240,
                        showBadges = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                } ?: Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${album.count} item • ${formatFileSize(album.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = album.path,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
                text = { Text(if (album.isPinned) "Lepas Sematan" else "Sematkan di Atas") },
                onClick = {
                    menuExpanded = false
                    onTogglePin()
                },
            )
            DropdownMenuItem(
                text = { Text("Sembunyikan Folder") },
                onClick = {
                    menuExpanded = false
                    onExclude()
                },
            )
        }
    }
}

@Composable
private fun PermissionOnboardingCard(
    onRequestPermission: () -> Unit,
    onPickPhotos: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_photo),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Akses Galeri Perangkat",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Izinkan Galeri Foto membaca foto dan folder Anda dengan cepat — atau pilih foto tertentu tanpa izin penuh.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grant_permission_button"),
            ) {
                Text("Izinkan Akses Galeri")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onPickPhotos,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_without_permission_button"),
            ) {
                Text("Pilih Foto (Tanpa Izin)")
            }
        }
    }
}

@Composable
private fun CompactPermissionBanner(onRequestPermission: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRequestPermission),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Ketuk untuk izinkan akses seluruh foto & folder",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Izinkan",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
