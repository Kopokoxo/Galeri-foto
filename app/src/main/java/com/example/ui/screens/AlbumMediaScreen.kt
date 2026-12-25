package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaItem
import com.example.data.VirtualAlbumIds
import com.example.ui.GalleryUiState
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.pinchStepDetector
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AlbumMediaScreen(
    state: GalleryUiState,
    albumId: String,
    title: String,
    onBack: () -> Unit,
    onOpenViewer: (MediaItem) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onChangeColumns: (Int) -> Unit,
    onShowSortDialog: () -> Unit,
    onShareSelected: (List<MediaItem>) -> Unit,
    onMoveToVaultSelected: (List<MediaItem>) -> Unit,
    onRestoreFromVaultSelected: (List<MediaItem>) -> Unit,
    onMoveToTrashSelected: (List<MediaItem>) -> Unit,
    onRestoreFromTrashSelected: (List<MediaItem>) -> Unit,
    onDeletePermanentlySelected: (List<MediaItem>) -> Unit,
    onEmptyTrash: () -> Unit,
    onRequestCopySelected: (List<MediaItem>) -> Unit,
    onRequestMoveSelected: (List<MediaItem>) -> Unit,
    onPickPhotos: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var zoomFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(zoomFeedback) {
        if (zoomFeedback != null) {
            delay(950)
            zoomFeedback = null
        }
    }

    val mediaList = remember(
        state.deviceMedia,
        state.importedMedia,
        state.vaultItems,
        state.trashItems,
        state.settings.mediaSort,
        state.settings.excludedFolders,
        albumId,
    ) {
        state.mediaForAlbum(albumId)
    }

    val isVault = albumId == VirtualAlbumIds.VAULT
    val isTrash = albumId == VirtualAlbumIds.TRASH
    val cols = state.settings.gridColumns.coerceIn(2, 5)
    val selectedItems = remember(mediaList, state.selectedUris) {
        mediaList.filter { state.selectedUris.contains(it.uri.toString()) }
    }

    // Group by readable date for QuickPic-style date headers
    val grouped = remember(mediaList) {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        mediaList.groupBy { fmt.format(Date(it.sortTimeMs)) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (state.isMultiSelectActive) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.testTag("clear_selection_button"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Batal")
                        }
                    },
                    title = { Text("${state.selectedUris.size} dipilih") },
                    actions = {
                        IconButton(
                            onClick = onSelectAll,
                            modifier = Modifier.testTag("select_all_button"),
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
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("album_media_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${mediaList.size} item • $cols kolom",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        if (isTrash && mediaList.isNotEmpty()) {
                            TextButton(
                                onClick = onEmptyTrash,
                                modifier = Modifier.testTag("empty_trash_button"),
                            ) {
                                Text("Kosongkan", color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val next = if (cols >= 5) 2 else cols + 1
                                    onChangeColumns(next)
                                },
                                modifier = Modifier.testTag("grid_cols_button"),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_grid),
                                    contentDescription = "Ubah Kolom",
                                )
                            }
                            IconButton(
                                onClick = onShowSortDialog,
                                modifier = Modifier.testTag("album_media_sort_button"),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sort),
                                    contentDescription = "Urutkan",
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (state.isMultiSelectActive) {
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
                        if (isTrash) {
                            BatchActionIcon(
                                iconRes = R.drawable.ic_restore,
                                label = "Pulihkan",
                                onClick = { onRestoreFromTrashSelected(selectedItems) },
                            )
                            BatchActionIcon(
                                iconRes = null,
                                vector = Icons.Default.Delete,
                                label = "Hapus",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { onDeletePermanentlySelected(selectedItems) },
                            )
                        } else {
                            BatchActionIcon(
                                iconRes = null,
                                vector = Icons.Default.Share,
                                label = "Bagikan",
                                onClick = { onShareSelected(selectedItems) },
                            )
                            if (!isVault) {
                                BatchActionIcon(
                                    iconRes = R.drawable.ic_copy,
                                    label = "Salin",
                                    onClick = { onRequestCopySelected(selectedItems) },
                                )
                                BatchActionIcon(
                                    iconRes = R.drawable.ic_move_folder,
                                    label = "Pindah",
                                    onClick = { onRequestMoveSelected(selectedItems) },
                                )
                                BatchActionIcon(
                                    iconRes = R.drawable.ic_vault,
                                    label = "Brankas",
                                    onClick = { onMoveToVaultSelected(selectedItems) },
                                )
                            } else {
                                BatchActionIcon(
                                    iconRes = R.drawable.ic_restore,
                                    label = "Keluarkan",
                                    onClick = { onRestoreFromVaultSelected(selectedItems) },
                                )
                            }
                            BatchActionIcon(
                                iconRes = null,
                                vector = Icons.Default.Delete,
                                label = "Sampah",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { onMoveToTrashSelected(selectedItems) },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (mediaList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painter = painterResource(
                            when {
                                isVault -> R.drawable.ic_vault
                                isTrash -> R.drawable.ic_restore
                                else -> R.drawable.ic_photo
                            },
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when {
                            isVault -> "Brankas Privat Kosong"
                            isTrash -> "Sampah Kosong"
                            else -> "Belum Ada Media"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            isVault -> "Pindahkan foto sensitif ke sini agar tersembunyi dan terkunci PIN."
                            isTrash -> "Item yang Anda hapus akan disimpan sementara di sini."
                            else -> "Tambahkan foto dari perangkat untuk mulai menjelajah."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!isVault && !isTrash) {
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onPickPhotos) {
                            Text("Pilih Foto")
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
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
                                        )
                                    } else Modifier,
                                )
                                .testTag("media_tile_${item.id}"),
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
                    Spacer(Modifier.height(16.dp))
                }
            }
            zoomFeedback?.let { label ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 28.dp),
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
}

@Composable
private fun BatchActionIcon(
    iconRes: Int?,
    label: String,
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
