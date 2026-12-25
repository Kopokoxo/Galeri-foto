package com.example.ui.screens

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.ExifDetails
import com.example.data.MediaItem
import com.example.data.rememberFullBitmap
import com.example.ui.GalleryUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    state: GalleryUiState,
    albumId: String,
    initialUri: String,
    onBack: () -> Unit,
    onShare: (MediaItem) -> Unit,
    onEdit: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onMoveToVault: (MediaItem) -> Unit,
    onRestoreFromVault: (MediaItem) -> Unit,
    onSetWallpaper: (MediaItem) -> Unit,
    onRequestRename: (MediaItem) -> Unit,
    onRequestCopy: (MediaItem) -> Unit,
    onRequestMove: (MediaItem) -> Unit,
    onLoadExif: (MediaItem) -> Unit,
    onDismissExif: () -> Unit,
    onRequestSlideshowSettings: () -> Unit,
) {
    val items = remember(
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

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val initialIndex = remember(items, initialUri) {
        items.indexOfFirst { it.uri.toString() == initialUri }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { items.size })

    var chromeVisible by remember { mutableStateOf(true) }
    var menuExpanded by remember { mutableStateOf(false) }
    var slideshowActive by remember { mutableStateOf(false) }
    var manualRotation by remember(pagerState.currentPage) { mutableFloatStateOf(0f) }

    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()

    // Auto slideshow timer
    LaunchedEffect(slideshowActive, pagerState.currentPage, state.settings.slideshowIntervalSec) {
        if (slideshowActive && items.size > 1) {
            delay(state.settings.slideshowIntervalSec * 1000L)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            if (item.isVideo) {
                VideoPlayerPage(
                    item = item,
                    onToggleChrome = { chromeVisible = !chromeVisible },
                )
            } else {
                ZoomableImagePage(
                    item = item,
                    extraRotation = if (page == pagerState.currentPage) manualRotation else 0f,
                    onTap = { chromeVisible = !chromeVisible },
                )
            }
        }

        // Top chrome overlay
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("viewer_back_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentItem.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${pagerState.currentPage + 1} / ${items.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
                IconButton(
                    onClick = { slideshowActive = !slideshowActive },
                    modifier = Modifier.testTag("viewer_slideshow_button"),
                ) {
                    Icon(
                        painter = painterResource(
                            if (slideshowActive) R.drawable.ic_pause else R.drawable.ic_slideshow,
                        ),
                        contentDescription = "Slideshow",
                        tint = if (slideshowActive) MaterialTheme.colorScheme.primary else Color.White,
                    )
                }
                IconButton(
                    onClick = { onLoadExif(currentItem) },
                    modifier = Modifier.testTag("viewer_info_button"),
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "Info & EXIF",
                        tint = Color.White,
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("viewer_more_button"),
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Opsi Lainnya",
                            tint = Color.White,
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        if (!currentItem.isVideo && !currentItem.isTrashed) {
                            DropdownMenuItem(
                                text = { Text("Putar 90°") },
                                onClick = {
                                    menuExpanded = false
                                    manualRotation = (manualRotation + 90f) % 360f
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Atur sebagai Wallpaper") },
                                onClick = {
                                    menuExpanded = false
                                    onSetWallpaper(currentItem)
                                },
                            )
                        }
                        if (!currentItem.isTrashed) {
                            DropdownMenuItem(
                                text = { Text("Ganti Nama") },
                                onClick = {
                                    menuExpanded = false
                                    onRequestRename(currentItem)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Salin ke Folder") },
                                onClick = {
                                    menuExpanded = false
                                    onRequestCopy(currentItem)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Pindah ke Folder") },
                                onClick = {
                                    menuExpanded = false
                                    onRequestMove(currentItem)
                                },
                            )
                            if (currentItem.isVault) {
                                DropdownMenuItem(
                                    text = { Text("Keluarkan dari Brankas") },
                                    onClick = {
                                        menuExpanded = false
                                        onRestoreFromVault(currentItem)
                                    },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Pindah ke Brankas Privat") },
                                    onClick = {
                                        menuExpanded = false
                                        onMoveToVault(currentItem)
                                    },
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("Interval Slideshow (${state.settings.slideshowIntervalSec}d)") },
                            onClick = {
                                menuExpanded = false
                                onRequestSlideshowSettings()
                            },
                        )
                    }
                }
            }
        }

        // Bottom quick toolbar
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerActionButton(
                    label = "Bagikan",
                    testTag = "viewer_share_button",
                    onClick = { onShare(currentItem) },
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Bagikan", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                if (!currentItem.isVideo && !currentItem.isTrashed) {
                    ViewerActionButton(
                        label = "Edit",
                        testTag = "viewer_edit_button",
                        onClick = { onEdit(currentItem) },
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Foto", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                ViewerActionButton(
                    label = "Hapus",
                    testTag = "viewer_delete_button",
                    onClick = { onDelete(currentItem) },
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFFF6B6B), modifier = Modifier.size(22.dp))
                }
            }
        }

        // Slideshow badge
        if (slideshowActive && !chromeVisible) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(14.dp)
                    .clickable { slideshowActive = false },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pause),
                        contentDescription = "Hentikan Slideshow",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Slideshow", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }

        // EXIF Details Bottom Sheet
        state.exifDetails?.let { details ->
            ModalBottomSheet(
                onDismissRequest = onDismissExif,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                ExifSheetContent(details = details)
            }
        }
    }
}

@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    extraRotation: Float,
    onTap: () -> Unit,
) {
    val bmp = rememberFullBitmap(item = item, maxDimPx = 2048)
    val imageBmp = remember(bmp) { bmp?.asImageBitmap() }

    var scale by remember(item.uri) { mutableFloatStateOf(1f) }
    var offsetX by remember(item.uri) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.uri) { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.uri) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            scale = 2.6f
                        }
                    },
                )
            }
            .pointerInput(item.uri) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = newScale
                    if (newScale > 1f) {
                        val maxShift = (newScale - 1f) * 600f
                        offsetX = (offsetX + pan.x).coerceIn(-maxShift, maxShift)
                        offsetY = (offsetY + pan.y).coerceIn(-maxShift, maxShift)
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (imageBmp != null) {
            Image(
                bitmap = imageBmp,
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY,
                        rotationZ = extraRotation,
                    ),
            )
        }
    }
}

@Composable
private fun VideoPlayerPage(
    item: MediaItem,
    onToggleChrome: () -> Unit,
) {
    var playing by remember(item.uri) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onToggleChrome() },
        contentAlignment = Alignment.Center,
    ) {
        if (playing) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setVideoURI(item.uri)
                        setOnPreparedListener { mp ->
                            mp.isLooping = false
                            start()
                        }
                        setOnCompletionListener { playing = false }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val frame = rememberFullBitmap(item = item, maxDimPx = 1080)
            val img = remember(frame) { frame?.asImageBitmap() }
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .clickable { playing = true }
                    .testTag("viewer_play_video_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = "Putar Video",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
    }
}

@Composable
private fun ViewerActionButton(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
    ) {
        icon()
        Spacer(Modifier.height(3.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun ExifSheetContent(details: ExifDetails) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Info & Detail EXIF",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        ExifRow("Nama File", details.fileName)
        ExifRow("Folder", details.path)
        ExifRow("Tanggal", details.dateFormatted)
        ExifRow("Resolusi", details.resolution)
        ExifRow("Ukuran", details.sizeFormatted)
        ExifRow("Format", details.mimeType)
        details.durationFormatted?.let { ExifRow("Durasi", it) }
        details.orientation?.let { ExifRow("Orientasi", it) }
        val camera = listOfNotNull(details.cameraMake, details.cameraModel).joinToString(" ").trim()
        if (camera.isNotBlank()) ExifRow("Kamera", camera)
        details.aperture?.let { ExifRow("Bukaan (Aperture)", it) }
        details.shutterSpeed?.let { ExifRow("Shutter Speed", it) }
        details.iso?.let { ExifRow("ISO", it) }
        details.focalLength?.let { ExifRow("Focal Length", it) }
        if (details.hasGps) ExifRow("Lokasi GPS", "Tersedia dalam metadata")
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ExifRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f),
        )
    }
}
